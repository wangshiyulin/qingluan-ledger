package com.qingluan.ledger

import androidx.compose.material3.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.datastore.preferences.core.edit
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
class FlowSmokeTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun ready() {
        compose.waitUntil(15000) {
            compose.onAllNodesWithTag("entry-button").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun searchAndSkipConfirmation() {
        ready()
        val vm = androidx.lifecycle.ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(30000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            vm.categories.value.size >= 10
        }
        val category = vm.categories.value.first { it.name == "交通" }
        kotlinx.coroutines.runBlocking {
            vm.repository.save(
                Entry(
                    amount = 450,
                    categoryId = category.id,
                    note = "地铁",
                    type = category.type,
                    occurredAt = System.currentTimeMillis(),
                )
            )
        }
        compose.waitUntil(10000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            vm.entries.value.any { it.note == "地铁" }
        }
        compose.onNodeWithContentDescription("搜索").performClick()
        compose.onNodeWithTag("search-island").performTextInput("地铁")
        compose.onNodeWithText("地铁").assertExists()
        compose.onNodeWithContentDescription("关闭搜索").performClick()
        compose.onNodeWithText("我的").performClick()
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("其他设置").performScrollTo().performClick()
        compose.onNodeWithText("删除账单免确认").performClick()
        compose.waitUntil(5000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            vm.experience.value.skipDeleteConfirmation
        }
        compose.onNodeWithContentDescription("返回").performClick()
        compose.onNodeWithContentDescription("返回").performClick()
        compose.onNodeWithText("明细").performClick()
        compose.onNodeWithText("地铁", substring = true).performTouchInput { swipeLeft() }
        compose.waitUntil(8000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            vm.entries.value.none { it.note == "地铁" }
        }
        compose.onNodeWithText("删除这笔账单？").assertDoesNotExist()
        compose.onNodeWithText("撤销").performClick()
        compose.waitUntil(8000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            vm.entries.value.any { it.note == "地铁" }
        }
        compose.onNodeWithText("我的").performClick()
        compose.mainClock.advanceTimeBy(3500)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("个性化").performScrollTo().performClick()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("主币种").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("动态配色").assertDoesNotExist()
        compose.onNodeWithText("主币种").performClick()
        compose.onNodeWithText("搜索币种").assertExists()
    }

    @Test
    fun newShortcuts() {
        ready()
        val context = compose.activity.applicationContext
        kotlinx.coroutines.runBlocking {
            kotlinx.coroutines.withTimeout(15000) {
                context.preferences.edit { it[DesktopEntry.enabledKey] = true }
            }
        }
        fun launch(action: String) {
            compose.runOnUiThread {
                androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                    .callActivityOnNewIntent(
                        compose.activity,
                        android.content.Intent(compose.activity.intent).setAction(action),
                    )
            }
        }
        compose.onNodeWithText("我的").performClick()
        compose.onNodeWithContentDescription("设置").performClick()
        launch(DesktopEntry.transferAction)
        compose.waitUntil(7000) {
            compose.onAllNodesWithText("转出账户").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("关闭记账").performClick()
        launch(DesktopEntry.searchAction)
        compose.waitUntil(7000) {
            compose.onAllNodesWithTag("search-island").fetchSemanticsNodes().isNotEmpty()
        }
    }
}
