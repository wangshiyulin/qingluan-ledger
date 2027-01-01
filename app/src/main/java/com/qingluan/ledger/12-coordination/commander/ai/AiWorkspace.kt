package com.qingluan.ledger

import android.content.Intent
import android.speech.RecognizerIntent
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.*
import kotlinx.coroutines.*

private class Photo(val jpeg: String, val preview: androidx.compose.ui.graphics.ImageBitmap)

private class AiSubmission(val text: String, val photo: Photo?)

@Composable
internal fun AiWorkspace(
    vm: LedgerViewModel,
    cats: List<Category>,
    profile: AiProfile,
    mode: String,
    back: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val entry = mode == "entry" || mode == "photo"
    val title = analysisModes[mode] ?: if (mode == "photo") "票据识别" else "一句话记账"
    val base = LocalMainCurrency.current
    var currency by remember { mutableStateOf(base) }
    var month by remember { mutableStateOf(YearMonth.now()) }
    var monthOpen by remember { mutableStateOf(false) }
    var prompt by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<Photo?>(null) }
    var preview by remember { mutableStateOf<AiSubmission?>(null) }
    var answer by remember { mutableStateOf("") }
    var drafts by remember { mutableStateOf<List<AiDraft>>(emptyList()) }
    var error by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    val rows by vm.entries.collectAsState()
    androidx.activity.compose.BackHandler(drafts.isNotEmpty()) { drafts = emptyList() }
    val budgets by vm.budgets.collectAsState()
    val privacy = LocalExperience.current.hideAmounts
    val scroll = rememberPageScrollState()
    fun run(block: suspend () -> Unit) {
        if (working) return
        working = true
        error = ""
        job = scope.launch {
            try {
                block()
            } catch (e: Exception) {
                error = aiMessage(e)
            } finally {
                working = false
            }
        }
    }
    val choose =
        rememberImagePicker(
            { uri ->
                run {
                    val bitmap = decodeAvatar(ctx, uri)
                    photo =
                        withContext(Dispatchers.Default) {
                            val stream = java.io.ByteArrayOutputStream()
                            check(
                                bitmap.compress(
                                    android.graphics.Bitmap.CompressFormat.JPEG,
                                    90,
                                    stream,
                                )
                            )
                            Photo(
                                Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP),
                                bitmap.asImageBitmap(),
                            )
                        }
                }
            },
            { error = "无法打开相册" },
        )
    val speech =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
            r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let {
                answer = ""
                prompt = (prompt + " " + it).trim().take(3000)
            }
        }
    fun send(request: AiSubmission) {
        preview = null
        if (!entry && privacy) return
        answer = ""
        run {
            val result = AiClient.ask(ctx, profile, request.text, request.photo?.jpeg)
            if (entry) drafts = decodeDrafts(result, cats) else answer = result
        }
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        FeatureHeader(title, { if (drafts.isNotEmpty()) drafts = emptyList() else back() })
        if (drafts.isNotEmpty()) {
            AiReview(
                vm,
                cats,
                drafts,
                { drafts = it },
                {
                    vm.message.value = "已保存 ${drafts.size} 笔账单"
                    back()
                },
            )
            return@Column
        }
        Column(
            Modifier.verticalScroll(scroll).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                profile.preset.label + " · " + profile.model,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            if (!entry) {
                Box {
                    FormValue("统计截止月", month.toString()) { monthOpen = true }
                    if (monthOpen)
                        PeriodPicker(month.atDay(1), "month", { monthOpen = false }) {
                            if (!working) {
                                answer = ""
                                month = YearMonth.from(it)
                            }
                            monthOpen = false
                        }
                }
            }
            CurrencyField(currency) {
                if (!working) {
                    currency = it
                    answer = ""
                }
            }
            if (mode == "photo") {
                val current = photo
                if (current != null)
                    Image(current.preview, "待识别图片", Modifier.fillMaxWidth().height(200.dp))
                OutlinedButton(choose, Modifier.fillMaxWidth(), enabled = !working) {
                    Text(if (current == null) "选择票据或账单截图" else "重新选择")
                }
                Text("请遮挡姓名和卡号，并选择支持图片的模型。", style = MaterialTheme.typography.bodySmall)
            }
            OutlinedTextField(
                prompt,
                {
                    prompt = it.take(3000)
                    answer = ""
                },
                Modifier.fillMaxWidth(),
                enabled = !working,
                minLines = 3,
                maxLines = 8,
                label = { Text(if (entry) "记账内容" else "问题或目标") },
                placeholder = {
                    Text(
                        when (mode) {
                            "entry" -> "昨天地铁 5 元，午饭 26 元，今天工资到账 8000 元"
                            "photo" -> "可选，补充日期、币种或用途"
                            "ask" -> "这三个月哪类支出增加最多？"
                            "saving" -> "例如，半年内存下 5000 元"
                            else -> "可选，补充你特别关注的事项"
                        }
                    )
                },
            )
            if (mode == "entry" || mode == "ask") {
                TextButton(
                    {
                        runCatching {
                            speech.launch(
                                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                    .putExtra(
                                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                                    )
                                    .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                            )
                        }
                            .onFailure { error = "未找到系统语音服务，可使用键盘输入" }
                    },
                    enabled = !working,
                ) {
                    Icon(Icons.Outlined.Mic, null)
                    Text("系统语音输入")
                }
                Text("语音由系统服务识别，可能联网。", style = MaterialTheme.typography.bodySmall)
            }
            Text(
                when {
                    entry -> "仅发送输入内容、所选图片和分类名。最多 20 笔，确认后入账。"
                    privacy -> "金额已隐藏，请先在明细页显示金额再分析。"
                    else ->
                        "仅汇总所选币种截至该月的 3 个月数据，不含账户、备注和票据。" +
                            if (mode == "budget") "含对应月份的预算上限。" else ""
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (working) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                TextButton({ job?.cancel() }) { Text("取消请求") }
            } else
                Button(
                    {
                        run {
                            val text =
                                withContext(Dispatchers.Default) {
                                    if (entry) draftPrompt(cats, currency, prompt)
                                    else
                                        reportPrompt(
                                            mode,
                                            month,
                                            currency,
                                            rows,
                                            cats,
                                            budgets,
                                            prompt,
                                        )
                                }
                            if (text.length > 32000) throw AiFailure("汇总内容过长，请减少分类或更换币种")
                            preview = AiSubmission(text, photo)
                        }
                    },
                    Modifier.fillMaxWidth(),
                    enabled =
                        when (mode) {
                            "photo" -> photo != null
                            "entry" -> prompt.isNotBlank()
                            "ask" -> !privacy && prompt.isNotBlank()
                            else -> !privacy
                        },
                ) {
                    Text("预览发送内容")
                }
            if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
            if (answer.isNotBlank() && !privacy) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("分析结果 · 仅供参考", color = MaterialTheme.colorScheme.primary)
                        SelectionContainer { Text(answer) }
                        TextButton({ answer = "" }) { Text("清除结果") }
                    }
                }
            }
        }
    }
    preview?.let { request ->
        GlassAlertDialog(
            onDismissRequest = { preview = null },
            title = { Text("确认发送至 " + profile.preset.label + "？") },
            text = {
                Column(
                    Modifier.heightIn(max = 380.dp).verticalScroll(rememberPageScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(profile.base + " · " + profile.model)
                    Text("本次请求可能消耗套餐或产生 API 费用。", color = MaterialTheme.colorScheme.primary)
                    request.photo?.let {
                        Image(it.preview, "将发送的图片", Modifier.fillMaxWidth().height(150.dp))
                    }
                    Text(request.text, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { Button({ send(request) }) { Text("确认发送") } },
            dismissButton = { TextButton({ preview = null }) { Text("取消") } },
        )
    }
}
