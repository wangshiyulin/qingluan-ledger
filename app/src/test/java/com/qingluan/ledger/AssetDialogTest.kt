package com.qingluan.ledger

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AssetDialogTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun accountSummaryAndLoanEditor() {
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("钱包").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("钱包").performClick()
        compose.onNodeWithText("添加账户后即可记录余额", substring = true).assertDoesNotExist()
        compose.onNodeWithText("CNY · 净资产").assertIsDisplayed()
        compose.onNodeWithText("新增").performClick()
        compose.onNode(hasText("借出") and hasAnyAncestor(isPopup())).performClick()
        compose.onNodeWithText("对方姓名").assertIsDisplayed()
        compose.onNodeWithText("资金账户").assertIsDisplayed()
        compose.onNodeWithText("预计归还").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("取消").performClick()
        compose.onNodeWithText("新增").performClick()
        compose.onNode(hasText("添加账户") and hasAnyAncestor(isPopup())).performClick()
        compose.onNodeWithText("选择类型").performScrollTo().performClick()
        compose.onNodeWithText("银行卡").performScrollTo().performClick()
        compose.onNodeWithText("选择类型").assertDoesNotExist()
        compose.onNode(hasText("银行卡") and hasSetTextAction()).assertExists()
        compose.onNode(hasText("银行卡") and hasSetTextAction()).performTextReplacement("工资卡")
        compose.onNode(hasText("银行卡") and hasClickAction()).performClick()
        compose.onNodeWithText("信用卡").performScrollTo().performClick()
        compose.onNode(hasText("工资卡") and hasSetTextAction()).assertExists()
        compose.onNodeWithText("账户名称").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("account-tail").performScrollTo().performTextInput("1234")
        compose.onNodeWithText("保存").assertIsDisplayed().performClick()
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("账户卡包").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("工资卡").assertIsDisplayed()
        compose.onNodeWithText("信用卡 · •• 1234").assertIsDisplayed()
        compose.onNode(hasText("工资卡") and hasText("CNY")).assertIsDisplayed()
    }
}
