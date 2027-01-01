package com.qingluan.ledger

import android.content.Context
import android.security.keystore.*
import android.util.Base64
import java.security.KeyStore
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.*

internal class AiVault(context: Context) {
    private val prefs by lazy {
        context.getSharedPreferences("ai-api-profiles", Context.MODE_PRIVATE)
    }
    private val alias = "qingluan.ai.credentials"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return store.getKey(alias, null) as? SecretKey
            ?: KeyGenerator.getInstance("AES", "AndroidKeyStore").run {
                init(
                    KeyGenParameterSpec.Builder(
                            alias,
                            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                        )
                        .setBlockModes("GCM")
                        .setEncryptionPaddings("NoPadding")
                        .build()
                )
                generateKey()
            }
    }

    suspend fun load(id: String? = null): AiProfile? =
        withContext(Dispatchers.IO) {
            val name = id ?: prefs.getString("active", null) ?: return@withContext null
            val encoded = prefs.getString(name, null) ?: return@withContext null
            val bytes = Base64.decode(encoded, Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, 12))
            cipher.updateAAD(name.toByteArray())
            AiProfile.read(cipher.doFinal(bytes, 12, bytes.size - 12).decodeToString()).also {
                require(it.provider == name)
            }
        }

    suspend fun save(profile: AiProfile) =
        withContext(Dispatchers.IO) {
            profile.validate()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key())
            cipher.updateAAD(profile.provider.toByteArray())
            val encrypted = cipher.iv + cipher.doFinal(profile.encode().toByteArray())
            check(
                prefs
                    .edit()
                    .putString("active", profile.provider)
                    .putString(profile.provider, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                    .commit()
            )
        }

    suspend fun clear() =
        withContext(Dispatchers.IO) {
            check(prefs.edit().clear().commit())
            KeyStore.getInstance("AndroidKeyStore").apply {
                load(null)
                deleteEntry(alias)
            }
        }
}
