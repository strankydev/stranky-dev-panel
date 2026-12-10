# R7 – WordPress (kandidát 1.0.3.0)

WP Toolkit používá webové rozhraní cPanelu v systémovém prohlížeči. Přímá cesta Jupiter je závislá na konfiguraci hostingu; náhradní vstup je domovská stránka cPanelu. Přihlášení je ruční, token se nepředává. Softaculous zůstává samostatný a načítá se na vyžádání. Diagnostika volá pouze Features/list_features; rozpoznání názvu funkce neznamená, že je povolena. Nativní WP Toolkit API a SSO nejsou implementovány.

## Akceptační testy
1. Sestavit a spustit Android testy přes GitHub Actions.
2. Na účtu s WP Toolkit otevřít přímý vstup, přihlásit se a ověřit seznam instalací. Pokud selže, otevřít cPanel → Domény → WP Toolkit.
3. Na účtu bez Softaculous ověřit, že WordPress obrazovka nezahajuje jeho načítání automaticky.
4. Na účtu se Softaculous načíst seznam a ověřit stávající funkce; zápis testovat jen na testovacím webu.
5. Ověřit ruční WP Admin, diagnostiku, přepnutí profilu a návrat z prohlížeče.

Dokumentace: https://docs.cpanel.net/cpanel/domains/wp-toolkit-for-cpanel/ a https://api.docs.cpanel.net/specifications/cpanel.openapi/cpanel-features .
