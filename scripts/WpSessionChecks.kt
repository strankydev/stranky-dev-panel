package dev.stranky.panel
fun main(){
    val r=WpSessionRoute("example.cz")
    val home="https://example.cz:2083/cpsess123/frontend/jupiter/index.html"
    check(r.destination(home,"softaculous")=="https://example.cz:2083/cpsess123/frontend/jupiter/softaculous/index.live.php?act=wordpress")
    check(r.destination(home,"toolkit")=="https://example.cz:2083/cpsess123/frontend/jupiter/wp-toolkit/index.live.php")
    check(r.destination(home.replace("jupiter","paper_lantern"),"toolkit")!!.contains("paper_lantern"))
    check(r.destination("https://example.cz:2083/cpsess123/login/","toolkit")==null)
    check(r.destination("https://example.cz:2083/frontend/jupiter/index.html","toolkit")==null)
    check(r.sso("https://example.cz:2083/cpsess123/login/?session=one-use"))
    for(u in listOf("http://example.cz:2083/cpsess123/login/","https://evil.cz:2083/cpsess123/login/","https://example.cz:443/cpsess123/login/","https://u@example.cz:2083/cpsess123/login/")){check(!r.allows(u));check(!r.sso(u))}
    println("PASS: WordPress session routing")
}
