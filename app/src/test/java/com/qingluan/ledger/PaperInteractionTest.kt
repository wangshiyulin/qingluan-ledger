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
@Config(sdk = [35], qualifiers = "w390dp-h760dp-night-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PaperInteractionTest {
    @Test
    fun tapSameDayClearsFilterWithoutExtraRow() {
        ready()
        val day = compose.onNodeWithTag("ledger-day-" + java.time.LocalDate.now().dayOfMonth)
        day.performClick().assertIsSelected()
        compose.onNodeWithText("查看整月").assertDoesNotExist()
        day.performClick().assertIsNotSelected()
    }

    @Test
    fun shortListPullsInBothDirections() {
        ready()
        val list = compose.onNodeWithTag("details-page")
        fun y() = compose.onNodeWithTag("detail-period").fetchSemanticsNode().boundsInRoot.top
        for (sign in listOf(1f, -1f)) {
            val old = y()
            list.performTouchInput {
                down(center)
                repeat(6) { moveBy(androidx.compose.ui.geometry.Offset(0f, sign * 28f), 25L) }
            }
            compose.waitForIdle()
            val delta = y() - old
            list.performTouchInput { up() }
            assertTrue("drag $sign moved $delta", delta * sign > 5f)
            assertEquals(old, y(), 1f)
        }
    }

    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun ready() {
        compose.waitUntil(15000) {
            compose.onAllNodesWithTag("entry-button").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun dragToEitherSideOfAddButtonKeepsLastTab() {
        ready()
        val bar = compose.onNodeWithTag("ledger-navigation")
        bar.performTouchInput { swipe(center.copy(x = width * .14f), center, 350) }
        compose.onNode(hasText("统计") and hasClickAction()).assertIsSelected()
        bar.performTouchInput { swipe(center.copy(x = width * .86f), center, 350) }
        compose.onNode(hasText("钱包") and hasClickAction()).assertIsSelected()
        compose.onNodeWithTag("entry-button").assertIsDisplayed()
    }

    @Test
    fun dragEntryAcrossTypes() {
        ready()
        compose.onNodeWithTag("entry-button").performClick()
        val track = compose.onNodeWithTag("entry-types", useUnmergedTree = true)
        track.performTouchInput { swipe(centerLeft, center, 350) }
        compose.onNodeWithText("收入").assertIsSelected()
        track.performTouchInput { swipe(center, centerRight, 350) }
        compose.onNodeWithText("转账").assertIsSelected()
        track.performTouchInput { swipe(centerRight, center, 350) }
        compose.onNodeWithText("收入").assertIsSelected()
    }

    @Test
    fun thumbnailAndPreview() {
        val bmp =
            android.graphics.Bitmap.createBitmap(900, 600, android.graphics.Bitmap.Config.ARGB_8888)
        bmp.eraseColor(android.graphics.Color.BLUE)
        val out = java.io.ByteArrayOutputStream()
        bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
        val raw = android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)
        compose.runOnUiThread {
            compose.activity.setContent { MaterialTheme { ReceiptSelector(raw) {} } }
        }
        fun waitImage(name: String) {
            compose.waitUntil(9000) {
                compose.onAllNodesWithContentDescription(name).fetchSemanticsNodes().isNotEmpty()
            }
        }
        waitImage("管理票据，1张")
        compose.onNodeWithContentDescription("管理票据，1张").performClick()
        waitImage("票据1")
        compose.onNodeWithContentDescription("票据1").assertIsDisplayed().performClick()
        waitImage("票据图片")
        compose.onNodeWithContentDescription("票据图片").assertIsDisplayed()
    }

    @Test
    fun unsupportedLauncherShowsGuide() {
        ready()
        compose.onNodeWithText("我的").performClick()
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("其他设置").performScrollTo().performClick()
        compose.onNodeWithText("添加桌面小组件").performScrollTo().performClick()
        compose.onNodeWithText("今日速记").performClick()
        compose.onNodeWithText("添加到桌面").performClick()
        compose.onNodeWithText("手动添加小组件").assertExists()
    }
}
