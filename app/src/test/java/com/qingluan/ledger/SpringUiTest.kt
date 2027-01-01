package com.qingluan.ledger

import androidx.activity.compose.setContent
import androidx.compose.material3.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h780dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SpringUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun ready() {
        compose.waitUntil(15000) {
            compose.onAllNodesWithTag("entry-button").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun transferIsATabAndPreservesBothAmounts() {
        ready()
        compose.onNodeWithTag("entry-button").performClick()
        compose.onNodeWithText("7").performClick()
        compose.onNodeWithText("转账").performClick()
        compose.onNodeWithText("转出账户").assertIsDisplayed()
        compose.onNode(isDialog()).assertDoesNotExist()
        compose.onNodeWithText("转账").assertIsSelected()
        compose.onNodeWithTag("transfer-手续费（可选）", useUnmergedTree = true).performClick()
        compose.onNodeWithText("2").performClick()
        compose.onNodeWithTag("transfer-手续费（可选）", useUnmergedTree = true).performClick()
        compose.onNodeWithText("8").performClick()
        compose.onNodeWithTag("transfer-手续费（可选）", useUnmergedTree = true).assertTextEquals("2")
        compose.onNodeWithText("支出").performClick()
        compose.onNodeWithTag("entry-amount").assertTextEquals("7")
        compose.onNodeWithText("转账").performClick()
        compose.onNodeWithTag("transfer-转出金额", useUnmergedTree = true).assertTextEquals("8")
        compose.onNodeWithText("收入").performClick().assertIsSelected()
        compose.onNodeWithContentDescription("分类管理").assertIsDisplayed()
    }

    @Test
    fun aboutKeepsSettingsScroll() {
        ready()
        compose.onNodeWithText("我的").performClick()
        compose.onNodeWithContentDescription("设置").performClick()
        val star = compose.onNodeWithText("给项目 Star")
        star.performScrollTo()
        val top = star.fetchSemanticsNode().boundsInRoot.top
        compose.onNodeWithText("关于").performClick()
        compose.onNodeWithContentDescription("返回").performClick()
        assertEquals(top, star.fetchSemanticsNode().boundsInRoot.top, 1f)
    }

    @Test
    fun clockSelectsMidnight() {
        var chosen: java.time.LocalTime? = null
        compose.runOnUiThread {
            compose.activity.setContent {
                MaterialTheme { AppTimeDialog(java.time.LocalTime.of(23, 59), {}) { chosen = it } }
            }
        }
        compose.onNodeWithTag("hour-wheel").performScrollToIndex(0)
        compose.onNodeWithTag("minute-wheel").performScrollToIndex(0)
        compose.onNodeWithText("确定").performClick()
        compose.runOnIdle { assertEquals(java.time.LocalTime.MIDNIGHT, chosen) }
    }

    @Test
    fun crossCurrencyTransferUsesSharedKeypad() {
        ready()
        val vm = androidx.lifecycle.ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        val bank = Movement(kind = "account", currency = "CNY", name = "测试银行卡", amount = 50000L)
        val wallet = Movement(kind = "account", currency = "USD", name = "测试钱包", amount = 0L)
        kotlinx.coroutines.runBlocking {
            vm.repository.changeMovement(bank)
            vm.repository.changeMovement(wallet)
        }
        compose.onNodeWithText("统计").performClick()
        compose.onNodeWithTag("entry-button").performClick()
        compose.onNodeWithText("转账").performClick()
        compose.waitUntil(10000) { vm.journal.value.any { it.uid == wallet.uid } }
        compose.onNodeWithText("转出账户").performClick()
        compose.onNodeWithText("测试银行卡 · CNY").performClick()
        compose.onNodeWithText("转入账户").performClick()
        compose.onNodeWithText("测试钱包 · USD").performClick()
        compose.onNodeWithText("7").performClick()
        compose.onNodeWithTag("transfer-到账金额", useUnmergedTree = true).performClick()
        compose.onNodeWithText("1").performClick()
        compose.onNodeWithTag("transfer-手续费（可选）", useUnmergedTree = true).performClick()
        compose.onNodeWithText("2").performClick()
        compose.onNodeWithTag("transfer-转出金额", useUnmergedTree = true).assertTextEquals("7")
        compose.onNodeWithTag("transfer-到账金额", useUnmergedTree = true).assertTextEquals("1")
        compose.onNodeWithTag("transfer-手续费（可选）", useUnmergedTree = true).assertTextEquals("2")
        compose.onNodeWithText("完成").assertIsEnabled()
        compose.onNodeWithText("完成").performScrollTo().performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithTag("transfer-pane").fetchSemanticsNodes()
            vm.message.value?.let { error(it) }
            vm.journal.value.any { it.kind == "transfer" }
        }
        val transfer = vm.journal.value.single { it.kind == "transfer" }
        assertEquals(bank.uid, transfer.source)
        assertEquals(wallet.uid, transfer.target)
        assertEquals(700L, transfer.amount)
        assertEquals(100L, transfer.received)
        compose.waitUntil(10000) {
            compose.onAllNodesWithTag("entry-button").fetchSemanticsNodes()
            vm.rawRows.value.any {
                it.syncId == stableSyncId("", "fee:" + transfer.uid) && it.amount == 200L
            }
        }
    }

    @Test
    fun tabsKeepKeypadAndToolbarInPlace() {
        ready()
        compose.onNodeWithTag("entry-button").performClick()
        fun bounds() =
            listOf(
                    compose.onNodeWithTag("entry-date"),
                    compose.onNodeWithTag("entry-types", useUnmergedTree = true),
                    compose.onNodeWithText("再记"),
                    compose.onNodeWithText("完成"),
                )
                .map { it.fetchSemanticsNode().boundsInRoot }
        val expected = bounds()
        for (tab in listOf("收入", "转账", "支出")) {
            compose.onNodeWithText(tab).performClick()
            val actual = bounds()
            if (tab == "转账") {
                // 转账已在上方选账户，日期可以向右扩展到空出的位置。
                assertEquals(expected.drop(1), actual.drop(1))
                assertEquals(expected.first().topLeft, actual.first().topLeft)
                assertEquals(expected.first().bottom, actual.first().bottom)
                assertTrue(actual.first().right >= expected.first().right)
            } else assertEquals(expected, actual)
        }
    }

    @Test
    fun mainTabsNeverExposeBothSurfaces() {
        ready()
        compose.mainClock.autoAdvance = false
        try {
            for (tab in listOf("钱包", "我的", "钱包", "我的")) {
                compose.onNodeWithText(tab).performClick()
                repeat(8) {
                    compose.mainClock.advanceTimeByFrame()
                    val assets =
                        compose
                            .onAllNodes(hasText("钱包") and !hasClickAction())
                            .fetchSemanticsNodes()
                    val settings = compose.onAllNodesWithText("账单待办").fetchSemanticsNodes()
                    assertTrue(assets.isEmpty() || settings.isEmpty())
                }
            }
        } finally {
            compose.mainClock.autoAdvance = true
        }
        compose.onNodeWithText("账单待办").assertIsDisplayed()
    }
}
