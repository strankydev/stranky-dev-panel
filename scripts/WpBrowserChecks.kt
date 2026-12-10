package dev.stranky.panel
fun main(){
    check(WpBrowser.home("example.cz")=="https://example.cz:2083/")
    check(WpBrowser.toolkit("https://example.cz:2083")=="https://example.cz:2083/frontend/jupiter/wp-toolkit/index.live.php")
    check(WpBrowser.admin("https://example.cz/wp")=="https://example.cz/wp/wp-admin/")
    check(WpBrowser.admin("https://example.cz/wp-admin/")=="https://example.cz/wp-admin/")
    for(url in listOf("http://example.cz","https://user@example.cz","https://example.cz/?token=x","https://example.cz/#x","javascript:alert(1)"))check(runCatching{WpBrowser.admin(url)}.isFailure)
    println("PASS: 9 browser URL checks")
}
