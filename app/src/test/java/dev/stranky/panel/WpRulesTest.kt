package dev.stranky.panel

import org.junit.Test
import org.junit.Assert.*

class WpRulesTest {
    @Test fun installationIds(){assertTrue(WpRules.validId("26_31793"));assertFalse(WpRules.validId("27_31793"));assertFalse(WpRules.validId("26_1&act=remove"))}
    @Test fun targetValidation(){WpRules.target("example.cz","");WpRules.target("example.cz","wp/staging");assertTrue(runCatching{WpRules.target("https://example.cz","wp")}.isFailure);assertTrue(runCatching{WpRules.target("example.cz","../public_html")}.isFailure);assertTrue(runCatching{WpRules.target("example.cz","wp//a")}.isFailure)}
    @Test fun signOnValidation(){val site="https://example.cz/wp";val origin="https://cpanel.example.cz:2083";assertTrue(WpRules.safeSignOn("https://example.cz/wp/signon.php?key=one",site,origin));assertTrue(WpRules.safeSignOn("$origin/cpsess123/login",site,origin));assertFalse(WpRules.safeSignOn("http://example.cz/wp/signon.php",site,origin));assertFalse(WpRules.safeSignOn("https://example.cz.evil.test/x",site,origin));assertFalse(WpRules.safeSignOn("https://user@example.cz/x",site,origin));assertFalse(WpRules.safeSignOn("https://example.cz:444/x",site,origin))}
    @Test fun extensions(){assertTrue(WpRules.slug("akismet"));assertFalse(WpRules.slug("../akismet"));assertTrue(WpRules.extensionPath("akismet/akismet.php","plugins"));assertTrue(WpRules.extensionPath("twentytwenty/style.css","themes"));assertFalse(WpRules.extensionPath("../config.php","plugins"))}
    @Test fun copyTarget(){assertTrue(WpRules.sameTarget("https://example.cz/wp/","example.cz","wp"));assertFalse(WpRules.sameTarget("https://example.cz/wp/","example.cz","staging"))}
}
