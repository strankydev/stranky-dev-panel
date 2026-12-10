# STRÁNKY.DEV PANEL · 1.0.6.0 · R10 (kandidát)

Revize 10: klasické GUI formuláře místo API konzole s automatickým načítáním nabídek (domény, schránky, databáze, PHP verze), oprava diagnostiky Cron a LangPHP, WordPress WebView, webová relace a diagnostika, zachovaný biometrický zámek. Rozpracovaný nativní Android klient cPanelu. Toto je zdrojový projekt beta verze, nikoli sestavený APK. Android 8.0+ (API 26), compile/target SDK 35, Kotlin 2.0.21, AGP 8.7.3, JDK 17. V první betě používáme nativní Android Views a HTTPSURLConnection místo doporučeného Compose/Retrofit; šifrovanou cache místo Room. Zachováváme původní sekce a barvy ze specifikace.

## Sestavení

1. Rozbalte ZIP. V Android Studiu otevřete tuto složku (obsahuje `settings.gradle.kts`).
2. Nastavte Gradle JDK 17, nainstalujte SDK Platform 35, Build Tools 35.0.0 a použijte Gradle 8.9. Projekt neobsahuje Gradle wrapper, takže při lokálním sestavení je třeba mít nainstalovaný Gradle 8.9; případně spustit `gradle wrapper --gradle-version 8.9` a poté použít wrapper.
3. Spusťte `gradle :app:testDebugUnitTest :app:assembleDebug`.
4. APK bude po úspěšném sestavení v `app/build/outputs/apk/debug/app-debug.apk`.

Alternativa bez Android Studia: nahrajte obsah projektu včetně skryté složky `.github` do GitHub repozitáře, otevřete Actions → Android beta APK → Run workflow. Workflow nainstaluje SDK a Gradle, spustí testy a při úspěchu publikuje APK jako artifact. Workflow zatím nebylo spuštěno.

## WordPress (R8)

- WP Toolkit a Softaculous WordPress Manager se otevírají v interním WebView. Přihlášení probíhá přes formulář cPanelu (včetně případného 2FA) nebo vloženým jednorázovým WHM SSO odkazem pro stejný server.
- API token není webové SSO; aplikace WHM odkaz sama nevydává. Po přihlášení se využije aktuální cpsess a téma cPanelu.
- Tlačítko cPanel umožňuje ruční výběr správce, pokud přímá cesta nefunguje. WebView blokuje jiné originy a neplatné TLS; cookies a webová data se při zavření mažou.
- Nativní Softaculous, ruční WordPress Admin a diagnostika zůstávají. Živý test je nutný.

## Testovací účet

V aplikaci zadejte `cpanel.stranky.dev`, port 2083 (doplní se automaticky), uživatele `demos`, typ API token a aktuální testovací token. Token ani heslo nejsou v projektu. Použijte nově vydaný testovací token. Aplikace nepřijímá neplatné HTTPS certifikáty a nepřeposílá autentizaci při přesměrování. V sekci Nástroje spusťte Diagnostika API (pouze čtení). Výsledky nerozlišují definitivně nepodporované endpointy od chyb parametrů nebo oprávnění.

## Obsah

- 5 záložek, dodaná PNG ikona, SVG logo načítané z požadované URL s náhradním logotypem při nedostupnosti.
- Více profilů, AES-GCM s Android Keystore, přepínání účtu a vzhledu, oblíbené nástroje.
- Šifrovaná cache údajů přehledu a schránek pro každý profil; čas posledního uložení a stav synchronizace. Cache není databází Room a neobsahuje obsah souborů.
- Formuláře pro e-maily; procházení adresářů, textový editor, textový export, multipart upload. Rozšíření: mkdir/mkfile, přejmenování, přesun, kopie, CHMOD, ZIP, extrakce, koš.
- 56 přednastavených operací v katalogu, každá jako klasický formulář s českým popisem a popsanými parametry; nabídky (domény, schránky, databáze, PHP verze) se načítají automaticky. Obecná konzole pro vlastní API požadavek zůstává jen jako pokročilá volba, import základního OpenAPI JSON během relace, diagnostika 15 čtecích operací. Přednastavení nejsou garancí dostupnosti na serveru. Rozšířené moduly zatím převážně používají obecné formuláře a JSON výstupy. Cron se volá přes API 2 (`listcron`), protože UAPI ekvivalent neexistuje; `php_get_vhost_versions` je funkce pro resellery, diagnostika ověřuje `php_get_installed_versions`.

## Biometrický zámek

Po připojení účtu otevřete ⚙ → Zabezpečení (otisk / PIN) → Zapnout zámek. Změnu ověřte v systémovém dialogu. Při novém vytvoření hlavní obrazovky se nejprve zobrazí zámek; profily, cache ani API se nenačtou před úspěšným ověřením. Ručně lze použít ⚙ → Zamknout a ukončit a aplikaci znovu otevřít. Vypnutí vyžaduje ověření. Android 11+ používá silnou biometrii nebo zámek telefonu; Android 8–10 dovoluje i biometrii třídy 2 kvůli kompatibilitě. Aplikace nepřistupuje k otiskům samotným.

Jde o UI zámek, nikoli biometricky vázaný šifrovací klíč. Návrat z pozadí do již otevřené aktivity se automaticky nezamyká. Rozpracované síťové operace se nemusí okamžitě zastavit. Při ztrátě všech systémových metod ověření může být nutné vymazat místní data aplikace (uložené profily/cache se ztratí). Zámek nebyl otestován na zařízení.

## Co zbývá

Úplné Android sestavení, živé testování všech operací, binární download, zvýrazňování syntaxe, ověření biometrie na zařízení a automatické zamykání při návratu z pozadí, pořadí oblíbených tažením, cache výpisu souborů, specializované obrazovky dalších modulů a podpora pluginů konkrétního hostingu. Změny na serveru zatím nebyly provedeny. Nejde o produkční vydání.

## Ověření

Lokálně prošel samostatný test čistého Kotlinu (Endpoint, FilePaths, Catalog). Není to Android build. Reprodukce s nainstalovaným Kotlin CLI:

```sh
kotlinc app/src/main/java/dev/stranky/panel/Endpoint.kt app/src/main/java/dev/stranky/panel/FilePaths.kt app/src/main/java/dev/stranky/panel/Catalog.kt scripts/LocalChecks.kt -include-runtime -d /tmp/panel-check.jar
java -jar /tmp/panel-check.jar
```

Samostatný čtecí test serveru: `python scripts/test-cpanel.py`. Token se zadává interaktivně. Viz také `docs/API-NOTES.md` a `docs/product-spec.md`.

## Dokumentace
- [Changelog](CHANGELOG.md)
- [Historie commitů](docs/COMMIT-HISTORY.txt)
- [Licence](LICENSE)
- [Bezpečnost](SECURITY.md)
