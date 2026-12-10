package dev.stranky.panel

import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection

object ServiceStatus {
    const val URL_TEXT="https://stranky.dev/stat.txt"
    fun parse(raw:String):JSONObject {
        val doc=JSONObject(raw.removePrefix("\uFEFF"))
        require(doc.optInt("schema_version",0)==1){"Nepodporovaný formát stavu služeb."}
        val items=doc.getJSONArray("services"); require(items.length() in 1..100){"Neplatný seznam služeb."}
        for(i in 0 until items.length()){
            val row=items.getJSONObject(i);require(row.optString("name").isNotBlank()){ "Služba nemá název." }
        }
        return doc
    }
    fun fetch():JSONObject {
        val c=URL(URL_TEXT).openConnection() as HttpsURLConnection
        try {
            c.connectTimeout=10000;c.readTimeout=10000;c.instanceFollowRedirects=false;c.useCaches=false
            c.setRequestProperty("Cache-Control","no-cache, no-store");c.setRequestProperty("Accept","application/json, text/plain")
            check(c.responseCode==200){"Zdroj stavu služeb je nedostupný (HTTP ${c.responseCode})."}
            return parse(c.inputStream.use{Api.bounded(it,256*1024)}.toString(Charsets.UTF_8))
        }finally{c.disconnect()}
    }
}
