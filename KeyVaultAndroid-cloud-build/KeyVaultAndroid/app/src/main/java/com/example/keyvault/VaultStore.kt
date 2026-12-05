package com.example.keyvault

import android.content.Context
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import java.util.UUID

data class Credential(val id: String, val site: String, val username: String, val password: String, val notes: String)

object VaultStore {
    private const val FILE = "vault.bin"
    private const val ITERATIONS = 310_000
    @Volatile var sessionKey: SecretKey? = null
        private set
    private val random = SecureRandom()
    private fun file(c: Context) = File(c.filesDir, FILE)
    fun exists(c: Context) = file(c).exists()

    private fun derive(master: CharArray, salt: ByteArray): SecretKey {
        val spec = PBEKeySpec(master, salt, ITERATIONS, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(bytes, "AES")
    }
    private fun encrypt(data: ByteArray, key: SecretKey, iv: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        return cipher.doFinal(data)
    }
    private fun decrypt(data: ByteArray, key: SecretKey, iv: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return cipher.doFinal(data)
    }
    fun create(c: Context, master: CharArray) {
        require(master.size >= 12) { "主密码至少需要12位" }
        val salt = ByteArray(16).also(random::nextBytes)
        val key = derive(master, salt)
        val iv = ByteArray(12).also(random::nextBytes)
        val cipherText = encrypt("[]".toByteArray(Charsets.UTF_8), key, iv)
        val envelope = JSONObject().put("v", 1).put("salt", b64(salt)).put("iv", b64(iv)).put("data", b64(cipherText))
        file(c).writeText(envelope.toString())
        sessionKey = key
    }
    fun unlock(c: Context, master: CharArray): List<Credential> {
        val env = JSONObject(file(c).readText())
        val key = derive(master, unb64(env.getString("salt")))
        val plain = decrypt(unb64(env.getString("data")), key, unb64(env.getString("iv")))
        sessionKey = key
        return parse(JSONArray(String(plain, Charsets.UTF_8)))
    }
    fun save(c: Context, items: List<Credential>) {
        val key = sessionKey ?: error("保险箱尚未解锁")
        val iv = ByteArray(12).also(random::nextBytes)
        val arr = JSONArray()
        items.forEach { arr.put(JSONObject().put("id",it.id).put("site",it.site).put("username",it.username).put("password",it.password).put("notes",it.notes)) }
        val env = JSONObject(file(c).readText()).put("iv",b64(iv)).put("data",b64(encrypt(arr.toString().toByteArray(Charsets.UTF_8),key,iv)))
        file(c).writeText(env.toString())
    }
    fun readUnlocked(c: Context): List<Credential> {
        val key = sessionKey ?: return emptyList()
        val env = JSONObject(file(c).readText())
        val plain = decrypt(unb64(env.getString("data")), key, unb64(env.getString("iv")))
        return parse(JSONArray(String(plain, Charsets.UTF_8)))
    }
    fun lock() { sessionKey = null }
    private fun parse(a: JSONArray): List<Credential> = (0 until a.length()).map { val o=a.getJSONObject(it); Credential(o.getString("id"),o.getString("site"),o.optString("username"),o.getString("password"),o.optString("notes")) }
    private fun b64(b: ByteArray)=Base64.encodeToString(b,Base64.NO_WRAP)
    private fun unb64(s: String)=Base64.decode(s,Base64.NO_WRAP)
    fun newCredential(site:String,user:String,pass:String,note:String)=Credential(UUID.randomUUID().toString(),site,user,pass,note)
}
