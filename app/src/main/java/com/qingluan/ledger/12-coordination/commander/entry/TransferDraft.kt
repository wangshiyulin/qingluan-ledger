package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

internal data class TransferDraft(
    val source: String = "",
    val target: String = "",
    val code: String,
    val out: String = "",
    val received: String = "",
    val fee: String = "",
    val memo: String = "",
    val field: String = "out",
    val replace: Boolean = false,
) : java.io.Serializable {
    val input
        get() =
            when (field) {
                "in" -> received
                "fee" -> fee
                else -> out
            }

    fun update(v: String) =
        when (field) {
            "in" -> copy(received = v, replace = false)
            "fee" -> copy(fee = v, replace = false)
            else -> copy(out = v, replace = false)
        }

    fun changeCode(next: String) =
        if (next == code) this
        else
            copy(
                code = next,
                source = "",
                fee = "",
                received = "",
                field = "out",
                out = out.takeIf { Money.parse(it, next) != null }.orEmpty(),
            )
}

@Composable
internal fun TransferMiddle(
    t: TransferDraft,
    accounts: List<Movement>,
    other: String,
    modifier: Modifier,
    change: (TransferDraft) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val available = accounts.associate { it.uid to (it.name + " · " + it.currency) }
    Column(
        modifier.testTag("transfer-pane").verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            for (outgoing in listOf(true, false)) {
                if (!outgoing)
                    IconButton(
                        enabled = t.source in available && t.target in available,
                        onClick = {
                            change(
                                t.copy(
                                    source = t.target,
                                    target = t.source,
                                    code = other,
                                    field = "out",
                                    out = if (other == t.code) t.out else t.received,
                                    received = if (other == t.code) "" else t.out,
                                    fee = if (other == t.code) t.fee else "",
                                )
                            )
                        },
                        modifier =
                            Modifier.background(
                                scheme.primary.copy(.14f),
                                androidx.compose.foundation.shape.CircleShape,
                            ),
                    ) {
                        Icon(Icons.Outlined.SwapHoriz, "交换账户", tint = scheme.primary)
                    }
                val id = if (outgoing) t.source else t.target
                val accent = entryAccent(if (outgoing) 0 else 1)
                var open by remember { mutableStateOf(false) }
                val shape =
                    if (outgoing) RoundedCornerShape(24.dp, 24.dp, 8.dp, 24.dp)
                    else RoundedCornerShape(24.dp, 24.dp, 24.dp, 8.dp)
                Box(Modifier.weight(1f)) {
                    Column(
                        Modifier.fillMaxWidth()
                            .clip(shape)
                            .background(
                                androidx.compose.ui.graphics.Brush.linearGradient(
                                    listOf(accent.copy(.17f), scheme.surfaceContainerHigh)
                                )
                            )
                            .clickable { open = true }
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                if (outgoing) Icons.Outlined.NorthEast
                                else Icons.Outlined.SouthWest,
                                null,
                                Modifier.size(16.dp),
                                tint = accent,
                            )
                            Text(
                                if (outgoing) "转出账户" else "转入账户",
                                style = MaterialTheme.typography.labelMedium,
                                color = accent,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                accounts.find { it.uid == id }?.name ?: "请选择",
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                            Icon(Icons.Outlined.ExpandMore, null, Modifier.size(17.dp))
                        }
                    }
                    BoxWithConstraints(Modifier.matchParentSize()) {
                        OptionMenu(
                            open,
                            if (outgoing) available else available - t.source,
                            id,
                            { open = false },
                            anchorWidth = maxWidth,
                        ) {
                            open = false
                            change(
                                if (outgoing)
                                    t.changeCode(accounts.first { a -> a.uid == it }.currency)
                                        .copy(
                                            source = it,
                                            target = t.target.takeUnless { v -> v == it }.orEmpty(),
                                            field = "out",
                                        )
                                else
                                    t.copy(
                                        target = it,
                                        received = if (it == t.target) t.received else "",
                                        field = "out",
                                    )
                            )
                        }
                    }
                }
            }
        }
        if (other != t.code)
            RateHint(t.code, Money.parse(calculateAmount(t.out, t.code) ?: t.out, t.code), other) {
                change(t.copy(received = it, field = "out"))
            }
        if (accounts.size < 2) Text("请先在钱包中添加两个可用账户", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (other != t.code)
                Box(Modifier.weight(1f)) {
                    TransferValue("到账金额", t.received, other, t.field == "in") {
                        change(t.copy(field = "in", replace = t.field != "in"))
                    }
                }
            Box(Modifier.weight(1f)) {
                TransferValue("手续费（可选）", t.fee, t.code, t.field == "fee") {
                    change(t.copy(field = if (t.field == "fee") "out" else "fee", replace = true))
                }
            }
        }
    }
}

@Composable
private fun TransferValue(
    label: String,
    value: String,
    code: String,
    active: Boolean,
    select: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier.fillMaxWidth()
            .clip(shape)
            .background(if (active) scheme.primary.copy(.16f) else scheme.surfaceContainerHigh)
            .clickable(onClick = select)
            .padding(vertical = 6.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        Text(
            "$label · $code",
            style = MaterialTheme.typography.labelMedium,
            color = if (active) scheme.primary else scheme.onSurfaceVariant,
        )
        val scroll = rememberScrollState()
        LaunchedEffect(value, scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }
        Text(
            value.ifBlank { Money.text(0, code) },
            Modifier.horizontalScroll(scroll).testTag("transfer-$label"),
            color = if (active) scheme.primary else scheme.onSurface,
            maxLines = 1,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}
