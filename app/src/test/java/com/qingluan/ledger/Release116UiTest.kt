package com.qingluan.ledger

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.IntSize
import java.time.LocalDate
import java.time.ZoneId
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
class Release116UiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun detailsShowsIncomeAndExpenseWithoutATypeSelection() {
        val now =
            LocalDate.now().atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val cats =
            listOf(
                Category(1, "餐饮", "EXPENSE"),
                Category(2, "工资", "INCOME"),
                Category(3, "还款", "EXPENSE", excludeStats = true),
            )
        val rows =
            listOf(
                Entry(1, "EXPENSE", 700, 1, now),
                Entry(2, "INCOME", 100000, 2, now),
                Entry(3, "EXPENSE", 8000, 3, now),
            )
        compose.runOnUiThread {
            compose.activity.setContent {
                MaterialTheme {
                    CompositionLocalProvider(LocalEffects provides UiEffects(motion = false)) {
                        Details(rows, cats, {}, {})
                    }
                }
            }
        }
        compose.onNodeWithTag("bill-row-1").assertIsDisplayed()
        compose.onNodeWithTag("bill-row-2").assertIsDisplayed()
        compose.onNodeWithTag("bill-row-3").assertIsDisplayed()
        assertEquals(Totals(100000, 700), totals(rows, cats))
        val all = BillSearch().predicate()
        assertTrue(rows.all(all))
        val expenses = BillSearch(type = "EXPENSE").predicate()
        assertTrue(expenses(rows[0]))
        assertFalse(expenses(rows[1]))
    }

    @Test
    fun excludingAllUsdBillsKeepsItsZeroCurrencySummary() {
        val cats = listOf(Category(1, "还款", "EXPENSE", excludeStats = true))
        val rows = listOf(Entry(id = 1, amount = 123, categoryId = 1, currencyCode = "USD"))
        compose.runOnUiThread {
            compose.activity.setContent { MaterialTheme { Summary(rows, cats) } }
        }
        compose.onNodeWithText(currencyLabel("USD")).assertIsDisplayed()
        compose.onAllNodesWithText("0.00").assertCountEquals(3)
    }

    @Test
    fun connectedChoicesKeepBoundsWhileChangingSelectionAndSupportAllRoles() {
        compose.runOnUiThread {
            compose.activity.setContent {
                MaterialTheme {
                    CompositionLocalProvider(LocalEffects provides UiEffects(motion = false)) {
                        var choice by remember { mutableStateOf("month") }
                        Column {
                            ConnectedButtonGroup(
                                listOf("month" to "月", "year" to "年", "all" to "全部"),
                                choice,
                                { choice = it },
                                tagPrefix = "test-period-",
                                role = ConnectedRole.Secondary,
                            )
                        }
                    }
                }
            }
        }
        val before = compose.onNodeWithTag("test-period-year").fetchSemanticsNode().boundsInRoot
        compose.onNodeWithTag("test-period-month").assertIsSelected()
        compose.onNodeWithTag("test-period-year").performClick().assertIsSelected()
        val after = compose.onNodeWithTag("test-period-year").fetchSemanticsNode().boundsInRoot
        assertEquals(before, after)
        compose.onNodeWithTag("test-period-all").performClick().assertIsSelected()
    }

    @Test
    fun reducedMotionThemeSwitchKeepsOneLiveContentTree() {
        var controller: ThemeRevealController? = null
        var applied = 0
        var instanceBefore = ""
        var instanceAfter = ""
        compose.runOnUiThread {
            compose.activity.setContent {
                var mode by remember { mutableStateOf("light") }
                ThemeRevealHost(
                    mode,
                    false,
                    {
                        mode = it
                        applied++
                    },
                ) {
                    val instance = remember { java.util.UUID.randomUUID().toString() }
                    val currentController = LocalThemeReveal.current
                    SideEffect { controller = currentController }
                    if (mode == "light") instanceBefore = instance else instanceAfter = instance
                    Text("theme-mode-$mode")
                }
            }
        }
        compose.runOnIdle { controller!!.change(Offset(40f, 40f), "dark") }
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("theme-mode-dark").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("theme-mode-dark").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(1, applied)
            assertEquals(instanceBefore, instanceAfter)
        }
    }

    @Test
    fun revealRadiusCoversTheFarthestWindowCorner() {
        assertEquals(500f, themeRevealRadius(Offset.Zero, IntSize(300, 400)), .001f)
        assertEquals(250f, themeRevealRadius(Offset(150f, 200f), IntSize(300, 400)), .001f)
    }
}
