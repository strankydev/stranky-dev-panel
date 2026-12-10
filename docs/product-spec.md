# Technická a produktová dokumentace: STRÁNKY.DEV PANEL

**Název aplikace:** STRÁNKY.DEV PANEL  
**Platforma:** Android (nativní Kotlin / Jetpack Compose nebo multiplatformní Flutter / React Native – doporučen nativní Android v Kotlinu pro maximální výkon a práci se soubory)  
**Vývojář / Vlastník:** Michal Holcr  
**Web:** [https://stranky.dev](https://stranky.dev)  
**Kontakt / Podpora:** developers@stranky.dev  
**Počáteční verze:** `0.0.1.0b` (Beta)  
**Logo aplikace:** `https://stranky.dev/wp-content/uploads/2026/11/default-monochrome.svg` (monochromatická vektorová varianta)

---

## 1. Vize a účel aplikace

**STRÁNKY.DEV PANEL** je mobilní klientská aplikace pro Android určená ke vzdálené, rychlé a přehledné správě webhostingových účtů běžících na systému **cPanel**. Aplikace eliminuje nutnost používat nepřehledné mobilní webové rozhraní cPanelu. 

Klíčové pilíře aplikace:
* **Okamžitá připravenost:** Po úvodním nastavení si aplikace bezpečně uloží přístupové údaje a při každém dalším spuštění automaticky na pozadí načte aktuální data (e-maily, statistiky serveru, domény, kořenový adresář souborů).
* **Oblíbené nástroje na dosah:** Hlavní obrazovka (Dashboard) je přizpůsobitelná a zobrazuje uživatelem zvolené nejpoužívanější funkce (Oblíbené) spolu s rychlým přehledem vytížení serveru.
* **Plnohodnotná správa na cestách:** Od rychlé změny hesla k e-mailu přes procházení a editaci souborů (např. `.htaccess` nebo `wp-config.php`) až po správu databází a DNS.

---

## 2. Vizuální identita a UI/UX Design (styl stranky.dev)

Design aplikace vychází z minimalistické, moderní a technicky precizní estetiky webu **stranky.dev** (čistá typografie, vysoký kontrast, přehledné bloky s jemnými okraji, důraz na funkčnost a přehlednost bez zbytečného balastu).

### 2.1 Barevná paleta
Aplikace podporuje primárně **Tmavý režim (Dark Mode)** s možností přepnutí do **Světlého režimu (Light Mode)** dle systémového nastavení Androidu.

| Role barvy | Tmavý režim (Výchozí / Doporučený) | Světlý režim | Použití v UI |
| :--- | :--- | :--- | :--- |
| **Pozadí hlavní (Background)** | `#0B0D10` (Hluboká uhlová černá) | `#F8F9FA` (Jemná světle šedá) | Základní plocha obrazovek |
| **Karty a panely (Surface)** | `#14181F` (Tmavě břidlicová) | `#FFFFFF` (Čistě bílá) | Karty modulů, seznamy, modální okna |
| **Ohraničení (Border / Divider)** | `#232933` (Jemná ocelová) | `#E2E8F0` (Světle šedá linka) | 1dp tenké linky oddělující karty (typické pro stranky.dev) |
| **Primární akcent (Primary)** | `#FFFFFF` / `#3B82F6` (Elektrická modrá) | `#0F172A` / `#2563EB` | Hlavní akční tlačítka, aktivní stavy, odkazy (`↗`) |
| **Text primární** | `#F8FAFC` (Téměř bílá) | `#0F172A` (Tmavě inkoustová) | Nadpisy, názvy účtů, hlavní hodnoty |
| **Text sekundární** | `#94A3B8` (Tlumená šedomodrá) | `#64748B` (Středně šedá) | Popisky, cesty k souborům, doplňkové info |
| **Stav: Úspěch (Active/OK)** | `#10B981` (Smaragdová zelená) | `#059669` | Aktivní SSL, úspěšné API volání, nízká zátěž |
| **Stav: Varování (Warning)** | `#F59E0B` (Jantarová) | `#D97706` | Využití disku nad 80 %, blížící se expirace |
| **Stav: Chyba / Kritické** | `#EF4444` (Korálová červená) | `#DC2626` | Chyba připojení k API, smazání položky, plný disk |

### 2.2 Typografie a komponenty
* **Písmo:** Bezpatkové moderní písmo (*Plus Jakarta Sans* nebo *Inter* pro nadpisy a UI texty; *JetBrains Mono* pro zobrazení IP adres, cest k souborům, kódu a API logů).
* **Logo:** V hlavičce přihlašovací obrazovky a v horní liště / menu bude vykresleno SVG logo z `https://stranky.dev/wp-content/uploads/2026/11/default-monochrome.svg` (v tmavém režimu bílé, ve světlém invertované do tmavé `#0F172A`).
* **Karty nástrojů:** Zaoblení rohů `12dp`, tenký rámeček `1dp` (`#232933`), vnitřní odsazení `16dp`. Každá karta obsahuje minimalistickou vektorovou ikonu (Lucide / Material Symbols), název funkce a ikonku hvězdičky pro připnutí do **Oblíbených**.

---

## 3. Architektura a komunikace s cPanel API

Aplikace komunikuje přímo se vzdáleným serverem přes zabezpečené HTTPS rozhraní cPanelu na standardním portu **2083**.

### 3.1 Autentizace a bezpečnost
cPanel podporuje dva způsoby autentizace, které aplikace umožní v nastavení:
1. **cPanel API Token (Doporučeno a preferováno):**
   * V cPanelu vygenerovaný token (*Security -> Manage API Tokens*).
   * HTTP hlavička požadavku:
     `Authorization: cpanel <uzivatelske_jmeno>:<API_TOKEN>`
2. **Základní autentizace (Uživatelské jméno a heslo cPanelu):**
   * HTTP hlavička požadavku:
     `Authorization: Basic <base64(uzivatelske_jmeno:heslo)>`
3. **Bezpečné uložení v Androidu:**
   * Veškeré přihlašovací údaje (URL serveru, port, uživatelské jméno, API token/heslo) musí být šifrovány pomocí **Android Keystore System** (`EncryptedSharedPreferences`).
   * Volitelná ochrana spuštění aplikace biometrií (otisk prstu / FaceID) přes `BiometricPrompt`.
   * Podpora více serverových profilů (možnost přepínat mezi více hostingy/účty).

### 3.2 API protokoly cPanelu
Aplikace využívá primárně moderní **cPanel UAPI** (všechny endpointy vracejí strukturovaný JSON) a pouze pro specifické legacy operace (např. některé akce ve správci souborů) **cPanel API 2**.

* **Základní formát UAPI volání:**
  `GET` nebo `POST` na `https://<server_url>:2083/execute/<Modul>/<Funkce>?<parametry>`
* **Struktura odpovědi UAPI:**
  ```json
  {
    "apiversion": 3,
    "module": "Email",
    "func": "list_pops_with_disk",
    "result": {
      "status": 1,
      "errors": null,
      "messages": null,
      "data": [ ... ]
    }
  }
  ```
  *(Poznámka pro vývoj: `status: 1` znamená úspěch, `status: 0` znamená chybu, jejíž detail je v poli `errors`.)*

---

## 4. Uživatelský tok (User Flow) a obrazovky aplikace

### 4.1 První spuštění (Onboarding & Nastavení serveru)
Při prvním otevření aplikace (když v úložišti neexistuje žádný uložený profil serveru) se místo prázdného dashboardu automaticky otevře obrazovka **Nastavení připojení**.

**Prvky formuláře:**
* Logo `stranky.dev` a uvítací text (*"Připojte svůj cPanel server"*).
* **Název profilu** (volitelné, např. *"Můj Hosting - holcr.cloud"*).
* **Adresa serveru (Hostname / URL)** (např. `holcr.cloud` nebo `server.eurohost.ink` – aplikace automaticky doplní `https://` a port `:2083`, pokud uživatel nezadá vlastní).
* **Uživatelské jméno cPanelu** (např. `holcrclo`).
* **Typ přihlášení (Přepínač):** `API Token` (výchozí) / `Heslo k účtu`.
* **API Token / Heslo** (maskované pole s tlačítkem pro zobrazení a tlačítkem *"Vložit ze schránky"*).
* **Tlačítko "Otestovat a uložit připojení":**
  * Zavolá testovací UAPI endpoint (např. `Variables/get_user_information`).
  * Při úspěchu uloží data do šifrovaného úložiště, spustí úvodní synchronizaci dat a přesměruje uživatele na **Hlavní obrazovku (Dashboard)**.
  * Při chybě zobrazí srozumitelnou hlášku (např. *Neplatný API token*, *Server neodpovídá na portu 2083*, *Chyba SSL certifikátu*).

### 4.2 Následná spuštění (Auto-Load & Cache)
Při každém dalším otevření aplikace:
1. Aplikace okamžitě vykreslí uložená data z lokální mezipaměti (Room Database / SQLite), aby uživatel nečekal na prázdnou obrazovku.
2. Současně na pozadí (asynchronně přes Coroutines / paralelní API požadavky) stáhne čerstvá data pro klíčové moduly:
   * Informace o účtu a statistiky vytížení (CPU, RAM, Disk, E-maily, Databáze).
   * Aktuální seznam e-mailových schránek a jejich zaplnění.
   * Kořenový adresář správce souborů (`/home/<user>`).
   * Seznam domén.
3. Po stažení plynule aktualizuje UI.

### 4.3 Navigace v aplikaci
Spodní navigační lišta (Bottom Navigation Bar) se 4 hlavními sekcemi:
1. **Přehled (Dashboard)** – Oblíbené nástroje, rychlé statistiky serveru, informace o účtu.
2. **E-maily** – Přímý přístup ke správě schránek, přesměrování a hesel.
3. **Soubory** – Integrovaný správce souborů (File Manager).
4. **Všechny nástroje** – Kompletní katalog funkcí cPanelu rozdělený do kategorií (podle dodaného přehledu z cPanelu) + Nastavení aplikace.

---

## 5. Detailní specifikace obrazovek a funkcionalit

### 5.1 Obrazovka 1: Přehled (Dashboard)
* **Horní lišta (Top Bar):**
  * Vlevo: Logo `stranky.dev` + název aktivního serveru (kliknutím lze přepnout na jiný uložený server nebo přidat nový).
  * Vpravo: Tlačítko pro ruční obnovení dat (Refresh) a ikona Nastavení (ozubené kolo).
* **Sekce "Oblíbené nástroje" (Prioritní zobrazení):**
  * Mřížka (2 nebo 3 sloupce) rychlých karet, které si uživatel označil hvězdičkou.
  * *Výchozí oblíbené při prvním spuštění:* E-mailové účty, Správce souborů, Zálohování, Správa databází, Domény, SSL/TLS.
  * Dlouhým podržením karty lze měnit pořadí (Drag & Drop) nebo položku z oblíbených odebrat.
* **Sekce "Statistiky a stav serveru" (Přehledné ukazatele / Progress bary):**
  * Využití disku (např. `3,14 GB / 48,83 GB - 6,43 %`)
  * Využití souborů (Inodes)
  * Využití databází (MySQL / PostgreSQL)
  * E-mailové účty (počet vytvořených / limit)
  * Vytížení CPU, Fyzická paměť (RAM) a Vstupní procesy
* **Karta "Obecné informace" (Sbalitelná):**
  * Aktuální uživatel, Primární doména, Stav SSL certifikátu (`Aktivní`), Sdílená IP adresa, Domovský adresář (`/home/...`), Verze cPanelu.

### 5.2 Obrazovka 2: Správa e-mailů (E-mailové schránky)
Hned po otevření záložky se zobrazí načtený seznam všech e-mailových schránek (bez nutnosti dalšího klikání).
* **Horní panel:** Vyhledávání v e-mailech + tlačítko **`+ Nový e-mail`**.
* **Seznam schránek:** Každá položka zobrazuje:
  * Celou e-mailovou adresu (např. `info@holcr.cloud`).
  * Využití kvóty schránky (např. `120 MB / 1 GB` + vizuální lišta).
  * Stav (Aktivní / Pozastaveno příjem či odesílání).
* **Akce po kliknutí na schránku (Detail / Bottom Sheet):**
  * **Změna hesla:** Formulář pro zadání nového hesla + generátor silného hesla + ukazatel síly hesla.
  * **Změna kvóty (velikosti schránky):** Nastavení limitu v MB/GB nebo "Neomezeno".
  * **Pozastavení / Obnovení:** Možnost jedním přepínačem zakázat příjem (`suspend_incoming`) nebo odesílání (`suspend_outgoing`) pošty.
  * **Konfigurace klienta:** Zobrazení IMAP/POP3/SMTP serverů a portů pro snadné nastavení v mobilu + možnost odeslat instrukce na jiný e-mail.
  * **Smazání schránky:** S potvrzovacím dialogem.
* **Další e-mailové nástroje (přístupné přes horní záložky v sekci E-mail):**
  * Přesměrování e-mailů (Forwarders) – výpis, přidání a smazání přesměrování.
  * Automatické odpovědi (Autoresponders) – zapnutí dovolené/automatické odpovědi přímo z mobilu.

### 5.3 Obrazovka 3: Správce souborů (File Manager)
Plnohodnotný mobilní prohlížeč souborů na serveru.
* **Navigace (Breadcrumbs):** Interaktivní cesta v horní části (např. `/ > home > holcrclo > public_html`), kliknutím na část cesty se uživatel vrátí o úroveň výš. Rychlá zkratka na `public_html`.
* **Seznam souborů a složek:**
  * Ikona dle typu souboru (složka, PHP, HTML, CSS, JS, obrázek, ZIP archiv, text).
  * Název, velikost souboru, datum poslední úpravy a oprávnění (CHMOD, např. `0644` / `0755`).
* **Podporované operace:**
  * **Procházení:** Otevírání složek, zobrazení skrytých souborů (dotfiles, např. `.htaccess` – přepínač v menu).
  * **Textový / Kódový editor:** Otevření textových souborů (`.php`, `.html`, `.css`, `.js`, `.json`, `.txt`, `.htaccess`, `wp-config.php`) přímo v aplikaci se zvýrazněním syntaxe, možností úpravy a uložením zpět na server.
  * **Nahrávání a stahování:** Nahrání souboru/fotky z telefonu na server; stažení souboru ze serveru do telefonu.
  * **Správa položek:** Vytvoření nové složky, vytvoření nového souboru, přejmenování, kopírování, přesun, změna oprávnění (CHMOD), komprimace do `.zip` a rozbalení archivu (Extract).
  * **Smazání:** Přesun do koše nebo trvalé smazání.

### 5.4 Obrazovka 4: Všechny nástroje cPanelu (Kompletní katalog)
Obsahuje vyhledávací lištu nahoře (okamžité filtrování funkcí podle názvu) a kompletní strukturu modulů převzatou z cPanelu. U každé položky je **hvězdička** pro přidání/odebrání z **Oblíbených** na hlavní stránce.

Rozdělení kategorií a funkcí (dle cPanelu):
1. **E-mail:**
   * E-mailové účty, Servery pro předávání (Forwarders), Směrování e-mailů (MX), Automatické respondéry, Výchozí adresa, Globální/uživatelské filtry, Doručitelnost e-mailů (SPF/DKIM), Spam Filters, Využití disku e-mailů.
2. **Soubory:**
   * Správce souborů, Využití disku, Účty FTP (vytvoření, změna hesla, smazání), Zálohování (stažení kompletní zálohy nebo zálohy DB/domovského adresáře), Git™ Version Control (pull/deploy repozitářů přímo z mobilu!).
3. **Databáze:**
   * Správa databází (MySQL – výpis databází, velikost, vytvoření nové DB, vytvoření uživatele a přiřazení práv), Remote MySQL (přidání povolené IP adresy pro vzdálený přístup – velmi užitečné pro vývojáře!), PostgreSQL databáze.
4. **Domény:**
   * Správa domén (přehled primárních, doplňkových domén a subdomén, jejich kořenové složky), Přesměrování (Redirects), Zone Editor (správa DNS záznamů A, AAAA, CNAME, MX, TXT), Dynamic DNS.
5. **Metrika:**
   * Návštěvníci, Chyby (Error log – zobrazení posledních chyb na webu), Šířka pásma (Bandwidth), Resource Usage (přehled vytížení a případných limitů CloudLinuxu).
6. **Zabezpečení:**
   * Blokování adres IP (rychlé zablokování útočící IP), SSL/TLS Status & Certifikáty (kontrola platnosti SSL, spuštění AutoSSL), Manage API Tokens, Ochrana HotLink, ModSecurity (zapnutí/vypnutí WAF), Imunify360 (přehled malwaru).
7. **Software & Pokročilé:**
   * Select PHP Version (změna verze PHP a zapínání/vypínání PHP rozšíření), WordPress Manager (přehled instalací WP, zapnutí/vypnutí debug módu, aktualizace), Úlohy Cron (výpis, přidání, úprava a smazání cron úloh).
8. **Předvolby a Nastavení aplikace:**
   * Správa uložených serverů (přidání dalšího cPanel účtu, úprava tokenu), Zabezpečení aplikace (PIN / Biometrie), Vzhled (Tmavý / Světlý režim), O aplikaci (Verze `0.0.1.0b`, vývojář Michal Holcr, odkaz na `stranky.dev`, podpora `developers@stranky.dev`).

---

## 6. Mapování cPanel API (Technický přehled pro vývojáře)

Níže jsou uvedeny konkrétní UAPI (případně API 2) moduly a funkce, které je třeba implementovat do síťové vrstvy aplikace (např. pomocí knihovny **Retrofit** + **OkHttp** v Kotlinu).

### 6.1 Systém, statistiky a informace o účtu
* **Informace o uživateli a doméně:** `UAPI -> Variables / get_user_information`
* **Statistiky vytížení (Disk, RAM, CPU, limity):** `UAPI -> ResourceUsage / get_usages` a `UAPI -> StatsBar / get_stats` (parametr `display=diskusage|bandwidthusage|emailaccounts|sqldatabases|addon_domains|subdomains|cpuload|memusage`)
* **Seznam domén:** `UAPI -> DomainInfo / list_domains`

### 6.2 E-mailový modul (`Email`)
* **Seznam schránek včetně využití místa:** `UAPI -> Email / list_pops_with_disk`
* **Vytvoření schránky:** `UAPI -> Email / add_pop` (`email`, `password`, `quota`, `domain`)
* **Změna hesla schránky:** `UAPI -> Email / passwd_pop` (`email`, `password`, `domain`)
* **Změna kvóty schránky:** `UAPI -> Email / edit_pop_quota` (`email`, `domain`, `quota`)
* **Smazání schránky:** `UAPI -> Email / delete_pop` (`email`, `domain`)
* **Pozastavení / Obnovení příjmu a odesílání:**
  * `UAPI -> Email / suspend_incoming` & `unsuspend_incoming`
  * `UAPI -> Email / suspend_outgoing` & `unsuspend_outgoing`
* **Přesměrování (Forwarders):**
  * Výpis: `UAPI -> Email / list_forwarders`
  * Přidání: `UAPI -> Email / add_forwarder`
  * Smazání: `UAPI -> Email / delete_forwarder`
* **Automatické odpovědi:**
  * Výpis: `UAPI -> Email / list_auto_responders`
  * Nastavení: `UAPI -> Email / add_auto_responder`

### 6.3 Správce souborů (`Fileman`)
* **Výpis obsahu adresáře:** `UAPI -> Fileman / list_files` (`dir`, `include_mime=1`, `include_permissions=1`, `show_hidden=1`)
* **Čtení obsahu souboru (pro editor):** `UAPI -> Fileman / get_file_content` (`dir`, `file`)
* **Uložení upraveného souboru:** `UAPI -> Fileman / save_file_content` (`dir`, `file`, `content`)
* **Nahrání souboru (Multipart):** `UAPI -> Fileman / upload_files` (`dir`, `file-1`)
* **Stažení souboru:** Přímý GET požadavek s autentizační hlavičkou na `/download?file=<cesta_k_souboru>`
* **Vytvoření složky / souboru / přejmenování / smazání / CHMOD:**
  * Pro operace jako `mkdir`, `mkfile`, `rename`, `trash`, `chmod`, `extract`, `compress` využívá cPanel primárně **cPanel API 2**:
  * Endpoint: `GET /json-api/cpanel?cpanel_jsonapi_apiversion=2&cpanel_jsonapi_module=Fileman&cpanel_jsonapi_func=fileop&op=<operace>&sourcefiles=<cesta>&destfiles=<cil>`

### 6.4 Databáze, Domény, Zabezpečení a Cron
* **MySQL databáze:**
  * Výpis databází: `UAPI -> Mysql / list_databases`
  * Vytvoření databáze: `UAPI -> Mysql / create_database`
  * Vytvoření uživatele: `UAPI -> Mysql / create_user`
  * Nastavení práv: `UAPI -> Mysql / set_privileges_on_database`
  * Remote MySQL (povolení IP): `UAPI -> Mysql / add_host`
* **DNS Zóny (Zone Editor):**
  * Výpis záznamů: `UAPI -> DNS / parse_zone` (`zone=<domena>`)
  * Úprava/přidání záznamu: `UAPI -> DNS / mass_edit_zone`
* **SSL/TLS:**
  * Stav certifikátů: `UAPI -> SSL / installed_hosts`
  * Spuštění AutoSSL: `UAPI -> SSL / start_autossl_check`
* **Blokování IP adres:**
  * Výpis: `UAPI -> BlockIP / list_blocked_ips` (nebo správa přes `.htaccess` / API 2 `DenyIp::add_deny_ip`)
* **Cron úlohy:**
  * Výpis: `UAPI -> Cron / list_cron`
  * Přidání: `UAPI -> Cron / add_line`
  * Smazání: `UAPI -> Cron / remove_line`
* **Git Version Control:**
  * Výpis repozitářů: `UAPI -> VersionControl / retrieve`
  * Aktualizace (Pull / Deploy): `UAPI -> VersionControl / update` & `UAPI -> VersionControlDeployment / create`

---

## 7. Doporučený technologický stack a struktura projektu (Android)

Pro čistý, moderní a snadno udržitelný vývoj v Android Studiu doporučujeme následující architekturu:

* **Jazyk:** Kotlin 2.0+
* **UI Framework:** Jetpack Compose (Material 3 s vlastním tématem dle barev `stranky.dev`)
* **Architektura:** MVVM (Model – View – ViewModel) + Clean Architecture (Repository pattern)
* **Asynchronní zpracování:** Kotlin Coroutines & StateFlow
* **Síťová komunikace:** Retrofit 2 + OkHttp 4 (vlastní `Interceptor` pro automatické vkládání hlavičky `Authorization: cpanel user:token` a dynamickou změnu Base URL podle zvoleného serveru) + Kotlinx Serialization / Gson
* **Lokální databáze a cache:**
  * **Room Database:** Ukládání seznamu oblíbených funkcí, mezipaměti statistik, seznamu e-mailů a seznamu serverových profilů.
  * **AndroidX Security (`EncryptedSharedPreferences`):** Bezpečné šifrované uložení API tokenů a hesel.
* **Načítání SVG loga:** Knihovna **Coil** s modulem `coil-svg` (pro bezproblémové vykreslení `default-monochrome.svg` z URL včetně kešování).

### Navrhovaná adresářová struktura kódu
```text
dev.stranky.panel/
├── data/
│   ├── api/                 # Retrofit rozhraní (UapiService.kt, Api2Service.kt)
│   ├── local/               # Room DB (Entity, DAO pro Oblíbené, Servery, Cache)
│   ├── model/               # Datové modely (EmailAccount, FileItem, ServerStats, CpanelResponse)
│   ├── repository/          # Implementace repozitářů (EmailRepo, FileRepo, ServerRepo)
│   └── security/            # EncryptedPrefsManager.kt, BiometricHelper.kt
├── domain/
│   └── catalog/             # Definice všech nástrojů cPanelu a jejich ikon/kategorií
├── ui/
│   ├── components/          # Znovupoužitelné UI prvky (StrankyLogo, StatProgressBar, ToolCard)
│   ├── navigation/          # NavGraph a BottomNavigationBar
│   ├── screens/
│   │   ├── onboarding/      # První spuštění a nastavení serveru
│   │   ├── dashboard/       # Hlavní obrazovka s oblíbenými a statistikami
│   │   ├── email/           # Seznam schránek, změna hesla, přesměrování
│   │   ├── files/           # Správce souborů a editor kódu
│   │   ├── tools/           # Kompletní katalog nástrojů a vyhledávání
│   │   └── settings/        # Správa více serverů, biometrie, o aplikaci
│   └── theme/               # Color.kt, Theme.kt, Type.kt (definice stylu stranky.dev)
└── MainActivity.kt
```

---

## 8. Roadmapa vývoje (Milníky)

* **Verze `0.0.1.0b` (MVP / První Beta):**
  * Úvodní obrazovka s nastavením připojení (Server + API Token) a testem spojení.
  * Hlavní obrazovka (Dashboard) s přehledem vytížení serveru a konfigurovatelnými **Oblíbenými**.
  * Plně funkční modul **E-maily** (okamžité načtení schránek, vytvoření, změna hesla, změna kvóty, smazání).
  * Základní **Správce souborů** (procházení složek, zobrazení a úprava textových souborů, upload/download).
* **Verze `0.0.2.0b`:**
  * Rozšíření modulu souborů (ZIP/Unzip, CHMOD, hromadné akce).
  * Modul **Databáze** (výpis MySQL, přidání IP do Remote MySQL) a **Domény / DNS Zone Editor**.
  * Podpora více serverových profilů (rychlé přepínání mezi různými cPanel účty).
* **Verze `0.1.0.0` (Produkční vydání):**
  * Integrace Git™ Deploymentu, Cron úloh, SSL kontroly a biometrického zámku aplikace.
  * Publikace na Google Play / interní distribuce pro klienty `stranky.dev`.