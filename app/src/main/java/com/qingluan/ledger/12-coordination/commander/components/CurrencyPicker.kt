package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun CurrencyButton(code: String, change: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val feedback = rememberAppFeedback()
    Box {
        TextButton(
            onClick = {
                feedback()
                open = true
            },
            contentPadding = PaddingValues(4.dp),
        ) {
            Text(currencyLabel(code), style = MaterialTheme.typography.labelLarge)
            Icon(Icons.Outlined.ArrowDropDown, null, Modifier.size(16.dp))
        }
        if (open)
            CurrencyPicker(code, { open = false }) {
                change(it)
            }
    }
}

@Composable
fun CurrencyPicker(
    code: String,
    dismiss: () -> Unit,
    all: Boolean = false,
    codes: List<String>? = null,
    width: Dp = 264.dp,
    choose: (String) -> Unit,
) {
    val feedback = rememberAppFeedback()
    var query by remember { mutableStateOf("") }
    val frequency = LocalCurrencyFrequency.current
    val ordered =
        remember(frequency, codes) {
            currencyDisplayOrder(frequency).filter { codes == null || it.code in codes }
        }
    val list =
        remember(query, ordered) {
            val term = query.trim()
            if (term.isEmpty()) ordered
            else ordered.filter { it.code.contains(term, true) || it.name.contains(term, true) }
        }
    AnchoredMenu(
        expanded = true,
        onDismissRequest = dismiss,
        modifier = Modifier.width(width),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(Modifier.width(width).padding(horizontal = 10.dp).clearFocusOnBlankTap()) {
            OutlinedTextField(
                query,
                { query = it },
                Modifier.fillMaxWidth().testTag("currency-search"),
                singleLine = true,
                placeholder = { Text("搜索币种") },
            )
            val viewport =
                minOf(224.dp, 56.dp * (ordered.size + if (all) 1 else 0).coerceAtLeast(1))
            LazyColumn(
                Modifier.fillMaxWidth().height(viewport).padding(top = 4.dp),
                state = key(query) { rememberLazyListState() },
            ) {
                if (all && query.isBlank())
                    item {
                        DropdownMenuItem(
                            text = { Text("所有币种") },
                            onClick = {
                                dismiss()
                                choose("all")
                            },
                        )
                    }
                if (list.isEmpty()) item { Text("无匹配币种", Modifier.padding(12.dp)) }
                items(list, key = { it.code }) { c ->
                    Row(
                        Modifier.fillMaxWidth()
                            .heightIn(min = 42.dp)
                            .selectable(
                                selected = code == c.code,
                                role = Role.RadioButton,
                                onClick = {
                                    feedback()
                                    dismiss()
                                    choose(c.code)
                                },
                            )
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val flag =
                            remember(c.code) {
                                currencyFlag(c.code)?.takeIf {
                                    android.graphics.Paint().hasGlyph(it)
                                }
                            }
                        Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) {
                            if (flag != null)
                                Text(
                                    flag,
                                    Modifier.clearAndSetSemantics {},
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            else Icon(Icons.Outlined.Public, null, Modifier.size(18.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(c.code, style = MaterialTheme.typography.labelLarge)
                            Text(
                                c.name,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        }
                        if (code == c.code) Icon(Icons.Outlined.Check, null, Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

val LocalCurrencyFrequency = staticCompositionLocalOf<Map<String, Int>> { emptyMap() }
private val commonCurrencyOrder =
    listOf(
        "CNY",
        "USD",
        "HKD",
        "EUR",
        "JPY",
        "GBP",
        "MOP",
        "TWD",
        "KRW",
        "SGD",
        "AUD",
        "CAD",
        "CHF",
        "MYR",
        "THB",
        "RUB",
    )

fun currencyDisplayOrder(frequency: Map<String, Int>): List<CurrencyUnit> =
    Currencies.all.sortedWith(
        compareByDescending<CurrencyUnit> { frequency[it.code] ?: 0 }
            .thenBy {
                commonCurrencyOrder.indexOf(it.code).takeIf { index -> index >= 0 } ?: Int.MAX_VALUE
            }
            .thenBy { it.code }
    )
