package dev.stranky.panel

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URL
import java.util.UUID
import javax.net.ssl.HttpsURLConnection

/** Softaculous end-user API; credentials never follow redirects or leave the configured origin. */
internal class Softaculous(private val profile:Profile) {
    private val origin=Endpoint.normalize(profile.url)
    private val path="/frontend/jupiter/softaculous/index.live.php"
    fun managerUrl()="$origin$path?act=wordpress"
    private fun call(query:Map<String,String>,post:Map<String,String>?=null):JSONObject {
        require(profile.user.isNotBlank() && profile.user.none{it==':'||it=='\r'||it=='\n'} && profile.secret.none{it=='\r'||it=='\n'}) {"Neplatné přihlašovací údaje."}
        val c=URL("$origin$path?"+Endpoint.form(query+mapOf("api" to "json"))).openConnection() as HttpsURLConnection
        try {
            c.connectTimeout=15000;c.readTimeout=if(post==null)45000 else 180000;c.instanceFollowRedirects=false;c.useCaches=false
            val auth=if(profile.token) "cpanel ${profile.user}:${profile.secret}" else "Basic "+Base64.encodeToString("${profile.user}:${profile.secret}".toByteArray(Charsets.UTF_8),Base64.NO_WRAP)
            c.setRequestProperty("Authorization",auth);c.setRequestProperty("Accept","application/json");c.setRequestProperty("Cache-Control","no-store")
            if(post!=null){val bytes=Endpoint.form(post).toByteArray(Charsets.UTF_8);c.requestMethod="POST";c.doOutput=true;c.setRequestProperty("Content-Type","application/x-www-form-urlencoded; charset=UTF-8");c.setFixedLengthStreamingMode(bytes.size);c.outputStream.use{it.write(bytes)}}
            val code=c.responseCode
            require(code in 200..299){when(code){401,403->"Softaculous odmítl přihlášení (HTTP $code). Zkuste heslo účtu nebo webový správce.";in 300..399->"Softaculous vyžaduje webovou relaci (HTTP $code). Zkuste heslo nebo webový správce.";404->"Softaculous nebyl na cestě Jupiter nalezen (HTTP 404).";else->"Softaculous: HTTP $code."}}
            val raw=c.inputStream.use{Api.bounded(it,8*1024*1024)}.toString(Charsets.UTF_8)
            val j=try{JSONObject(raw)}catch(_:Exception){error("Softaculous nevrátil JSON. Ověřte instalaci, licenci a způsob přihlášení.")}
            if(hasError(j.opt("error"))||hasError(j.opt("errors"))) error("Softaculous operaci odmítl. Zkontrolujte oprávnění a parametry ve webovém správci.")
            return j
        } finally {c.disconnect()}
    }
    private fun done(j:JSONObject){require(j.opt("done").let{it==true||it?.toString() in setOf("1","true")}){"Softaculous nepotvrdil dokončení. Ověřte výsledek ve správci; operaci neopakujte naslepo."}}
    fun list():List<WpSite>{
        val j=call(mapOf("act" to "installations"))
        require(j.has("installations")||j.has("iscripts")){"Odpověď neobsahuje seznam instalací."}
        val entries=j.opt("installations")?.takeUnless{it==JSONObject.NULL}?:j.opt("iscripts")
        require(entries is JSONObject||entries is JSONArray){"Softaculous vrátil neplatný formát seznamu instalací."}
        return WpSite.parse(entries)
    }
    fun install(domain:String,directory:String,db:String,user:String,password:String,email:String,name:String,language:String){
        WpRules.target(domain,directory);require(db.matches(Regex("[A-Za-z0-9_]{1,32}"))){"Zadejte název databáze (písmena, čísla, podtržítko)."}
        require(user.isNotBlank()&&password.length>=12&&email.contains('@')&&name.isNotBlank()){"Vyplňte jméno webu, správce, platný e-mail a heslo alespoň 12 znaků."}
        require(language.matches(Regex("[a-z]{2}(?:_[A-Z]{2})?"))){"Neplatný kód jazyka."}
        done(call(mapOf("act" to "software","soft" to "26"),mapOf("softsubmit" to "1","softdomain" to domain,"softdirectory" to directory,"softdb" to db,"admin_username" to user,"admin_pass" to password,"admin_email" to email,"site_name" to name,"language" to language,"softproto" to "3")))
    }
    fun importSite(domain:String,directory:String){WpRules.target(domain,directory);done(call(mapOf("act" to "import","soft" to "26"),mapOf("softsubmit" to "1","softdomain" to domain,"softdirectory" to directory)))}
    fun upgrade(site:WpSite){done(call(siteQuery("upgrade",site),mapOf("softsubmit" to "1")))}
    fun backup(site:WpSite){done(call(siteQuery("backup",site),mapOf("backupins" to "1","backup_dir" to "1","backup_db" to "1","backup_datadir" to "1")))}
    fun setting(site:WpSite,key:String,value:String){require((key=="wp_debug"&&value in setOf("0","1"))||(key=="auto_upgrade_core"&&value in setOf("0","1","2"))||(key in setOf("auto_upgrade_plugins","auto_upgrade_themes")&&value in setOf("0","1")));done(call(mapOf("act" to "wordpress"),mapOf("insid" to WpRules.id(site.id),key to value,"save" to "1")))}
    fun copySite(site:WpSite,domain:String,directory:String,db:String,staging:Boolean){
        WpRules.target(domain,directory);require(directory.isNotBlank()){"Pro bezpečnost zadejte samostatný cílový adresář."}
        require(db.matches(Regex("[A-Za-z0-9_]{1,32}"))){"Neplatný název nové databáze."}
        require(!WpRules.sameTarget(site.url,domain,directory)){"Cíl nesmí být shodný s původním webem."}
        done(call(siteQuery(if(staging)"staging" else "sclone",site),mapOf("softsubmit" to "1","softdomain" to domain,"softdirectory" to directory,"softdb" to db)))
    }
    fun extensions(site:WpSite,type:String):List<WpExtension>{
        require(type in setOf("plugins","themes"))
        val j=call(mapOf("act" to "wordpress"),mapOf("insid" to WpRules.id(site.id),"type" to type,"list" to "1"))
        val entries=j.opt(type)?:j.optJSONObject("data")?.opt(type)?:error("Softaculous neposkytl seznam rozšíření v očekávaném formátu. Použijte webový správce.")
        return WpExtension.parse(entries,type)
    }
    fun extensionAction(site:WpSite,type:String,slug:String,action:String){
        require(type in setOf("plugins","themes")&&action in setOf("install","activate","deactivate")&&!(type=="themes"&&action=="deactivate"))
        require(if(action=="install")WpRules.slug(slug)else WpRules.extensionPath(slug,type)){"Neplatný identifikátor rozšíření."}
        done(call(mapOf("act" to "wordpress"),mapOf("insid" to WpRules.id(site.id),"type" to type,"slug" to slug,action to "1")))
    }
    fun signOn(site:WpSite):String {
        val j=call(siteQuery("sign_on",site)+mapOf("autoid" to UUID.randomUUID().toString().replace("-","")))
        val url=j.optString("sign_on_url");require(WpRules.safeSignOn(url,site.url,origin)){"SSO nevrátilo bezpečnou HTTPS adresu tohoto webu nebo serveru."};return url
    }
    private fun siteQuery(action:String,s:WpSite)=mapOf("act" to action,"insid" to WpRules.id(s.id))
    private fun hasError(v:Any?):Boolean=when(v){null,JSONObject.NULL,false->false;is JSONObject->v.length()>0;is JSONArray->v.length()>0;else->v.toString().trim() !in setOf("","0","false")}
}
internal data class WpSite(val id:String,val name:String,val url:String,val version:String){
    companion object {
        // Softaculous groups installed scripts by SID and/or installation ID; accept both object and array shapes.
        fun parse(root:Any?):List<WpSite>{
            val out=linkedMapOf<String,WpSite>()
            fun scalar(j:JSONObject,vararg keys:String):String=keys.firstNotNullOfOrNull{k->j.opt(k)?.takeUnless{it==JSONObject.NULL||it is JSONObject||it is JSONArray}?.toString()?.trim()?.takeIf{it.isNotBlank()}}.orEmpty()
            fun visit(value:Any?,key:String="",depth:Int=0){
                if(depth>12)return
                when(value){is JSONObject->{
                    val id=scalar(value,"insid","installation_id","id").takeIf{WpRules.validId(it)}?:key.takeIf{WpRules.validId(it)}
                    val url=scalar(value,"softurl","url","siteurl")
                    if(id!=null&&WpRules.webUrl(url)){out[id]=WpSite(id,scalar(value,"site_name","softname","name").ifBlank{URI(url).host},url,scalar(value,"ver","version","softversion"));return}
                    value.keys().forEach{k->visit(value.opt(k),k,depth+1)}
                };is JSONArray->for(i in 0 until value.length())visit(value.opt(i),"",depth+1)}
            }
            visit(root);return out.values.sortedBy{it.url}
        }
    }
}

