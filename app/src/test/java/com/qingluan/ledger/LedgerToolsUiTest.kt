package com.qingluan.ledger

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h740dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LedgerToolsUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun templatePrefillsAndManualCategoryWins() {
        val vm = ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(15000) {
            compose.onAllNodesWithTag("entry-button").fetchSemanticsNodes().isNotEmpty() &&
                vm.categories.value.size >= 5
        }
        val cats = vm.categories.value.filter { it.type == "EXPENSE" }
        val template = BillTemplate("通勤卡", "EXPENSE", cats[1].name, "CNY", 1250, "站台", "", "")
        val rule = MatchRule("地铁", "EXPENSE", cats[2].name)
        runBlocking {
            vm.updateTools { it.copy(templates = it.templates + template, rules = it.rules + rule) }
        }
        try {
            compose.onNodeWithTag("entry-button").performClick()
            val note = compose.onNodeWithTag("entry-note")
            note.performTextInput("地铁")
            compose.onNodeWithTag("entry-category-" + cats[2].id).assertIsSelected()
            compose.onNodeWithTag("entry-category-" + cats[0].id).performClick()
            note.performTextInput("票")
            compose.onNodeWithTag("entry-category-" + cats[0].id).assertIsSelected()
            compose.onNodeWithContentDescription("常用模板").performClick()
            compose.onNodeWithText("通勤卡").performClick()
            compose.onNodeWithTag("entry-category-" + cats[1].id).assertIsSelected()
            compose.onNodeWithTag("entry-amount").assertTextEquals("12.50")
        } finally {
            runBlocking {
                vm.updateTools {
                    it.copy(templates = it.templates - template, rules = it.rules - rule)
                }
            }
        }
    }
}
