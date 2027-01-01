package com.qingluan.ledger

import androidx.activity.compose.setContent
import androidx.compose.material3.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h900dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Release115UiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun dayWheelClampsLeapFebruary() {
        var result: LocalDate? = null
        compose.runOnUiThread {
            compose.activity.setContent {
                MaterialTheme { AppDateDialog(LocalDate.of(2024, 1, 31), {}) { result = it } }
            }
        }
        compose.onNodeWithText("今天").assertExists()
        listOf("昨天", "前天").forEach { compose.onNodeWithText(it).assertDoesNotExist() }
        compose.onNodeWithTag("month-wheel").performScrollToIndex(1)
        compose.onNodeWithTag("period-day-29").assertIsSelected()
        compose.onNodeWithTag("year-wheel").performScrollToIndex(125)
        compose.onNodeWithTag("period-day-28").assertIsSelected()
        compose.onNodeWithText("确定").performClick()
        compose.waitForIdle()
        assertEquals(LocalDate.of(2025, 2, 28), result)
    }

    @Test
    fun privacyRequiresSuccessToRevealAndDisable() {
        val first = AmountPrivacy(compose.activity)
        first.configure(AmountMethod.Credential, false)
        first.complete(false)
        assertNull(first.method)
        first.configure(AmountMethod.Credential, false)
        first.complete(true)
        first.change(true)
        val restored = AmountPrivacy(compose.activity)
        assertTrue(restored.hidden(false))
        var persisted = false
        restored.change(false) { persisted = true }
        assertEquals(AmountMethod.Credential, restored.requested)
        restored.complete(false)
        assertFalse(persisted)
        assertTrue(restored.hidden(false))
        restored.configure(null, true)
        restored.complete(false)
        assertEquals(AmountMethod.Credential, restored.method)
        restored.change(false) { persisted = true }
        restored.complete(true)
        assertTrue(persisted)
        assertFalse(restored.hidden(false))
        restored.configure(null, false)
        restored.complete(true)
        assertNull(AmountPrivacy(compose.activity).method)
    }

    @Test
    fun monthSelectionAndCurrencyDisplayStayReadable() {
        var result: LocalDate? = null
        compose.runOnUiThread {
            compose.activity.setContent {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    PeriodPicker(LocalDate.of(2026, 11, 1), "month", {}, { result = it })
                }
            }
        }
        compose.onNodeWithTag("period-month-11").assertIsSelected()
        compose.onNodeWithTag("period-month-10").assertIsNotSelected()
        compose.onNodeWithTag("period-month-10").performClick()
        compose.onNodeWithTag("period-month-10").assertIsSelected()
        compose.onNodeWithTag("year-wheel").performScrollToIndex(125)
        compose.onNodeWithTag("period-year-2025").assertIsSelected()
        compose.onNodeWithText("确定").performClick()
        compose.waitForIdle()
        assertEquals(LocalDate.of(2025, 10, 1), result)
        assertEquals("🇨🇳 CNY", currencyLabel("CNY"))
        assertEquals("🇺🇸 USD", currencyLabel("USD"))
        assertEquals("🌐 XAU", currencyLabel("XAU"))
        assertEquals("¥", currencyPrefix("CNY"))
        assertEquals("🇺🇸 USD", currencyPrefix("USD"))
    }

    @Test
    fun categoryPickerKeepsItsBoundsAcrossUnequalTypesAndScrollsBeyondTwelve() {
        val cats =
            (1..18).map { Category(it.toLong(), "支出$it", "EXPENSE", "food") } +
                (101..105).map { Category(it.toLong(), "收入$it", "INCOME", "salary") }
        compose.runOnUiThread {
            compose.activity.setContent {
                MaterialTheme {
                    CompositionLocalProvider(LocalEffects provides UiEffects(motion = false)) {
                        EntrySheet({}) {
                            EntryPanel(
                                null,
                                LocalDate.now(),
                                cats,
                                false,
                                onManage = {},
                                save = {},
                            )
                        }
                    }
                }
            }
        }
        val before = compose.onNodeWithTag("entry-panel").fetchSemanticsNode().boundsInRoot
        val grid = compose.onNodeWithTag("entry-category-grid").fetchSemanticsNode().boundsInRoot
        for (id in 1..12) compose.onNodeWithTag("entry-category-$id").assertIsDisplayed()
        compose.onNodeWithText("收入").performClick()
        val after = compose.onNodeWithTag("entry-panel").fetchSemanticsNode().boundsInRoot
        val incomeGrid =
            compose.onNodeWithTag("entry-category-grid").fetchSemanticsNode().boundsInRoot
        assertEquals(before.top, after.top, 1f)
        assertEquals(before.height, after.height, 1f)
        assertEquals(grid.height, incomeGrid.height, 1f)
        for (id in 101..105) compose.onNodeWithTag("entry-category-$id").assertIsDisplayed()
        compose.onNodeWithText("支出").performClick()
        compose.onNodeWithTag("entry-category-grid").performScrollToIndex(17)
        compose.onNodeWithTag("entry-category-18").assertIsDisplayed()
        compose.onNodeWithTag("entry-category-18").performClick()
        compose.onNodeWithText("完成").assertExists()
    }

    @Test
    fun centerButtonOpensEntryWhilePeriodsRemainSelectable() {
        compose.waitUntil(10000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            compose.onAllNodesWithTag("entry-button").fetchSemanticsNodes().isNotEmpty()
        }
        val bounds = compose.onNodeWithTag("entry-button").fetchSemanticsNode().boundsInRoot
        assertEquals(68f * compose.activity.resources.displayMetrics.density, bounds.width, 1f)
        compose.onNodeWithTag("entry-button").performClick()
        compose.waitUntil(10000) { compose.onNodeWithTag("entry-category-grid").isDisplayed() }
        compose.onNodeWithTag("entry-category-grid").assertIsDisplayed()
        compose.onNodeWithText("取消").assertDoesNotExist()
        // The grid is composed before Room finishes loading the category rows.
        val dining = compose.onNode(hasText("餐饮") and hasAnyAncestor(hasTestTag("entry-panel")))
        compose.waitUntil(10000) { dining.isDisplayed() }
        dining.performClick()
        val note = compose.onNodeWithTag("entry-note")
        note.performTextReplacement("测试备注")
        note.assertTextContains("测试备注")
        assertTrue(
            note.fetchSemanticsNode().boundsInRoot.height <=
                56f * compose.activity.resources.displayMetrics.density
        )
        note.performClick().assertIsFocused()
        compose.onNodeWithText("7").performTouchInput { click() }
        note.assertIsNotFocused().assertTextContains("测试备注")
        compose.onNodeWithTag("entry-amount").assertTextEquals("7")
        note.performClick().performImeAction()
        compose.onNodeWithContentDescription("关闭记账").performClick()
        compose.onNodeWithText("统计").performClick()
        compose.onNodeWithTag("insight-period-year").performClick().assertIsSelected()
        compose.onNodeWithTag("insight-period-all").assertDoesNotExist()
        compose.onNodeWithTag("insight-period-month").performClick().assertIsSelected()
    }
}
