#!/usr/bin/env python3
"""Read-only cPanel UAPI smoke test. Python 3, no dependencies."""
import getpass, http.client, json, ssl, socket
from urllib.parse import urlencode

HOST = 'cpanel.stranky.dev'
USER = 'demos'
PORT = 2083
TESTS = [
 ('Variables','get_user_information',{}),
 ('Features','list_features',{}),
 ('DomainInfo','list_domains',{}),
 ('Email','list_pops_with_disk',{}),
 ('Fileman','list_files',{'dir':'/home/demos','show_hidden':'0'}),
 ('Quota','get_quota_info',{}),
 ('Mysql','list_databases',{}),
 ('Mysql','list_users',{}),
 ('Ftp','list_ftp',{}),
 ('Backup','list_backups',{}),
 ('SSL','installed_hosts',{}),
 ('Cron','list_cron',{}),
 ('LangPHP','php_get_vhost_versions',{}),
 ('StatsBar','get_stats',{'display':'diskusage|bandwidthusage|emailaccounts|cpanelversion'}),
]

def main():
    token = getpass.getpass('API token (nezobrazuje se): ').strip()
    if not token or '\r' in token or '\n' in token:
        print('Neplatný vstup.'); return 1
    report = []
    for module, func, params in TESTS:
        name = f'{module}/{func}'
        path = '/execute/'+name+('?' + urlencode(params) if params else '')
        conn = http.client.HTTPSConnection(HOST,PORT,timeout=12,context=ssl.create_default_context())
        try:
            conn.request('GET',path,headers={'Authorization':f'cpanel {USER}:{token}','Accept':'application/json','Cache-Control':'no-store'})
            res = conn.getresponse()
            if res.status != 200:
                status = f'HTTP {res.status}'
            else:
                payload = json.loads(res.read(8*1024*1024).decode('utf-8'))
                result = payload.get('result',payload)
                status = 'OK' if result.get('status') in (1,'1') else 'UAPI odmítlo operaci (parametry/oprávnění/dostupnost)'
            report.append((name,status)); print(name,':',status)
            if res.status in (401,403) and len(report)==1: break
        except (socket.gaierror, ssl.SSLError, TimeoutError, OSError, http.client.HTTPException) as e:
            print('Spojení selhalo:',type(e).__name__); return 2
        except (ValueError,AttributeError):
            status='Neplatná JSON odpověď'; report.append((name,status)); print(name,':',status)
        finally:
            conn.close()
    print(f'Úspěšné: {sum(s=="OK" for _,s in report)}/{len(TESTS)}; provedené: {len(report)}. Žádné údaje účtu ani token nejsou vypisovány.')
    return 0 if all(s=='OK' for _,s in report) and len(report)==len(TESTS) else 3

if __name__ == '__main__':
    raise SystemExit(main())
