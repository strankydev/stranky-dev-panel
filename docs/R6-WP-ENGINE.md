# STRÁNKY.DEV PANEL — R6 / 1.0.2.0 / WP Engine

Výchozí stav: R5 s hotfixem SSO-Webmail-2. Aktualizace nemění `.github/workflows/android.yml` ani předchozí opravy CI. `versionCode` je 7, `versionName` je 1.0.2.0; ID aplikace zůstává stejné.

## WordPress
- Samostatná pátá navigační položka WordPress, plus zkratka z přehledu. Zachována stránka O aplikaci a stávající obrazovky.
- Nativní seznam WordPress instalací z evidence Softaculous, verze a adresa webu.
- Nová instalace přes HTTPS bez volby přepisu existujících souborů; import ruční instalace.
- WordPress Admin: jednorázový sign-on přes Softaculous, otevíraný v systémovém prohlížeči; možnost ručního přihlášení.
- Ruční aktualizace, záloha souborů a databáze, nastavení automatických aktualizací jádra/pluginů/šablon a WP_DEBUG.
- Pluginy a šablony: seznam, instalace dle slugu z WordPress.org, aktivace, deaktivace pluginů. Při neznámém formátu odpovědi nabídnut webový správce. Po změně znovu otevřete seznam.
- Klon a staging na nový adresář a novou databázi, nikoli nasazení na produkci.
- Pokročilé funkce (obnova zálohy, odstranění instalace, přesun stagingu na produkci, upload vlastních ZIP pluginů) zůstávají ve webovém WordPress Manageru.

## Připojení
Použit je cPanel end-user endpoint `/frontend/jupiter/softaculous/index.live.php` s `api=json`. Nevyžaduje WHM/root. Softaculous musí být na serveru nainstalovaný a dostupný pro příslušný účet. Dokumentace používá Basic autentizaci; podpora tokenu není zaručena. Aplikace zkusí existující profil, umožní zadat heslo cPanelu pouze do paměti procesu, případně otevřít webový WordPress Manager, který může vyžadovat přihlášení. Heslo se neupravuje v uloženém profilu a při změně profilu se odstraní z paměťové reference. TLS ověřování je zachováno, automatické přesměrování API požadavků zakázáno. Změny jsou POST, potvrzené uživatelem, bez automatického opakování. Při timeoutu ověřte skutečný stav serveru, než operaci zopakujete. Webmail R5 zůstává beze změny. WP Engine je interní kódové označení, nikoli integrace stejnojmenné hostingové služby.

## Reference API
https://www.softaculous.com/docs/api/api/

## Ověření
Lokální JVM kontroly `WpRules` (adresy, identifikátory, cíle, SSO a slug). Síťová třída prošla kontrolou kompilace proti minimálním lokálním stubům Android/JSON. To není kompilace Android aplikace ani test skutečných JSON odpovědí. Testy `WpRulesTest.kt` se provedou v GitHub Actions. Je nutné prověřit sestavení a živý server, nejprve seznam, SSO, instalaci do testovacího adresáře, zálohu a až potom další operace. Nikdy nezveřejňujte SSO odkazy, hesla ani tokeny.
