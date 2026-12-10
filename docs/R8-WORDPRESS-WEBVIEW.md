# R8 – WordPress WebView

R7 ZIP je základ. V aplikaci WordPress → WP Toolkit nebo Softaculous WordPress Manager → přihlášení v cPanelu, případně jednorázový WHM SSO odkaz. Odkaz musí mít HTTPS origin profilu a cestu /cpsess…/login. WHM přístup není součástí profilu, odkaz musí vydat oprávněný WHM systém. API token se nepředává WebView. Po přihlášení na stránku frontend se použije aktuální cpsess a téma. Při chybě přímé cesty použijte cPanel a jeho ikonu správce. Externí originy (včetně odkazů na samotné WordPress weby) jsou v tomto WebView blokovány; ruční WP Admin zůstává v externím prohlížeči.

## Akceptace na zařízení
1. Sestavit CI, otestovat API 26 a aktuální Android System WebView.
2. Otevřít oba správce, přihlásit se v cPanelu (i 2FA), zkontrolovat seznam instalací a návrat.
3. Vložit platný jednorázový WHM odkaz, ověřit přesměrování a cookies; vyzkoušet vypršelý odkaz.
4. Ověřit náhradní cestu cPanel, HTTP chybu, neplatný certifikát, zavření, změnu profilu a Webmail.
5. Ověřit případné externí zdroje potřebné pro vykreslení; omezení originu může vyžadovat explicitní bezpečný allowlist hostingu.

Reference: https://api.docs.cpanel.net/guides/guide-to-api-authentication/guide-to-api-authentication-single-sign-on a https://www.softaculous.com/docs/api/api/
