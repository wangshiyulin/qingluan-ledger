package com.qingluan.ledger

import android.app.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*
import java.time.*

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun LedgerApp(
    vm: LedgerViewModel = viewModel(),
    quickType: String? = null,
    consumeQuickEntry: () -> Unit = {},
) {
    val busy by vm.saving.collectAsStateWithLifecycle()
    val theme by vm.theme.collectAsStateWithLifecycle()
    val dark = theme == "dark" || (theme == "system" && isSystemInDarkTheme())
    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, vm) {
        val observer =
            androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) vm.refreshDueDate()
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val currentView = androidx.compose.ui.platform.LocalView.current
    SideEffect {
        val activity = context as? android.app.Activity
        if (activity != null) {
            androidx.core.view.WindowCompat.getInsetsController(activity.window, currentView)
                .apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
        }
    }
    val appearance by vm.appearance.collectAsStateWithLifecycle()
    val scheme = appearanceColors(context, dark, appearance)
    val family = rememberAppFont(appearance)
    val typography =
        remember(appearance.fontSize, appearance.customFontPercent, family) {
            appearanceTypography(appearance, family)
        }
    val transitionEffects by vm.effects.collectAsStateWithLifecycle()
    ThemeRevealHost(theme, motionAllowed(transitionEffects), vm::theme) {
        MaterialTheme(
            colorScheme = scheme,
            typography = typography,
            shapes =
                Shapes(
                    extraSmall = RoundedCornerShape(8.dp),
                    small = RoundedCornerShape(12.dp),
                    medium = RoundedCornerShape(20.dp),
                    large = RoundedCornerShape(28.dp),
                    extraLarge = RoundedCornerShape(32.dp),
                ),
        ) {
            UpdateOnStart()
            val rows by vm.entries.collectAsStateWithLifecycle()
            val cats by vm.categories.collectAsStateWithLifecycle()
            val message by vm.message.collectAsStateWithLifecycle()
            val undoBatch by vm.undoBatch.collectAsStateWithLifecycle()
            val effects = transitionEffects
            val selecting by vm.multiSelecting.collectAsStateWithLifecycle()
            val experience by vm.experience.collectAsStateWithLifecycle()
            val mainCurrency by vm.mainCurrency.collectAsStateWithLifecycle()
            val managedTags by vm.managedTags.collectAsStateWithLifecycle()
            val privacy = rememberAmountPrivacy(vm)
            val visibleExperience =
                experience.copy(hideAmounts = privacy.hidden(experience.hideAmounts))
            val widgetPrefs = LocalLedgerPrefs.current
            LaunchedEffect(rows, cats, widgetPrefs, privacy.method, visibleExperience.hideAmounts) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    refreshWidgets(context)
                }
            }
            val toggleAmounts: () -> Unit = { privacy.change(!visibleExperience.hideAmounts) }
            val nav = rememberNavController()
            val navigationFocus = androidx.compose.ui.platform.LocalFocusManager.current
            val navigationKeyboard =
                androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
            fun openPage(page: String) {
                if (nav.currentDestination?.route != page) {
                    navigationFocus.clearFocus()
                    navigationKeyboard?.hide()
                    nav.navigate(page) { launchSingleTop = true }
                }
            }
            var transferData by rememberSaveable { mutableStateOf("") }
            val back by nav.currentBackStackEntryAsState()
            val route = back?.destination?.route ?: "明细"
            val secondaryRoute =
                route in secondaryPages ||
                    route in legacySettingsRoutes ||
                    route == ANNUAL_REPORT_ROUTE
            var editId by rememberSaveable { mutableLongStateOf(0L) }
            // Edit the original gross amount immediately. Only image data needs another read.
            val edit =
                if (editId == 0L) null
                else {
                    val originals by vm.rawRows.collectAsStateWithLifecycle()
                    val summary = remember(editId, originals) { originals.find { it.id == editId } }
                    if (summary == null || summary.receipt.isEmpty()) summary
                    else
                        key(editId) {
                            produceState<Entry?>(null, summary) {
                                    value = vm.bills.load(summary.id)
                                }
                                .value
                        }
                }
            var sheetOpen by rememberSaveable { mutableStateOf(false) }
            var entryInitialType by rememberSaveable { mutableStateOf("EXPENSE") }
            val entryState = rememberSaveableStateHolder()
            // Large image drafts stay in memory across management pages, outside saved-state
            // Bundles.
            var draftReceipt by remember { mutableStateOf<String?>(null) }
            var initialDate by remember { mutableStateOf(LocalDate.now()) }
            fun openTransfer(movement: Movement) {
                navigationFocus.clearFocus()
                navigationKeyboard?.hide()
                entryState.removeState("entry")
                editId = 0L
                initialDate = LocalDate.now()
                entryInitialType = "EXPENSE"
                draftReceipt = null
                transferData = movement.json().toString()
                sheetOpen = true
            }
            var quickSearch by remember { mutableStateOf(false) }
            LaunchedEffect(quickType, sheetOpen, busy) {
                if (quickType != null && !quickType.startsWith("PAY:") && !sheetOpen && !busy) {
                    if (quickType == "REMINDERS") {
                        openPage("账单待办")
                        consumeQuickEntry()
                        return@LaunchedEffect
                    }
                    if (quickType == "SEARCH") {
                        if (nav.currentDestination?.route != "明细") nav.popBackStack("明细", false)
                        quickSearch = true
                        consumeQuickEntry()
                        return@LaunchedEffect
                    }
                    if (quickType == "TRANSFER") {
                        if (secondaryRoute) nav.popBackStack("明细", false)
                        openTransfer(
                            Movement(kind = "transfer", currency = mainCurrency, amount = 0)
                        )
                        consumeQuickEntry()
                        return@LaunchedEffect
                    }
                    entryInitialType = quickType
                    editId = 0L
                    initialDate = LocalDate.now()
                    entryState.removeState("entry")
                    draftReceipt = null
                    if (nav.currentDestination?.route != "明细")
                        nav.navigate("明细") {
                            popUpTo(nav.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                        }
                    transferData = ""
                    sheetOpen = true
                    consumeQuickEntry()
                }
            }

            val snack = remember { SnackbarHostState() }
            LaunchedEffect(message, undoBatch?.token) {
                message?.let { text ->
                    val batch = undoBatch?.takeIf {
                        vm.undo.value.isNotEmpty() && text.startsWith("已删除")
                    }
                    val undoable = batch != null
                    val result =
                        showTransientSnackbar(
                            snack,
                            text,
                            actionLabel = if (undoable) "撤销" else null,
                            withDismissAction = undoable,
                        )
                    if (undoable) {
                        if (result == SnackbarResult.ActionPerformed) vm.undoDelete(batch)
                        else vm.clearUndo(batch.token)
                    }
                    if (vm.message.value == text) vm.message.value = null
                }
            }
            val nativeHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
            val silentHaptic = remember {
                object : androidx.compose.ui.hapticfeedback.HapticFeedback {
                    override fun performHapticFeedback(
                        hapticFeedbackType: androidx.compose.ui.hapticfeedback.HapticFeedbackType
                    ) {}
                }
            }
            CompositionLocalProvider(
                androidx.compose.ui.platform.LocalHapticFeedback provides
                    if (effects.haptics) nativeHaptic else silentHaptic,
                LocalEffects provides effects,
                LocalFeedbackEvents provides remember { FeedbackEvents() },
                LocalIndication provides appPressIndication(effects, experience.motionStrength),
                LocalDarkAppearance provides dark,
                LocalExperience provides visibleExperience,
                LocalMainCurrency provides mainCurrency,
                LocalRates provides rememberRates(vm.today.collectAsStateWithLifecycle().value),
                LocalTagCatalog provides managedTags,
                LocalCurrency provides mainCurrency,
                LocalToggleAmounts provides toggleAmounts,
                LocalAmountPrivacy provides privacy,
                LocalCurrencyFrequency provides
                    remember(rows) { rows.groupingBy { it.currencyCode }.eachCount() },
                LocalAppearance provides appearance,
                LocalCategoryIndex provides remember(cats) { cats.associateBy { it.id } },
            ) {
                TrackWorth(vm)
                SideEffect { currentView.isHapticFeedbackEnabled = effects.haptics }
                val feedback = rememberAppFeedback()
                val editing = sheetOpen && !secondaryRoute && (editId == 0L || edit?.id == editId)
                Box(
                    Modifier.fillMaxSize()
                        .ledgerBackdrop(route)
                        .clearFocusOnBlankTap()
                        .activePane(!editing),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Scaffold(
                        modifier = Modifier.widthIn(max = 1100.dp).fillMaxSize(),
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                        bottomBar = {
                            if (!secondaryRoute) {
                                val density = androidx.compose.ui.platform.LocalDensity.current
                                CompositionLocalProvider(
                                    androidx.compose.ui.platform.LocalDensity provides
                                        Density(
                                            density.density,
                                            density.fontScale * appearance.scale,
                                        )
                                ) {
                                    LedgerNavigation(
                                        route,
                                        !selecting,
                                        add = {
                                            feedback()
                                            editId = 0L
                                            entryInitialType = "EXPENSE"
                                            initialDate = LocalDate.now()
                                            entryState.removeState("entry")
                                            draftReceipt = null
                                            transferData = ""
                                            sheetOpen = true
                                        },
                                    ) { label ->
                                        if (label != nav.currentDestination?.route) {
                                            navigationFocus.clearFocus()
                                            navigationKeyboard?.hide()
                                            nav.navigate(label) {
                                                popUpTo(nav.graph.startDestinationId) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                    }
                                }
                            }
                        },
                    ) { padding ->
                        // The outgoing tab must keep its viewport while the bottom bar disappears.
                        val bottom = padding.calculateBottomPadding()
                        var lastTabBottom by remember { mutableStateOf(0.dp) }
                        if (!secondaryRoute) SideEffect { lastTabBottom = bottom }
                        val tabBottom = if (secondaryRoute) lastTabBottom else bottom
                        val systemBottom =
                            WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                        CompositionLocalProvider(
                            LocalDockInset provides (tabBottom - systemBottom).coerceAtLeast(0.dp)
                        ) {
                            val transitions = motionAllowed(transitionEffects)
                            val tabs = mainRoutes
                            Box(Modifier.fillMaxSize()) {
                                NavHost(
                                    nav,
                                    startDestination = "明细",
                                    enterTransition = {
                                        routeArrival(
                                            transitions,
                                            false,
                                            targetState.destination.route in tabs,
                                        )
                                    },
                                    exitTransition = {
                                        routeDeparture(transitions, false)
                                    },
                                    popEnterTransition = {
                                        routeArrival(
                                            transitions,
                                            true,
                                            initialState.destination.route in tabs &&
                                                targetState.destination.route in tabs,
                                        )
                                    },
                                    popExitTransition = {
                                        routeDeparture(transitions, true)
                                    },
                                    modifier =
                                        Modifier.fillMaxSize()
                                            .padding(
                                                top = padding.calculateTopPadding(),
                                                bottom = systemBottom,
                                                start =
                                                    padding.calculateStartPadding(
                                                        androidx.compose.ui.platform
                                                            .LocalLayoutDirection
                                                            .current
                                                    ),
                                                end =
                                                    padding.calculateEndPadding(
                                                        androidx.compose.ui.platform
                                                            .LocalLayoutDirection
                                                            .current
                                                    ),
                                            ),
                                ) {
                                    composable("明细") { entry ->
                                        RouteSurface(
                                            nav.currentBackStackEntryAsState().value === entry
                                        ) {
                                            Details(
                                                rows,
                                                cats,
                                                onEdit = {
                                                    editId = it.id
                                                    entryState.removeState("entry")
                                                    draftReceipt = null
                                                    transferData = ""
                                                    sheetOpen = true
                                                },
                                                onDelete = { vm.deleteEntries(listOf(it)) },
                                                vm = vm,
                                                openRecurring = { openPage("账单待办") },
                                                openDuplicates = { openPage("重复账单") },
                                                openCalendar = { openPage("订阅日历") },
                                                quickSearch = quickSearch,
                                                consumeSearch = { quickSearch = false },
                                            )
                                        }
                                    }
                                    composable("洞察") { entry ->
                                        RouteSurface(
                                            nav.currentBackStackEntryAsState().value === entry
                                        ) {
                                            Insights(
                                                rows,
                                                cats,
                                                persist = vm::experience,
                                                rules = vm.budgets.collectAsState().value,
                                                openAnnual = { year -> openPage("年度报告/$year") },
                                                openBudget = { month ->
                                                    openPage("预算管理")
                                                    nav.currentBackStackEntry
                                                        ?.savedStateHandle
                                                        ?.set("budgetMonth", month.toString())
                                                },
                                            ) { d ->
                                                initialDate = d
                                                entryInitialType = "EXPENSE"
                                                editId = 0L
                                                entryState.removeState("entry")
                                                draftReceipt = null
                                                transferData = ""
                                                sheetOpen = true
                                            }
                                        }
                                    }
                                    composable("资产管理") { entry ->
                                        RouteSurface(
                                            nav.currentBackStackEntryAsState().value === entry
                                        ) {
                                            FinancePage(
                                                vm,
                                                "资产管理",
                                                { nav.popBackStack() },
                                                ::openPage,
                                                ::openTransfer,
                                            )
                                        }
                                    }
                                    composable("我的") { entry ->
                                        RouteSurface(
                                            nav.currentBackStackEntryAsState().value === entry
                                        ) {
                                            SettingsHome(vm, rows, ::openPage)
                                        }
                                    }
                                    composable(
                                        ANNUAL_REPORT_ROUTE,
                                        arguments =
                                            listOf(
                                                androidx.navigation.navArgument("year") {
                                                    type = androidx.navigation.NavType.IntType
                                                }
                                            ),
                                    ) { entry ->
                                        RouteSurface(
                                            nav.currentBackStackEntryAsState().value === entry
                                        ) {
                                            AnnualReportPage(
                                                rows,
                                                cats,
                                                entry.arguments?.getInt("year")
                                                    ?: LocalDate.now().year,
                                            ) {
                                                if (
                                                    nav.currentDestination?.route ==
                                                        ANNUAL_REPORT_ROUTE
                                                )
                                                    nav.popBackStack()
                                            }
                                        }
                                    }
                                    secondaryPages.forEach { page ->
                                        composable(page) { entry ->
                                            RouteSurface(
                                                nav.currentBackStackEntryAsState().value === entry
                                            ) {
                                                CompositionLocalProvider(
                                                    LocalDockInset provides 0.dp
                                                ) {
                                                    Settings(
                                                        vm,
                                                        cats,
                                                        page,
                                                        budgetMonth =
                                                            entry.savedStateHandle
                                                                .get<String>("budgetMonth")
                                                                ?.let(java.time.LocalDate::parse),
                                                        back = {
                                                            if (nav.currentBackStackEntry === entry)
                                                                nav.popBackStack()
                                                        },
                                                        open = ::openPage,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    legacySettingsRoutes.forEach { (oldRoute, targetRoute) ->
                                        composable(oldRoute) {
                                            LaunchedEffect(oldRoute) {
                                                nav.navigate(targetRoute) {
                                                    popUpTo(oldRoute) { inclusive = true }
                                                    launchSingleTop = true
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                BackupReminder(vm)
                if (editing) {
                    EntrySheet(
                        dismiss = {
                            transferData = ""
                            sheetOpen = false
                            draftReceipt = null
                        }
                    ) {
                        entryState.SaveableStateProvider("entry") {
                            EntryPanel(
                                edit,
                                initialDate,
                                cats,
                                busy,
                                vm = vm,
                                initialCurrency = mainCurrency,
                                initialType = entryInitialType,
                                onManage = { openPage("分类管理") },
                                onManageTags = { openPage("标签管理") },
                                initialTransfer =
                                    remember(transferData) {
                                        transferData
                                            .takeIf { it.isNotEmpty() }
                                            ?.let { Movement.read(org.json.JSONObject(it)) }
                                    },
                                draftReceipt = draftReceipt,
                                updateDraftReceipt = { draftReceipt = it },
                                save = { e ->
                                    vm.save(e) {
                                        if (e.id == 0L)
                                            vm.getApplication<Application>()
                                                .getSharedPreferences("entryDraft", 0)
                                                .edit()
                                                .remove("data")
                                                .apply()
                                        feedback()
                                        transferData = ""
                                        sheetOpen = false
                                        entryState.removeState("entry")
                                        draftReceipt = null
                                        editId = 0L
                                        nav.navigate("明细") { popUpTo("明细") { inclusive = true } }
                                    }
                                },
                            )
                        }
                    }
                }
                if (quickType?.startsWith("PAY:") == true)
                    key(quickType) {
                        PaymentPrompt(
                            vm,
                            cats,
                            quickType.removePrefix("PAY:"),
                            busy,
                            consumeQuickEntry,
                        )
                    }
                TopNotice(snack)
            }
        }
    }
}
