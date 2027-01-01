package com.qingluan.ledger

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun FontDialog(vm: LedgerViewModel, style: AppAppearance, dismiss: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val initial = remember(style) { normalizeFontSize(style.fontSize, style.customFontPercent) }
    var percent by remember { mutableIntStateOf(initial.second) }
    var text by remember { mutableStateOf(initial.second.toString()) }
    var fontId by remember { mutableStateOf(style.customFontId) }
    var importing by remember { mutableStateOf(false) }
    var fontError by remember { mutableStateOf("") }
    val staged = remember { mutableListOf<String>() }
    val alive = remember { java.util.concurrent.atomic.AtomicBoolean(true) }
    DisposableEffect(Unit) {
        onDispose {
            alive.set(false)
            val files = staged.toList()
            CoroutineScope(Dispatchers.IO).launch {
                val keep = runCatching {
                    context.preferences.data
                        .first()[
                            androidx.datastore.preferences.core.stringPreferencesKey(
                                "customFontId"
                            )] ?: ""
                }
                    .getOrElse {
                        return@launch
                    }
                FontFiles.discard(context, files, keep)
            }
        }
    }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null && !importing) {
                importing = true
                vm.action {
                    try {
                        val id = FontFiles.stage(context, uri)
                        if (alive.get()) {
                            staged += id
                            fontId = id
                            fontError = ""
                        } else FontFiles.discard(context, listOf(id), "")
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (alive.get()) fontError = "无法导入，请选择有效的TTF/OTF字体（最多32MiB）"
                        throw e
                    } finally {
                        importing = false
                    }
                }
            }
        }
    val value = text.toIntOrNull()
    val valid = value != null && value in 75..160
    val family = if (fontId.isBlank()) "system" else "custom"
    val previewFamily = rememberAppFont(style.copy(fontFamily = family, customFontId = fontId))
    fun resize(next: Int) {
        percent = next.coerceIn(75, 160)
        text = percent.toString()
    }
    GlassAlertDialog(
        onDismissRequest = dismiss,
        title = { Text("自定义字体") },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        "青鸾记账   ¥ 128.50",
                        Modifier.fillMaxWidth().padding(16.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        fontFamily = previewFamily,
                        fontSize = (17 * percent / 100f).sp,
                        lineHeight = (24 * percent / 100f).sp,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("字号", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                    OutlinedTextField(
                        text,
                        { input ->
                            text = input.filter { it in '0'..'9' }.take(3)
                            text.toIntOrNull()?.takeIf { it in 75..160 }?.let { percent = it }
                        },
                        Modifier.width(96.dp).testTag("font-custom-percent"),
                        suffix = { Text("%") },
                        singleLine = true,
                        isError = !valid,
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    TextButton(onClick = { resize(100) }) { Text("重置") }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { resize(percent - 1) }, enabled = percent > 75) {
                        Text("−", fontSize = 20.sp)
                    }
                    Slider(
                        percent.toFloat(),
                        { resize(it.roundToInt()) },
                        Modifier.weight(1f).testTag("font-custom-slider"),
                        valueRange = 75f..160f,
                        steps = 84,
                    )
                    IconButton(onClick = { resize(percent + 1) }, enabled = percent < 160) {
                        Text("+", fontSize = 20.sp)
                    }
                }
                if (!valid)
                    Text(
                        "请输入 75 到 160 之间的整数",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                HorizontalDivider()
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(
                        onClick = {
                            try {
                                picker.launch(arrayOf("*/*"))
                            } catch (_: Exception) {
                                fontError = "无法打开系统文件选择器"
                            }
                        },
                        enabled = !importing,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(if (importing) "导入中…" else if (fontId.isBlank()) "导入字体" else "更换字体")
                    }
                    if (fontId.isNotBlank())
                        TextButton(
                            onClick = {
                                fontId = ""
                                fontError = ""
                            },
                            enabled = !importing,
                        ) {
                            Text("移除字体")
                        }
                }
                Text(
                    fontError.ifEmpty { "TTF / OTF · 最大 32 MiB · 仅保存在本机" },
                    style = MaterialTheme.typography.labelSmall,
                    color =
                        if (fontError.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.error,
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !importing && valid,
                onClick = {
                    vm.applyFont("custom", percent, family, fontId, dismiss)
                },
            ) {
                Text("保存")
            }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("取消") } },
    )
}
