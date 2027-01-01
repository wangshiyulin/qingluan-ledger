package com.qingluan.ledger

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.*
import androidx.compose.ui.unit.dp

@Composable
fun HomeToolbar(
    query: String,
    change: (String) -> Unit,
    search: Boolean,
    openSearch: () -> Unit,
    closeSearch: () -> Unit,
    searchBounds: (Rect) -> Unit,
    filter: () -> Unit,
    filtered: Boolean = false,
    openDuplicates: (() -> Unit)? = null,
) {
    val effects = LocalEffects.current
    val feedback = rememberAppFeedback()
    val keyboard = LocalSoftwareKeyboardController.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val animate = motionAllowed(effects)
        Box(
            Modifier.weight(1f).height(56.dp).clipToBounds(),
            contentAlignment = Alignment.CenterEnd,
        ) {
            if (!search) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "明细",
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    )
                    if (openDuplicates != null)
                        IconButton(openDuplicates) { Icon(Icons.Outlined.ContentCopy, "重复账单") }
                    val hidden = LocalExperience.current.hideAmounts
                    val toggleAmounts = LocalToggleAmounts.current
                    IconButton(
                        onClick = {
                            feedback()
                            toggleAmounts?.invoke()
                        }
                    ) {
                        Icon(
                            if (hidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            if (hidden) "临时显示金额" else "临时隐藏金额",
                        )
                    }
                    IconButton(
                        onClick = {
                            feedback()
                            openSearch()
                        }
                    ) {
                        Icon(
                            Icons.Outlined.Search,
                            "搜索",
                            tint =
                                if (filtered) MaterialTheme.colorScheme.primary
                                else LocalContentColor.current,
                        )
                    }
                }
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = search,
                enter =
                    if (animate)
                        fadeIn(tween(160)) +
                            scaleIn(tween(200, easing = LinearOutSlowInEasing), initialScale = .97f)
                    else EnterTransition.None,
                exit = ExitTransition.None,
            ) {
                val focus = remember { FocusRequester() }
                val colors = MaterialTheme.colorScheme
                Row(
                    Modifier.fillMaxWidth()
                        .height(56.dp)
                        .background(colors.surfaceContainerHigh, RoundedCornerShape(22.dp))
                        .onGloballyPositioned { searchBounds(it.boundsInWindow()) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = closeSearch) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, "关闭搜索")
                    }
                    androidx.compose.foundation.text.BasicTextField(
                        query,
                        change,
                        Modifier.weight(1f).focusRequester(focus).testTag("search-island"),
                        singleLine = true,
                        textStyle =
                            MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.primary),
                        keyboardOptions =
                            androidx.compose.foundation.text.KeyboardOptions(
                                imeAction = androidx.compose.ui.text.input.ImeAction.Search
                            ),
                        keyboardActions =
                            androidx.compose.foundation.text.KeyboardActions(
                                onSearch = { keyboard?.hide() }
                            ),
                        decorationBox = { inner ->
                            Box(Modifier.height(48.dp), contentAlignment = Alignment.CenterStart) {
                                if (query.isEmpty())
                                    Text("分类、备注、标签", color = colors.onSurfaceVariant, maxLines = 1)
                                inner()
                            }
                        },
                    )
                    if (query.isNotEmpty())
                        IconButton(
                            onClick = {
                                change("")
                                focus.requestFocus()
                                keyboard?.show()
                            }
                        ) {
                            Icon(
                                Icons.Outlined.Cancel,
                                "清空关键词",
                                Modifier.size(19.dp),
                                tint = colors.onSurfaceVariant,
                            )
                        }
                    IconButton(
                        onClick = {
                            keyboard?.hide()
                            filter()
                        }
                    ) {
                        Icon(Icons.Outlined.Tune, "筛选", tint = colors.primary)
                    }
                }
                LaunchedEffect(Unit) {
                    focus.requestFocus()
                    keyboard?.show()
                }
            }
        }
    }
}
