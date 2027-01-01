package com.qingluan.ledger

import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.*
import kotlin.math.abs

// Only displace the viewport. The scroll position and saved list anchor never overshoot.
@Composable
internal fun Modifier.edgeBounce(): Modifier {
    if (!motionAllowed(LocalEffects.current)) return this
    val limit = with(LocalDensity.current) { 88.dp.toPx() }
    val edge = remember(limit) { EdgeBounce(limit) }
    return clipToBounds().nestedScroll(edge).graphicsLayer { translationY = edge.distance }
}

internal class EdgeBounce(private val limit: Float) : NestedScrollConnection {
    var distance by mutableFloatStateOf(0f)
        private set

    private var generation = 0

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || available.y == 0f) return Offset.Zero
        generation++
        if (distance * available.y >= 0f) return Offset.Zero
        val consumed =
            if (abs(available.y) * .65f >= abs(distance)) -distance / .65f else available.y
        distance = if (consumed != available.y) 0f else distance + consumed * .65f
        return Offset(0f, consumed)
    }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        if (source != NestedScrollSource.UserInput || available.y == 0f) return Offset.Zero
        val resistance = .48f * (1f - abs(distance) / limit)
        distance = (distance + available.y * resistance).coerceIn(-limit, limit)
        return Offset(0f, available.y)
    }

    private suspend fun settle(velocity: Float) {
        val ticket = ++generation
        try {
            animate(
                distance,
                0f,
                initialVelocity = velocity.coerceIn(-limit * 5, limit * 5),
                animationSpec = spring(.83f, 280f),
            ) { value, _ ->
                if (ticket == generation) distance = value.coerceIn(-limit, limit)
            }
        } finally {
            if (ticket == generation) distance = 0f
        }
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (distance == 0f) return Velocity.Zero
        settle(available.y * .15f)
        return Velocity(0f, available.y)
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (abs(available.y) < 1f) return Velocity.Zero
        settle(available.y * .25f)
        return Velocity(0f, available.y)
    }
}
