package com.qingluan.ledger

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier

/** Animate only the fixed category viewport; the sheet header and keypad never slide. */
@Composable
internal fun EntryCategoryTransition(
    type: String,
    modifier: Modifier = Modifier,
    content: @Composable (String) -> Unit,
) {
    if (!motionAllowed(LocalEffects.current)) {
        Box(modifier) { content(type) }
        return
    }
    AnimatedContent(
        targetState = type,
        modifier = modifier,
        label = "entry-category-transition",
        transitionSpec = {
            val direction = if (targetState == "INCOME") 1 else -1
            (fadeIn(tween(180, delayMillis = 30)) +
                slideInHorizontally(tween(UiMotion.PageMillis, easing = FastOutSlowInEasing)) {
                    it / 18 * direction
                }) togetherWith
                (fadeOut(tween(100)) +
                    slideOutHorizontally(tween(160, easing = FastOutSlowInEasing)) {
                        -it / 24 * direction
                    })
        },
    ) { paneType ->
        Box(Modifier.fillMaxWidth().activePane(paneType == type)) { content(paneType) }
    }
}
