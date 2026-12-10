package dev.stranky.panel

import java.net.URI
import org.json.JSONObject

/** One-use cPanel login. Never persist or put the session secret in a query URL. */
class WebmailSession private constructor(val origin:String,val directOrigin:String,val token:String,private val session:String){
    val loginUrl get()="$origin$token/login"
    fun postBody()=Endpoint.form(mapOf("session" to session)).toByteArray(Charsets.UTF_8)
    companion object {
        const val WEBMAIL_URL="https://webmail.stranky.dev"
        const val WEBMAIL_HOST="webmail.stranky.dev"
        private val tokenPattern=Regex("/cpsess[0-9]+")
        fun tokenFromPath(path:String?):String?=path.orEmpty().split('/').getOrNull(1)?.let{"/$it"}?.takeIf{tokenPattern.matches(it)}

        /** Only explicit Webmail origins; never follow arbitrary hosts or insecure URLs. */
        fun allows(url:URI,directOrigin:String?=null):Boolean {
            if(!url.scheme.equals("https",true)||url.rawUserInfo!=null)return false
            val host=url.host?:return false
            val port=if(url.port==-1)443 else url.port
            if(host.equals(WEBMAIL_HOST,true)&&(port==443||port==2096))return true
            if(host.equals("stranky.dev",true)&&port==2096)return true
            val direct=directOrigin?.let{URI(it)}
            return direct!=null&&host.equals(direct.host,true)&&port==2096
        }
        fun profileOrigin(p:Profile):String {
            val host=URI(Endpoint.normalize(p.url)).host ?: error("Neplatný hostname cPanelu.")
            return URI("https",null,host,2096,null,null,null).toASCIIString()
        }
        /** Diagnostic output includes only a validated hostname/port and known page category. */
        fun safeLocation(raw:String):String=runCatching {
            val u=URI(raw);val host=u.host ?: return@runCatching "(bez hostname)"
            if(!u.scheme.equals("https",true))return@runCatching "(nepovolený protokol)"
            val path=u.path.orEmpty();val category=when {
                path.trimEnd('/').endsWith("/login")->"login"
                path.contains("/3rdparty/roundcube/")->"Roundcube"
                path.contains("/webmail/")->"Webmail Home"
                path.isBlank()||path=="/"->"kořen"
                else->"jiná cesta"
            }
            "https://$host${if(u.port!=-1) ":${u.port}" else ""} [$category]"
        }.getOrDefault("(neplatná URL)")
        fun create(p:Profile,address:String,direct:Boolean=true):WebmailSession {
            val local=address.substringBeforeLast('@',"");val domain=address.substringAfterLast('@',"")
            require(local.isNotBlank()&&domain.isNotBlank()){ "Neplatná e-mailová adresa." }
            val data=Api(p).call("Session","create_webmail_session_for_mail_user",mapOf("login" to local,"domain" to domain)) as? JSONObject ?:error("Server neposkytl webmailovou relaci.")
            val fallback=URI(Endpoint.normalize(p.url)).host ?: error("Neplatný hostname cPanelu.")
            val host=data.optString("hostname",fallback).let{if(it.isBlank()||it=="null")fallback else it}
            require(host.isNotBlank()&&host.none{it=='/'||it=='@'||it=='?'||it=='#'||it.isWhitespace()}){"Neplatný hostname webmailu."}
            val u=URI("https",null,host,2096,null,null,null)
            require(u.host!=null&&u.userInfo==null){"Neplatný hostname webmailu."}
            val directOrigin=u.toASCIIString()
            val token="/"+data.optString("token").trimStart('/')
            require(tokenPattern.matches(token)){"Server neposkytl platný bezpečnostní token webmailu."}
            val session=data.optString("session");require(session.isNotBlank()&&session!="null"){ "Server neposkytl jednorázovou relaci." }
            return WebmailSession(if(direct)directOrigin else WEBMAIL_URL,directOrigin,token,session)
        }
    }
}
