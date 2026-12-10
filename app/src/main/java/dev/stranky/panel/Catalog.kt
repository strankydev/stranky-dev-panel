package dev.stranky.panel

enum class ParamKind { TEXT, SECRET, NUMBER, CHOICE, DOMAIN, EMAIL, DATABASE, DIRECTORY }

/** Jeden parametr API funkce: co zadat, proč a v jakém tvaru. */
data class ParamSpec(
    val name: String,
    val label: String,
    val hint: String,
    val required: Boolean = false,
    val secret: Boolean = false,
    val kind: ParamKind = ParamKind.TEXT,
    val options: List<String> = emptyList()
)

data class Tool(
    val group: String,
    val title: String,
    val module: String,
    val function: String,
    val description: String = "",
    val params: List<ParamSpec> = emptyList(),
    val write: Boolean = false,
    val legacy: Boolean = false
) {
    val id get() = "$module/$function"
    /** Názvy parametrů oddělené čárkou, pro zpětnou kompatibilitu. */
    val fields get() = params.joinToString(",") { it.name }
}

data class Probe(val module: String, val function: String, val params: Map<String, String> = emptyMap(), val legacy: Boolean = false)

object Catalog {
    private fun p(name: String, label: String, hint: String, required: Boolean = false, kind: ParamKind = ParamKind.TEXT, options: List<String> = emptyList()) =
        ParamSpec(name, label, hint, required, secret = kind == ParamKind.SECRET, kind = kind)
    private fun secret(name: String, label: String, hint: String, required: Boolean = true) =
        ParamSpec(name, label, hint, required, secret = true, kind = ParamKind.SECRET)
    private fun domain(name: String = "domain", label: String = "Doména", hint: String = "Vyberte doménu z účtu, nebo zadejte vlastní.", required: Boolean = true) =
        ParamSpec(name, label, hint, required, kind = ParamKind.DOMAIN)
    private fun email(name: String, label: String, hint: String, required: Boolean = true) =
        ParamSpec(name, label, hint, required, kind = ParamKind.EMAIL)
    private fun account(name: String, label: String, hint: String, required: Boolean = true) =
        ParamSpec(name, label, hint, required, kind = ParamKind.TEXT)

    // Diagnostika: jen čtení. Cron nemá UAPI ekvivalent, volá se přes API 2
    // (Cron::listcron); php_get_vhost_versions je funkce pro resellery, takže
    // se pro běžný účet ověřuje php_get_installed_versions.
    val probes = listOf(
        Probe("Variables", "get_user_information"),
        Probe("Features", "list_features"),
        Probe("DomainInfo", "list_domains"),
        Probe("Email", "list_pops_with_disk"),
        Probe("Fileman", "list_files"),
        Probe("Quota", "get_quota_info"),
        Probe("Mysql", "list_databases"),
        Probe("Mysql", "list_users"),
        Probe("Ftp", "list_ftp"),
        Probe("Backup", "list_backups"),
        Probe("SSL", "installed_hosts"),
        Probe("Cron", "listcron", legacy = true),
        Probe("LangPHP", "php_get_installed_versions"),
        Probe("StatsBar", "get_stats", mapOf("display" to "diskusage|bandwidthusage|emailaccounts|cpanelversion")),
        Probe("ResourceUsage", "get_usages")
    )

