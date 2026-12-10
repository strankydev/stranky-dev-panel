package dev.stranky.panel

import java.net.URI
internal object WpRules {
    fun validId(id:String)=id.matches(Regex("26_[0-9]{1,24}"))
    fun id(id:String):String{require(validId(id)){"Neplatné ID instalace WordPress."};return id}
    fun target(domain:String,dir:String){
        require(domain.length<=253&&domain.contains('.')&&domain.split('.').all{it.matches(Regex("[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?"))}){"Zadejte doménu bez protokolu a cesty."}
        require(dir.length<=180&&(dir.isEmpty()||dir.split('/').all{it.matches(Regex("[A-Za-z0-9_-][A-Za-z0-9_.-]*"))&&it!=".."&&it!="."})) {"Neplatný instalační adresář."}
    }
    private fun uri(s:String)=runCatching{URI(s)}.getOrNull()
    fun webUrl(s:String):Boolean{val u=uri(s)?:return false;return u.scheme in setOf("http","https")&&u.host!=null&&u.userInfo==null&&u.query==null&&u.fragment==null}
    fun slug(s:String)=s.matches(Regex("[a-z0-9][a-z0-9_-]{0,99}"))
    fun extensionPath(s:String,type:String):Boolean{
        if(s.length>220||s.split('/').any{it==".."||it=="."})return false
        return when(type){"plugins"->s.matches(Regex("(?:[A-Za-z0-9_-]+/)?[A-Za-z0-9_.-]+[.]php"));"themes"->s.matches(Regex("[A-Za-z0-9_-]+/style[.]css"));else->false}
    }
    fun sameTarget(site:String,domain:String,dir:String):Boolean{val u=uri(site)?:return false;return u.host.equals(domain,true)&&u.path.orEmpty().trim('/')==dir.trim('/')}
    private fun port(u:URI)=if(u.port!=-1)u.port else if(u.scheme=="https")443 else 80
    fun safeSignOn(s:String,site:String,origin:String):Boolean{
        val u=uri(s)?:return false;val w=uri(site)?:return false;val p=uri(origin)?:return false
        if(u.scheme!="https"||u.host==null||u.userInfo!=null)return false
        return (u.host.equals(w.host,true)&&port(u)==if(w.scheme=="https")port(w) else 443)||(u.host.equals(p.host,true)&&port(u)==port(p))
    }
}
