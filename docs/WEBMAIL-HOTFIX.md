# R5 — oprava Webmailu a SSO

- Výchozí HTTPS adresa: `https://webmail.stranky.dev` (port 443). Stejná adresa pro ruční přihlášení.
- SSO: UAPI vytvoří novou jednorázovou relaci pro vybranou schránku; POST `session` na `/cpsess…/login`. Při neúspěchu lze tlačítkem **SSO :2096** vytvořit novou relaci a použít přímý hostname vrácený API. Jednorázová relace se neopakuje.
- Cookies včetně cookies třetích stran, JavaScript, DOM Storage (localStorage/sessionStorage), obrázky a přesměrování mezi povolenými HTTPS adresami. TLS se nadále ověřuje; externí originy a HTTP zůstávají blokované.
- Automatický přechod do Roundcube z Webmail Home používá aktuální token a host po přesměrování. Viditelný průběh, chyby sítě/HTTP/TLS, timeout 30 sekund a ruční volby místo prázdné obrazovky.
- Relace zůstává aktivní při otevřeném Webmailu; cookies a data jsou vyčištěny při zavření, aby se další schránka neotevřela pod předchozím účtem.
- Změněny pouze MainActivity.kt (část Webmail) a WebmailSession.kt; stav služeb, stat.txt, verze a ostatní soubory R5 beze změny. Balíček je aktualizační ZIP, ne celý projekt ani APK.

## Ověření po sestavení
1. Otevřít vybranou schránku, zkontrolovat SSO a obsah Roundcube.
2. Pokud proxy SSO nefunguje, zkusit SSO :2096, poté ruční login na webmail.stranky.dev.
3. Zavřít Webmail, otevřít jinou schránku a ověřit, že relace nejsou sdílené.
4. Zkusit offline režim a neplatný certifikát; očekává se viditelná chyba, nikoli obejití TLS.

Živou dostupnost webmail.stranky.dev ani Android sestavení nelze v tomto prostředí ověřit (chybí celý Gradle projekt a Android SDK). Funkčnost SSO přes proxy závisí na konfiguraci cPanelu. 
