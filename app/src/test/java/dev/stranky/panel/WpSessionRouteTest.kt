package dev.stranky.panel
import org.junit.Test
import org.junit.Assert.*
class WpSessionRouteTest {
    private val r=WpSessionRoute("example.cz")
    @Test fun manager(){assertEquals("https://example.cz:2083/cpsess123/frontend/jupiter/softaculous/index.live.php?act=wordpress",r.destination("https://example.cz:2083/cpsess123/frontend/jupiter/index.html","softaculous"))}
    @Test fun login(){assertNull(r.destination("https://example.cz:2083/cpsess123/login/","toolkit"));assertTrue(r.sso("https://example.cz:2083/cpsess123/login/?session=x"))}
    @Test fun isolation(){assertFalse(r.allows("https://other.cz:2083/cpsess123/login/"));assertFalse(r.allows("http://example.cz:2083/"));assertFalse(r.allows("https://example.cz:443/"));assertFalse(r.allows("https://user@example.cz:2083/"))}
}
