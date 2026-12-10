package dev.stranky.panel
import org.junit.Test
import org.junit.Assert.*
class WpBrowserTest {
    @Test fun toolkit(){assertEquals("https://example.cz:2083/frontend/jupiter/wp-toolkit/index.live.php",WpBrowser.toolkit("example.cz"))}
    @Test fun admin(){assertEquals("https://example.cz/wp/wp-admin/",WpBrowser.admin("https://example.cz/wp"));assertEquals("https://example.cz/wp-admin/",WpBrowser.admin("https://example.cz/wp-admin/"))}
    @Test fun reject(){for(url in listOf("http://example.cz","https://user@example.cz","https://example.cz/?token=x","https://example.cz/#x"))assertTrue(runCatching{WpBrowser.admin(url)}.isFailure)}
}
