package com.qingluan.ledger

import androidx.activity.compose.setContent
import androidx.compose.material3.*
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
class EntryCurrencyUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun searchAndChooseCurrencyWhileEnteringAmount() {
        var saved: Entry? = null
        compose.runOnUiThread {
            compose.activity.setContent {
                MaterialTheme {
                    EntrySheet({}) {
                        EntryPanel(
                            null,
                            LocalDate.now(),
                            listOf(Category(1L, "餐饮", "EXPENSE", "food")),
                            false,
                            onManage = {},
                            save = { saved = it },
                        )
                    }
                }
            }
        }
        compose.onNodeWithText("5").performClick()
        compose.onNodeWithText(currencyLabel("CNY")).performClick()
        compose.onNodeWithTag("currency-search").performTextInput("USD")
        compose.onNode(hasText("USD") and isSelectable()).performClick()
        compose.onNodeWithText(currencyLabel("USD")).assertExists()
        compose.onNodeWithText("完成").performClick()
        compose.runOnIdle {
            assertEquals("USD", saved?.currencyCode)
            assertEquals(500L, saved?.amount)
        }
    }
}
