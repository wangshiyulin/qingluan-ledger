package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*

/** Keep the menu centred on its own field. Fall back above only near the bottom. */
internal class MenuPosition(private val gap: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = anchorBounds.center.x - popupContentSize.width / 2
        val below = anchorBounds.bottom + gap
        val above = anchorBounds.top - gap - popupContentSize.height
        val bottom = windowSize.height - popupContentSize.height
        val y =
            if (
                below <= bottom ||
                    (above < 0 && windowSize.height - anchorBounds.bottom >= anchorBounds.top)
            )
                below
            else above
        return IntOffset(
            x.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)),
            y.coerceIn(0, bottom.coerceAtLeast(0)),
        )
    }
}

@Composable
internal fun AnchoredMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier,
    shape: Shape,
    containerColor: Color,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!expanded) return
    val gap = with(LocalDensity.current) { 4.dp.roundToPx() }
    Popup(
        popupPositionProvider = remember(gap) { MenuPosition(gap) },
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true),
    ) {
        val progress = remember { androidx.compose.animation.core.Animatable(0f) }
        val enabled = motionAllowed(LocalEffects.current)
        LaunchedEffect(enabled) {
            if (enabled)
                progress.animateTo(1f, androidx.compose.animation.core.tween(UiMotion.ShortMillis))
            else progress.snapTo(1f)
        }
        Surface(
            modifier =
                Modifier.graphicsLayer {
                    alpha = progress.value
                    scaleX = .98f + .02f * progress.value
                    scaleY = .94f + .06f * progress.value
                    transformOrigin = TransformOrigin(.5f, 0f)
                },
            shape = shape,
            color = containerColor,
            shadowElevation = 6.dp,
        ) {
            Column(
                modifier
                    .width(IntrinsicSize.Max)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                content = content,
            )
        }
    }
}
