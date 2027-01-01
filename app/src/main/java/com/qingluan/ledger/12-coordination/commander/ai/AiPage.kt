package com.qingluan.ledger

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.*

@Composable
internal fun AiPage(vm: LedgerViewModel, cats: List<Category>, back: () -> Unit) {
    val c = LocalContext.current
    val settings = LocalLedgerPrefs.current
    if (settings[disableAi] == true) {
        LaunchedEffect(Unit) { back() }
        return
    }
    val scroll = rememberPageScrollState()
    val vault = remember { AiVault(c.applicationContext) }
    var profile by remember { mutableStateOf<AiProfile?>(null) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var section by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        try {
            profile = vault.load()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            failed = true
        } finally {
            loading = false
        }
    }
    fun home() {
        section = ""
    }
    BackHandler(section.isNotEmpty() && LocalRouteActive.current) { home() }
    val active = profile
    NestedPages(section) {
        if (section == "setup") {
            AiSetup(vault, profile, ::home) {
                profile = it
                failed = false
                home()
            }
            return@NestedPages
        }
        if (active != null && section != "") {
            AiWorkspace(vm, cats, active, section, ::home)
            return@NestedPages
        }
        Column(Modifier.fillMaxSize()) {
            FeatureHeader("AI记账", back) {
                IconButton({ section = "setup" }, enabled = !loading) {
                    Icon(Icons.Outlined.Tune, "模型设置")
                }
            }
            Column(
                Modifier.verticalScroll(scroll).testTag("ai-home-scroll").padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                val colors = MaterialTheme.colorScheme
                Column(
                    Modifier.fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(colors.primary.copy(.17f), colors.surfaceContainerLow)
                            ),
                            RoundedCornerShape(26.dp),
                        )
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, null, tint = colors.primary)
                        Text(
                            active?.preset?.label ?: "本机助手",
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                    Text(
                        when {
                            loading -> "正在读取配置…"
                            failed -> "凭证不可用，请重新配置"
                            active == null -> "连接模型后可识别票据、分析收支。"
                            else -> active.model
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    FilledTonalButton({ section = "setup" }, enabled = !loading) { Text("模型与订阅") }
                }
                SettingsHeading("记账与分析")
                fun start(mode: String) {
                    if (loading) return
                    section = if (active == null) "setup" else mode
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AiTile("一句话记账", Icons.Outlined.EditNote, 0) { start("entry") }
                        AiTile("票据识别", Icons.AutoMirrored.Outlined.ReceiptLong, 1) {
                            start("photo")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AiTile("账本问答", Icons.Outlined.QuestionAnswer, 1) { start("ask") }
                        AiTile("收支复盘", Icons.Outlined.QueryStats, 2) { start("review") }
                    }
                }
                SettingsGroup {
                    SettingsActionCard(
                        "预算建议",
                        Icons.Outlined.AccountBalanceWallet,
                        { start("budget") },
                    )
                    SettingsActionCard("异常分析", Icons.Outlined.TravelExplore, { start("unusual") })
                    SettingsActionCard("储蓄计划", Icons.Outlined.Savings, { start("saving") })
                }
                SettingsHeading("本地功能")
                SettingsGroup {
                    ConfigSwitch("AI 分类建议", settings[aiCategory] ?: true) { v ->
                        vm.action { c.preferences.edit { it[aiCategory] = v } }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.AiTile(title: String, image: ImageVector, tone: Int, click: () -> Unit) {
    val accent = decorAccent(tone)
    Surface(
        Modifier.weight(1f).elasticClickable(click),
        shape = RoundedCornerShape(22.dp),
        color = accent.copy(.12f),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(image, null, tint = accent)
            Text(title, style = MaterialTheme.typography.titleMedium)
        }
    }
}
