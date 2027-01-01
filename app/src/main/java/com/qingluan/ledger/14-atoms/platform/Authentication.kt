package com.qingluan.ledger

import android.app.Activity
import android.app.KeyguardManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.*
import kotlinx.coroutines.launch

@Composable
fun rememberAuthenticate(credentialOnly: Boolean = false, result: (Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val callback by rememberUpdatedState(result)
    val fallback =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            callback(it.resultCode == Activity.RESULT_OK)
        }
    var signal by remember { mutableStateOf<android.os.CancellationSignal?>(null) }
    DisposableEffect(Unit) { onDispose { signal?.cancel() } }
    fun credential() {
        try {
            val keyguard = context.getSystemService(KeyguardManager::class.java)
            @Suppress("DEPRECATION")
            val intent = keyguard?.createConfirmDeviceCredentialIntent("青鸾记账", "验证后继续")
            if (intent != null) fallback.launch(intent) else callback(false)
        } catch (_: Exception) {
            callback(false)
        }
    }
    return {
        val manager = context.getSystemService(KeyguardManager::class.java)
        if (manager?.isDeviceSecure != true) callback(false)
        else {
            signal?.cancel()
            val current = android.os.CancellationSignal()
            signal = current
            try {
                val prompt =
                    android.hardware.biometrics.BiometricPrompt.Builder(context)
                        .setTitle("验证青鸾记账身份")
                        .setAllowedAuthenticators(
                            if (credentialOnly)
                                android.hardware.biometrics.BiometricManager.Authenticators
                                    .DEVICE_CREDENTIAL
                            else
                                android.hardware.biometrics.BiometricManager.Authenticators
                                    .BIOMETRIC_STRONG or
                                    android.hardware.biometrics.BiometricManager.Authenticators
                                        .DEVICE_CREDENTIAL
                        )
                        .build()
                prompt.authenticate(
                    current,
                    context.mainExecutor,
                    object : android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(
                            result: android.hardware.biometrics.BiometricPrompt.AuthenticationResult
                        ) {
                            callback(true)
                        }

                        override fun onAuthenticationError(code: Int, message: CharSequence) {
                            if (code in setOf(1, 11, 12, 15)) credential() else callback(false)
                        }
                    },
                )
            } catch (_: Exception) {
                credential()
            }
        }
    }
}
