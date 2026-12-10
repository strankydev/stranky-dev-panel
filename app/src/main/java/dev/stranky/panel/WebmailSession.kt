package dev.stranky.panel

import java.net.URI
import org.json.JSONObject

/** Session secrets are kept in memory, never placed in a query URL or in persistent storage. */
class WebmailSession(val origin:String,val token:String,val session:String){
    val loginUrl get()="$origin$token/login"
    val roundcubeUrl get()="$origin$token/3rdparty/roundcube/index.php"
    fun postBody()=Endpoint.form(mapOf("session" to session)).toByteArray(Charsets.UTF_8)
    companion object {
        fun create(p:Profile,address:String):WebmailSession {
            val local=address.substringBeforeLast('@',"");val domain=address.substringAfterLast('@',"")
            require(local.isNotBlank()&&domain.isNotBlank()){ "Neplatná e-mailová adresa." }
            val data=Api(p).call("Session","create_webmail_session_for_mail_user",mapOf("login" to local,"domain" to domain)) as? JSONObject ?:error("Server neposkytl webmailovou relaci.")
            val fallback=URI(Endpoint.normalize(p.url)).host ?: error("Neplatný hostname cPanelu.")
            val host=data.optString("hostname",fallback).let{if(it.isBlank()||it=="null")fallback else it}
            require(host.isNotBlank()&&host.none{it=='/'||it=='@'||it=='?'||it=='#'||it.isWhitespace()}){"Neplatný hostname webmailu."}
            val u=URI("https",null,host,2096,null,null,null);require(u.host!=null&&u.userInfo==null){"Neplatný hostname webmailu."};val origin=u.toASCIIString()
            val token="/"+data.optString("token").trimStart('/')
            require(token.matches(Regex("/cpsess[0-9]+"))){"Server neposkytl platný bezpečnostní token webmailu."}
            val session=data.optString("session");require(session.isNotBlank()&&session!="null"){ "Server neposkytl jednorázovou relaci." }
            return WebmailSession(origin,token,session)
        }
    }
}
