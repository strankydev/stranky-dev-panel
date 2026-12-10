package dev.stranky.panel

import java.net.URL
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject

/** Kontrola nové verze při spuštění. Zdroj: GitHub Releases, žádné sledování. */
object UpdateCheck {
    const val RELEASES_URL = "https://api.github.com/repos/strankydev/stranky-dev-panel/releases/latest"
    const val RELEASES_PAGE = "https://github.com/strankydev/stranky-dev-panel/releases"

    data class Release(val version: String, val tag: String, val url: String, val notes: String)

    /** Porovná dvě verze "1.0.4.0" po číselných částech. Vrací >0, když je [a] novější než [b]. */
    fun compareVersions(a: String, b: String): Int {
        val pa = a.trim().removePrefix("v").split(".", "-", "_").map { it.toIntOrNull() ?: 0 }
        val pb = b.trim().removePrefix("v").split(".", "-", "_").map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val d = (pa.getOrElse(i) { 0 }) - (pb.getOrElse(i) { 0 })
            if (d != 0) return d
        }
        return 0
    }

    fun isNewer(latest: String, current: String): Boolean = compareVersions(latest, current) > 0

    fun parseRelease(json: String): Release? {
        val root = JSONObject(json)
        val tag = root.optString("tag_name", "").trim()
        if (tag.isBlank()) return null
        return Release(
            version = tag.removePrefix("v"),
            tag = tag,
            url = root.optString("html_url", RELEASES_PAGE).ifBlank { RELEASES_PAGE },
            notes = root.optString("body", "").trim()
        )
    }

    /** Načte nejnovější release. Vrací null, když není síť, není žádný release, nebo odpověď nejde přečíst. */
    fun latest(): Release? {
        val c = URL(RELEASES_URL).openConnection() as HttpsURLConnection
        c.connectTimeout = 10000
        c.readTimeout = 10000
        c.instanceFollowRedirects = false
        c.setRequestProperty("Accept", "application/vnd.github+json")
        c.setRequestProperty("User-Agent", "STRANKY-DEV-PANEL")
        try {
            if (c.responseCode != 200) return null
            val body = c.inputStream.use { Api.bounded(it, 256 * 1024) }.toString(Charsets.UTF_8)
            return parseRelease(body)
        } finally {
            c.disconnect()
        }
    }
}
