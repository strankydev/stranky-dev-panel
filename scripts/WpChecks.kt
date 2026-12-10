package dev.stranky.panel
fun main(){
    check(WpRules.validId("26_31793"));check(!WpRules.validId("27_31793"));check(!WpRules.validId("26_1&act=remove"))
    WpRules.target("example.cz","");WpRules.target("example.cz","wp/staging")
    for((domain,path) in listOf("https://example.cz" to "wp","example.cz" to "../wp","example.cz" to "wp//a"))check(runCatching{WpRules.target(domain,path)}.isFailure)
    val site="https://example.cz/wp";val origin="https://cpanel.example.cz:2083"
    check(WpRules.safeSignOn("https://example.cz/wp/signon.php?key=one",site,origin));check(WpRules.safeSignOn("$origin/cpsess123/login",site,origin))
    for(url in listOf("http://example.cz/wp/signon.php","https://example.cz.evil.test/x","https://user@example.cz/x","https://example.cz:444/x"))check(!WpRules.safeSignOn(url,site,origin))
    check(WpRules.slug("akismet"));check(!WpRules.slug("../akismet"));check(WpRules.extensionPath("akismet/akismet.php","plugins"));check(WpRules.extensionPath("twentytwenty/style.css","themes"));check(!WpRules.extensionPath("../config.php","plugins"));check(WpRules.sameTarget("https://example.cz/wp/","example.cz","wp"));check(!WpRules.sameTarget("https://example.cz/wp/","example.cz","staging"))
    check(WpRules.webUrl("https://example.cz/wp"));check(!WpRules.webUrl("https://example.cz/wp?token=x"));check(!WpRules.webUrl("https://user@example.cz/wp"))
    println("PASS: 23 WordPress validation checks")
}
