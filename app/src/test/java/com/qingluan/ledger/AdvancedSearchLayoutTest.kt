package com.qingluan.ledger

import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AdvancedSearchLayoutTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun headerAndActionsRemainVisibleWhileConditionsScroll() {
        val vm = ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.runOnUiThread {
            compose.activity.setContent {
                MaterialTheme { AdvancedSearchDialog(vm, emptyList(), BillSearch(), {}, {}) }
            }
        }
        compose.onNode(isDialog()).assertExists()
        compose.onNodeWithText("高级搜索").assertIsDisplayed()
        compose.onNodeWithText("应用").assertIsDisplayed()
        compose.onNodeWithText("取消").assertIsDisplayed()
        compose.onNodeWithText("币种").performScrollTo().performClick()
        compose.onNodeWithText("搜索币种").performTextInput("USD")
        compose.onNode(hasText("USD") and isSelectable()).performClick()
        compose.onNodeWithText("USD", substring = true).assertExists()
        val footerTop = compose.onNodeWithText("应用").fetchSemanticsNode().boundsInRoot.top

        compose.onNodeWithText("保存当前筛选").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("高级搜索").assertIsDisplayed()
        compose.onNodeWithText("重置").assertIsDisplayed()
        compose.onNodeWithText("取消").assertIsDisplayed()
        compose.onNodeWithText("应用").assertIsDisplayed()
        assertEquals(
            footerTop,
            compose.onNodeWithText("应用").fetchSemanticsNode().boundsInRoot.top,
            1f,
        )

        compose.runOnUiThread { compose.activity.setContent {} }
        compose.waitForIdle()
    }
}
