package com.qingluan.ledger

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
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
@Config(sdk = [35], qualifiers = "w360dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Navigation120Test {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun centerEntryAndWalletTab() {
        compose.waitUntil(10000) {
            compose.onAllNodesWithTag("entry-button").fetchSemanticsNodes().isNotEmpty()
        }
        val bar = compose.onNodeWithTag("ledger-navigation").fetchSemanticsNode().boundsInRoot
        val add = compose.onNodeWithTag("entry-button").fetchSemanticsNode().boundsInRoot
        val asset = compose.onNodeWithText("钱包").fetchSemanticsNode().boundsInRoot
        assertEquals(bar.center.x,add.center.x,2f)
        assertTrue(add.right <= bar.right)
        assertTrue(add.top < asset.top)
        compose.onNodeWithText("钱包").performClick()
        compose
            .onNode(hasText("钱包") and hasAnyAncestor(hasTestTag("ledger-navigation")))
            .assertIsSelected()
        compose.onNode(hasText("钱包") and !hasClickAction()).assertIsDisplayed()
        compose.onNodeWithTag("page-back").assertDoesNotExist()
        compose.onNodeWithText("我的").performClick()
        compose.onNode(hasText("钱包") and !hasClickAction()).assertDoesNotExist()
        compose.onNodeWithText("账单管理").performScrollTo().performClick()
        compose.onNodeWithTag("ledger-navigation").assertDoesNotExist()
        val heading = compose.onNodeWithText("账单管理").fetchSemanticsNode().boundsInRoot
        val firstRow = compose.onNodeWithText("账单待办").fetchSemanticsNode().boundsInRoot
        compose.onNodeWithText("列表显示").performScrollTo().performClick()
        val next = compose.onNodeWithText("列表显示").fetchSemanticsNode().boundsInRoot
        assertEquals(heading.left, next.left, 1f)
        assertEquals(heading.top, next.top, 1f)
        assertEquals(
            firstRow.top,
            compose.onNodeWithText("列表密度").fetchSemanticsNode().boundsInRoot.top,
            1f,
        )
        compose.onNodeWithTag("page-back").performClick()
        compose.onNodeWithTag("page-back").performClick()
        compose.onNode(hasText("我的") and isSelected()).assertIsSelected()
    }

    @Test
    fun planActionsKeepOrderAndHandlers() {
        val hits = mutableListOf<Int>()
        compose.runOnUiThread {
            compose.activity.setContent {
                MaterialTheme {
                    Column {
                        PlanActions(
                            true,
                            due = true,
                            edit = { hits.add(1) },
                            toggle = { hits.add(2) },
                            delete = { hits.add(3) },
                            confirm = { hits.add(4) },
                            skip = { hits.add(5) },
                        )
                    }
                }
            }
        }
        val bounds =
            listOf("编辑", "暂停", "删除", "确认入账", "跳过本期").map {
                val node = compose.onNodeWithText(it)
                node.assertIsDisplayed().performClick()
                node.fetchSemanticsNode().boundsInRoot
            }
        assertEquals((1..5).toList(), hits)
        assertEquals(bounds[0].width, bounds[2].width, 1f)
        assertEquals(bounds[3].width, bounds[4].width, 1f)
        assertTrue(bounds[3].top >= bounds[0].bottom)
    }
}
