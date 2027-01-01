package com.qingluan.ledger

import androidx.compose.runtime.*
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

data class UiEffects(val motion: Boolean = true, val haptics: Boolean = true)

val LocalEffects = staticCompositionLocalOf { UiEffects() }
val LocalCurrency = staticCompositionLocalOf { "CNY" }

// Let the most specific control choose its feedback scene, including an explicit opt-out.
internal class FeedbackEvents {
    var sequence = 0L
}

internal val LocalFeedbackEvents = staticCompositionLocalOf { FeedbackEvents() }

@Composable
internal fun feedbackClick(action: () -> Unit): () -> Unit {
    val events = LocalFeedbackEvents.current
    val pulse = rememberAppFeedback()
    return remember(events, pulse, action) {
        {
            val before = events.sequence
            action()
            if (before == events.sequence) pulse()
        }
    }
}

@Composable
fun rememberAppFeedback(scene: String = "actions"): () -> Unit {
    val e = LocalExperience.current
    val sceneEnabled =
        when (scene) {
            "navigation" -> e.feedbackNavigation
            "input" -> e.feedbackInput
            else -> e.feedbackActions
        }
    val enabled = LocalEffects.current.haptics && sceneEnabled
    val haptic = LocalHapticFeedback.current
    val events = LocalFeedbackEvents.current
    return remember(events, enabled, haptic, e.hapticStrength) {
        {
            events.sequence++
            if (enabled)
                haptic.performHapticFeedback(
                    if (e.hapticStrength == "firm") HapticFeedbackType.LongPress
                    else HapticFeedbackType.TextHandleMove
                )
        }
    }
}

fun currencyPrefix(code: String) = if (code == "CNY") "¥" else currencyLabel(code)
