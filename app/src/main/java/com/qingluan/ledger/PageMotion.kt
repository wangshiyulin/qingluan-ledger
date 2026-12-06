package com.qingluan.ledger

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.navigation.NavBackStackEntry

val LocalRouteActive = staticCompositionLocalOf { true }
private val mainTabs = listOf("明细", "洞察", "我的")

private fun AnimatedContentTransitionScope<NavBackStackEntry>.tabChange() =
    initialState.destination.route in mainTabs && targetState.destination.route in mainTabs

fun AnimatedContentTransitionScope<NavBackStackEntry>.pageEnter(
    enabled: Boolean,
    pop: Boolean = false,
): EnterTransition {
    if (!enabled || initialState.destination.route == targetState.destination.route)
        return EnterTransition.None
    val tab = tabChange()
    val direction =
        if (
            tab &&
                mainTabs.indexOf(targetState.destination.route.orEmpty()) <
                    mainTabs.indexOf(initialState.destination.route.orEmpty())
        )
            -1
        else 1
    val offset = if (tab) 20 else 8
    return slideInHorizontally(tween(UiMotion.PageMillis, easing = FastOutSlowInEasing)) {
        it / offset * if (tab) direction else if (pop) -1 else 1
    } + fadeIn(tween(180))
}

fun AnimatedContentTransitionScope<NavBackStackEntry>.pageExit(
    enabled: Boolean,
    pop: Boolean = false,
): ExitTransition {
    if (!enabled || initialState.destination.route == targetState.destination.route)
        return ExitTransition.None
    val tab = tabChange()
    val direction =
        if (
            tab &&
                mainTabs.indexOf(targetState.destination.route.orEmpty()) <
                    mainTabs.indexOf(initialState.destination.route.orEmpty())
        )
            -1
        else 1
    val offset = if (tab) 24 else 12
    return slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) {
        it / offset * if (tab) -direction else if (pop) 1 else -1
    } + fadeOut(tween(120))
}

/** Keep outgoing panes opaque and inert while new pages can already receive input. */
@Composable
fun RouteSurface(active: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalRouteActive provides active) {
        Box(
            Modifier.fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .activePane(active)
        ) {
            content()
        }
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
