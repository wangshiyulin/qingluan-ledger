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
@Config(sdk = [35], qualifiers = "w390dp-h760dp-night-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WaveUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun flingOncePerMonth() {
        compose.waitUntil(15000) {
            compose.onAllNodesWithTag("month-strip").fetchSemanticsNodes().isNotEmpty()
        }
        val month = java.time.YearMonth.now()
        fun checkMonth(offset: Long) {
            compose.onNodeWithText("${month.plusMonths(offset).monthValue}月").assertExists()
        }
        val strip = compose.onNodeWithTag("month-strip")
        strip.performScrollToIndex(10)
        strip.performTouchInput { swipeLeft(durationMillis = 140) }
        checkMonth(0)
        strip.performScrollToIndex(10)
        strip.performTouchInput { swipeRight(durationMillis = 140) }
        checkMonth(0)
        strip.performScrollToIndex(month.lengthOfMonth() - 1)
        strip.performTouchInput { swipeLeft(durationMillis = 900) }
        checkMonth(0)
        compose.onNodeWithTag("month-strip").performTouchInput { swipeLeft(durationMillis = 140) }
        checkMonth(1)
        compose.onNodeWithTag("ledger-day-1").assertIsDisplayed()
        compose.onNodeWithTag("month-strip").performTouchInput { swipeRight(durationMillis = 140) }
        checkMonth(0)
    }
}
