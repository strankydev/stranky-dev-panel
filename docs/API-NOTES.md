# API a stav ověření

UAPI `/execute/Module/function`, HTTPS 2083, autentizace `Authorization: cpanel USER:TOKEN`. API 2 jen pro specifické legacy funkce; cPanel označuje API 2 za zastaralé. Katalog vychází z produktové specifikace, jednotlivé předvolby nejsou kompletně ověřeny na živém serveru. WHM API 1 není součástí tohoto klienta.

Oficiální zdroje:
- https://api.docs.cpanel.net/cpanel/introduction
- https://api.docs.cpanel.net/cpanel-api-2/cpanel-api-2-modules-fileman/cpanel-api-2-functions-fileman-fileop
- https://api.docs.cpanel.net/cpanel-api-2/cpanel-api-2-modules-fileman/cpanel-api-2-functions-fileman-mkdir
- https://api.docs.cpanel.net/cpanel-api-2/cpanel-api-2-modules-fileman/cpanel-api-2-functions-fileman-mkfile
- https://api.docs.cpanel.net/guides/quickstart-development-guide/tutorial-use-uapis-fileman-upload-files-function-in-custom-code

Fileop přijímá seznam cest oddělených čárkou. UI dovoluje jednu cestu relativní k domovskému adresáři, odmítá čárky, traversal a cesty mimo home; používá `doubledecode=0`. CHMOD používá metadata s oktalovou hodnotou a komprese metadata `zip`. Skutečný výsledek závisí na cPanelu, verzi a oprávnění. Především ověřit legacy POST kompatibilitu, upload a chování komprese/extrakce na samostatných testovacích souborech.

## R10 – GUI formuláře místo konzole, oprava Cron a LangPHP

- Každý nástroj v katalogu má český popis a popsané parametry (`Catalog.ParamSpec`: název, popisek, nápověda s příkladem, povinnost, typ). Formulář v `MainActivity.console(tool)` je klasické GUI: textová pole, pole pro hesla, čísla a rozbalovací pole (AutoCompleteTextView) – modul, funkce ani JSON se už pro přednastavené nástroje nepíšou. Ruční JSON zůstává jen v pokročilém „Vlastním API požadavku“.
- Nabídky se načítají automaticky: domény a schránky z cache přehledu, databáze (`Mysql/list_databases`), uživatelé (`Mysql/list_users`) a PHP verze (`LangPHP/php_get_installed_versions`) ze serveru při otevření nástroje, s tlačítkem „Načíst nabídky ze serveru“ pro obnovení.
- Cron nemá UAPI ekvivalent (dokumentace cPanelu: „no equivalent UAPI function exists“ pro `Cron::listcron`). Aplikace proto volala neexistující `/execute/Cron/list_cron` a cPanel volání odmítl – diagnostika 13/15. Opraveno na API 2 `Cron/listcron`, stejně tak `add_line` a `remove_line` jsou API 2 (`legacy = true`).
- `LangPHP/php_get_vhost_versions` vrací verze všech vhostů, které ovládá reseller; běžný účet ho může odmítnout. Diagnostika proto ověřuje `php_get_installed_versions`. Nástroj „PHP verze“ má nepovinný parametr `vhost`.
- `LangPHP/php_set_vhost_versions` bere parametry `version` a `vhost-0` (např. `vhost-0=example.tld version=ea-php74`), nikoli `vhost`.

# Doporučený akceptační scénář

1. Přihlásit se testovacím tokenem. Ověřit chybu neplatného tokenu a TLS.
2. Spustit čtecí diagnostiku; zaznamenat pouze stav endpointů, ne obsah účtu.
3. Znovu spustit aplikaci offline; ověřit oddělenou šifrovanou cache profilů a indikaci chyb synchronizace.
4. Na testovací doméně vytvořit jednorázovou schránku, změnit kvótu a heslo, poté smazat.
5. Vytvořit samostatnou testovací složku, soubor, upravit text, provést kopii/přesun, CHMOD, ZIP, extrakci a upload. Nepoužívat produkční data. Ověřit, že koš nezasáhl jiné položky.
6. Přepnout účet během synchronizace a ověřit oddělení dat.

Výsledek lokálních testů: PASS (čistý Kotlin, 56 předvoleb, 15 diagnostických volání). Android SDK/Gradle a přímé spojení s testovacím serverem nejsou v pracovním prostředí dostupné. APK nevytvořeno.
