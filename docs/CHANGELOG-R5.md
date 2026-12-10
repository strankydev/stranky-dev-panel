# STRÁNKY.DEV PANEL — 0.0.1.0b-r5

- R5-001: Nová zamykací obrazovka s hlavním SVG logem z původní URL, místní mezipamětí obrázku a ikonou otisku. Při nedostupnosti SVG se zobrazí původní ikona a text.
- R5-002: Čistý seznam schránek, oddělená správa, tlačítko Zobrazit e-maily. Jednorázová relace UAPI Session/create_webmail_session_for_mail_user a HTTPS POST na webmail:2096. Roundcube je preferovaný; pokud automatické přihlášení není povolené, lze otevřít ruční přihlášení. WebView omezuje navigaci a zdroje na webmailový origin, maže lokální webmailové cookies a data při zavření. Neobsahuje stahování příloh ani nahrávání souborů z WebView. Kompatibilita se serverem vyžaduje test.
- R5-003: Kontakt a podpora: https://stranky.dev/, developers@stranky.dev, https://wa.me/420607422554, https://fb.me/stranky.dev. Dostupné z přehledu, nastavení, nástrojů a O aplikaci.
- R5-004: Nativní animace tří radiálních gradientů s průhlednými kartami, světlý a tmavý režim, vypínač v nastavení. Animace pozastavená při onPause; bez skutečného rozostření karet.
- R5-005: Stav služeb z https://stranky.dev/stat.txt. UTF-8 JSON schema_version 1; services je pole položek id, name, status a message; updated_at a message jsou volitelné. Stavy: ok, degraded, maintenance, outage, unknown. Obnova po otevření a po 60 s pouze při zobrazení stránky, ruční obnova, poslední úspěšná odpověď v místní mezipaměti s časem načtení. Jde o ručně publikovaný stav, nikoli monitoring. Zdroj nevyžaduje přihlášení cPanel.

## Testování na zařízení
1. Zkompilovat a nainstalovat APK přes stávající workflow (workflow se v aktualizaci nemění).
2. Zapnout zámek a restartovat aplikaci: logo, otisk/PIN, offline náhradní ikona.
3. Ověřit e-mailové účty, otevřít dvě různé schránky postupně, zkontrolovat správného uživatele a návrat do seznamu; vyzkoušet nedostupný webmail.
4. Zkontrolovat odkazy podpory, WhatsApp a Facebook.
5. Ověřit animaci v obou motivech a její vypnutí v Nastavení.
6. Nahrát stat.txt na server, změnit stav, obnovit stránku, otestovat offline režim a neplatný JSON.

Přístupové údaje do aplikace ani tohoto balíčku nejsou vloženy. Snímky obrazovky zůstávají povolené. Android kompilace a živý server vyžadují ověření.
