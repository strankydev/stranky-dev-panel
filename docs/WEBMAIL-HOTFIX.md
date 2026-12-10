# R5-SSO2 — maximalizovaný Webmail a diagnostika

- Vychází z přesně dodaného ZIP R5-SSO-Webmail-1, nepřepisuje jiné obrazovky ani workflow.
- SSO výchozí: hostname z UAPI a HTTPS port 2096 (podle dokumentace cPanel); při null hostname použije server profilu. Proxy webmail.stranky.dev:443 je volitelný pokus s novou jednorázovou relací.
- Samostatné neplovoucí okno Dialog s plnou šířkou/výškou, respektuje systémové lišty a klávesnici. Záhlaví je kompaktní: zpět, Roundcube, menu. WebView vyplní zbývající prostor.
- Diagnostika v menu ⋮ a při chybě: anonymizovaná cílová cesta, průběh, WebView verze, síťové/HTTP/TLS chyby, blokované požadavky, stav DOM, vykreslení, timeout 45 s a rozměry. Bez API tokenu, přihlašovací relace, cookies, adresy schránky a obsahu pošty. Hostname může být viditelný.
- Ruční přihlášení v okně nebo externím prohlížeči, případně proxy. Externí prohlížeč nedostane SSO token. Nepovolují se neplatné certifikáty.
- Přechod do Roundcube z Webmail Home se pokusí použít aktuální token a origin. Cookies a lokální webová data se čistí při zavření.
- Volitelný lokální test HTTP mimo WebView: `python scripts/webmail-diagnostika.py` (Termux: `pkg install python`). Vyžaduje vlastní přístup k cPanelu, zadávaný lokálně. Token skrytý. Nevypisuje tělo odpovědi, session, cookies ani celé URL; nepřeposílá autentizaci na jiný host. Test vytváří vlastní jednorázovou relaci, nemění poštu ani hesla.
- versionCode 6 / versionName 0.0.1.0b-r5-sso2.

## Ověření
Lokálně: 9 kontrol Kotlin (test double pro API/JSON), syntaxe Pythonu a integrita ZIP. Android kompilace, vykreslení a přihlášení na skutečný server nejsou ověřeny v tomto prostředí.

1. Sestavit a nainstalovat APK. Otevřít schránku. Pokud nefunguje, ⋮ → Kopírovat diagnostiku.
2. Zkusit ruční přihlášení v prohlížeči, aby se odlišil problém WebView od síťové dostupnosti nebo konfigurace serveru.
3. Podle potřeby spustit Python diagnostiku HTTP. Nezveřejňovat přístupové údaje ani screenshoty soukromých e-mailů.
4. Zkontrolovat dvě schránky po sobě, návrat, klávesnici, otáčení obrazovky a chybu TLS.
