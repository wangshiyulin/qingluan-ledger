package com.qingluan.ledger

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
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
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CategoryEditorUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun editUsesColorIconAndStatisticsDraftUntilSave() {
        val original = Category(1, "餐饮", "EXPENSE", "food")
        var saved: Category? = null
        val vm = androidx.lifecycle.ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(10000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            vm.categories.value.isNotEmpty()
        }
        compose.waitForIdle()
        compose.runOnUiThread {
            compose.activity.setContent {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    Spacer(Modifier.fillMaxSize())
                    var open by remember { mutableStateOf(true) }
                    if (open)
                        CategoryEditorDialog(original, { open = false }) {
                            saved = it
                            open = false
                        }
                }
            }
        }
        compose.onNodeWithTag("category-exclude-stats").performClick()
        compose.onNodeWithText("背景颜色").performScrollTo().performClick()
        compose.onNodeWithTag("category-color-blue").performScrollTo().performClick()
        compose.onNodeWithText("完成").performClick()
        compose.onNodeWithTag("category-icon-search").assertDoesNotExist()
        compose.onNodeWithTag("category-icon-grid").performScrollTo()
        compose
            .onNodeWithTag("category-icon-grid")
            .performScrollToNode(hasTestTag("category-icon-repayment"))
        compose.onNodeWithTag("category-icon-repayment").assertIsDisplayed().performClick()
        compose.onNodeWithTag("category-icon-repayment").assertIsSelected()
        compose.runOnIdle {
            assertNull(saved)
            assertEquals("auto", original.colorKey)
        }
        compose.onNodeWithText("保存").performClick()
        compose.runOnIdle {
            assertEquals("blue", saved?.colorKey)
            assertEquals("repayment", saved?.iconKey)
            assertEquals(true, saved?.excludeStats)
            assertEquals(original.id, saved?.id)
        }
    }

    @Test
    fun newIncomeCategoryHasColorButNoExpenseSwitchAndCancelDoesNotSave() {
        var saved: Category? = null
        var cancelled = false
        val vm = androidx.lifecycle.ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(10000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            vm.categories.value.isNotEmpty()
        }
        compose.waitForIdle()
        compose.runOnUiThread {
            compose.activity.setContent {
                MaterialTheme {
                    Spacer(Modifier.fillMaxSize())
                    var open by remember { mutableStateOf(true) }
                    if (open)
                        CategoryEditorDialog(
                            Category(name = "", type = "INCOME"),
                            {
                                open = false
                                cancelled = true
                            },
                        ) {
                            saved = it
                        }
                }
            }
        }
        compose.onNodeWithTag("category-exclude-stats").assertDoesNotExist()
        compose.onNodeWithText("保存").assertIsNotEnabled()
        compose.onNodeWithTag("category-name").performTextReplacement("临时收入")
        compose.onNodeWithText("背景颜色").performScrollTo().assertExists()
        compose.onNodeWithText("取消").performClick()
        compose.runOnIdle {
            assertTrue(cancelled)
            assertNull(saved)
        }
    }
}
