package com.qingluan.ledger

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

@Composable
internal fun TopNotice(host: SnackbarHostState) {
    val motion = motionAllowed(LocalEffects.current)
    val current = host.currentSnackbarData
    var last by remember { mutableStateOf<SnackbarData?>(null) }
    SideEffect { if (current != null) last = current }
    val visibility = remember { MutableTransitionState(false) }
    visibility.targetState = current != null
    if (visibility.isIdle && !visibility.currentState && current == null) {
        SideEffect { last = null }
        return
    }
    val item = current ?: last ?: return
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp, vertical = 6.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        androidx.compose.animation.AnimatedVisibility(
            visibleState = visibility,
            enter =
                if (motion)
                    slideInVertically(tween(235, easing = LinearOutSlowInEasing)) { -it } +
                        fadeIn(tween(145)) +
                        scaleIn(initialScale = .91f)
                else EnterTransition.None,
            exit =
                if (motion) slideOutVertically(tween(175)) { -it } + fadeOut(tween(150))
                else ExitTransition.None,
        ) {
            Surface(
                Modifier.widthIn(max = 440.dp).semantics {
                    liveRegion = LiveRegionMode.Polite
                    dismiss {
                        item.dismiss()
                        true
                    }
                },
                shape = RoundedCornerShape(26.dp),
                color = colors.inverseSurface,
                contentColor = colors.inverseOnSurface,
                shadowElevation = 6.dp,
            ) {
                Row(
                    Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        item.visuals.message,
                        Modifier.weight(1f, fill = false).padding(vertical = 10.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 4,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                    item.visuals.actionLabel?.let { label ->
                        TextButton({ item.performAction() }) {
                            Text(label, color = colors.inversePrimary)
                        }
                    }
                }
            }
        }
    }
}
