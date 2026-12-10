#!/usr/bin/env python3
"""Local cPanel Webmail SSO diagnostic; no tokens, cookies or mail bodies printed."""
import getpass
import http.cookiejar
import json
import re
import ssl
import urllib.error
import urllib.parse as u
import urllib.request as r

class NoRedirect(r.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def location(url):
    x = u.urlsplit(url)
    if x.scheme != 'https' or not x.hostname:
        return '[nepovolený protokol nebo adresa]'
    p = x.path
    kind = ('Roundcube' if '/3rdparty/roundcube/' in p else
            'Webmail Home' if '/webmail/' in p else
            'login' if p.rstrip('/').endswith('/login') else 'jiná cesta')
    return f'https://{x.hostname}:{x.port or 443} [{kind}]'


def main():
    raw = input('cPanel adresa (např. server.example.cz:2083): ').strip()
    endpoint = u.urlsplit(raw if '://' in raw else 'https://' + raw)
    if (endpoint.scheme != 'https' or not endpoint.hostname or endpoint.username or endpoint.password
            or endpoint.path not in ('', '/') or endpoint.query or endpoint.fragment):
        print('Zadejte čistou HTTPS adresu cPanelu.'); return
    host = endpoint.hostname
    if not re.fullmatch(r'[A-Za-z0-9.-]+', host):
        print('Nepodporovaný hostname.'); return
    base = f'https://{host}:{endpoint.port or 2083}'
    user = input('Uživatel cPanelu: ').strip()
    email = input('Vlastní e-mailová schránka: ').strip()
    local, sep, domain = email.rpartition('@')
    if not sep or not local or not domain or not re.fullmatch(r'[A-Za-z0-9_.-]+', user):
        print('Neplatná schránka nebo uživatel.'); return
    token = getpass.getpass('API token cPanelu (skrytý): ')
    if not token or '\r' in token or '\n' in token:
        print('Neplatný token.'); return
    api = r.build_opener(NoRedirect(), r.HTTPSHandler(context=ssl.create_default_context()))
    req = r.Request(base + '/execute/Session/create_webmail_session_for_mail_user?' + u.urlencode({'login': local, 'domain': domain}), headers={'Authorization': f'cpanel {user}:{token}', 'Accept': 'application/json'})
    print('1. UAPI – vytvoření nové jednorázové relace')
    try:
        with api.open(req, timeout=30) as resp:
            print('   HTTP', resp.status)
            result = json.loads(resp.read(1024 * 1024)).get('result', {})
    except urllib.error.HTTPError as e:
        print('   UAPI HTTP', e.code); return
    if result.get('status') != 1 or not isinstance(result.get('data'), dict):
        print('   UAPI relaci odmítlo nebo nevrátilo data.'); return
    data = result['data']; hostname = data.get('hostname') or host
    path = '/' + str(data.get('token') or '').lstrip('/')
    secret = data.get('session')
    if not isinstance(hostname, str) or not re.fullmatch(r'[A-Za-z0-9.-]+', hostname) or not re.fullmatch(r'/cpsess[0-9]+', path) or not isinstance(secret, str) or not secret:
        print('   Neplatná struktura relace.'); return
    origin = f'https://{hostname}:2096'
    url = origin + path + '/login'
    jar = http.cookiejar.CookieJar()
    web = r.build_opener(NoRedirect(), r.HTTPSHandler(context=ssl.create_default_context()), r.HTTPCookieProcessor(jar))
    print('2. POST webmail login:', location(url))
    req = r.Request(url, data=u.urlencode({'session': secret}).encode(), headers={'Content-Type':'application/x-www-form-urlencoded', 'User-Agent':'STRANKY.DEV Webmail Diagnostic'})
    for i in range(6):
        try:
            response = web.open(req, timeout=30)
        except urllib.error.HTTPError as e:
            response = e
        with response:
            status = response.code
            print(f'   HTTP {status}; cookies v paměti: {len(jar)}; Set-Cookie: {bool(response.headers.get_all("Set-Cookie"))}')
            target = response.headers.get('Location')
            if not target:
                print('   Konečná stránka:', location(req.full_url), '; Content-Type:', (response.headers.get_content_type()))
                print('   Tělo stránky nebylo načteno. HTTP 200 samo nepotvrzuje otevření schránky.'); return
            target = u.urljoin(req.full_url, target)
            print('   Přesměrování:', location(target))
            parsed = u.urlsplit(target)
            if parsed.scheme != 'https' or parsed.hostname != hostname.lower() or (parsed.port or 443) != 2096 or parsed.username or parsed.password:
                print('   Jiný origin – test zastaven bez předání relace.'); return
            if status not in (301, 302, 303):
                print('   Přesměrování vyžaduje další ověření; POST nebude opakován.'); return
            req = r.Request(target, headers={'User-Agent':'STRANKY.DEV Webmail Diagnostic'})
    print('   Příliš mnoho přesměrování.')

if __name__ == '__main__':
    try:
        main()
    except Exception as e:
        # Never print exception details: they may embed the private URL or a token.
        print('Diagnostika skončila chybou:', type(e).__name__)
        if isinstance(e, urllib.error.URLError):
            print('Síťová příčina:', type(e.reason).__name__)
