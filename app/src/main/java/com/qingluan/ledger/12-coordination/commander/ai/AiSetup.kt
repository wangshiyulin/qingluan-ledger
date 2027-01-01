package com.qingluan.ledger

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

@Composable
internal fun AiSetup(
    vault: AiVault,
    active: AiProfile?,
    back: () -> Unit,
    update: (AiProfile?) -> Unit,
) {
    val context = LocalContext.current
    val links = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var config by remember { mutableStateOf(active ?: AiProfile.blank("deepseek")) }
    var models by remember { mutableStateOf(emptyList<String>()) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var clear by remember { mutableStateOf(false) }
    var task by remember { mutableStateOf<Job?>(null) }
    fun perform(block: suspend () -> String) {
        if (busy) return
        busy = true
        status = ""
        task = scope.launch {
            try {
                status = block()
            } catch (e: Exception) {
                status =
                    when (e) {
                        is CancellationException -> throw e
                        is IllegalArgumentException -> "请检查模型 ID、API Key 和 HTTPS 根地址"
                        is AiFailure -> aiMessage(e)
                        else -> "无法读取或保存密钥，请检查系统密钥库"
                    }
            } finally {
                busy = false
            }
        }
    }
    BackHandler { back() }
    Column(Modifier.fillMaxSize()) {
        FeatureHeader("模型与订阅", back)
        Column(
            Modifier.verticalScroll(rememberPageScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsHeading("模型服务")
            PickerField("厂商", config.provider, providers.mapValues { it.value.label }) { id ->
                if (!busy && id != config.provider) {
                    models = emptyList()
                    config = AiProfile.blank(id)
                    perform {
                        val saved = vault.load(id)
                        if (saved != null) config = saved
                        ""
                    }
                }
            }
            val plan = config.preset.plan
            if (plan != null) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            if (config.provider == "nano") "NanoGPT Pro" else "Ollama Cloud",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            if (config.provider == "nano")
                                "在官网把密钥的 Billing mode 设为 Subscription only，再选择套餐内的模型。普通密钥可能扣余额。"
                            else "使用订阅账号的密钥。请在 Ollama 核对额度和超额费用。",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        TextButton({
                            runCatching { links.openUri(plan) }.onFailure { status = "无法打开浏览器" }
                        }) {
                            Text("查看官方套餐说明 ↗")
                        }
                    }
                }
            } else
                Text(
                    "请使用 API 密钥。聊天会员和编程专用套餐通常不适用。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            if (config.provider == "custom")
                OutlinedTextField(
                    config.base,
                    { v ->
                        config = config.copy(base = v.trim(), token = "")
                        models = emptyList()
                    },
                    Modifier.fillMaxWidth(),
                    enabled = !busy,
                    label = { Text("HTTPS 根地址（含版本路径）") },
                    singleLine = true,
                    placeholder = { Text("https://example.com/v1") },
                )
            else
                Text(
                    config.base,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            OutlinedTextField(
                config.token,
                {
                    config = config.copy(token = it.trim().take(4096))
                    models = emptyList()
                    status = ""
                },
                Modifier.fillMaxWidth(),
                enabled = !busy,
                singleLine = true,
                label = { Text("API Key") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            )
            OutlinedTextField(
                config.model,
                { config = config.copy(model = it.trim().take(180)) },
                Modifier.fillMaxWidth(),
                enabled = !busy,
                singleLine = true,
                label = { Text(if (config.provider == "doubao") "模型 ID 或推理接入点 ID" else "模型 ID") },
            )
            if (models.isNotEmpty())
                PickerField("可用模型", config.model, models.associateWith { it }) {
                    if (!busy) config = config.copy(model = it)
                }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    {
                        perform {
                            models = AiClient.models(context, config)
                            "获取到 ${models.size} 个模型"
                        }
                    },
                    Modifier.weight(1f),
                    enabled = !busy && config.token.isNotEmpty(),
                ) {
                    Text("获取模型")
                }
                OutlinedButton(
                    {
                        perform {
                            AiClient.ask(context, config, "Reply only OK")
                            "连接成功"
                        }
                    },
                    Modifier.weight(1f),
                    enabled = !busy && config.token.isNotBlank() && config.model.isNotBlank(),
                ) {
                    Text("测试连接")
                }
            }
            Text(
                "测试发送「Reply only OK」，可能计费。密钥在本机加密保存，不随账本备份。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                TextButton({ task?.cancel() }) { Text("取消") }
            }
            if (status.isNotEmpty()) Text(status, color = MaterialTheme.colorScheme.primary)
            Button(
                {
                    perform {
                        val next = config.copy(base = config.base.trimEnd('/'))
                        vault.save(next)
                        update(next)
                        ""
                    }
                },
                Modifier.fillMaxWidth(),
                enabled = !busy && config.token.isNotBlank() && config.model.isNotBlank(),
            ) {
                Text("保存并使用")
            }
            TextButton({ clear = true }, enabled = !busy) {
                Text("清除全部模型凭证", color = MaterialTheme.colorScheme.error)
            }
        }
    }
    if (clear)
        GlassAlertDialog(
            onDismissRequest = { clear = false },
            title = { Text("清除所有模型凭证？") },
            text = { Text("将删除本机保存的厂商配置和密钥。订阅仍由厂商管理。") },
            confirmButton = {
                TextButton({
                    clear = false
                    perform {
                        vault.clear()
                        update(null)
                        ""
                    }
                }) {
                    Text("清除")
                }
            },
            dismissButton = { TextButton({ clear = false }) { Text("取消") } },
        )
}
