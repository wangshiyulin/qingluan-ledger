package com.qingluan.ledger

import android.app.*
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val pendingQuickEntry = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    private var launchReady by mutableStateOf(false)
    private var launchMotion by mutableStateOf(true)
    private var launchAnimation: android.animation.Animator? = null
    private var pendingSplashExit: (() -> Unit)? = null
    private var pendingSplashRemove: (() -> Unit)? = null
    private var appliedShortcutState: Boolean? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingQuickEntry.value = paymentRequest(intent)
        enableEdgeToEdge()
        splashScreen.setOnExitAnimationListener { splash ->
            pendingSplashRemove = { runCatching { splash.remove() } }
            val exit: () -> Unit = {
                launchAnimation =
                    animateStartupExit(splash, launchMotion) {
                        runCatching { splash.remove() }
                        launchAnimation = null
                        pendingSplashRemove = null
                    }
            }
            if (launchReady) exit() else pendingSplashExit = exit
        }
        setContent {
            val screen: @Composable () -> Unit = {
                SecurityGate(
                    onReady = { prefs ->
                        val shortcutEnabled = prefs[DesktopEntry.enabledKey] ?: false
                        if (
                            appliedShortcutState == null &&
                                shortcutEnabled &&
                                intent.action != PAYMENT_ACTION
                        )
                            pendingQuickEntry.value = DesktopEntry.parse(intent)
                        if (appliedShortcutState == null)
                            widgetRequest(intent)?.let { pendingQuickEntry.value = it }
                        if (appliedShortcutState == null && intent.action == REMINDER_ACTION)
                            pendingQuickEntry.value = "REMINDERS"
                        if (
                            !shortcutEnabled &&
                                widgetRequest(intent) == null &&
                                pendingQuickEntry.value != "REMINDERS" &&
                                pendingQuickEntry.value?.startsWith("PAY:") != true
                        )
                            pendingQuickEntry.value = null
                        if (appliedShortcutState != shortcutEnabled) {
                            appliedShortcutState = shortcutEnabled
                            runCatching {
                                DesktopEntry.configure(this@MainActivity, shortcutEnabled)
                            }
                        }
                        launchMotion = true
                        launchReady = true
                        pendingSplashExit?.let { exit ->
                            pendingSplashExit = null
                            exit()
                        }
                    }
                ) {
                    val quickType by pendingQuickEntry.collectAsStateWithLifecycle()
                    LedgerApp(
                        quickType = quickType,
                        consumeQuickEntry = {
                            pendingQuickEntry.value = null
                            intent.removeExtra("ticket")
                            intent.action = android.content.Intent.ACTION_MAIN
                        },
                    )
                }
            }
            screen()
        }
    }

    private fun paymentRequest(intent: android.content.Intent): String? =
        if (intent.action == PAYMENT_ACTION)
            intent.getStringExtra("ticket")?.takeIf { it.length <= 160 }?.let { "PAY:" + it }
        else null

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        lifecycleScope.launch {
            val enabled = preferences.data.first()[DesktopEntry.enabledKey] ?: false
            pendingQuickEntry.value =
                if (intent.action == PAYMENT_ACTION) paymentRequest(intent)
                else if (intent.action == REMINDER_ACTION) "REMINDERS"
                else widgetRequest(intent) ?: if (enabled) DesktopEntry.parse(intent) else null
        }
    }

    override fun onDestroy() {
        try {
            pendingSplashExit = null
            runCatching { launchAnimation?.cancel() }
            runCatching { pendingSplashRemove?.invoke() }
        } finally {
            launchAnimation = null
            pendingSplashRemove = null
            super.onDestroy()
        }
    }
}
