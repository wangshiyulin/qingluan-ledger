package com.qingluan.ledger

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h800dp-night-xhdpi")
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class ReminderFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun ready(): LedgerViewModel {
        compose.waitUntil(20000) {
            compose.onAllNodesWithTag("entry-button").fetchSemanticsNodes().isNotEmpty()
        }
        return ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h640dp-night-xhdpi")
    fun repeatedBottomReturn() {
        ready()
        compose.onNodeWithText("我的").performClick()
        fun checkPage(tag: String, child: String) {
            val node = compose.onNodeWithTag(tag)
            node.performTouchInput { swipeUp() }
            fun range() =
                node.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
            val before = range().value()
            assertTrue(before > 0f)
            assertEquals(range().maxValue(), before, 1f)
            repeat(2) {
                compose.onNodeWithText(child).performClick()
                compose.onNodeWithContentDescription("返回").performClick()
                assertEquals(before, range().value(), 1f)
                assertEquals(range().maxValue(), range().value(), 1f)
            }
        }
        checkPage("profile-scroll", "账单管理")
        compose.onNodeWithContentDescription("设置").performScrollTo().performClick()
        checkPage("settings-scroll", "其他设置")
    }

    @Test
    fun dueOnly() {
        val d = "2026-12-30"
        val r = RecurringBill(name = "房租", amount = 100, categoryId = 1, nextDate = d)
        val p =
            InstallmentPlan(name = "电脑", principal = 100, categoryId = 1, nextDate = d, terms = 2)
        val loan = Movement(kind = "lend", currency = "CNY", amount = 100, due = d)
        val paid = Movement(kind = "repay", currency = "CNY", amount = 100, parent = loan.uid)
        val claim = Movement(kind = "claim", currency = "CNY", parent = "e", amount = 20)
        val counts =
            reminderCounts(
                d,
                listOf(r, r.copy(enabled = false), r.copy(nextDate = "2027-01-01")),
                listOf(p, p.copy(paidTerms = 2)),
                listOf(
                    loan,
                    paid,
                    loan.copy(uid = "b", kind = "borrow"),
                    claim,
                    claim.copy(parent = "deleted"),
                ),
                setOf("e"),
            )
        assertEquals(mapOf("recurring" to 1, "plan" to 1, "claim" to 1, "borrow" to 1), counts)
    }

    @Test
    fun calendarAndArchive() {
        val vm = ready()
        val loan = Movement(name = "归档测试", kind = "lend", currency = "CNY", amount = 100)
        val paid = Movement(kind = "repay", currency = "CNY", amount = 100, parent = loan.uid)
        runBlocking {
            vm.repository.changeMovement(loan)
            vm.repository.changeMovement(paid)
        }
        compose.onNodeWithText("统计").performClick()
        compose.onNodeWithTag("insight-period-year").performClick()
        compose.onNodeWithTag("insight-period-month").performClick()
        compose.onNodeWithTag("calendar-day-1").performScrollTo().performClick()
        compose.onNode(isDialog()).assertDoesNotExist()
        compose.onNodeWithText("当天暂无记录").assertExists()
        compose.onNodeWithText("钱包").performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithContentDescription("借贷归档").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("归档测试").assertDoesNotExist()
        compose.onNodeWithContentDescription("借贷归档").performClick()
        compose.onNodeWithText("归档测试").assertExists()
        runBlocking { vm.repository.changeMovement(paid, paid, true) }
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("暂无已结清借贷").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("返回").performClick()
        compose.onNodeWithText("归档测试").assertExists()
        runBlocking { vm.repository.changeMovement(loan, loan, true) }
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h640dp-night-xhdpi")
    fun aiNavigation() {
        ready()
        compose.onNodeWithText("我的").performClick()
        compose.onNodeWithTag("profile-scroll").performTouchInput { swipeUp() }
        compose.onNodeWithText("AI记账").performScrollTo().performClick()
        compose.onNodeWithText("一句话记账").assertExists()
        compose.onNodeWithText("AI 分类建议").assertExists()
        fun offset() =
            compose
                .onNodeWithTag("ai-home-scroll")
                .fetchSemanticsNode()
                .config[SemanticsProperties.VerticalScrollAxisRange]
                .value()
        compose.onNodeWithText("异常支出提醒").assertDoesNotExist()
        compose.onNodeWithText("AI 分类建议").performScrollTo()
        val old = offset()
        assertTrue(old > 0f)
        compose.onNodeWithText("储蓄计划").performClick()
        compose.onNodeWithContentDescription("返回").performClick()
        assertEquals(old, offset(), 1f)
        compose.onNodeWithText("模型与订阅").performScrollTo().performClick()
        compose.onNodeWithText("测试连接").assertIsNotEnabled()
    }

    @Test
    fun settingsAndSync() {
        ready()
        compose.onNodeWithText("我的").performClick()
        compose.onNodeWithContentDescription("设置").performClick()
        fun open(label: String) {
            compose.onNodeWithText(label).performScrollTo().performClick()
        }
        fun back() {
            compose.onNodeWithContentDescription("返回").performClick()
        }
        open("使用说明")
        compose.onNodeWithTag("guide-search").performTextInput("标签统计")
        compose.onNodeWithText("标签统计为什么不能相加？").performClick()
        compose.onNodeWithText("顶部汇总只计", substring = true).assertExists()
        back()
        open("通知设置")
        compose.onNodeWithText("开启账单提醒").assertIsOff()
        compose.onNodeWithText("周期账单").assertExists()
        back()
        open("其他设置")
        compose.onNodeWithText("支付后询问记账").assertIsOff().performClick()
        compose.onNodeWithText("继续授权").assertExists()
        compose.onNodeWithText("取消").performClick()
        compose.onNodeWithText("支付后询问记账").assertIsOff()
        compose.onNodeWithText("禁用 AI").performClick()
        compose.waitUntil(5000) {
            compose.onAllNodes(isOn() and hasText("禁用 AI")).fetchSemanticsNodes().isNotEmpty()
        }
        back()
        compose.onNodeWithText("AI记账").assertDoesNotExist()
        back()
        compose.onNodeWithText("AI记账").assertDoesNotExist()
        compose.onNodeWithContentDescription("设置").performClick()
        open("其他设置")
        compose.onNodeWithText("禁用 AI").performClick()
        compose.waitUntil(5000) {
            compose.onAllNodes(isOff() and hasText("禁用 AI")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("自动检查更新").assertIsOff()
        compose.onNodeWithText("删除后可撤销").assertExists()
        back()
        open("AI记账")
        compose.onNodeWithText("模型与订阅").assertExists()
        back()
        open("同步")
        open("共享文件夹")
        compose.onNodeWithText("选择文件夹").assertExists()
    }

    @Test
    fun unarchiveAndDelete() {
        val vm = ready()
        val loan = Movement(name = "归档往返", kind = "borrow", currency = "CNY", amount = 1190)
        val payment = Movement(kind = "repay", currency = "CNY", amount = 1190, parent = loan.uid)
        runBlocking {
            vm.repository.changeMovement(loan)
            vm.repository.changeMovement(payment)
        }
        compose.onNodeWithText("钱包").performClick()
        compose.onNodeWithContentDescription("借贷归档").performClick()
        fun waitFor(s: String) {
            compose.waitUntil(9000) {
                compose.onAllNodesWithText(s).fetchSemanticsNodes().isNotEmpty()
            }
        }
        waitFor("归档往返")
        compose.onNodeWithText("移出归档").performClick()
        waitFor("暂无已结清借贷")
        compose.onNodeWithContentDescription("返回").performClick()
        waitFor("重新归档 · 归档往返")
        compose
            .onNodeWithText("重新归档 · 归档往返")
            .performScrollTo()
            .assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("归档往返").fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithContentDescription("借贷归档").performClick()
        waitFor("归档往返")
        compose.onNodeWithContentDescription("删除借贷").performClick()
        compose.onNodeWithText("确认删除").performClick()
        waitFor("暂无已结清借贷")
        assertTrue(
            runBlocking {
                vm.repository.dao.journal().none { it.uid == loan.uid || it.uid == payment.uid }
            }
        )
    }

    @Test
    fun tagFilters() {
        val vm = ready()
        compose.waitUntil(9000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            vm.categories.value.size >= 10
        }
        val cat = vm.categories.value.first { it.type == "EXPENSE" }
        runBlocking {
            listOf("周末聚餐", "工作午餐", "咖啡", "工作午餐").forEachIndexed { i, t ->
                vm.repository.save(
                    Entry(
                        categoryId = cat.id,
                        amount = listOf(26800L, 2300L, 2900L, 3800L)[i],
                        tags = t,
                        occurredAt = System.currentTimeMillis() - i,
                    )
                )
            }
            vm.repository.saveRecurring(
                RecurringBill(name = "影音会员", amount = 2500, categoryId = cat.id)
            )
            vm.repository.saveInstallment(
                InstallmentPlan(name = "笔记本电脑", categoryId = cat.id, principal = 460000, terms = 12)
            )
        }
        compose.onNodeWithText("我的").performClick()
        compose.onNodeWithText("账单待办").performClick()
        compose.onNodeWithText("周期账单 · 1").assertExists()
        compose.onNodeWithText("分期账单 · 1").assertExists()
        compose.onNodeWithContentDescription("返回").performClick()
        compose.onNodeWithTag("profile-scroll").performTouchInput { swipeUp() }
        compose.onNodeWithText("账单管理").performClick()
        compose.onNodeWithText("标签统计").performScrollTo().performClick()
        compose.onNodeWithText("标签排行").assertExists()
        val category = compose.onNodeWithText("所有分类")
        val currency = compose.onNodeWithText("币种")
        val width = category.fetchSemanticsNode().boundsInRoot.width
        assertEquals(width, currency.fetchSemanticsNode().boundsInRoot.width, 1f)
        category.performClick()
        assertEquals(
            width,
            compose.onNodeWithTag("field-menu").fetchSemanticsNode().boundsInRoot.width,
            1f,
        )
        compose.onNodeWithText("餐饮").assertExists()
        compose.onNodeWithText("购物").performClick()
        compose.onNodeWithText("购物").assertExists()
        currency.performClick()
        compose.onNodeWithTag("currency-search").assertExists()
        compose.onNode(hasText("CNY") and isSelectable()).assertIsSelected().performClick()
        compose.onNodeWithTag("currency-search").assertDoesNotExist()
    }
}
