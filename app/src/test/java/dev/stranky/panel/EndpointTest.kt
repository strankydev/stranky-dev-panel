package dev.stranky.panel
import org.junit.Test
import org.junit.Assert.*
class EndpointTest {
    @Test fun defaultPort(){ assertEquals("https://example.cz:2083",Endpoint.normalize("example.cz")) }
    @Test fun customPort(){ assertEquals("https://example.cz:443",Endpoint.normalize("https://example.cz:443/")) }
    @Test fun rejectsUnsafe(){listOf("http://example.cz","https://u:p@example.cz","https://example.cz/path","https://example.cz?secret=1","https://example.cz#x").forEach{assertTrue(runCatching{Endpoint.normalize(it)}.isFailure)}}
    @Test fun formEncoding(){assertEquals("email=a%2Bb%40example.cz&content=x%26y%3D%2B",Endpoint.form(linkedMapOf("email" to "a+b@example.cz","content" to "x&y=+")))}
    @Test fun rejectsInjectedPath(){assertTrue(runCatching{Endpoint.checkName("../Fileman")}.isFailure)}
}
