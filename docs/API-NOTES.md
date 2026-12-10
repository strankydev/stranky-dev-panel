# API a stav ověření

UAPI `/execute/Module/function`, HTTPS 2083, autentizace `Authorization: cpanel USER:TOKEN`. API 2 jen pro specifické legacy funkce; cPanel označuje API 2 za zastaralé. Katalog vychází z produktové specifikace, jednotlivé předvolby nejsou kompletně ověřeny na živém serveru. WHM API 1 není součástí tohoto klienta.

Oficiální zdroje:
- https://api.docs.cpanel.net/cpanel/introduction
- https://api.docs.cpanel.net/cpanel-api-2/cpanel-api-2-modules-fileman/cpanel-api-2-functions-fileman-fileop
- https://api.docs.cpanel.net/cpanel-api-2/cpanel-api-2-modules-fileman/cpanel-api-2-functions-fileman-mkdir
- https://api.docs.cpanel.net/cpanel-api-2/cpanel-api-2-modules-fileman/cpanel-api-2-functions-fileman-mkfile
- https://api.docs.cpanel.net/guides/quickstart-development-guide/tutorial-use-uapis-fileman-upload-files-function-in-custom-code

Fileop přijímá seznam cest oddělených čárkou. UI dovoluje jednu cestu relativní k domovskému adresáři, odmítá čárky, traversal a cesty mimo home; používá `doubledecode=0`. CHMOD používá metadata s oktalovou hodnotou a komprese metadata `zip`. Skutečný výsledek závisí na cPanelu, verzi a oprávnění. Především ověřit legacy POST kompatibilitu, upload a chování komprese/extrakce na samostatných testovacích souborech.

# Doporučený akceptační scénář

1. Přihlásit se testovacím tokenem. Ověřit chybu neplatného tokenu a TLS.
2. Spustit čtecí diagnostiku; zaznamenat pouze stav endpointů, ne obsah účtu.
3. Znovu spustit aplikaci offline; ověřit oddělenou šifrovanou cache profilů a indikaci chyb synchronizace.
4. Na testovací doméně vytvořit jednorázovou schránku, změnit kvótu a heslo, poté smazat.
5. Vytvořit samostatnou testovací složku, soubor, upravit text, provést kopii/přesun, CHMOD, ZIP, extrakci a upload. Nepoužívat produkční data. Ověřit, že koš nezasáhl jiné položky.
6. Přepnout účet během synchronizace a ověřit oddělení dat.

Výsledek lokálních testů: PASS (čistý Kotlin, 56 předvoleb, 15 diagnostických volání). Android SDK/Gradle a přímé spojení s testovacím serverem nejsou v pracovním prostředí dostupné. APK nevytvořeno.
