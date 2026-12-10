package dev.stranky.panel

data class Tool(val group:String,val title:String,val module:String,val function:String,val fields:String="",val write:Boolean=false,val legacy:Boolean=false) { val id get()="$module/$function" }
data class Probe(val module:String,val function:String,val params:Map<String,String> = emptyMap())
object Catalog {
    val probes = listOf(Probe("Variables","get_user_information"),Probe("Features","list_features"),Probe("DomainInfo","list_domains"),Probe("Email","list_pops_with_disk"),Probe("Fileman","list_files"),Probe("Quota","get_quota_info"),Probe("Mysql","list_databases"),Probe("Mysql","list_users"),Probe("Ftp","list_ftp"),Probe("Backup","list_backups"),Probe("SSL","installed_hosts"),Probe("Cron","list_cron"),Probe("LangPHP","php_get_vhost_versions"),Probe("StatsBar","get_stats",mapOf("display" to "diskusage|bandwidthusage|emailaccounts|cpanelversion")),Probe("ResourceUsage","get_usages"))

    // Presets from product specification, with additional standard cPanel endpoints.
    val tools = listOf(
        Tool("E-mail","E-mailové účty","Email","list_pops_with_disk"),
        Tool("E-mail","Nová schránka","Email","add_pop","email,domain,password,quota",true),
        Tool("E-mail","Změna hesla","Email","passwd_pop","email,domain,password",true),
        Tool("E-mail","Změna kvóty","Email","edit_pop_quota","email,domain,quota",true),
        Tool("E-mail","Smazání schránky","Email","delete_pop","email,domain",true),
        Tool("E-mail","Přesměrování","Email","list_forwarders"),
        Tool("E-mail","Přidat přesměrování","Email","add_forwarder","domain,email,fwdopt,fwdemail",true),
        Tool("E-mail","Smazat přesměrování","Email","delete_forwarder","address,forwarder",true),
        Tool("E-mail","Automatické odpovědi","Email","list_auto_responders"),
        Tool("E-mail","Nastavit automatickou odpověď","Email","add_auto_responder","email,domain,from,subject,body,interval",true),
        Tool("E-mail","MX záznamy","Email","list_mxs"),
        Tool("E-mail","Filtry","Email","list_filters","account"),
        Tool("E-mail","SPF","EmailAuth","validate_current_spfs","domain"),
        Tool("E-mail","DKIM","EmailAuth","validate_current_dkims","domain"),
        Tool("E-mail","Využití pošty","Email","list_pops_with_disk"),
        Tool("Soubory","Správce souborů","Fileman","list_files","dir,show_hidden"),
        Tool("Soubory","Disk","Quota","get_quota_info"),
        Tool("Soubory","FTP účty","Ftp","list_ftp"),
        Tool("Soubory","Vytvořit FTP účet","Ftp","add_ftp","user,pass,homedir,quota",true),
        Tool("Soubory","Zálohování","Backup","list_backups"),
        Tool("Soubory","Vytvořit zálohu do home","Backup","fullbackup_to_homedir","email",true),
        Tool("Soubory","Git repozitáře","VersionControl","retrieve"),
        Tool("Soubory","Git pull","VersionControl","update","repository_root,branch",true),
        Tool("Soubory","Git deployment","VersionControlDeployment","create","repository_root",true),
        Tool("Databáze","Správa databází","Mysql","list_databases"),
        Tool("Databáze","MySQL uživatelé","Mysql","list_users"),
        Tool("Databáze","Vytvořit databázi","Mysql","create_database","name",true),
        Tool("Databáze","Vytvořit uživatele","Mysql","create_user","name,password",true),
        Tool("Databáze","Přiřadit práva","Mysql","set_privileges_on_database","user,database,privileges",true),
        Tool("Databáze","Smazat databázi","Mysql","delete_database","name",true),
        Tool("Databáze","Remote MySQL","Mysql","list_hosts"),
        Tool("Databáze","Povolit vzdálený host","Mysql","add_host","host",true),
        Tool("Databáze","PostgreSQL","Postgresql","list_databases"),
        Tool("Domény","Domény","DomainInfo","list_domains"),
        Tool("Domény","Kořenové složky","DomainInfo","domains_data"),
        Tool("Domény","Přesměrování","Mime","list_redirects"),
        Tool("Domény","DNS zóna","DNS","parse_zone","zone"),
        Tool("Domény","Změna DNS (pokročilé)","DNS","mass_edit_zone","zone,serial,add,edit,remove",true),
        Tool("Domény","Dynamické DNS","DynamicDNS","list"),
        Tool("Metrika","Statistiky účtu","StatsBar","get_stats","display"),
        Tool("Metrika","Vytížení a limity","ResourceUsage","get_usages"),
        Tool("Metrika","Logy","LogManager","list_archives"),
        Tool("Zabezpečení","SSL/TLS","SSL","installed_hosts"),
        Tool("Zabezpečení","AutoSSL","SSL","start_autossl_check","",true),
        Tool("Zabezpečení","API tokeny","Tokens","list"),
        Tool("Zabezpečení","Blokování IP (API 2)","DenyIp","add_deny_ip","ip",true,true),
        Tool("Zabezpečení","ModSecurity","ModSecurity","list_domains"),
        Tool("Software","PHP verze","LangPHP","php_get_vhost_versions"),
        Tool("Software","Dostupné PHP verze","LangPHP","php_get_installed_versions"),
        Tool("Software","Změnit PHP","LangPHP","php_set_vhost_versions","version,vhost",true),
        Tool("Software","Cron úlohy","Cron","list_cron"),
        Tool("Software","Přidat Cron úlohu","Cron","add_line","minute,hour,day,month,weekday,command",true),
        Tool("Software","Smazat Cron úlohu","Cron","remove_line","line",true),
        Tool("Software","Aplikace cPanel","Branding","get_applications"),
        Tool("Účet","Informace o účtu","Variables","get_user_information"),
        Tool("Účet","Informace o serveru","Variables","get_server_information"),
        Tool("Účet","Dostupné funkce","Features","list_features")
    ).distinctBy { it.id }
    val defaults=setOf("Email/list_pops_with_disk","Fileman/list_files","Backup/list_backups","Mysql/list_databases","DomainInfo/list_domains","SSL/installed_hosts")
    const val stats="diskusage|bandwidthusage|emailaccounts|sqldatabases|addondomains|subdomains|cpanelversion|sharedip"
}