internal data class WpExtension(val path:String,val name:String,val version:String,val active:Boolean?){
    companion object {
        fun parse(entries:Any?,type:String):List<WpExtension>{
            val result=linkedMapOf<String,WpExtension>()
            fun walk(v:Any?,key:String="",depth:Int=0){
                if(depth>8)return
                when(v){is JSONObject->{
                    val path=listOf(v.optString("slug"),v.optString("file"),v.optString("path"),key).firstOrNull{WpRules.extensionPath(it,type)}
                    if(path!=null){val state=v.opt("active")?:v.opt("status");val active=when(state?.toString()?.lowercase()){ "true","1","active","enabled"->true;"false","0","inactive","disabled"->false;else->null};result[path]=WpExtension(path,v.optString("name").ifBlank{v.optString("Name").ifBlank{path}},v.optString("version").ifBlank{v.optString("Version")},active);return}
                    v.keys().forEach{k->walk(v.opt(k),k,depth+1)}
                };is JSONArray->for(i in 0 until v.length())walk(v.opt(i),"",depth+1)}
            }
            walk(entries)
            if(result.isEmpty()&&((entries is JSONObject&&entries.length()>0)||(entries is JSONArray&&entries.length()>0)))error("Formát seznamu rozšíření není rozpoznán. Použijte webový správce.")
            return result.values.sortedBy{it.name.lowercase()}
        }
    }
}
