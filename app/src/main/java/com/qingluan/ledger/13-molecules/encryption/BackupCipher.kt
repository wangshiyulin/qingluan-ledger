package com.qingluan.ledger

import android.util.Base64
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import org.json.JSONObject

object BackupCipher {
    private const val ITERATIONS = 210000

    private fun key(password: CharArray, salt: ByteArray): SecretKeySpec {
        require(password.size in 8..128) { "密码需8–128位" }
        val spec = PBEKeySpec(password, salt, ITERATIONS, 256)
        return try {
            SecretKeySpec(
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded,
                "AES",
            )
        } finally {
            spec.clearPassword()
        }
    }

    // Chunk boundaries and the terminal count are authenticated, including the last short block.
    private const val CHUNK = 256 * 1024

    private fun chunkCipher(
        mode: Int,
        secret: SecretKeySpec,
        prefix: ByteArray,
        index: Int,
        count: Int,
    ): Cipher {
        val nonce = java.nio.ByteBuffer.allocate(12).put(prefix).putInt(index).array()
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, secret, GCMParameterSpec(128, nonce))
            updateAAD("qingluan-v2:$index:$count".toByteArray())
        }
    }

    private fun encryptChunks(raw: String, password: CharArray): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val prefix = ByteArray(8).also { SecureRandom().nextBytes(it) }
        val secret = key(password, salt)
        val bytes = raw.toByteArray(Charsets.UTF_8)
        require(bytes.size <= backupByteLimit)
        val count = (bytes.size + CHUNK - 1) / CHUNK
        val blocks = org.json.JSONArray()
        repeat(count) { i ->
            val start = i * CHUNK
            val data =
                chunkCipher(Cipher.ENCRYPT_MODE, secret, prefix, i, count)
                    .doFinal(bytes, start, minOf(CHUNK, bytes.size - start))
            blocks.put(Base64.encodeToString(data, Base64.NO_WRAP))
        }
        return JSONObject()
            .put("encrypted", "qingluan-v2")
            .put("iterations", ITERATIONS)
            .put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .put("prefix", Base64.encodeToString(prefix, Base64.NO_WRAP))
            .put("blocks", blocks)
            .toString()
            .also { require(it.length <= backupByteLimit) { "加密备份超出容量限制" } }
    }

    private fun decryptChunks(j: JSONObject, password: CharArray): String {
        val salt = Base64.decode(j.getString("salt"), Base64.NO_WRAP)
        val prefix = Base64.decode(j.getString("prefix"), Base64.NO_WRAP)
        val blocks = j.getJSONArray("blocks")
        require(
            salt.size == 16 &&
                prefix.size == 8 &&
                j.getInt("iterations") == ITERATIONS &&
                blocks.length() in 1..backupByteLimit / CHUNK
        )
        val secret = key(password, salt)
        val out = java.io.ByteArrayOutputStream()
        repeat(blocks.length()) { i ->
            val str = blocks.getString(i)
            require(str.length < CHUNK * 2)
            val clear =
                chunkCipher(Cipher.DECRYPT_MODE, secret, prefix, i, blocks.length())
                    .doFinal(Base64.decode(str, Base64.NO_WRAP))
            require(clear.size in 1..CHUNK && (i == blocks.length() - 1 || clear.size == CHUNK))
            out.write(clear)
        }
        return out.toString("UTF-8")
    }

    fun encrypt(raw: String, password: CharArray): String {
        if (raw.length > CHUNK) return encryptChunks(raw, password)
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
        cipher.updateAAD("qingluan-backup-v1".toByteArray())
        fun b64(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)
        return JSONObject()
            .put("encrypted", "qingluan-v1")
            .put("iterations", ITERATIONS)
            .put("salt", b64(salt))
            .put("iv", b64(iv))
            .put("data", b64(cipher.doFinal(raw.toByteArray(Charsets.UTF_8))))
            .toString()
            .also {
                require(it.toByteArray(Charsets.UTF_8).size <= backupByteLimit) {
                    "加密备份超过64MB，请缩小范围"
                }
            }
    }

    fun decrypt(raw: String, password: CharArray): String {
        require(raw.toByteArray(Charsets.UTF_8).size <= backupByteLimit) { "文件超过64MB" }
        val j = JSONObject(raw)
        if (j.optString("encrypted") == "qingluan-v2")
            return try {
                decryptChunks(j, password)
            } catch (e: Exception) {
                throw IllegalArgumentException("密码错误或文件已损坏", e)
            }
        require(j.getString("encrypted") == "qingluan-v1" && j.getInt("iterations") == ITERATIONS) {
            "加密格式无效"
        }
        val salt = Base64.decode(j.getString("salt"), Base64.NO_WRAP)
        val iv = Base64.decode(j.getString("iv"), Base64.NO_WRAP)
        require(salt.size == 16 && iv.size == 12) { "加密参数无效" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
        cipher.updateAAD("qingluan-backup-v1".toByteArray())
        return try {
            String(
                cipher.doFinal(Base64.decode(j.getString("data"), Base64.NO_WRAP)),
                Charsets.UTF_8,
            )
        } catch (e: javax.crypto.AEADBadTagException) {
            throw IllegalArgumentException("密码错误或文件已损坏", e)
        }
    }
}
