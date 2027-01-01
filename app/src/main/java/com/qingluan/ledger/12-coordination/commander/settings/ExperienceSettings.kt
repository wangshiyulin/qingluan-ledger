package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*

@Composable
fun ExperienceControls(vm: LedgerViewModel, page: String) {
    val e by vm.experience.collectAsState()
    val effects by vm.effects.collectAsState()
    fun set(key: String, value: Any) = vm.experience(key, value)
    when (page) {
        "操作反馈" -> {
            ConfigSwitch("触觉反馈", effects.haptics) { vm.effect("haptics", it) }
            ConfigChoice("触觉强度", e.hapticStrength, linkedMapOf("light" to "轻", "firm" to "强")) {
                set("hapticStrength", it)
            }
            ConfigSwitch("导航反馈", e.feedbackNavigation) { set("feedbackNavigation", it) }
            ConfigSwitch("输入反馈", e.feedbackInput) { set("feedbackInput", it) }
            ConfigSwitch("操作反馈", e.feedbackActions) { set("feedbackActions", it) }
        }
        "列表显示" -> {
            ConfigChoice("列表密度", e.density, linkedMapOf("compact" to "紧凑", "comfortable" to "舒适")) {
                set("density", it)
            }
            ConfigChoice("账单排序", e.order, sortModes) { set("order", it) }
            ConfigSwitch("每日收支汇总", e.daily) { set("daily", it) }
            ConfigSwitch("显示时间", e.showTime) { set("showTime", it) }
            ConfigSwitch("显示备注", e.showNote) { set("showNote", it) }
            ConfigSwitch("显示标签", e.showTags) { set("showTags", it) }
            val privacy = LocalAmountPrivacy.current
            ConfigSwitch("隐藏金额", privacy?.hidden(e.hideAmounts) ?: e.hideAmounts) { hide ->
                if (privacy == null) set("hideAmounts", hide)
                else privacy.change(hide) { set("hideAmounts", hide) }
            }
        }
        "统计偏好" -> {
            ConfigChoice(
                "默认周期",
                e.statUnit,
                linkedMapOf("month" to "月", "year" to "年"),
            ) {
                set("statUnit", it)
                set("statDate", "")
            }
            ConfigChoice("默认统计类型", e.statType, insightTypeNames) { set("statType", it) }
            ConfigChoice(
                "默认图表",
                if (e.statPie) "pie" else "list",
                linkedMapOf("list" to "列表", "pie" to "圆环"),
            ) {
                set("statPie", it == "pie")
            }
            ConfigSwitch("记住统计筛选", e.rememberStats) { set("rememberStats", it) }
        }
    }
}

val secondaryPages =
    listOf(
        "设置",
        "分类管理",
        "标签管理",
        "存储空间管理",
        "个性化",
        "数据管理",
        "操作反馈",
        "列表显示",
        "统计偏好",
        "数据保护",
        "同步",
        "回收站",
        "周期账单",
        "预算管理",
        "账单待办",
        "报销管理",
        "自动备份",
        "分期账单",
        "标签统计",
        "账单管理",
        "其他设置",
        "使用说明",
        "分类规则",
        "重复账单",
        "订阅日历",
        "储蓄目标",
        "银行对账",
        "净资产历史",
        "现金流预测",
        "信用卡账期",
        "应急金",
        "AI记账",
        "通知设置",
        "借贷归档",
    ) + aboutPages
