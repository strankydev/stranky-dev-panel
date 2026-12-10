package dev.stranky.panel

import java.net.URI

internal class WpSessionRoute(server:String) {
    val origin=Endpoint.normalize(server)
    private val base=URI(origin)
    fun allows(raw:String):Boolean=runCatching {
        val u=URI(raw)
        u.scheme.equals("https",true)&&u.rawUserInfo==null&&u.host.equals(base.host,true)&&
            (if(u.port==-1)443 else u.port)==base.port
    }.getOrDefault(false)
    fun token(raw:String):String?=if(allows(raw)) Regex("^/cpsess[0-9]+(?=/|$)").find(URI(raw).path.orEmpty())?.value else null
    fun destination(raw:String,target:String):String? {
        val t=token(raw)?:return null
        val path=URI(raw).path.orEmpty()
        if(!path.startsWith("$t/frontend/"))return null
        val theme=path.removePrefix("$t/frontend/").substringBefore('/')
        if(!theme.matches(Regex("[A-Za-z0-9_-]+")))return null
        return when(target){
            "toolkit"->"$origin$t/frontend/$theme/wp-toolkit/index.live.php"
            "softaculous"->"$origin$t/frontend/$theme/softaculous/index.live.php?act=wordpress"
            else->null
        }
    }
    fun sso(raw:String):Boolean=allows(raw)&&token(raw)!=null&&URI(raw).path.orEmpty().trimEnd('/').endsWith("/login")
}
