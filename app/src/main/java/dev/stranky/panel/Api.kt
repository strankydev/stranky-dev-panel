package dev.stranky.panel

import android.util.Base64
import org.json.JSONObject
import org.json.JSONArray
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import java.io.InputStream
import java.io.ByteArrayOutputStream
import java.util.UUID

class Api(private val p: Profile) {
    private fun connection(path: String): HttpsURLConnection = (URL(Endpoint.normalize(p.url)+path).openConnection() as HttpsURLConnection).apply {
        connectTimeout=15000; readTimeout=45000; instanceFollowRedirects=false; useCaches=false
        require(!p.user.contains(':') && p.user.none { it=='\n'||it=='\r' } && p.secret.none { it=='\n'||it=='\r' }) { "Neplatné přihlašovací údaje." }
        val auth = if(p.token) "cpanel ${p.user}:${p.secret}" else "Basic "+Base64.encodeToString("${p.user}:${p.secret}".toByteArray(Charsets.UTF_8),Base64.NO_WRAP)
        setRequestProperty("Authorization",auth); setRequestProperty("Accept","application/json"); setRequestProperty("Cache-Control","no-store")
    }
    private fun response(c: HttpsURLConnection, legacy: Boolean): Any? {
        val code=c.responseCode
        if(code !in 200..299) error(when(code){401,403->"Přístup zamítnut (HTTP $code). Ověřte token a oprávnění."; in 300..399->"Server požaduje přesměrování; zadejte jeho konečnou HTTPS adresu.";else->"Server vrátil HTTP $code."})
        val raw=c.inputStream.use { bounded(it,8*1024*1024) }.toString(Charsets.UTF_8)
        val root=try { JSONObject(raw) } catch(e:Exception) { error("Server nevrátil platný JSON.") }
        if(legacy){
            val r=root.optJSONObject("cpanelresult") ?: error("Neplatná odpověď API 2.")
            if(r.has("error") && !r.isNull("error")) error("API 2 operaci odmítlo.")
            if(r.optJSONObject("event")?.optInt("result",1)==0) error("API 2 operaci odmítlo.")
            val d=r.opt("data"); if(d is JSONArray) for(i in 0 until d.length()) { val row=d.optJSONObject(i); if(row?.optString("result")=="0") error("API 2 operaci odmítlo.") }
            return d
        }
        val r=root.optJSONObject("result") ?: root
        if(r.optInt("status",0)!=1) error("cPanel operaci odmítl. Zkontrolujte parametry, dostupnost funkce a oprávnění.")
        return r.opt("data").takeUnless { it==JSONObject.NULL }
    }
    // GET for read operations; POST for writes and secrets, never retry writes automatically.
    fun call(module:String, function:String, params:Map<String,String> = emptyMap(), write:Boolean=false, legacy:Boolean=false): Any? {
        Endpoint.checkName(module); Endpoint.checkName(function)
        val all=if(legacy) params + mapOf("cpanel_jsonapi_user" to p.user,"cpanel_jsonapi_apiversion" to "2","cpanel_jsonapi_module" to module,"cpanel_jsonapi_func" to function) else params
        val body=Endpoint.form(all); val path=if(legacy) "/json-api/cpanel" else "/execute/$module/$function"
        val c=connection(path+if(!write && body.isNotEmpty()) "?$body" else "")
        try { if(write){ c.requestMethod="POST"; c.doOutput=true; c.setRequestProperty("Content-Type","application/x-www-form-urlencoded; charset=UTF-8"); val bytes=body.toByteArray(Charsets.UTF_8); c.setFixedLengthStreamingMode(bytes.size); c.outputStream.use { it.write(bytes) } }; return response(c,legacy) } finally { c.disconnect() }
    }
    fun upload(dir:String,name:String,input:InputStream):Any? {
        require(name.isNotBlank() && name.none { it=='/' || it=='\\' || it=='\r'||it=='\n'||it=='"' }) { "Neplatný název souboru." }
        val boundary="panel-${UUID.randomUUID()}"; val c=connection("/execute/Fileman/upload_files")
        try { c.requestMethod="POST";c.doOutput=true;c.setChunkedStreamingMode(65536);c.setRequestProperty("Content-Type","multipart/form-data; boundary=$boundary")
            c.outputStream.use { out ->
                out.write("--$boundary\r\nContent-Disposition: form-data; name=\"dir\"\r\n\r\n$dir\r\n--$boundary\r\nContent-Disposition: form-data; name=\"file-1\"; filename=\"$name\"\r\nContent-Type: application/octet-stream\r\n\r\n".toByteArray(Charsets.UTF_8)); input.copyTo(out);out.write("\r\n--$boundary--\r\n".toByteArray())
            }; return response(c,false)
        } finally { c.disconnect() }
    }
    companion object { fun bounded(input:InputStream,limit:Int):ByteArray { val out=ByteArrayOutputStream(); val b=ByteArray(8192); while(true){ val n=input.read(b);if(n<0)break;require(out.size()+n<=limit){"Odpověď je příliš velká."};out.write(b,0,n) };return out.toByteArray() } }
}
