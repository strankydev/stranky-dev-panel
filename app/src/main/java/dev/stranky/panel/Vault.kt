package dev.stranky.panel

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import java.util.UUID

// No plaintext credentials on disk. A single authenticated encrypted blob contains profiles.
data class Profile(val id: String = UUID.randomUUID().toString(), val name: String, val url: String, val user: String, val secret: String, val token: Boolean) {
    fun json() = JSONObject().put("id",id).put("name",name).put("url",url).put("user",user).put("secret",secret).put("token",token)
    companion object { fun from(j: JSONObject) = Profile(j.getString("id"),j.getString("name"),j.getString("url"),j.getString("user"),j.getString("secret"),j.getBoolean("token")) }
}
class Vault(context: Context) {
    private val prefs = context.getSharedPreferences("encrypted_profiles",Context.MODE_PRIVATE)
    private val alias = "stranky.panel.v1"
    @Synchronized private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(alias,null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        }.generateKey()
    }
    private fun encrypt(value: JSONObject): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE,key()) }
        return Base64.encodeToString(c.iv + c.doFinal(value.toString().toByteArray(Charsets.UTF_8)),Base64.NO_WRAP)
    }
    private fun decrypt(raw: String): JSONObject {
        val b = Base64.decode(raw,Base64.NO_WRAP)
        require(b.size >= 28)
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,b.copyOfRange(0,12))) }
        return JSONObject(String(c.doFinal(b.copyOfRange(12,b.size)),Charsets.UTF_8))
    }
    // Store only dashboard snapshots, never generic API results or file contents.
    fun saveCache(id: String, data: Map<String,Any?>) {
        val snapshot = JSONObject().put("timestamp",System.currentTimeMillis())
        data.filterKeys { it in setOf("account","stats","domains","email","resources") }.forEach { (k,v) -> snapshot.put(k,v ?: JSONObject.NULL) }
        if(snapshot.toString().length <= 2_000_000) prefs.edit().putString("cache_$id",encrypt(snapshot)).apply()
    }
    fun loadCache(id: String): JSONObject? = prefs.getString("cache_$id",null)?.let { decrypt(it) }
    fun clearCache(id: String) { prefs.edit().remove("cache_$id").apply() }
    fun save(items: List<Profile>, active: String) {
        val j = JSONObject().put("active",active).put("profiles",JSONArray().apply { items.forEach { put(it.json()) } })
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE,key()) }
        val bytes = c.doFinal(j.toString().toByteArray(Charsets.UTF_8))
        check(prefs.edit().putString("blob",Base64.encodeToString(c.iv + bytes,Base64.NO_WRAP)).commit()) { "Uložení profilu selhalo." }
    }
    fun load(): Pair<List<Profile>,String> {
        val raw = prefs.getString("blob",null) ?: return emptyList<Profile>() to ""
        val b = Base64.decode(raw,Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,b.copyOfRange(0,12))) }
        val j = JSONObject(String(c.doFinal(b.copyOfRange(12,b.size)),Charsets.UTF_8)); val a=j.getJSONArray("profiles")
        return (0 until a.length()).map { Profile.from(a.getJSONObject(it)) } to j.getString("active")
    }
}
