package com.qingluan.ledger

import androidx.compose.ui.test.*
import org.junit.*

class AppTest : LedgerScenarios() {
    // The platform picker is external. Only the host suite intercepts its intent.
    override fun verifyReceiptPicker() {
        compose.onNodeWithContentDescription("选择票据").assertIsEnabled()
    }

    @Test
    fun nativeSplashReleasesOverlayOnceEvenOnCancel() {
        compose.runOnUiThread {
            val view = android.view.View(compose.activity)
            var removals = 0
            val animation = animateStartupExit(view, true) { removals++ }
            animation?.cancel()
            Assert.assertEquals(1, removals)
            Assert.assertNull(animateStartupExit(view, false) { removals++ })
            Assert.assertEquals(2, removals)
        }
    }
}
