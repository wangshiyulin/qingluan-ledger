package com.qingluan.ledger

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlinx.coroutines.flow.takeWhile

val LocalRouteActive = staticCompositionLocalOf { true }

/** All routes share a stationary backdrop extending behind the system bars. */
@Composable
fun RouteSurface(active: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalRouteActive provides active,
        androidx.compose.foundation.LocalOverscrollFactory provides null,
    ) {
        Box(modifier.fillMaxSize().activePane(active).edgeBounce()) {
            content()
        }
    }
}

private val arrivalEase = CubicBezierEasing(.18f, .72f, .23f, 1f)
private const val ArrivalScale = .965f
private const val ArrivalMillis = 350

/** Empty destination is the parent. Its first entrance belongs to NavHost. */
@Composable
internal fun NestedPages(destination: String, content: @Composable () -> Unit) {
    var visited by remember { mutableStateOf(false) }
    val parent = destination.isEmpty()
    if (!parent) SideEffect { visited = true }
    val arrival =
        if (!parent || visited) Modifier.pageArrival(destination, back = parent) else Modifier
    Box(Modifier.fillMaxSize().then(arrival)) { content() }
}

/** Local panes use the same curve and distance as navigation destinations. */
@Composable
internal fun Modifier.pageArrival(key: Any?, back: Boolean = false): Modifier {
    if (!motionAllowed(LocalEffects.current)) return this
    val progress = remember(key) { Animatable(0f) }
    LaunchedEffect(progress) {
        progress.animateTo(1f, tween(ArrivalMillis, easing = arrivalEase))
    }
    return graphicsLayer {
        val remaining = 1f - progress.value
        alpha = progress.value
        scaleX = 1f - (if (back) .014f else 1f - ArrivalScale) * remaining
        scaleY = scaleX
    }
}

/** Removed panes neither remain accessible nor receive taps during overlapping transitions. */
internal fun Modifier.activePane(active: Boolean): Modifier =
    if (active) this
    else
        clearAndSetSemantics {}
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach {
                        it.consume()
                    }
                }
            }

/** A low contrast neutral canvas keeps the four tabs visually stable. */
@Composable
internal fun Modifier.ledgerBackdrop(route: String = ""): Modifier {
    val base = MaterialTheme.colorScheme.background
    val dark = base.luminance() < .5f
    val index = mainRoutes.indexOf(route)
    if (index < 0) return background(if (dark) Color.Black else base)
    val paper = if (dark) Color(0xff101113) else Color(0xfffaf9f7)
    val wash = tabAccent(index, dark)
    return background(paper).drawWithContent {
        drawRect(
            Brush.radialGradient(
                listOf(wash.copy(if (dark) .103f else .075f), Color.Transparent),
                center =
                    androidx.compose.ui.geometry.Offset(size.width * .83f, -size.height * .06f),
                radius = minOf(size.width * 1.25f, size.height * .62f),
            )
        )
        drawContent()
    }
}

internal fun routeArrival(enabled: Boolean, back: Boolean, tab: Boolean): EnterTransition {
    if (!enabled) return EnterTransition.None
    val duration = if (tab) 290 else ArrivalMillis
    val start =
        when {
            tab -> .99f
            back -> 1.014f
            else -> ArrivalScale
        }
    return fadeIn(tween(duration - 75, delayMillis = 75, easing = FastOutSlowInEasing)) +
        scaleIn(
            tween(duration, easing = arrivalEase),
            initialScale = start,
            transformOrigin = TransformOrigin.Center,
        )
}

internal fun routeDeparture(enabled: Boolean, back: Boolean): ExitTransition {
    if (!enabled) return ExitTransition.None
    return fadeOut(tween(145, easing = FastOutLinearInEasing)) +
        scaleOut(tween(180, easing = FastOutSlowInEasing), targetScale = if (back) .973f else .991f)
}

// A temporarily shorter first layout must not overwrite the back stack's scroll target.
private class PagePosition(val target: Int = 0, val bottom: Boolean = false) {
    val scroll = ScrollState(target)
}

private val positionSaver =
    listSaver<PagePosition, Any>(
        save = { with(it.scroll) { listOf(value, value > 0 && value == maxValue) } },
        restore = { PagePosition(it[0] as Int, it[1] as Boolean) },
    )

@Composable
internal fun rememberPageScrollState(): ScrollState {
    val position = rememberSaveable(saver = positionSaver) { PagePosition() }
    val scroll = position.scroll
    if (position.target > 0)
        LaunchedEffect(position) {
            var expected = position.target
            snapshotFlow { Triple(scroll.maxValue, scroll.value, scroll.isScrollInProgress) }
                .takeWhile { (max, value, moving) ->
                    if (max == Int.MAX_VALUE) return@takeWhile true
                    if (moving || value != minOf(expected, max)) return@takeWhile false
                    expected = if (position.bottom) max else minOf(max, position.target)
                    if (value != expected) scroll.scrollTo(expected)
                    position.bottom || max < position.target
                }
                .collect {}
        }
    return scroll
}
