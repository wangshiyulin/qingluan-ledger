package com.qingluan.ledger

import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.*

abstract class LedgerScenarios {
    @get:Rule(order = 0)
    val cleanState =
        object : org.junit.rules.ExternalResource() {
            override fun before() {
                val context =
                    androidx.test.core.app.ApplicationProvider.getApplicationContext<
                        android.content.Context
                    >()
                kotlinx.coroutines.runBlocking {
                    val repository = Repository(context)
                    repository.dao.clearJournal()
                    repository.dao.clearInstallments()
                    repository.dao.clearRecurring()
                    repository.dao.clearTrash()
                    repository.dao.clear()
                    repository.dao.clearCategories()
                    repository.db.close()
                }
                kotlinx.coroutines.runBlocking {
                    context.preferences.updateData {
                        androidx.datastore.preferences.core.emptyPreferences()
                    }
                }
            }
        }
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun resetRunningRepository() {
        val vm = androidx.lifecycle.ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(10000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            vm.categories.value.isNotEmpty()
        }
        kotlinx.coroutines.runBlocking {
            vm.repository.dao.clearInstallments()
            vm.repository.dao.clearRecurring()
            vm.repository.dao.clearTrash()
            vm.repository.dao.clear()
        }
        compose.waitUntil(10000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            vm.entries.value.isEmpty()
        }
        compose.onNodeWithText("暂无账单").assertExists()
    }

    @After
    fun disposeModalRoots() {
        compose.mainClock.autoAdvance = true
        compose.runOnUiThread { compose.activity.setContent {} }
        compose.waitForIdle()
    }

    @Test
    fun compactPagesAndSettingsNavigation() {
        compose.onNodeWithTag("detail-period").assertExists()
        compose.onNodeWithText("暂无账单").assertExists()
        compose.onNodeWithText("把日子，记得清楚").assertDoesNotExist()
        compose.onNodeWithContentDescription("记账").clickNode()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("餐饮").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("分类管理").clickNode()
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNode(hasText("餐饮") and hasAnyAncestor(hasTestTag("entry-panel"))).clickNode()
        compose.onNodeWithText("2").clickNode()
        compose.onNodeWithTag("entry-note").performTextInput("午饭")
        compose.onNode(hasText("支出") and hasClickAction()).clickNode()
        compose.onNodeWithContentDescription("分类管理").clickNode()
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNode(hasText("餐饮") and hasAnyAncestor(hasTestTag("entry-panel"))).clickNode()
        compose.onNodeWithTag("entry-amount").assertTextEquals("2")
        compose.onNodeWithText("午饭").assertExists()
        cancelOverlay()
        compose.onNodeWithText("统计").clickNode()
        compose.onNodeWithText("每一笔，都有迹可循").assertDoesNotExist()
        compose.onNodeWithText("我的").clickNode()
        compose.onNodeWithContentDescription("设置").clickNode()
        compose.onNodeWithText("浅色模式").assertDoesNotExist()
        compose.onNodeWithText("个性化").scrollIfNeeded().clickNode()
        compose.onNodeWithText("外观模式").clickNode()
        compose.onNodeWithText("浅色模式").clickNode()
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNodeWithText("数据管理").scrollIfNeeded().clickNode()
        compose.onNodeWithText("导出").assertExists()
    }

