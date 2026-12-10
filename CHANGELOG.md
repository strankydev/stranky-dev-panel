# CHANGELOG – STRÁNKY.DEV PANEL

## [1.0.6.0] – R10 – 2026-12-10 (kandidát)

- API konzole nahrazena klasickým GUI: každý nástroj se otevře jako formulář s českým popisem, co dělá, a s popsanými parametry (název, k čemu slouží, příklad, povinný/nepovinný). Ruční psaní modulu, funkce a JSON objektu zůstává jen v pokročilém „Vlastním API požadavku“.
- Automatické načítání nabídek: domény a schránky se nabízejí z již načtených dat, databáze, uživatelé a PHP verze se při otevření nástroje načtou ze serveru. Pole jsou rozbalovací (vybrat nebo napsat vlastní hodnotu).
- Oprava diagnostiky 13/15: Cron nemá UAPI ekvivalent – `Cron/list_cron` cPanel odmítá, volá se proto přes API 2 jako `Cron/listcron` (včetně přidání a smazání úlohy). `LangPHP/php_get_vhost_versions` je funkce pro resellery a běžný účet ji může odmítnout – diagnostika nově ověřuje `php_get_installed_versions`, nástroj pro PHP verze domény má nepovinný parametr vhost.
- Změna PHP verze opravena na parametry podle dokumentace (`version`, `vhost-0`).
- Android build a živý test zatím neprovedeny.

## [1.0.5.0] – R9 – 2026-12-10 (kandidát)

- Kontrola nové verze při spuštění: aplikace se podívá na GitHub Releases a když je novější verze, ukáže upozornění s odkazem ke stažení. Ruční kontrola je v Nastavení a v O aplikaci.
- Kontrola je jen čtení, nic nestahuje ani neinstaluje sama. Bez sítě nebo bez vydaného releasu se tiše nic nestane.
- Android build a živý test zatím neprovedeny.

## [1.0.4.0] – R8 – 2026-12-10 (kandidát)
- Interní WebView pro WP Toolkit, Softaculous WordPress Manager a cPanel.
- Přihlášení přes cPanel nebo vložený WHM SSO odkaz; zachování cpsess a cookies v relaci.
- Omezení originu, chybové hlášky, čištění webových dat.
- Android build a živý test zatím neprovedeny.

## [1.0.3.0] – R7 – 2026-12-10 (kandidát)
- Samostatný webový vstup WP Toolkit a náhradní přístup přes cPanel.
- Ruční otevření HTTPS WordPress Admin nezávisle na Softaculous.
- Čtecí diagnostika cPanel Features; nativní seznam Softaculous se načítá na vyžádání.
- Aktualizace verze aplikace, README a názvu CI artefaktu.
- Živý test WP Toolkit a Android sestavení jsou nutné před vydáním.

## [1.0.2.0] – R6 – 2026-12-10
- WP Engine (`8445a44d`).

## R5 SSO2 – 2026-12-10
- Fullscreen Webmail a diagnostika (`5a466ea2`).

## R5 SSO Fix – 2026-12-10
- Opravy Webmail SSO, cookies a Roundcube (`aca1ffeb`).

## R5 Aurora UI – 2026-12-10
- Aurora UI, Roundcube, podpora a stav služeb (`4b63f7a8`).

## R4 – 2026-12-10
- Větší logo, ikony, About a screenshoty (`00f53161`).
