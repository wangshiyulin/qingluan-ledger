package com.qingluan.ledger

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
class WalletUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun ready() {
        compose.waitUntil(15000) {
            compose.onAllNodesWithTag("entry-button").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun walletExpandsAndReturnsToSameAccounts() {
        ready()
        val vm = androidx.lifecycle.ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        val bank =
            Movement(
                kind = "account",
                position = -2,
                name = "工资账户",
                currency = "CNY",
                amount = 456700L,
            )
        val cash =
            Movement(
                kind = "account",
                name = "零用金",
                currency = "CNY",
                amount = 1500L,
                position = -1,
            )
        kotlinx.coroutines.runBlocking {
            vm.repository.changeMovement(bank)
            vm.repository.changeMovement(cash)
        }
        compose.onNodeWithText("钱包").performClick()
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("展开").fetchSemanticsNodes().isNotEmpty()
        }
        fun first() = compose.onNodeWithTag("wallet-" + bank.uid)
        fun second() = compose.onNodeWithTag("wallet-" + cash.uid)
        fun gap() =
            second().fetchSemanticsNode().boundsInRoot.top -
                first().fetchSemanticsNode().boundsInRoot.top
        val folded = gap()
        compose.onNodeWithText("展开").performClick()
        assertTrue(gap() > folded)
        compose.onNodeWithText("收起").performClick()
        assertEquals(folded, gap(), 1f)
        second().assertIsDisplayed()
        first().performClick()
        compose.onNodeWithTag("wallet-" + bank.uid).performTouchInput { swipeLeft() }
        assertTrue(second().fetchSemanticsNode().boundsInRoot.height > folded)
        compose.onNodeWithTag("wallet-" + cash.uid).performTouchInput { swipeRight() }
        compose.onNodeWithText("账户流水").assertIsDisplayed()
        compose.onNodeWithTag("page-back").performClick()
        first().assertIsDisplayed()
        second().assertIsDisplayed()
    }

    @Test
    fun accountFocusAndCurrencyGroups() {
        ready()
        compose.onNodeWithText("钱包").performClick()
        compose.onNodeWithText("新增").performClick()
        compose.onNode(hasText("添加账户") and hasAnyAncestor(isPopup())).performClick()
        compose.onNodeWithText("图标").performScrollTo().performClick()
        compose.onNodeWithText("搜索全部机构").performTextInput("okx")
        compose.onNodeWithText("欧易 OKX").performClick()
        compose.onNodeWithTag("account-preview").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("通用图标").assertDoesNotExist()
        compose.onNodeWithText("银行图标").assertDoesNotExist()
        val amount = compose.onNodeWithTag("account-amount")
        compose.onNodeWithText("账户图标").performScrollTo()
        amount.performScrollTo().performTouchInput { click() }
        amount.assertIsFocused()
        compose.onNodeWithText("余额").performTouchInput { click() }
        amount.assertIsNotFocused()
        compose.onNodeWithText("虚拟币").performScrollTo().performClick()
        compose.onNodeWithTag("currency-search").performTextInput("BTC")
        compose.onNodeWithText("比特币", substring = true).performClick()
        compose.onNodeWithText("初始余额 · BTC").assertExists()
        compose.onNodeWithText("常规币种").performScrollTo().performClick()
        compose.onNodeWithTag("currency-search").performTextInput("BTC")
        compose.onNodeWithText("无匹配币种").assertExists()
    }
}