    @Test
    fun popupEntryCrud() {
        compose.onNodeWithContentDescription("记账").clickNode()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("餐饮").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasText("餐饮") and hasAnyAncestor(hasTestTag("entry-panel"))).clickNode()
        listOf("1", "2", ".", "3", "4").forEach { compose.onNodeWithText(it).clickNode() }
        compose.onNodeWithText("完成").clickNode()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("−12.34").fetchSemanticsNodes().isNotEmpty()
        }
        dismissSnackbar()
        compose.onNodeWithText("统计").clickNode()
        compose.onNodeWithTag("insight-type").assertExists()
        compose.onNodeWithText("对比").assertDoesNotExist()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("分类排行"))
        compose.onNodeWithText("分类排行").assertExists()
        compose.onNodeWithContentDescription("分类占比").clickNode()
        compose.onNodeWithText("总计").scrollIfNeeded().assertExists()
        compose.onNodeWithContentDescription("分类列表").assertExists()
        compose.onNodeWithText("100.0%").scrollIfNeeded().assertExists()
        compose.onNodeWithText("明细").clickNode()
        compose.onNodeWithTag("details-page").performScrollToNode(hasText("−12.34"))
        compose.onNodeWithText("−12.34").clickNode()
        compose.onNodeWithTag("entry-amount").assertTextEquals("12.34")
        compose.onNodeWithContentDescription("删除一位").performTouchInput { longClick() }
        listOf("5", "6", ".", "7", "8").forEach { compose.onNodeWithText(it).clickNode() }
        compose.onNodeWithText("完成").clickNode()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("−56.78").fetchSemanticsNodes().isNotEmpty()
        }
        dismissSnackbar()
        compose.onNodeWithTag("details-page").performScrollToNode(hasText("−56.78"))
        compose.onNodeWithText("−56.78").performTouchInput { swipeLeft() }
        compose.onNodeWithText("删除").clickNode()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("暂无账单").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun categoryGridDragPersistsAndMenuOpens() {
        compose.onNodeWithText("我的").clickNode()
        compose.onNodeWithContentDescription("设置").clickNode()
        compose.onNodeWithText("分类管理").clickNode()
        compose.waitUntil(5000) {
            compose.onAllNodesWithContentDescription("餐饮").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("餐饮").performTouchInput {
            down(center)
            advanceEventTime(700)
            moveBy(androidx.compose.ui.geometry.Offset(width.toFloat(), 0f), 100)
            up()
        }
        compose.waitUntil(5000) {
            compose.onNodeWithContentDescription("餐饮").fetchSemanticsNode().boundsInRoot.left >
                compose.onNodeWithContentDescription("购物").fetchSemanticsNode().boundsInRoot.left
        }
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNodeWithText("分类管理").clickNode()
        compose.waitUntil(5000) {
            compose.onNodeWithContentDescription("餐饮").fetchSemanticsNode().boundsInRoot.left >
                compose.onNodeWithContentDescription("购物").fetchSemanticsNode().boundsInRoot.left
        }
        compose.onNodeWithContentDescription("餐饮").clickNode()
        compose.onNodeWithText("编辑").assertExists()
        compose.onNodeWithText("删除").assertExists()
    }

    @Test
    fun filterDropdownAndMigrationGrid() {
        compose.onNodeWithContentDescription("搜索").clickNode()
        compose.onNodeWithContentDescription("筛选").clickNode()
        compose.onNodeWithText("收支类型").clickNode()
        compose.onNode(hasText("支出") and hasAnyAncestor(hasTestTag("option-menu"))).clickNode()
        compose.onNodeWithText("分类").clickNode()
        // The drag scenario can change the persisted order. Compare with the active ledger.
        val model =
            androidx.lifecycle.ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        val expenses = model.categories.value.filter { it.type == "EXPENSE" }
        val firstTwo =
            expenses.take(2).map {
                compose
                    .onNode(hasText(it.name) and hasAnyAncestor(hasTestTag("field-menu")))
                    .fetchSemanticsNode()
                    .boundsInRoot
            }
        Assert.assertEquals(2, firstTwo.size)
        Assert.assertTrue("菜单顺序 $firstTwo", firstTwo[0].top < firstTwo[1].top)
        compose
            .onNode(hasScrollToIndexAction() and hasAnyAncestor(hasTestTag("field-menu")))
            .performScrollToNode(hasText("购物"))
        compose.onNode(hasText("购物") and hasAnyAncestor(hasTestTag("field-menu"))).clickNode()
        compose.onNode(hasText("分类") and hasText("购物")).assertExists()
        compose.onNodeWithText("重置").clickNode()
        compose.onNodeWithText("应用").clickNode()
        compose.onNodeWithText("我的").clickNode()
        compose.onNodeWithContentDescription("设置").clickNode()
        compose.onNodeWithText("分类管理").clickNode()
        compose.waitUntil(5000) {
            compose.onAllNodesWithContentDescription("餐饮").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("餐饮").clickNode()
        compose.onNodeWithText("删除").clickNode()
        val targets =
            expenses
                .filterNot { it.name == "餐饮" }
                .take(2)
                .map {
                    compose
                        .onNode(hasText(it.name) and hasAnyAncestor(isDialog()))
                        .fetchSemanticsNode()
                        .boundsInRoot
                }
        Assert.assertEquals(targets[0].top, targets[1].top, 4f)
        Assert.assertTrue(targets[0].left < targets[1].left)
        cancelOverlay()
    }

    @Test
    fun immediateNavigationFabAndThemedDates() {
        compose.onNodeWithText("记账").assertDoesNotExist()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("我的").performSemanticsAction(SemanticsActions.OnClick) { it() }
        compose.onNode(hasText("明细") and hasClickAction()).performSemanticsAction(
            SemanticsActions.OnClick
        ) {
            it()
        }
        compose.mainClock.advanceTimeBy(400)
        compose.onNodeWithTag("detail-period").assertExists()
        compose.onNodeWithContentDescription("设置").assertDoesNotExist()
        compose.onNodeWithText("我的").clickNode()
        compose.mainClock.advanceTimeBy(400)
        compose.onNodeWithContentDescription("设置").assertExists()
        compose.onNodeWithText("统计").clickNode()
        compose.mainClock.advanceTimeBy(400)
        compose.onNodeWithContentDescription("设置").assertDoesNotExist()
        compose.onNodeWithTag("insight-type").assertExists()
        compose.mainClock.autoAdvance = true

        repeat(3) {
            compose.onNodeWithText("我的").performClick()
            compose.onNodeWithContentDescription("设置").assertExists()
            compose.onNodeWithText("统计").performClick()
            compose.onNodeWithTag("insight-type").assertExists()
            compose.onNodeWithText("明细").performClick()
            compose.onNodeWithTag("detail-period").assertExists()
        }
        compose.onNodeWithContentDescription("记账").performClick()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("餐饮").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasText("餐饮") and hasAnyAncestor(hasTestTag("entry-panel"))).clickNode()
        compose.onNodeWithTag("entry-date").clickNode()
        compose.onNodeWithTag("app-date-picker").assertExists()
        compose.onNodeWithText("确定").clickNode()
        cancelOverlay()
    }

    @Test
    fun monthYearSearchAndPersonalization() {
        compose.onNodeWithTag("detail-period").clickNode()
        compose.onNodeWithTag("month-wheel").assertExists()
        cancelOverlay()
        compose.onNodeWithContentDescription("搜索").clickNode()
        compose.onNodeWithTag("search-island").assertExists()
        compose.onNodeWithContentDescription("关闭搜索").clickNode()
        compose.onNodeWithText("统计").clickNode()
        compose.onNodeWithText("年").clickNode()
        compose.onNodeWithText("月均").assertExists()
        compose
            .onNode(hasText(java.time.LocalDate.now().year.toString()) and hasClickAction())
            .clickNode()
        compose.onNodeWithTag("year-wheel").assertExists()
        cancelOverlay()
        compose.onNodeWithText("更多", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("我的").clickNode()
        compose.onNodeWithContentDescription("设置").clickNode()
        compose.onNodeWithText("个性化").scrollIfNeeded().clickNode()
        compose.onNodeWithText("灵动效果").assertDoesNotExist()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("操作反馈"))
        compose.onNodeWithText("操作反馈").scrollIfNeeded().clickNode()
        compose.onNodeWithText("触觉反馈").clickNode()
        waitForOff("触觉反馈")
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNodeWithText("液态材质").assertDoesNotExist()
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNodeWithText("个性化").scrollIfNeeded().clickNode()
        compose.onNodeWithText("灵动效果").assertDoesNotExist()
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNodeWithContentDescription("返回").assertDoesNotExist()
        compose.onNodeWithText("明细").clickNode()
        compose.onNodeWithContentDescription("记账").clickNode()
        compose.onNode(hasText("餐饮") and hasAnyAncestor(hasTestTag("entry-panel"))).clickNode()
        compose.onNodeWithTag("entry-amount").assertExists()
        cancelOverlay()
    }

    @Test
    fun nonCnyEntryKeepsItsCurrencyAndPrecision() {
        compose.onNodeWithContentDescription("记账").clickNode()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("餐饮").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasText("餐饮") and hasAnyAncestor(hasTestTag("entry-panel"))).clickNode()
        compose
            .onNode(hasText(currencyLabel("CNY")) and hasAnyAncestor(hasTestTag("entry-panel")))
            .clickNode()
        compose.onNodeWithTag("currency-search").performTextInput("KWD")
        compose
            .onNode(
                hasText("KWD", substring = true) and
                    hasAnyAncestor(isPopup()) and
                    hasClickAction() and
                    !hasSetTextAction()
            )
            .clickNode()
        listOf("1", ".", "2", "3", "4").forEach { compose.onNodeWithText(it).clickNode() }
        compose.onNodeWithText("完成").clickNode()
        compose.waitUntil(5000) {
            compose
                .onAllNodesWithText("${currencyLabel("KWD")} −1.234")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        dismissSnackbar()
        compose
            .onNodeWithTag("details-page")
            .performScrollToNode(hasText("${currencyLabel("KWD")} −1.234"))
        compose.onNodeWithText("${currencyLabel("KWD")} −1.234").assertExists()
        compose.onNodeWithText("统计").clickNode()
        compose.onNodeWithText("${currencyPrefix("KWD")} 1.234").assertExists()
    }

    @Test
    open fun requestedLayoutProfileAndMixedCurrency() {
        compose.onNodeWithText("CNY").assertDoesNotExist()
        compose.waitUntil(5000) {
            androidx.lifecycle
                .ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
                .categories
                .value
                .isNotEmpty()
        }
        val vm = androidx.lifecycle.ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        val category = vm.categories.value.first { it.type == "EXPENSE" }
        kotlinx.coroutines.runBlocking {
            vm.repository.save(Entry(amount = 100, categoryId = category.id))
            vm.repository.save(Entry(amount = 200, categoryId = category.id, currencyCode = "USD"))
        }
        compose.waitUntil(5000) {
            compose
                .onAllNodesWithText("${currencyLabel("USD")} −2.00")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose.onNodeWithText("入 0.00 · 出 1.00").assertDoesNotExist()
        compose.onNodeWithText("我的").clickNode()
        compose.onNodeWithText("已记账", substring = true).assertExists()
        compose
            .onNode(hasText("已记账", substring = true) and hasText("2 笔", substring = true))
            .assertExists()
        compose.onNodeWithTag("profile-avatar").clickNode()
        compose.onNodeWithText("相册").assertExists()
        compose.onNodeWithText("拍照").assertExists()
        compose.onNodeWithTag("profile-nickname").performTextInput("小青")
        compose.onNodeWithText("保存").clickNode()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("小青").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("统计").clickNode()
        compose.onNodeWithText("CNY").assertDoesNotExist()
        listOf("周", "自选").forEach { compose.onNodeWithText(it).assertDoesNotExist() }
        compose.onNodeWithTag("insight-type").assertExists()
        compose
            .onNode(hasScrollToIndexAction())
            .performScrollToNode(hasText("${currencyPrefix("USD")} 2.00"))
        compose.onNodeWithText("${currencyPrefix("USD")} 2.00").assertExists()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        compose.onNodeWithText("年").clickNode()
        compose
            .onNode(hasText(java.time.LocalDate.now().year.toString()) and hasClickAction())
            .clickNode()
        compose.onNodeWithTag("year-wheel").assertExists()
        val year = java.time.LocalDate.now().year
        val a =
            compose
                .onNodeWithTag("period-year-$year")
                .assertIsSelected()
                .fetchSemanticsNode()
                .boundsInRoot
        val b = compose.onNodeWithTag("period-year-${year + 1}").fetchSemanticsNode().boundsInRoot
        Assert.assertTrue(b.top > a.top)
        Assert.assertTrue(a.height <= 50f * compose.activity.resources.displayMetrics.density)
        cancelOverlay()
        compose.onNodeWithText("我的").clickNode()
        compose.onNodeWithText("小青").assertExists()
    }

    @Test
    open fun swipeEditAndThemeDialog() {
        compose.onNodeWithContentDescription("记账").clickNode()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("餐饮").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasText("餐饮") and hasAnyAncestor(hasTestTag("entry-panel"))).clickNode()
        listOf("1", "2", ".", "3", "4").forEach { compose.onNodeWithText(it).clickNode() }
        compose.onNodeWithText("完成").clickNode()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("−12.34").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("−12.34").clickNode()
        compose.onNodeWithTag("entry-amount").assertTextEquals("12.34")
        compose.onNodeWithText("编辑").assertDoesNotExist()
        cancelOverlay()
        compose.onNodeWithText("−12.34").performTouchInput {
            swipe(center, center + androidx.compose.ui.geometry.Offset(-32f, 0f), 200)
        }
        compose.onNodeWithText("删除这笔账单？").assertDoesNotExist()
        compose.onNodeWithText("−12.34").performTouchInput { swipeLeft() }
        compose.onNodeWithText("−12.34").assertExists()
        compose.onNodeWithText("删除这笔账单？").assertExists()
        cancelOverlay()
        compose.onNodeWithText("−12.34").assertExists()
        compose.onNodeWithContentDescription("删除账单").assertDoesNotExist()
        compose.onNodeWithText("−12.34").performTouchInput { swipeLeft() }
        compose.onNodeWithText("删除").clickNode()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("暂无账单").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("我的").clickNode()
        compose.onNodeWithContentDescription("设置").clickNode()
        compose.onNodeWithText("外观设置").assertDoesNotExist()
        compose.onNodeWithText("个性化").scrollIfNeeded().clickNode()
        compose.onNodeWithText("外观模式").clickNode()
        compose.onNode(hasText("深色模式") and isSelectable()).clickNode()
        val themeVm =
            androidx.lifecycle.ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(5000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            themeVm.theme.value == "dark"
        }
        compose.onNode(hasText("深色模式") and isSelectable()).assertDoesNotExist()
        compose.onNodeWithText("外观模式").clickNode()
        compose.onNode(hasText("深色模式") and isSelectable()).assertIsSelected()
        compose.onNode(hasText("深色模式") and isSelectable()).clickNode()
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNodeWithText("数据管理").scrollIfNeeded().clickNode()
        compose.onNodeWithText("导出").assertExists()
    }

    @Test
    open fun freeDragAcrossRowsAndExpandedIcons() {
        compose.onNodeWithText("我的").clickNode()
        compose.onNodeWithContentDescription("设置").clickNode()
        compose.onNodeWithText("分类管理").clickNode()
        compose.waitUntil(5000) {
            compose.onAllNodesWithContentDescription("旅行").fetchSemanticsNodes().isNotEmpty()
        }
        val origin =
            compose.onNodeWithContentDescription("餐饮").fetchSemanticsNode().boundsInRoot.center
        val target =
            compose.onNodeWithContentDescription("旅行").fetchSemanticsNode().boundsInRoot.center
        compose.onNodeWithContentDescription("餐饮").performTouchInput {
            down(center)
            advanceEventTime(700)
            moveBy(target - origin, 350)
            up()
        }
        val vm = androidx.lifecycle.ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(5000) {
            compose.onAllNodesWithContentDescription("餐饮").fetchSemanticsNodes()
            vm.categories.value.filter { it.type == "EXPENSE" }.indexOfFirst { it.name == "餐饮" } ==
                7
        }
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNodeWithText("分类管理").clickNode()
        compose.onNodeWithContentDescription("餐饮").clickNode()
        compose.onNodeWithText("编辑").clickNode()
        compose.onNodeWithTag("category-icon-grid").performScrollToNode(hasContentDescription("快递"))
        compose.onNodeWithContentDescription("快递").clickNode()
        compose.onNodeWithText("保存").clickNode()
        compose.waitUntil(5000) {
            compose.onAllNodesWithContentDescription("餐饮").fetchSemanticsNodes()
            vm.categories.value.any { it.name == "餐饮" && it.iconKey == "delivery" }
        }
    }

    @Test
    open fun filterOpensBottomDateWheels() {
        compose.onNodeWithContentDescription("搜索").clickNode()
        compose.onNodeWithContentDescription("筛选").clickNode()
        compose.onNodeWithText("日期范围").clickNode()
        compose
            .onNode(hasText("自定义") and hasAnyAncestor(hasTestTag("option-menu")))
            .performScrollTo()
            .clickNode()
        compose.onNodeWithText("开始日期").scrollIfNeeded().clickNode()
        listOf("year", "month", "day").forEach {
            compose.onNodeWithTag("$it-wheel").assertIsDisplayed()
        }
        compose.onNodeWithTag("app-date-picker").assertExists()
        compose.onNodeWithText("确定").clickNode()
        compose.onNodeWithText("应用").clickNode()
        compose.onNodeWithTag("search-island").assertExists()
    }

    @Test
    open fun outsideSearchAndTwoTypeFilters() {
        val vm = androidx.lifecycle.ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("青鸾记账").fetchSemanticsNodes()
            vm.categories.value.isNotEmpty()
        }
        kotlinx.coroutines.runBlocking {
            vm.repository.save(
                Entry(
                    amount = 1000,
                    categoryId = vm.categories.value.first { it.type == "EXPENSE" }.id,
                )
            )
            vm.repository.save(
                Entry(
                    type = "INCOME",
                    amount = 2000,
                    categoryId = vm.categories.value.first { it.type == "INCOME" }.id,
                )
            )
        }
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("−10.00").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("+20.00").assertExists()
        compose.onNodeWithText("−10.00").assertExists()
        compose.onNodeWithContentDescription("搜索").clickNode()
        compose.onNodeWithContentDescription("筛选").clickNode()
        compose.onNode(hasText("全部") and hasAnyAncestor(isDialog())).assertExists()
        compose.onNodeWithText("收支类型").performClick()
        compose.onNode(hasText("收入") and isSelectable()).performClick()
        compose.onNodeWithText("分类").performClick()
        compose.onNode(hasText("餐饮", substring = true) and isSelectable()).assertDoesNotExist()
        compose.onNode(hasText("不限") and isSelectable()).performClick()
        compose.onNodeWithText("应用").clickNode()
        compose.onNodeWithText("+20.00").assertExists()
        compose.onNodeWithText("−10.00").assertDoesNotExist()
        compose.onNodeWithTag("search-island").assertExists()
        compose.onNodeWithContentDescription("筛选").clickNode()
        compose.onNodeWithText("重置").clickNode()
        compose.onNodeWithText("应用").clickNode()
        compose.onNodeWithText("−10.00").assertExists()
        compose.onNodeWithText("+20.00").assertExists()
        compose.onNodeWithTag("search-island").assertExists()
        compose.onNodeWithTag("search-island").performTouchInput { click(center) }
        compose.onNodeWithTag("search-island").performTextInput("不存在的备注")
        compose.onNodeWithText("没有匹配的账单").assertExists()
        compose.onNodeWithTag("details-page").performTouchInput { swipeUp() }
        compose.onNodeWithTag("search-island").assertExists()
        compose.onNodeWithTag("details-page").performTouchInput {
            click(androidx.compose.ui.geometry.Offset(width - 4f, height / 2f))
        }
        compose.onNodeWithTag("search-island").assertDoesNotExist()
        compose.onNodeWithTag("details-page").performScrollToIndex(0)
        compose.onNodeWithTag("detail-period").assertExists()
        compose.onNodeWithText("−10.00").assertExists()
        compose.onNodeWithContentDescription("搜索").clickNode()
        compose.onNodeWithContentDescription("筛选").clickNode()
        compose.onNode(hasText("全部") and hasAnyAncestor(isDialog())).assertExists()
        compose.onNodeWithText("应用").clickNode()
    }

    @Test
    open fun screenshotCategorySectionsAndDataLabels() {
        val vm = androidx.lifecycle.ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("青鸾记账").fetchSemanticsNodes()
            vm.categories.value.isNotEmpty()
        }
        val food = vm.categories.value.first { it.name == "餐饮" }
        val shopping = vm.categories.value.first { it.name == "购物" }
        val salary = vm.categories.value.first { it.name == "工资" }
        kotlinx.coroutines.runBlocking {
            vm.repository.save(Entry(amount = 8000, categoryId = food.id))
            vm.repository.save(Entry(amount = 1000, categoryId = shopping.id))
            vm.repository.save(Entry(type = "INCOME", amount = 20000, categoryId = salary.id))
        }
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("−80.00").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("搜索").clickNode()
        compose.onNodeWithContentDescription("筛选").clickNode()
        compose.onNodeWithText("全部分类").assertDoesNotExist()
        filterCategory("餐饮").clickNode()
        compose.onNodeWithText("应用").clickNode()
        compose.onNodeWithText("−80.00").assertExists()
        compose.onNodeWithText("−10.00").assertDoesNotExist()
        compose.onNodeWithTag("search-island").assertExists()
        compose.onNodeWithContentDescription("筛选").clickNode()
        filterCategory("不限").clickNode()
        compose.onNodeWithText("应用").clickNode()
        compose.onNodeWithText("−10.00").assertExists()
        compose.onNodeWithTag("search-island").assertExists()
        compose.onNodeWithContentDescription("筛选").clickNode()
        compose.onNodeWithText("收支类型").clickNode()
        compose.onNode(hasText("收入") and hasAnyAncestor(hasTestTag("option-menu"))).clickNode()
        compose.onNodeWithText("全部分类").assertDoesNotExist()
        compose.onNodeWithText("重置").clickNode()
        compose.onNodeWithText("应用").clickNode()
        compose.onNodeWithText("统计").clickNode()
        compose.onNodeWithTag("insight-calendar-CNY").assertExists()
        compose
            .onNode(hasScrollToIndexAction())
            .performScrollToNode(hasTestTag("insight-calendar-CNY"))

        compose
            .onNode(hasText("90.00") and hasAnyAncestor(hasTestTag("insight-calendar-CNY")))
            .assertExists()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        compose.onNodeWithContentDescription("更多").clickNode()
        compose.onNodeWithText("年度报告").clickNode()
        compose.onNodeWithTag("annual-report-page").assertExists()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("年度结余").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        compose.onNodeWithTag("insight-type").clickNode()
        compose.onNode(hasText("收入") and isSelectable()).clickNode()
        compose.onNodeWithTag("insight-calendar-CNY").assertExists()
        compose
            .onNode(hasScrollToIndexAction())
            .performScrollToNode(hasTestTag("insight-calendar-CNY"))
        compose
            .onNode(hasText("200.00") and hasAnyAncestor(hasTestTag("insight-calendar-CNY")))
            .assertExists()
        compose.onNodeWithText("我的").clickNode()
        compose.onNodeWithContentDescription("设置").clickNode()
        compose.onNodeWithText("数据管理").scrollIfNeeded().clickNode()
        compose.onNodeWithText("导出").assertExists()
        compose.onNodeWithText("导入").assertExists()
        compose.onNodeWithText("备份数据").assertDoesNotExist()
        compose.onNodeWithText("从备份恢复").assertDoesNotExist()
    }

    @Test
    open fun fontThemeExportAndProgressiveRows() {
        compose.onNodeWithText("我的").clickNode()
        compose.onNodeWithContentDescription("设置").clickNode()
        compose.onNodeWithText("个性化").scrollIfNeeded().clickNode()
        compose.onNodeWithText("字体").clickNode()
        compose.onNodeWithText("自定义").clickNode()
        compose.onNodeWithTag("font-custom-percent").scrollIfNeeded().performTextReplacement("115")
        compose.onNodeWithText("字形").assertDoesNotExist()
        compose.onNodeWithText("保存").clickNode()
        val vm = androidx.lifecycle.ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("字体").fetchSemanticsNodes()
            vm.appearance.value.fontSize == "custom" && vm.appearance.value.customFontPercent == 115
        }
        compose.onNodeWithText("配色").assertDoesNotExist()
        compose.onNodeWithText("动态配色").assertDoesNotExist()
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNodeWithText("数据管理").scrollIfNeeded().clickNode()
        compose.onNodeWithText("导出").clickNode()
        compose.onNodeWithText("文件格式").assertExists()
        compose.onNodeWithText("范围").assertExists()
        cancelOverlay()
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNodeWithText("明细").clickNode()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("青鸾记账").fetchSemanticsNodes()
            vm.categories.value.isNotEmpty()
        }
        val category = vm.categories.value.first { it.type == "EXPENSE" }.id
        val now = System.currentTimeMillis()
        kotlinx.coroutines.runBlocking {
            repeat(70) {
                vm.repository.save(
                    Entry(
                        amount = 100,
                        categoryId = category,
                        occurredAt = now + it,
                        note = "渐进-$it",
                    )
                )
            }
        }
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("渐进-69", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("details-page").performScrollToIndex(51)
        compose.onNodeWithTag("details-page").performScrollToNode(hasText("渐进-0", substring = true))
        compose.onNodeWithText("渐进-0", substring = true).assertExists()
    }

    @Test
    open fun compactPreferencesImportFormatsAndLargerButton() {
        Assert.assertTrue(
            compose.onNodeWithContentDescription("记账").fetchSemanticsNode().boundsInRoot.width >=
                64f * compose.activity.resources.displayMetrics.density
        )
        compose.onNodeWithText("我的").clickNode()
        compose.onNodeWithContentDescription("设置").clickNode()
        compose.onNodeWithText("个性化").scrollIfNeeded().clickNode()
        compose.onNodeWithText("液态材质").assertDoesNotExist()
        compose.onNodeWithText("字体").clickNode()
        compose.onNode(hasText("自定义") and isSelectable()).clickNode()
        compose.onNodeWithText("导入字体").scrollIfNeeded().assertExists()
        compose.onNodeWithText("取消").clickNode()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("操作反馈"))
        compose.onNodeWithText("操作反馈").scrollIfNeeded().clickNode()
        compose.onNodeWithText("触觉反馈").assertExists()
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNodeWithText("数据管理").scrollIfNeeded().clickNode()
        compose.onNodeWithText("导入").clickNode()
        compose.onNodeWithText("文件格式").clickNode()
        compose.onNode(hasText("JSON") and isSelectable()).assertExists()
        compose.onNode(hasText("CSV") and isSelectable()).clickNode()
        cancelOverlay()
        compose.onNodeWithText("导出").clickNode()
        compose.onNodeWithText("文件格式").assertExists()
        compose.onNodeWithText("范围").assertExists()
        cancelOverlay()
    }

    @Test
    open fun balanceDialogPastelGridAndLargerFab() {
        Assert.assertTrue(
            compose.onNodeWithContentDescription("记账").fetchSemanticsNode().boundsInRoot.width >=
                68f * compose.activity.resources.displayMetrics.density
        )
        val vm = androidx.lifecycle.ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("青鸾记账").fetchSemanticsNodes()
            vm.categories.value.any { it.type == "INCOME" }
        }
        val income = vm.categories.value.first { it.type == "INCOME" }.id
        val expense = vm.categories.value.first { it.type == "EXPENSE" }.id
        kotlinx.coroutines.runBlocking {
            vm.repository.save(Entry(type = "INCOME", amount = 10000, categoryId = income))
            vm.repository.save(Entry(amount = 15000, categoryId = expense))
        }
        compose.onNodeWithText("统计").clickNode()
        compose.onNodeWithTag("insight-type").clickNode()
        compose.onNodeWithTag("option-menu").assertExists()
        compose.onNode(hasText("结余") and isSelectable()).clickNode()
        compose.onNodeWithTag("insight-type").assertTextContains("结余")
        compose.onNodeWithText("¥ -50.00").assertExists()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("收入分类"))
        compose.onNodeWithText("收入分类").assertExists()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("支出分类"))
        compose.onNodeWithText("支出分类").assertExists()
        compose.onNodeWithText("我的").clickNode()
        compose.onNodeWithContentDescription("设置").clickNode()
        compose.onNodeWithText("个性化").scrollIfNeeded().clickNode()
        compose.onNodeWithText("动态配色").assertDoesNotExist()
        compose.onNodeWithText("配色").assertDoesNotExist()
        compose.onNodeWithText("纯黑深色").assertDoesNotExist()
        compose.onNodeWithText("主币种").clickNode()
        compose.onNodeWithTag("currency-search").performTextReplacement("USD")
        compose.onNode(hasText("USD") and isSelectable()).assertExists()
        compose.onNodeWithText("JPY").assertDoesNotExist()
        compose.onNode(hasText("USD") and isSelectable()).clickNode()
    }

    @Test
    open fun experienceBatchManagementAndTransferUi() {
        val vm = androidx.lifecycle.ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("青鸾记账").fetchSemanticsNodes()
            vm.categories.value.isNotEmpty()
        }
        val category = vm.categories.value.first { it.type == "EXPENSE" }.id
        kotlinx.coroutines.runBlocking {
            vm.repository.save(Entry(amount = 100, categoryId = category, note = "多选测试"))
        }
        compose.waitUntil(5000) {
            compose.onAllNodes(hasText("多选测试", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasText("多选测试", substring = true)).performTouchInput { longClick() }
        compose.onNodeWithText("已选 1 笔").assertExists()
        compose.onNodeWithText("导出").clickNode()
        compose.onNodeWithText("导出所选账单").assertExists()
        compose.onNodeWithText("选择保存位置").assertExists()
        compose.onNodeWithText("文件格式").clickNode()
        compose.onNode(hasText("CSV") and isSelectable()).clickNode()
        compose.onNodeWithText("备注列").scrollIfNeeded().assertExists()
        cancelOverlay()
        compose.onNodeWithContentDescription("退出多选").clickNode()
        compose.onNodeWithText("我的").clickNode()
        compose.onNodeWithTag("profile-avatar").clickNode()
        compose.onNodeWithContentDescription("重置个人资料").assertExists()
        cancelOverlay()
        compose.onNodeWithContentDescription("设置").clickNode()
        compose.onNodeWithText("账单管理").scrollIfNeeded().clickNode()
        compose.onNodeWithText("列表显示").scrollIfNeeded().clickNode()
        compose.onNodeWithText("隐藏金额").assertExists()
        compose.onNodeWithText("显示时间").assertExists()
        compose.onNodeWithText("隐藏金额").clickNode()
        compose.onNodeWithText("列表密度").clickNode()
        compose.onNode(hasText("舒适") and isSelectable()).clickNode()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("列表密度").fetchSemanticsNodes()
            vm.experience.value.density == "comfortable"
        }
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNodeWithText("个性化").scrollIfNeeded().clickNode()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("统计偏好"))
        compose.onNodeWithText("统计偏好").clickNode()
        compose.onNodeWithText("默认统计类型").clickNode()
        compose.onNode(hasText("结余") and isSelectable()).clickNode()
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNodeWithText("统计").clickNode()
        compose.onNodeWithTag("insight-type").assertTextContains("结余")
        compose.onNodeWithText("我的").clickNode()
        compose.onNodeWithContentDescription("设置").clickNode()
        compose.onNodeWithText("数据管理").scrollIfNeeded().clickNode()
        compose.onNodeWithText("导出").clickNode()
        compose.onNodeWithText("范围").clickNode()
        compose.onNode(hasText("指定日期") and isSelectable()).assertExists()
        compose.onNode(hasText("当前明细筛选") and isSelectable()).assertExists()
        compose.onNode(hasText("指定日期") and isSelectable()).clickNode()
        cancelOverlay()
        compose.onNodeWithText("数据保护").clickNode()
        compose.onNodeWithText("应用锁").assertExists()
        compose.onNodeWithText("隐藏后台预览").clickNode()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("应用锁").fetchSemanticsNodes()
            compose.activity.window.attributes.flags and
                android.view.WindowManager.LayoutParams.FLAG_SECURE != 0
        }
    }

    @Test
    open fun aboutRootSettingsAndRightSideSelection() {
        val vm = androidx.lifecycle.ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("青鸾记账").fetchSemanticsNodes()
            vm.categories.value.isNotEmpty()
        }
        val category = vm.categories.value.first { it.type == "EXPENSE" }.id
        kotlinx.coroutines.runBlocking {
            vm.repository.save(Entry(amount = 100, categoryId = category, note = "多选布局"))
        }
        compose.waitUntil(5000) {
            compose.onAllNodes(hasText("多选布局", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        val before =
            compose.onNode(hasText("多选布局", substring = true)).fetchSemanticsNode().boundsInRoot
        val id = kotlinx.coroutines.runBlocking { vm.repository.dao.allEntries().first().id }
        compose.onNode(hasText("多选布局", substring = true)).performTouchInput { longClick() }
        val after =
            compose
                .onAllNodes(hasText("多选布局", substring = true))
                .onLast()
                .fetchSemanticsNode()
                .boundsInRoot
        val check =
            compose
                .onNodeWithTag("bill-checkbox-$id", useUnmergedTree = true)
                .fetchSemanticsNode()
                .boundsInRoot
        Assert.assertTrue(kotlin.math.abs(before.left - after.left) < 2f)
        Assert.assertTrue(check.left > after.center.x && check.right <= after.right)
        compose
            .onNodeWithTag("bill-checkbox-$id", useUnmergedTree = true)
            .assert(
                SemanticsMatcher.expectValue(
                    androidx.compose.ui.semantics.SemanticsProperties.StateDescription,
                    "已选",
                )
            )
        compose.onNodeWithTag("bill-row-$id").clickNode()
        compose
            .onNodeWithTag("bill-checkbox-$id", useUnmergedTree = true)
            .assert(
                SemanticsMatcher.expectValue(
                    androidx.compose.ui.semantics.SemanticsProperties.StateDescription,
                    "未选",
                )
            )
        compose.onNodeWithContentDescription("退出多选").clickNode()
        compose.onNodeWithText("我的").clickNode()
        compose.onNodeWithContentDescription("设置").clickNode()
        compose.onNodeWithText("账单管理").scrollIfNeeded().clickNode()
        compose.onNodeWithText("列表显示").scrollIfNeeded().assertExists()
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNodeWithText("个性化").scrollIfNeeded().clickNode()
        listOf("常用备注", "列表显示").forEach { compose.onNodeWithText(it).assertDoesNotExist() }
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("操作反馈"))
        compose.onNodeWithText("操作反馈").assertExists()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("统计偏好"))
        compose.onNodeWithText("统计偏好").assertExists()
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNodeWithText("关于").scrollIfNeeded()
        compose.onNode(hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) {
            it(0f, 200f)
        }
        compose.onNodeWithText("关于").clickNode()
        val installedVersion =
            compose.activity.packageManager
                .getPackageInfo(compose.activity.packageName, 0)
                .versionName ?: "—"
        compose.onNodeWithText("版本 $installedVersion").assertExists()
        listOf("官网", "GitHub", "博客").forEach { compose.onNodeWithText(it).assertExists() }
        compose.onNodeWithText("检测更新").scrollIfNeeded().assertExists()
        compose.onNodeWithText("问题反馈").scrollIfNeeded().assertExists()
        compose.onNodeWithText("更新日志").scrollIfNeeded().clickNode()
        compose.onNodeWithText("1.0.0").assertExists()
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNodeWithText("运行日志").scrollIfNeeded().clickNode()
        compose.onNodeWithText("仅保留最近100条操作结果，不包含账单内容。").assertExists()
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNodeWithText("开源许可").scrollIfNeeded().clickNode()
        compose.waitUntil(5000) {
            compose
                .onAllNodes(hasText("Apache", substring = true))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose.onNode(hasText("Apache", substring = true)).assertExists()
    }

    @Test
    open fun releaseLayoutReceiptAndMenuCleanup() {
        val vm = androidx.lifecycle.ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("青鸾记账").fetchSemanticsNodes()
            vm.categories.value.isNotEmpty()
        }
        val category = vm.categories.value.first { it.type == "EXPENSE" }.name
        compose.onNodeWithText("我的").clickNode()
        compose.onNodeWithContentDescription("设置").clickNode()
        compose.onNodeWithText("常用备注").assertDoesNotExist()
        compose.onNodeWithText("分类管理").scrollIfNeeded().clickNode()
        val baseline = compose.onNodeWithTag("page-back").fetchSemanticsNode().boundsInRoot
        compose.onNodeWithContentDescription("返回").clickNode()
        listOf("个性化", "账单管理", "数据管理", "关于").forEach { page ->
            compose.onNodeWithText(page).scrollIfNeeded()
            val target = compose.onNodeWithText(page).fetchSemanticsNode().boundsInRoot
            val safeBottom =
                compose.activity.resources.displayMetrics.heightPixels -
                    150f * compose.activity.resources.displayMetrics.density
            if (target.bottom > safeBottom)
                compose.onNode(hasScrollAction()).performSemanticsAction(
                    SemanticsActions.ScrollBy
                ) {
                    it(0f, target.bottom - safeBottom)
                }
            compose.onNodeWithText(page).clickNode()
            val bounds = compose.onNodeWithTag("page-back").fetchSemanticsNode().boundsInRoot
            org.junit.Assert.assertEquals(baseline.width, bounds.width, 1f)
            org.junit.Assert.assertEquals(baseline.height, bounds.height, 1f)
            Assert.assertTrue(
                bounds.width >= 40f * compose.activity.resources.displayMetrics.density
            )
            if (page == "数据管理")
                listOf("导入", "导出", "数据保护", "清空账单").forEach {
                    compose.onNodeWithText(it).assertExists()
                }
            if (page == "关于") {
                compose.onNodeWithText("官网").assertExists()
                compose.onNodeWithText("待配置").assertDoesNotExist()
            }
            compose.onNodeWithContentDescription("返回").clickNode()
        }
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNodeWithText("明细").clickNode()
        compose.onNodeWithContentDescription("记账").clickNode()
        compose.onNodeWithText(category).clickNode()
        compose.onNodeWithText("标签与票据").assertDoesNotExist()
        compose.waitUntil(5000) {
            compose
                .onAllNodes(hasContentDescription("选择票据") and isEnabled())
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        verifyReceiptPicker()
        Assert.assertTrue(AboutLinks.website == "https://ledger.qingluanx.com")
    }

    @Test
    open fun inlineSelectionReplaceAmountAndSyncProposal() {
        val vm = androidx.lifecycle.ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("青鸾记账").fetchSemanticsNodes()
            vm.categories.value.isNotEmpty()
        }
        val cat = vm.categories.value.first { it.type == "EXPENSE" }.id
        kotlinx.coroutines.runBlocking {
            vm.repository.save(Entry(amount = 123456, categoryId = cat, note = "待编辑"))
            vm.repository.save(Entry(amount = 200, categoryId = cat, note = "另一笔"))
        }
        compose.waitUntil(5000) {
            compose.onAllNodes(hasText("待编辑", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(hasText("待编辑", substring = true)).performTouchInput { longClick() }
        compose.onAllNodes(isDialog()).assertCountEquals(0)
        listOf("编辑", "导出", "删除").forEach { compose.onNodeWithText(it).assertExists() }
        compose.onNodeWithText("全选", substring = true).assertExists()
        compose.onNodeWithText("全选").clickNode()
        compose.onNodeWithText("已选 2 笔").assertExists()
        compose.onNodeWithContentDescription("退出多选").clickNode()
        compose.onNode(hasText("待编辑", substring = true)).clickNode()
        compose.onNodeWithTag("entry-amount").assertTextEquals("1234.56")
        compose.onNodeWithText("7").clickNode()
        compose.onNodeWithTag("entry-amount").assertTextEquals("7")
        Assert.assertTrue(
            kotlinx.coroutines.runBlocking {
                vm.repository.dao.allEntries().first { it.note == "待编辑" }.amount
            } == 123456L
        )
        cancelOverlay()
        compose.onNode(hasText("待编辑", substring = true)).clickNode()
        compose.onNodeWithTag("entry-amount").assertTextEquals("1234.56")
        compose.onNodeWithText("8").clickNode()
        compose.onNodeWithText("完成").clickNode()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("青鸾记账").fetchSemanticsNodes()
            vm.entries.value.any { it.note == "待编辑" && it.amount == 800L }
        }
        compose.onNodeWithText("我的").clickNode()
        compose.onNodeWithContentDescription("设置").clickNode()
        compose.onNodeWithText("同步").scrollIfNeeded()
        val bottom = compose.onNodeWithText("同步").fetchSemanticsNode().boundsInRoot.bottom
        val safe =
            compose.activity.resources.displayMetrics.heightPixels -
                150f * compose.activity.resources.displayMetrics.density
        if (bottom > safe)
            compose.onNode(hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) {
                it(0f, bottom - safe)
            }
        compose.onNodeWithText("同步").clickNode()
        compose.onNodeWithText("WebDAV").clickNode()
        compose.onNodeWithText("WebDAV 连接").assertExists()
        compose.onNodeWithText("上传备份").scrollIfNeeded().assertExists()
    }

    @Test
    open fun customFontsMigrationEntryAndPageMotion() {
        val vm = androidx.lifecycle.ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("青鸾记账").fetchSemanticsNodes()
            vm.categories.value.isNotEmpty()
        }
        compose.onNodeWithText("我的").clickNode()
        compose.onNodeWithContentDescription("设置").clickNode()
        compose.onNodeWithText("个性化").scrollIfNeeded().clickNode()
        compose.onNodeWithText("字体").clickNode()
        compose.onNode(hasText("自定义") and isSelectable()).scrollIfNeeded().clickNode()
        compose.onNodeWithTag("font-custom-percent").scrollIfNeeded().performTextReplacement("125")
        compose.onNodeWithText("保存").clickNode()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("字体").fetchSemanticsNodes()
            vm.appearance.value.fontSize == "custom" && vm.appearance.value.customFontPercent == 125
        }
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNodeWithText("分类管理").scrollIfNeeded().clickNode()
        compose.onNodeWithContentDescription("分类迁移").clickNode()
        compose.onNodeWithText("来源分类").assertExists()
        compose.onNodeWithText("目标分类").assertExists()
        compose.onNodeWithText("只迁移账单，保留来源和目标分类。").assertExists()
        compose.onAllNodesWithText("取消").onLast().clickNode()
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.onNodeWithContentDescription("返回").clickNode()
        compose.waitForIdle()
        compose.onNode(hasText("明细") and hasClickAction()).assertExists()
        compose.mainClock.autoAdvance = false
        compose.onNode(hasText("明细") and hasClickAction()).performSemanticsAction(
            SemanticsActions.OnClick
        ) {
            it()
        }
        compose.mainClock.advanceTimeBy(32)
        compose.onNodeWithText("统计").performSemanticsAction(SemanticsActions.OnClick) { it() }
        compose.mainClock.advanceTimeBy(32)
        compose.onNodeWithText("我的").performSemanticsAction(SemanticsActions.OnClick) { it() }
        compose.mainClock.advanceTimeBy(400)
        compose.mainClock.autoAdvance = true
        compose.onNodeWithContentDescription("设置").scrollIfNeeded().assertExists()
        compose.onNodeWithText("暂无账单").assertDoesNotExist()
    }

    @Test
    open fun floatingSelectionPreservesRowsAndWebDavForm() {
        val vm = androidx.lifecycle.ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("青鸾记账").fetchSemanticsNodes()
            vm.categories.value.isNotEmpty()
        }
        val category = vm.categories.value.first { it.type == "EXPENSE" }
        val id =
            kotlinx.coroutines.runBlocking {
                vm.repository.dao.insert(
                    Entry(
                        amount = 700,
                        categoryId = category.id,
                        occurredAt = System.currentTimeMillis(),
                        note = "固定尺寸",
                    )
                )
            }
        compose.waitUntil(5000) {
            compose.onAllNodesWithTag("bill-row-$id").fetchSemanticsNodes().isNotEmpty()
        }
        val before = compose.onNodeWithTag("bill-row-$id").fetchSemanticsNode().boundsInRoot
        compose.onNodeWithTag("bill-row-$id").performTouchInput { longClick() }
        val after = compose.onNodeWithTag("bill-row-$id").fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertEquals(before, after)
        compose.onNodeWithTag("bill-checkbox-$id", useUnmergedTree = true).assertExists()
        listOf("编辑", "导出", "删除").forEach { compose.onNodeWithText(it).assertExists() }
        compose.onNodeWithText("全选", substring = true).assertExists()
        compose.onNodeWithContentDescription("退出多选").clickNode()
        org.junit.Assert.assertEquals(
            before,
            compose.onNodeWithTag("bill-row-$id").fetchSemanticsNode().boundsInRoot,
        )
        compose.onNodeWithText("我的").clickNode()
        compose.onNodeWithContentDescription("设置").clickNode()
        compose.onNodeWithText("同步").scrollIfNeeded()
        val syncBottom = compose.onNodeWithText("同步").fetchSemanticsNode().boundsInRoot.bottom
        val safeBottom =
            compose.activity.resources.displayMetrics.heightPixels -
                150f * compose.activity.resources.displayMetrics.density
        if (syncBottom > safeBottom)
            compose.onNode(hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) {
                it(0f, syncBottom - safeBottom)
            }
        compose.onNodeWithText("同步").clickNode()
        compose.onNodeWithText("WebDAV").clickNode()
        compose.waitUntil(5000) {
            compose
                .onAllNodes(hasTestTag("webdav-address") and isEnabled())
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose.onNodeWithTag("webdav-address").performTextInput("ftp://invalid.example/")
        compose.onNodeWithTag("webdav-username").performTextInput("user")
        compose.onNodeWithTag("webdav-password").performTextInput("pass")
        compose.onNodeWithText("测试连接").scrollIfNeeded().clickNode()
        compose.waitUntil(5000) {
            compose
                .onAllNodes(hasText("HTTPS", substring = true) and hasTestTag("webdav-status"))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose
            .onNodeWithTag("webdav-status")
            .scrollIfNeeded()
            .assertTextContains("HTTPS", substring = true)
    }

    @Test
    open fun simplifiedSyncSystemThemeAndCompactCalendar() {
        val vm = androidx.lifecycle.ViewModelProvider(compose.activity)[LedgerViewModel::class.java]
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("青鸾记账").fetchSemanticsNodes()
            vm.categories.value.isNotEmpty()
        }
        org.junit.Assert.assertEquals("system", vm.theme.value)
        compose.onNodeWithText("我的").clickNode()
        compose.onNodeWithContentDescription("设置").clickNode()
        compose.onNodeWithText("同步").scrollIfNeeded()
        val bottom = compose.onNodeWithText("同步").fetchSemanticsNode().boundsInRoot.bottom
        val safe =
            compose.activity.resources.displayMetrics.heightPixels -
                150f * compose.activity.resources.displayMetrics.density
        if (bottom > safe)
            compose.onNode(hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) {
                it(0f, bottom - safe)
            }
        compose.onNodeWithText("同步").clickNode()
        compose.onNodeWithText("WebDAV").clickNode()
        compose.waitUntil(5000) {
            compose
                .onAllNodes(hasTestTag("webdav-address") and isEnabled())
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose.onNodeWithText("手动备份同步").assertDoesNotExist()
        compose.onNodeWithTag("webdav-backup-password").assertDoesNotExist()
        compose.onNodeWithContentDescription("同步说明").assertDoesNotExist()
        compose.onNodeWithTag("webdav-address").assertIsEnabled()
        compose.onNodeWithTag("webdav-address").performTextInput("https://dav.example/ledger/")
        compose.onNodeWithTag("webdav-username").performTextInput("user")
        compose.onNodeWithTag("webdav-password").performTextInput("password")
        compose.onNodeWithText("上传备份").scrollIfNeeded().clickNode()
        compose.onNodeWithTag("webdav-backup-password").assertExists()
        compose.onNodeWithText("继续").assertIsNotEnabled()
        cancelOverlay()
        compose.onNodeWithTag("webdav-backup-password").assertDoesNotExist()
        compose.runOnUiThread {
            compose.activity.setContent {
                androidx.compose.material3.MaterialTheme {
                    CalendarMonth(java.time.LocalDate.of(2026, 11, 1), emptyList()) {}
                }
            }
        }
        val two = compose.onNodeWithText("2").fetchSemanticsNode().boundsInRoot.top
        val nine = compose.onNodeWithText("9").fetchSemanticsNode().boundsInRoot.top
        val cell = compose.onNodeWithTag("calendar-day-2").fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertEquals(
            cell.height + 4f * compose.activity.resources.displayMetrics.density,
            nine - two,
            1f,
        )
        Assert.assertTrue(cell.height <= 52f * compose.activity.resources.displayMetrics.density)
        Assert.assertTrue(cell.height >= 40f * compose.activity.resources.displayMetrics.density)
    }

    protected abstract fun verifyReceiptPicker()

    private fun filterCategory(label: String): SemanticsNodeInteraction {
        compose.onNodeWithText("分类").scrollIfNeeded().clickNode()
        val choice = if (label == "不限") label else "$label · 支出"
        compose
            .onNode(hasScrollToIndexAction() and hasAnyAncestor(hasTestTag("field-menu")))
            .performScrollToNode(hasText(choice))
        return compose.onNode(hasText(choice) and hasAnyAncestor(hasTestTag("field-menu")))
    }

    private fun cancelOverlay() {
        if (compose.onAllNodes(isPopup()).fetchSemanticsNodes().isNotEmpty()) {
            compose.onNode(hasText("确定") and hasAnyAncestor(isPopup())).clickNode()
            return
        }
        if (
            compose.onAllNodesWithContentDescription("关闭记账").fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty()
        ) {
            compose.onNodeWithContentDescription("关闭记账").clickNode()
            return
        }
        val modal = hasText("取消") and hasAnyAncestor(isDialog())
        if (compose.onAllNodes(modal).fetchSemanticsNodes().isNotEmpty())
            compose.onAllNodes(modal).onLast().clickNode()
        else
            compose.onNode(isDialog()).performTouchInput {
                click(androidx.compose.ui.geometry.Offset(width / 2f, 1f))
            }
    }

    private fun waitForOff(label: String) {
        compose.waitUntil(5000) {
            compose.onNodeWithText(label).fetchSemanticsNode().config.getOrElse(
                androidx.compose.ui.semantics.SemanticsProperties.ToggleableState
            ) {
                androidx.compose.ui.state.ToggleableState.On
            } == androidx.compose.ui.state.ToggleableState.Off
        }
        compose.onNodeWithText(label).assertIsOff()
    }

    private fun dismissSnackbar() {
        val matcher = SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss)
        if (compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty())
            compose.onAllNodes(matcher).onFirst().performSemanticsAction(SemanticsActions.Dismiss) {
                it()
            }
    }
}

private fun SemanticsNodeInteraction.scrollIfNeeded(): SemanticsNodeInteraction {
    if (!isDisplayed()) performScrollTo()
    return this
}

internal fun SemanticsNodeInteraction.clickNode(): SemanticsNodeInteraction {
    if (fetchSemanticsNode().config.contains(SemanticsActions.OnClick))
        performSemanticsAction(SemanticsActions.OnClick) { it() }
    else performClick()
    return this
}
