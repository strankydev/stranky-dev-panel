package dev.stranky.panel

import java.net.URI
import java.net.URLEncoder

object Endpoint {
    fun normalize(input: String): String {
        val raw = input.trim()
        require(raw.isNotEmpty()) { "Zadejte adresu serveru." }
        val u = URI(if (raw.contains("://")) raw else "https://$raw")
        require(u.scheme.equals("https", true) && u.host != null && u.userInfo == null && u.query == null && u.fragment == null && (u.path.isNullOrEmpty() || u.path == "/")) { "Použijte HTTPS adresu serveru bez cesty a přihlašovacích údajů." }
        val port = if (u.port == -1) 2083 else u.port
        require(port in 1..65535) { "Neplatný port." }
        return URI("https", null, u.host, port, null, null, null).toASCIIString()
    }
    fun checkName(s: String): String { require(s.matches(Regex("[A-Za-z][A-Za-z0-9_]*"))) { "Neplatný název API modulu nebo funkce." }; return s }
    fun encode(s: String): String = URLEncoder.encode(s, "UTF-8")
    fun form(params: Map<String,String>) = params.entries.joinToString("&") { "${encode(it.key)}=${encode(it.value)}" }
}
