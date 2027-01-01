package com.qingluan.ledger

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch

// Observe the control's real press lifecycle, including cancelled list gestures.
internal data class PressBounce(val depth: Float) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): Modifier.Node =
        BounceNode(interactionSource, depth)

    private class BounceNode(val source: InteractionSource, val depth: Float) :
        Modifier.Node(), DrawModifierNode {
        private val fraction = Animatable(0f)

        override fun onAttach() {
            coroutineScope.launch {
                source.interactions.filterIsInstance<PressInteraction>().collectLatest { interaction
                    ->
                    when (interaction) {
                        is PressInteraction.Press ->
                            fraction.animateTo(1f, tween(76, easing = LinearOutSlowInEasing))
                        is PressInteraction.Release -> {
                            // A quick tap may deliver press and release in the same frame.
                            if (fraction.value < .42f) fraction.animateTo(.42f, tween(32))
                            fraction.animateTo(0f, spring(dampingRatio = .78f, stiffness = 355f))
                        }
                        is PressInteraction.Cancel -> fraction.animateTo(0f, tween(68))
                    }
                }
            }
        }

        override fun ContentDrawScope.draw() {
            val inset = depth * fraction.value
            if (inset == 0f) drawContent()
            else
                scale(
                    1f - inset * .68f * minOf(1f, 112f.dp.toPx() / size.width.coerceAtLeast(1f)),
                    1f - inset,
                ) {
                    this@draw.drawContent()
                }
        }
    }
}

@Composable
internal fun appPressIndication(effects: UiEffects, strength: String): Indication {
    val active = motionAllowed(effects)
    val fallback = LocalIndication.current
    return remember(active, strength, fallback) {
        if (!active) fallback
        else
            PressBounce(
                when (strength) {
                    "subtle" -> .032f
                    "lively" -> .066f
                    else -> .046f
                }
            )
    }
}

@Composable
internal fun Modifier.pressResponse(source: MutableInteractionSource): Modifier {
    val effect = appPressIndication(LocalEffects.current, LocalExperience.current.motionStrength)
    return if (effect is PressBounce) indication(source, effect) else this
}
