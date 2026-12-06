package com.qingluan.ledger

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

enum class ConnectedRole {
    Primary,
    Secondary,
    Tertiary,
}

@Composable
fun ConnectedButtonGroup(
    options: List<Pair<String, String>>,
    selected: String,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "",
    role: ConnectedRole = ConnectedRole.Primary,
) {
    val colors = MaterialTheme.colorScheme
    val roles = role.colors(colors)
    val motion = motionAllowed(LocalEffects.current)
    val height =
        maxOf(
            48.dp,
            with(LocalDensity.current) {
                MaterialTheme.typography.labelLarge.lineHeight.toDp() + 24.dp
            },
        )
    Row(modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEachIndexed { index, (key, label) ->
            val active = selected == key
            val interactions = remember(key) { MutableInteractionSource() }
            val pressed by interactions.collectIsPressedAsState()
            val corner by
                animateDpAsState(
                    targetValue =
                        when {
                            pressed -> 4.dp
                            active -> height / 2
                            else -> 8.dp
                        },
                    animationSpec =
                        if (motion) spring(dampingRatio = .85f, stiffness = 450f) else snap(),
                    label = "connected-corner-$key",
                )
            val shape =
                RoundedCornerShape(
                    topStart = if (index == 0) height / 2 else corner,
                    bottomStart = if (index == 0) height / 2 else corner,
                    topEnd = if (index == options.lastIndex) height / 2 else corner,
                    bottomEnd = if (index == options.lastIndex) height / 2 else corner,
                )
            Button(
                onClick = { onSelected(key) },
                modifier =
                    Modifier.weight(1f)
                        .heightIn(min = height)
                        .then(
                            if (tagPrefix.isEmpty()) Modifier
                            else Modifier.testTag("$tagPrefix$key")
                        )
                        .semantics {
                            this.selected = active
                            this.role = Role.Tab
                        },
                shape = shape,
                interactionSource = interactions,
                border = if (active) BorderStroke(1.dp, colors.outline) else null,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = if (active) roles.accent else roles.container,
                        contentColor = if (active) roles.onAccent else roles.onContainer,
                    ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
