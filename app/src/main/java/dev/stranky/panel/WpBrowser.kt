package dev.stranky.panel

import java.net.URI

/** Browser URLs never contain API credentials or session tokens. */
internal object WpBrowser {
    fun home(server:String)=Endpoint.normalize(server)+"/"
    fun toolkit(server:String)=Endpoint.normalize(server)+"/frontend/jupiter/wp-toolkit/index.live.php"
    fun admin(raw:String):String {
        val u=URI(raw.trim())
        require(u.scheme.equals("https",true)&&u.host!=null&&u.userInfo==null&&u.query==null&&u.fragment==null)
        require(u.port==-1||u.port in 1..65535)
        val path=u.normalize().path.orEmpty().trimEnd('/')
        require(path.split('/').none{it==".."||it=="."}&&!path.contains('\\'))
        val target=if(path.endsWith("/wp-admin")) "$path/" else "$path/wp-admin/"
        return URI("https",null,u.host,u.port,target,null,null).toASCIIString()
    }
}