    // Předvolby z produktové specifikace + standardní cPanel endpointy.
    // Každý nástroj má český popis a popsané parametry, aby ho šlo použít
    // z klasického formuláře bez ručního psaní JSON.
    val tools = listOf(
        Tool("E-mail", "E-mailové účty", "Email", "list_pops_with_disk", "Vypíše všechny schránky na účtu včetně využití disku."),
        Tool("E-mail", "Nová schránka", "Email", "add_pop", "Vytvoří novou e-mailovou schránku. Heslo se odesílá šifrovaně (POST) a neukládá se do aplikace.", listOf(
            account("email", "Název schránky", "Část před @, např. info. Celá adresa vznikne s doménou níže.", true),
            domain(hint = "Doména, pod kterou schránka vznikne, např. stranky.dev."),
            secret("password", "Heslo schránky", "Silné heslo pro novou schránku."),
            p("quota", "Kvóta v MB", "0 = neomezeně. Např. 1024 = 1 GB.", false, ParamKind.NUMBER)
        ), true),
        Tool("E-mail", "Změna hesla", "Email", "passwd_pop", "Změní heslo existující schránky.", listOf(
            account("email", "Název schránky", "Část před @, např. info.", true),
            domain(),
            secret("password", "Nové heslo", "Nové silné heslo schránky.")
        ), true),
        Tool("E-mail", "Změna kvóty", "Email", "edit_pop_quota", "Změní limit místa pro schránku.", listOf(
            account("email", "Název schránky", "Část před @, např. info.", true),
            domain(),
            p("quota", "Kvóta v MB", "0 = neomezeně. Např. 1024 = 1 GB.", true, ParamKind.NUMBER)
        ), true),
        Tool("E-mail", "Smazání schránky", "Email", "delete_pop", "Trvale smaže schránku včetně jejích e-mailů. Nejde vrátit.", listOf(
            account("email", "Název schránky", "Část před @, např. info.", true),
            domain()
        ), true),
        Tool("E-mail", "Přesměrování", "Email", "list_forwarders", "Vypíše všechna nastavená přesměrování e-mailů."),
        Tool("E-mail", "Přidat přesměrování", "Email", "add_forwarder", "Přeposílá poštu z jedné adresy na jinou. Volba „Selhat s chybou“ poštu odmítne.", listOf(
            domain(),
            account("email", "Zdrojová adresa (část před @)", "Např. info – pošta na info@doména se přesměruje.", true),
            p("fwdopt", "Co s poštou", "fail = odmítnout s chybou, fwd = přeposlat na adresu níže.", true, ParamKind.CHOICE, listOf("fwd", "fail")),
            email("fwdemail", "Cílová adresa", "Kam se má pošta přeposlat, např. jmeno@seznam.cz.", false)
        ), true),
        Tool("E-mail", "Smazat přesměrování", "Email", "delete_forwarder", "Zruší přesměrování e-mailu.", listOf(
            email("address", "Zdrojová adresa", "Celá adresa, ze které se přeposílá, např. info@stranky.dev.", true),
            email("forwarder", "Cílová adresa", "Adresa, na kterou se přeposílalo.", true)
        ), true),
        Tool("E-mail", "Automatické odpovědi", "Email", "list_auto_responders", "Vypíše automatické odpovědi (např. dovolená) pro schránky."),
        Tool("E-mail", "Nastavit automatickou odpověď", "Email", "add_auto_responder", "Nastaví automatickou odpověď pro schránku, např. při dovolené.", listOf(
            account("email", "Název schránky", "Část před @, např. info.", true),
            domain(),
            p("from", "Odesílatel", "Jméno uvedené v odpovědi, např. Podpora stránky.dev.", true),
            p("subject", "Předmět", "Předmět automatické odpovědi.", true),
            p("body", "Text odpovědi", "Text, který se odešle každému odesílateli.", true),
            p("interval", "Interval ve dnech", "Jak často se má stejné adrese odpovídat znovu. Např. 1.", false, ParamKind.NUMBER)
        ), true),
        Tool("E-mail", "MX záznamy", "Email", "list_mxs", "Vypíše MX záznamy – kam se doručuje pošta pro doménu.", listOf(domain(required = false))),
        Tool("E-mail", "Filtry", "Email", "list_filters", "Vypíše filtry pošty pro vybranou schránku.", listOf(
            email("account", "E-mailová schránka", "Celá adresa schránky, např. info@stranky.dev.", true)
        )),
        Tool("E-mail", "SPF", "EmailAuth", "validate_current_spfs", "Zkontroluje, zda má doména platný SPF záznam (ochrana proti spoofingu).", listOf(domain())),
        Tool("E-mail", "DKIM", "EmailAuth", "validate_current_dkims", "Zkontroluje, zda má doména platný DKIM záznam (podpis odchozí pošty).", listOf(domain())),
        Tool("E-mail", "Využití pošty", "Email", "list_pops_with_disk", "Vypíše schránky i s využitím disku."),
        Tool("Soubory", "Správce souborů", "Fileman", "list_files", "Vypíše soubory a složky v zadaném adresáři.", listOf(
            p("dir", "Adresář", "Prázdné = domovský adresář. Např. public_html.", false, ParamKind.DIRECTORY),
            p("show_hidden", "Zobrazit skryté soubory", "1 = ano, 0 = ne.", false, ParamKind.CHOICE, listOf("0", "1"))
        )),
        Tool("Soubory", "Disk", "Quota", "get_quota_info", "Zobrazí využití disku a limit účtu."),
        Tool("Soubory", "FTP účty", "Ftp", "list_ftp", "Vypíše FTP účty na hostingu."),
        Tool("Soubory", "Vytvořit FTP účet", "Ftp", "add_ftp", "Vytvoří FTP účet s přístupem do vybraného adresáře.", listOf(
            account("user", "Uživatelské jméno", "Bez domény, např. webmaster.", true),
            secret("pass", "Heslo", "Heslo FTP účtu."),
            p("homedir", "Domovský adresář", "Adresář, do kterého bude mít účet přístup, např. public_html.", true, ParamKind.DIRECTORY),
            p("quota", "Kvóta v MB", "0 = neomezeně.", false, ParamKind.NUMBER)
        ), true),
        Tool("Soubory", "Zálohování", "Backup", "list_backups", "Vypíše dostupné zálohy účtu."),
        Tool("Soubory", "Vytvořit zálohu do home", "Backup", "fullbackup_to_homedir", "Spustí vytvoření úplné zálohy účtu do domovského adresáře. Může trvat desítky minut.", listOf(
            email("email", "E-mail pro oznámení", "Po dokončení zálohy přijde oznámení na tuto adresu.", false)
        ), true),
        Tool("Soubory", "Git repozitáře", "VersionControl", "retrieve", "Vypíše Git repozitáře evidované v cPanelu."),
        Tool("Soubory", "Git pull", "VersionControl", "update", "Stáhne nové změny (git pull) do vybraného repozitáře.", listOf(
            p("repository_root", "Kořen repozitáře", "Cesta k repozitáři, např. /home/uzivatel/repozitar.", true, ParamKind.DIRECTORY),
            p("branch", "Větev", "Např. main nebo master. Prázdné = výchozí větev.", false)
        ), true),
        Tool("Soubory", "Git deployment", "VersionControlDeployment", "create", "Nastaví automatické nasazení repozitáře (deployment) na server.", listOf(
            p("repository_root", "Kořen repozitáře", "Cesta k repozitáři, např. /home/uzivatel/repozitar.", true, ParamKind.DIRECTORY)
        ), true),
        Tool("Databáze", "Správa databází", "Mysql", "list_databases", "Vypíše MySQL databáze na účtu."),
        Tool("Databáze", "MySQL uživatelé", "Mysql", "list_users", "Vypíše MySQL uživatele na účtu."),
        Tool("Databáze", "Vytvořit databázi", "Mysql", "create_database", "Vytvoří novou MySQL databázi. cPanel k názvu doplní předponu účtu.", listOf(
            p("name", "Název databáze", "Bez předpony účtu, jen povolené znaky a podtržítko, např. eshop.", true, ParamKind.DATABASE)
        ), true),
        Tool("Databáze", "Vytvořit uživatele", "Mysql", "create_user", "Vytvoří nového MySQL uživatele.", listOf(
            p("name", "Uživatelské jméno", "Bez předpony účtu, např. eshop_user.", true),
            secret("password", "Heslo", "Silné heslo k databázi.")
        ), true),
        Tool("Databáze", "Přiřadit práva", "Mysql", "set_privileges_on_database", "Přiřadí uživateli práva k databázi.", listOf(
            p("user", "Uživatel", "Vyberte existujícího MySQL uživatele.", true),
            p("database", "Databáze", "Vyberte existující databázi.", true, ParamKind.DATABASE),
            p("privileges", "Práva", "Např. ALL PRIVILEGES, nebo SELECT,INSERT,UPDATE,DELETE.", true)
        ), true),
        Tool("Databáze", "Smazat databázi", "Mysql", "delete_database", "Trvale smaže databázi včetně dat. Nejde vrátit.", listOf(
            p("name", "Databáze", "Vyberte databázi ke smazání.", true, ParamKind.DATABASE)
        ), true),
        Tool("Databáze", "Remote MySQL", "Mysql", "list_hosts", "Vypíše hosty povolené pro vzdálené připojení k MySQL."),
        Tool("Databáze", "Povolit vzdálený host", "Mysql", "add_host", "Povolí vzdálené připojení k MySQL z dané IP adresy nebo hostitele.", listOf(
            p("host", "Host / IP adresa", "Např. 203.0.113.10, nebo % pro všechny (nedoporučuje se).", true)
        ), true),
        Tool("Databáze", "PostgreSQL", "Postgresql", "list_databases", "Vypíše PostgreSQL databáze na účtu."),
        Tool("Domény", "Domény", "DomainInfo", "list_domains", "Vypíše hlavní, doplňkové domény, subdomény a aliasy."),
        Tool("Domény", "Kořenové složky", "DomainInfo", "domains_data", "Vypíše domény i s jejich kořenovými složkami (document root)."),
        Tool("Domény", "Přesměrování", "Mime", "list_redirects", "Vypíše přesměrování domén (např. stará doména → nová)."),
        Tool("Domény", "DNS zóna", "DNS", "parse_zone", "Zobrazí DNS záznamy zóny vybrané domény.", listOf(
            p("zone", "Zóna (doména)", "Doména, jejíž DNS záznamy chcete zobrazit.", true, ParamKind.DOMAIN)
        )),
        Tool("Domény", "Změna DNS (pokročilé)", "DNS", "mass_edit_zone", "Hromadně upraví DNS zónu. Změna se projeví po propagaci DNS.", listOf(
            p("zone", "Zóna (doména)", "Doména, jejíž zónu upravujete.", true, ParamKind.DOMAIN),
            p("serial", "Sériové číslo zóny", "Aktuální sériové číslo zóny (zjistíte z výpisu DNS zóny).", true, ParamKind.NUMBER),
            p("add", "Přidat záznamy", "Záznamy ve formátu cPanelu, jeden na řádek. Prázdné = nic nepřidávat.", false),
            p("edit", "Upravit záznamy", "Záznamy ve formátu cPanelu, jeden na řádek.", false),
            p("remove", "Smazat záznamy", "Čísla řádků záznamů ke smazání.", false)
        ), true),
        Tool("Domény", "Dynamické DNS", "DynamicDNS", "list", "Vypíše záznamy dynamického DNS."),
        Tool("Metrika", "Statistiky účtu", "StatsBar", "get_stats", "Zobrazí vybrané statistiky účtu – disk, přenos dat, počet schránek a další.", listOf(
            p("display", "Co zobrazit", "Vyberte statistiky, které chcete vidět.", true, ParamKind.CHOICE, listOf("diskusage", "bandwidthusage", "emailaccounts", "sqldatabases", "addondomains", "subdomains", "cpanelversion", "sharedip"))
        )),
        Tool("Metrika", "Vytížení a limity", "ResourceUsage", "get_usages", "Zobrazí využití CPU, paměti a dalších limitů hostingu."),
        Tool("Metrika", "Logy", "LogManager", "list_archives", "Vypíše archivované logy serveru."),
        Tool("Zabezpečení", "SSL/TLS", "SSL", "installed_hosts", "Vypíše nainstalované SSL certifikáty pro jednotlivé domény (hosty)."),
        Tool("Zabezpečení", "AutoSSL", "SSL", "start_autossl_check", "Spustí kontrolu AutoSSL – zkusí vystavit nebo obnovit certifikáty pro domény.", emptyList(), true),
        Tool("Zabezpečení", "API tokeny", "Tokens", "list", "Vypíše API tokeny vytvořené na účtu. Hodnoty tokenů se nezobrazují."),
        Tool("Zabezpečení", "Blokování IP (API 2)", "DenyIp", "add_deny_ip", "Zablokuje IP adresu (přístup na web). Volá se přes starší API 2.", listOf(
            p("ip", "IP adresa", "Např. 203.0.113.10. Blokuje se přístup z této adresy.", true)
        ), true, true),
        Tool("Zabezpečení", "ModSecurity", "ModSecurity", "list_domains", "Vypíše domény, u kterých lze zapnout nebo vypnout ModSecurity."),
        Tool("Software", "PHP verze", "LangPHP", "php_get_vhost_versions", "Vrátí PHP verzi pro každou doménu (vhost). Bez domény vrátí všechny – to ale funguje hlavně pro resellery; běžný účet může volání odmítnout. Pak použijte „Dostupné PHP verze“.", listOf(
            p("vhost", "Doména (vhost)", "Prázdné = všechny domény. Např. stranky.dev.", false, ParamKind.DOMAIN)
        )),
        Tool("Software", "Dostupné PHP verze", "LangPHP", "php_get_installed_versions", "Vypíše PHP verze nainstalované na serveru (např. ea-php84)."),
        Tool("Software", "Změnit PHP", "LangPHP", "php_set_vhost_versions", "Změní PHP verzi pro vybranou doménu. Web se po změně může chovat jinak – doporučujeme předem zálohu.", listOf(
            p("version", "PHP verze", "Vyberte z nabídky načtené ze serveru, např. ea-php84.", true, ParamKind.CHOICE),
            p("vhost-0", "Doména", "Doména, které se změna týká.", true, ParamKind.DOMAIN)
        ), true),
        Tool("Software", "Cron úlohy", "Cron", "listcron", "Vypíše naplánované cron úlohy. Cron nemá UAPI, volá se přes starší API 2 – na některých serverech může být pro API token zakázaný.", emptyList(), false, true),
        Tool("Software", "Přidat Cron úlohu", "Cron", "add_line", "Přidá cron úlohu – příkaz, který se spouští v daný čas. Časové údaje: * = pokaždé, */5 = každých 5, 0,30 = v 0. a 30. minutě.", listOf(
            p("minute", "Minuta", "0–59, * nebo */5.", true),
            p("hour", "Hodina", "0–23, * nebo */2.", true),
            p("day", "Den v měsíci", "1–31 nebo *.", true),
            p("month", "Měsíc", "1–12 nebo *.", true),
            p("weekday", "Den v týdnu", "0–7 (0 i 7 = neděle) nebo *.", true),
            p("command", "Příkaz", "Celý příkaz ke spuštění, např. /usr/local/bin/php /home/uzivatel/public_html/cron.php.", true)
        ), true, true),
        Tool("Software", "Smazat Cron úlohu", "Cron", "remove_line", "Smaže cron úlohu podle čísla řádku z výpisu.", listOf(
            p("line", "Číslo řádku", "Číslo úlohy z výpisu cron úloh.", true, ParamKind.NUMBER)
        ), true, true),
        Tool("Software", "Aplikace cPanel", "Branding", "get_applications", "Vypíše aplikace dostupné v cPanelu pro tento účet."),
        Tool("Účet", "Informace o účtu", "Variables", "get_user_information", "Zobrazí základní informace o účtu – uživatele, domovský adresář, balíček a IP."),
        Tool("Účet", "Informace o serveru", "Variables", "get_server_information", "Zobrazí informace o serveru – hostname, verzi cPanelu a další."),
        Tool("Účet", "Dostupné funkce", "Features", "list_features", "Vypíše funkce, které má účet v cPanelu povolené.")
    ).distinctBy { it.id }
    val defaults = setOf("Email/list_pops_with_disk", "Fileman/list_files", "Backup/list_backups", "Mysql/list_databases", "DomainInfo/list_domains", "SSL/installed_hosts")
    const val stats = "diskusage|bandwidthusage|emailaccounts|sqldatabases|addondomains|subdomains|cpanelversion|sharedip"
}
