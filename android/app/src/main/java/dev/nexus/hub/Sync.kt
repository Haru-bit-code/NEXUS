package dev.nexus.hub

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

object Keys {
    @Synchronized private fun key(alias: String, algorithm: String): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias,null) as? SecretKey)?.let { return it }
        val aes = algorithm == "AES"
        val spec = KeyGenParameterSpec.Builder(alias, if(aes) KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT else KeyProperties.PURPOSE_SIGN)
        if(aes) spec.setBlockModes("GCM").setEncryptionPaddings("NoPadding") else spec.setDigests("SHA-256")
        return KeyGenerator.getInstance(algorithm,"AndroidKeyStore").apply { init(spec.build()) }.generateKey()
    }
    fun hmac() = key("nexus-local-group","HmacSHA256")
    fun wrapping() = key("nexus-pair-storage","AES")
}
private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes,Base64.NO_WRAP)
private fun decode(s: String) = Base64.decode(s,Base64.NO_WRAP)

object Sync {
    private fun cipher() = Cipher.getInstance("AES/GCM/NoPadding")
    fun pair(context: Context, code: String) {
        val data = JSONObject(code)
        require(data.getInt("v") == 1 && data.getString("token").matches(Regex("[0-9a-f]{64}")) && decode(data.getString("key")).size == 32)
        val url = URL(data.getString("url"))
        require(url.userInfo == null && url.query == null && url.ref == null && url.path == "/api/pair")
        require(url.protocol == "https" || (url.protocol == "http" && url.host in setOf("localhost","127.0.0.1")))
        val c = cipher().apply { init(Cipher.ENCRYPT_MODE, Keys.wrapping()) }
        context.prefs().edit().putString("pair",encode(c.iv)+"."+encode(c.doFinal(code.toByteArray()))).apply()
    }
    @Synchronized fun publish(context: Context, counts: Map<String,Int>): String {
        val stored = context.prefs().getString("pair",null) ?: return "Local review complete"
        val parts = stored.split(".")
        val unwrap = cipher().apply { init(Cipher.DECRYPT_MODE, Keys.wrapping(),GCMParameterSpec(128,decode(parts[0]))) }
        val data = JSONObject(String(unwrap.doFinal(decode(parts[1]))))
        val encrypt = cipher().apply { init(Cipher.ENCRYPT_MODE,SecretKeySpec(decode(data.getString("key")),"AES")) }
        val allowed = listOf("security","jobs","work","finance","ai-tech","other")
        val categories = JSONObject().apply { allowed.forEach { put(it,counts[it] ?: 0) } }
        val plain = JSONObject().put("v",1).put("categories",categories)
        val box = JSONObject().put("v",1).put("iv",encode(encrypt.iv)).put("box",encode(encrypt.doFinal(plain.toString().toByteArray())))
        val connection = URL(data.getString("url")).openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.requestMethod = "PUT"; connection.connectTimeout = 5000; connection.readTimeout = 5000
            connection.setRequestProperty("Authorization","Bearer "+data.getString("token"))
            connection.setRequestProperty("Content-Type","application/json")
            connection.doOutput = true
            connection.outputStream.use { it.write(box.toString().toByteArray()) }
            if (connection.responseCode == 404) {
                forget(context)
                return "Pairing expired or revoked"
            }
            check(connection.responseCode in 200..299)
        } finally { connection.disconnect() }
        return "Encrypted category counts synced"
    }
    @Synchronized fun forget(context: Context) { context.prefs().edit().remove("pair").apply() }
}
