package com.example.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.components.PhosphorIcons
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.ui.unit.Dp
import com.example.ui.components.AppChrome
import com.example.ui.components.AppHubDrawerContent
import com.example.ui.components.BottomFadeScrim
import com.example.ui.components.ProfileAvatar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.BudgetCalculator
import com.example.data.model.BudgetInput
import com.example.data.model.BudgetsSummary
import com.example.data.model.GoalsSummary
import com.example.data.model.MoneyFlowInput
import com.example.data.export.ExportMonth
import com.example.data.model.NotificationCenterUiState
import com.example.data.model.ProductLookupResult
import com.example.data.model.SavingsGoalInput
import com.example.data.model.SavingsTransactionInput
import com.example.data.model.WishlistItemInput
import com.example.ui.components.AddTransactionSheet
import com.example.ui.components.UserAuthModal
import com.example.ui.navigation.AppDestination
import com.example.ui.screens.BudgetsScreen
import com.example.ui.screens.ExportExcelScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MoneyFlowScreen
import com.example.ui.screens.NotificationActions
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SavingsScreen
import com.example.ui.screens.SettingsScreen
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.activity.compose.BackHandler
import com.example.ui.screens.TransactionDetailScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.screens.WishlistScreen
import com.example.ui.viewmodel.ExpenseTrackerViewModel
import com.example.data.model.TransactionItem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.example.data.local.entities.BudgetEntity
import com.example.data.local.entities.MoneyFlowEntity
import com.example.data.local.entities.SavingsTransactionEntity
import com.example.data.local.entities.UserEntity
import com.example.data.local.entities.WishlistItemEntity
import com.example.ui.viewmodel.DashboardSummaryUiState
import com.example.ui.components.formatMoney
import com.example.ui.screens.TransactionAttachmentManager
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

private val PagerDestinations = listOf(
    AppDestination.HOME,
    AppDestination.TRANSACTIONS,
    AppDestination.BUDGETS,
    AppDestination.WISHLIST,
    AppDestination.SAVINGS,
    AppDestination.MONEY_FLOW,
    AppDestination.PROFILE,
    AppDestination.SETTINGS,
    AppDestination.NOTIFICATIONS,
    AppDestination.EXPORT
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppShell(
    viewModel: ExpenseTrackerViewModel,
    modifier: Modifier = Modifier
) {
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val allUsers by viewModel.allUsers.collectAsStateWithLifecycle()
    val summary by viewModel.dashboardSummary.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val savingsTransactions by viewModel.savingsTransactions.collectAsStateWithLifecycle()
    val moneyFlows by viewModel.moneyFlows.collectAsStateWithLifecycle()
    val wishlist by viewModel.wishlist.collectAsStateWithLifecycle()
    val budgets by viewModel.budgets.collectAsStateWithLifecycle()
    val budgetsSummary by viewModel.budgetsSummary.collectAsStateWithLifecycle()
    val goalsSummary by viewModel.goalsSummary.collectAsStateWithLifecycle()
    val customCategories by viewModel.customCategories.collectAsStateWithLifecycle()
    val notificationCenter by viewModel.notificationCenter.collectAsStateWithLifecycle()
    val exportMonths by viewModel.exportMonths.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Receipts are stored per transaction on disk, apart from the database, so whatever removes
    // transactions in bulk also removes their files.
    fun deleteAttachmentsOf(items: List<TransactionItem>) {
        val keys = items.map { TransactionAttachmentManager.getTransactionKey(it.type, it.id) }
        scope.launch(Dispatchers.IO) {
            keys.forEach { TransactionAttachmentManager.deleteAttachments(context, it) }
        }
    }
    val removeAccount = {
        deleteAttachmentsOf(transactions)
        viewModel.deleteCurrentUser()
    }
    val clearData = {
        deleteAttachmentsOf(transactions)
        viewModel.clearCurrentUserData()
    }
    val updateProfile = { name: String, email: String, pfp: String?, onResult: (String?) -> Unit ->
        viewModel.updateProfile(name, email, pfp, onResult)
    }

    val pagerState = key("dock_pager") {
        rememberPagerState { PagerDestinations.size }
    }
    val currentDestination = PagerDestinations[pagerState.currentPage]

    // Handle "Navigate To" requests from within screens (e.g. "See all -> transactions")
    val navigateToDestination = { routeName: String ->
        val page = PagerDestinations.indexOfFirst { it.route == routeName }
        if (page >= 0) pagerState.requestScrollToPage(page)
    }

    val notificationActions = remember(viewModel) {
        NotificationActions(
            onMarkRead = { viewModel.markNotificationRead(it) },
            onMarkAllRead = viewModel::markAllNotificationsRead,
            onDismiss = { viewModel.dismissNotifications(it) },
            onRestore = { viewModel.restoreNotifications(it) },
            onRestoreAllDismissed = viewModel::restoreDismissedNotifications,
            onSetCategoryEnabled = { category, enabled -> viewModel.setNotificationCategoryEnabled(category, enabled) }
        )
    }

    var showAddTransactionSheet by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<TransactionItem?>(null) }
    var viewingTransaction by remember { mutableStateOf<TransactionItem?>(null) }
    var transactionToDelete by remember { mutableStateOf<TransactionItem?>(null) }
    var showAuthModal by remember { mutableStateOf(false) }
    var isWishlistDetailActive by remember { mutableStateOf(false) }
    // Page whose own add form the dock's add button asked to open; cleared once that page opens it.
    var dockAddRequest by remember { mutableStateOf<AppDestination?>(null) }

    val addSheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden }
    )
    val authSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val isDrawerOpen = drawerState.isOpen || drawerState.targetValue == DrawerValue.Open
    val hasShellOverlay = isDrawerOpen || viewingTransaction != null
    val isWishlistDetailVisible = currentDestination == AppDestination.WISHLIST && isWishlistDetailActive
    val pageSwipeEnabled = !hasShellOverlay && !isWishlistDetailVisible

    // Register before the pager so a screen can handle Back within its own content first.
    BackHandler(enabled = hasShellOverlay || currentDestination != AppDestination.HOME) {
        when {
            isDrawerOpen -> scope.launch { drawerState.close() }
            viewingTransaction != null -> viewingTransaction = null
            else -> navigateToDestination(AppDestination.HOME.route)
        }
    }

    val openDrawerOnSwipeRight = remember(pagerState, drawerState, scope) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val horizontal = abs(available.x) > abs(available.y)
                val atFirstPage = pagerState.currentPage == 0 &&
                        pagerState.currentPageOffsetFraction == 0f
                return if (source == NestedScrollSource.UserInput && available.x > 0f &&
                    horizontal && atFirstPage && drawerState.isClosed
                ) {
                    scope.launch { drawerState.open() }
                    available
                } else {
                    Offset.Zero
                }
            }
        }
    }

    // Retain the last viewing transaction item so content remains fully rendered during exit transition
    var activeDetailTransaction by remember { mutableStateOf<TransactionItem?>(null) }
    if (viewingTransaction != null) {
        activeDetailTransaction = viewingTransaction
    }

    val detailSlideProgress by animateFloatAsState(
        targetValue = if (viewingTransaction != null) 1f else 0f,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "transaction_detail_slide"
    )

    // The hub drawer behind Home's menu button, shared by the phone and wide layouts.
    val hubDrawerSheet: @Composable () -> Unit = {
        ModalDrawerSheet(
            drawerContainerColor = MaterialTheme.colorScheme.background,
            drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
            windowInsets = WindowInsets(0, 0, 0, 0),
            modifier = Modifier.width(312.dp)
        ) {
            AppHubDrawerContent(
                currentUser = currentUser,
                currentDestination = currentDestination,
                accountCount = allUsers.size,
                onNavigate = { dest ->
                    scope.launch { drawerState.close() }
                    navigateToDestination(dest.route)
                },
                onSwitchProfile = {
                    scope.launch { drawerState.close() }
                    showAuthModal = true
                }
            )
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 720.dp

        // Background Screen Container (Shifts to the left with dimming, creating depth/parallax movement like Instagram/iOS push)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = -(size.width * 0.25f * detailSlideProgress)
                }
        ) {
            if (isWideScreen) {
                // Tablet & Desktop Canonical Layout with NavigationRail. Home's menu button opens
                // the same hub drawer as on phones; the rail already covers navigation, so here
                // the drawer opens from that button only, never from a swipe.
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    gesturesEnabled = drawerState.isOpen,
                    scrimColor = Color.Black.copy(alpha = 0.55f),
                    drawerContent = hubDrawerSheet
                ) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                            containerColor = MaterialTheme.colorScheme.surface,
                            header = {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(vertical = 16.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer)
                                            .clickable { showAuthModal = true },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = PhosphorIcons.Bold.User,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(16.dp))
                                    FloatingActionButton(
                                        onClick = { 
                                            editingTransaction = null
                                            showAddTransactionSheet = true 
                                        },
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("rail_fab_add")
                                    ) {
                                        Icon(imageVector = PhosphorIcons.Bold.Plus, contentDescription = "Add Flow")
                                    }
                                }
                            }
                        ) {
                            PagerDestinations.forEach { dest ->
                                NavigationRailItem(
                                    selected = currentDestination == dest,
                                    onClick = { navigateToDestination(dest.route) },
                                    icon = { Icon(imageVector = dest.icon, contentDescription = dest.title) },
                                    label = { Text(dest.title, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("rail_item_${dest.route}")
                                )
                            }
                        }

                        // Main Content for Wide Screens
                        Scaffold { innerPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                Box(modifier = Modifier.widthIn(max = 1100.dp)) {
                                    ScreenRouter(
                                        pagerState = pagerState,
                                        pageSwipeEnabled = pageSwipeEnabled,
                                        currentUser = currentUser,
                                        summary = summary,
                                        transactions = transactions,
                                        moneyFlows = moneyFlows,
                                        wishlist = wishlist,
                                        savingsTransactions = savingsTransactions,
                                        budgets = budgets,
                                        budgetsSummary = budgetsSummary,
                                        goalsSummary = goalsSummary,
                                        notificationCenter = notificationCenter,
                                        notificationActions = notificationActions,
                                        exportMonths = exportMonths,
                                        excelFileNameFor = viewModel::excelExportFileName,
                                        onBuildExcel = viewModel::buildExcelExport,
                                        allUsersCount = allUsers.size,
                                        onNavigateTo = navigateToDestination,
                                        onOpenAddTransaction = {
                                            editingTransaction = null
                                            showAddTransactionSheet = true
                                        },
                                        onOpenAuthModal = { showAuthModal = true },
                                        onDeleteTransaction = { transactionToDelete = it },
                                        onEditTransaction = { item ->
                                            viewingTransaction = item
                                        },
                                        onUpdateSalaryAndPayday = { salary, payday, logThisMonth ->
                                            viewModel.updateSalaryAndPayday(salary, payday, logThisMonth)
                                        },
                                        onAddMoneyFlow = { viewModel.addMoneyFlow(it) },
                                        onUpdateMoneyFlow = { id, input -> viewModel.updateMoneyFlow(id, input) },
                                        onDeleteMoneyFlow = { viewModel.deleteMoneyFlow(it) },
                                        onToggleMoneyFlow = { viewModel.toggleMoneyFlowSettled(it) },
                                        onAddWishlistItem = { viewModel.addWishlistItem(it) },
                                        onUpdateWishlistItem = { id, input -> viewModel.updateWishlistItem(id, input) },
                                        onDeleteWishlistItem = { viewModel.deleteWishlistItem(it) },
                                        onLookupProduct = viewModel::lookupProduct,
                                        onToggleWishlist = { viewModel.toggleWishlistItem(it) },
                                        onAddSavingsTransaction = { viewModel.addSavingsTransaction(it) },
                                        onUpdateSavingsTransaction = { id, input -> viewModel.updateSavingsTransaction(id, input) },
                                        onDeleteSavingsTransaction = { viewModel.deleteSavingsTransaction(it) },
                                        onAddBudget = { viewModel.addBudget(it) },
                                        onUpdateBudget = { id, input -> viewModel.updateBudget(id, input) },
                                        onDeleteBudget = { viewModel.deleteBudget(it) },
                                        onAddGoal = { input, starting -> viewModel.addSavingsGoal(input, starting) },
                                        onUpdateGoal = { id, input -> viewModel.updateSavingsGoal(id, input) },
                                        onDeleteGoal = { viewModel.deleteSavingsGoal(it) },
                                        onContributeToGoal = { goalId, type, amount, note -> viewModel.contributeToGoal(goalId, type, amount, note) },
                                        onUpdateCurrency = { viewModel.updateCurrency(it) },
                                        onExportData = viewModel::exportUserDataToJson,
                                        onImportData = viewModel::importUserDataFromJson,
                                        onRemoveAccount = removeAccount,
                                        onUpdateProfile = updateProfile,
                                        onClearData = clearData,
                                        pageBackEnabled = !hasShellOverlay,
                                        onWishlistDetailToggle = { isWishlistDetailActive = it },
                                        onOpenDrawer = { scope.launch { drawerState.open() } }
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Mobile canonical layout: pages draw full-bleed, with the gradient top bar
                // and the floating dock overlaid on top of them.
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    // Only Home offers the drawer, so no other page can be swiped into it.
                    gesturesEnabled = drawerState.isOpen ||
                            (currentDestination == AppDestination.HOME && viewingTransaction == null),
                    scrimColor = Color.Black.copy(alpha = 0.55f),
                    drawerContent = hubDrawerSheet
                ) {
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        contentWindowInsets = WindowInsets(0, 0, 0, 0)
                    ) { _ ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .nestedScroll(openDrawerOnSwipeRight)
                        ) {
                        ScreenRouter(
                            pagerState = pagerState,
                            pageSwipeEnabled = pageSwipeEnabled,
                            currentUser = currentUser,
                            summary = summary,
                            transactions = transactions,
                            moneyFlows = moneyFlows,
                            wishlist = wishlist,
                            savingsTransactions = savingsTransactions,
                            budgets = budgets,
                            budgetsSummary = budgetsSummary,
                            goalsSummary = goalsSummary,
                            notificationCenter = notificationCenter,
                            notificationActions = notificationActions,
                            exportMonths = exportMonths,
                            excelFileNameFor = viewModel::excelExportFileName,
                            onBuildExcel = viewModel::buildExcelExport,
                            allUsersCount = allUsers.size,
                            onNavigateTo = navigateToDestination,
                            onOpenAddTransaction = {
                                editingTransaction = null
                                showAddTransactionSheet = true
                            },
                            onOpenAuthModal = { showAuthModal = true },
                            onDeleteTransaction = { transactionToDelete = it },
                            onEditTransaction = { item ->
                                viewingTransaction = item
                            },
                            onUpdateSalaryAndPayday = { salary, payday, logThisMonth ->
                                viewModel.updateSalaryAndPayday(salary, payday, logThisMonth)
                            },
                            onAddMoneyFlow = { viewModel.addMoneyFlow(it) },
                            onUpdateMoneyFlow = { id, input -> viewModel.updateMoneyFlow(id, input) },
                            onDeleteMoneyFlow = { viewModel.deleteMoneyFlow(it) },
                            onToggleMoneyFlow = { viewModel.toggleMoneyFlowSettled(it) },
                            onAddWishlistItem = { viewModel.addWishlistItem(it) },
                            onUpdateWishlistItem = { id, input -> viewModel.updateWishlistItem(id, input) },
                            onDeleteWishlistItem = { viewModel.deleteWishlistItem(it) },
                            onLookupProduct = viewModel::lookupProduct,
                            onToggleWishlist = { viewModel.toggleWishlistItem(it) },
                            onAddSavingsTransaction = { viewModel.addSavingsTransaction(it) },
                            onUpdateSavingsTransaction = { id, input -> viewModel.updateSavingsTransaction(id, input) },
                            onDeleteSavingsTransaction = { viewModel.deleteSavingsTransaction(it) },
                            onAddBudget = { viewModel.addBudget(it) },
                            onUpdateBudget = { id, input -> viewModel.updateBudget(id, input) },
                            onDeleteBudget = { viewModel.deleteBudget(it) },
                            onAddGoal = { input, starting -> viewModel.addSavingsGoal(input, starting) },
                            onUpdateGoal = { id, input -> viewModel.updateSavingsGoal(id, input) },
                            onDeleteGoal = { viewModel.deleteSavingsGoal(it) },
                            onContributeToGoal = { goalId, type, amount, note -> viewModel.contributeToGoal(goalId, type, amount, note) },
                            onUpdateCurrency = { viewModel.updateCurrency(it) },
                            onExportData = viewModel::exportUserDataToJson,
                            onImportData = viewModel::importUserDataFromJson,
                            onRemoveAccount = removeAccount,
                            onUpdateProfile = updateProfile,
                            onClearData = clearData,
                            pageBackEnabled = !hasShellOverlay,
                            dockBottomPadding = AppChrome.BottomContentPadding,
                            onOpenDrawer = { scope.launch { drawerState.open() } },
                            dockAddRequest = dockAddRequest,
                            onDockAddRequestHandled = { dockAddRequest = null },
                            onWishlistDetailToggle = { isWishlistDetailActive = it }
                        )

                        // Bottom chrome: a fade that darkens page content as it scrolls
                        // beneath, with the dock floating on top so it stays legible.
                        AnimatedVisibility(
                            visible = !isWishlistDetailVisible,
                            enter = slideInVertically(
                                initialOffsetY = { fullHeight -> fullHeight },
                                animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
                            ) + fadeIn(animationSpec = tween(durationMillis = 200)),
                            exit = slideOutVertically(
                                targetOffsetY = { fullHeight -> fullHeight },
                                animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
                            ) + fadeOut(animationSpec = tween(durationMillis = 200)),
                            label = "bottom_dock_visibility",
                            modifier = Modifier.align(Alignment.BottomCenter)
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                BottomFadeScrim()
                                Column {
                                    FloatingDock(
                                        pagerState = pagerState,
                                        currentDestination = currentDestination,
                                        currentUser = currentUser,
                                        onNavigate = { page ->
                                            scope.launch {
                                                pagerState.animateScrollToPage(
                                                    page,
                                                    animationSpec = tween(200, easing = FastOutSlowInEasing)
                                                )
                                            }
                                        },
                                        onDockAdd = {
                                            when (currentDestination) {
                                                AppDestination.TRANSACTIONS -> {
                                                    editingTransaction = null
                                                    showAddTransactionSheet = true
                                                }
                                                AppDestination.WISHLIST,
                                                AppDestination.MONEY_FLOW,
                                                AppDestination.BUDGETS -> dockAddRequest = currentDestination
                                                AppDestination.HOME,
                                                AppDestination.SAVINGS,
                                                AppDestination.PROFILE,
                                                AppDestination.SETTINGS,
                                                AppDestination.NOTIFICATIONS,
                                                AppDestination.EXPORT -> Unit
                                            }
                                        },
                                        onOpenProfile = {
                                            navigateToDestination(AppDestination.PROFILE.route)
                                        }
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Spacer(modifier = Modifier.navigationBarsPadding())
                                }
                            }
                        }
                        }
                    }
                }
            }

            // Dark Scrim overlay over background during Transaction Detail slide
            if (detailSlideProgress > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.25f * detailSlideProgress))
                )
            }
        }
    }

    // Add / Edit Transaction Bottom Sheet
    if (showAddTransactionSheet) {
        AddTransactionSheet(
            currency = currentUser?.currencySymbol ?: "₹",
            sheetState = addSheetState,
            onDismiss = {
                showAddTransactionSheet = false
                editingTransaction = null
            },
            initialItem = editingTransaction,
            customCategories = customCategories,
            onCreateCustomCategory = { name, emoji, type, colorHex ->
                viewModel.addCustomCategory(name, emoji, type, colorHex)
            },
            onSaveTransaction = { type, title, amount, category, notes, method, date, recurrence ->
                val currentEdit = editingTransaction
                if (currentEdit != null) {
                    viewModel.updateTransaction(
                        original = currentEdit,
                        type = type,
                        title = title,
                        amount = amount,
                        category = category,
                        date = date,
                        notes = notes,
                        paymentMethod = method,
                        recurrence = recurrence
                    ) { saved ->
                        scope.launch {
                            // Switching between expense and income gives the entry a new id, and
                            // its receipts are filed under type and id, so they move with it.
                            if (saved.type != currentEdit.type) {
                                withContext(Dispatchers.IO) {
                                    TransactionAttachmentManager.moveAttachments(
                                        context,
                                        TransactionAttachmentManager.getTransactionKey(currentEdit.type, currentEdit.id),
                                        TransactionAttachmentManager.getTransactionKey(saved.type, saved.id)
                                    )
                                }
                            }
                            // A detail page left open on this entry follows it to its new identity.
                            if (viewingTransaction?.let { it.id == currentEdit.id && it.type == currentEdit.type } == true) {
                                viewingTransaction = saved
                            }
                        }
                    }
                } else {
                    viewModel.addTransaction(
                        type = type,
                        title = title,
                        amount = amount,
                        category = category,
                        notes = notes,
                        paymentMethod = method,
                        date = date,
                        recurrence = recurrence
                    )
                }
                editingTransaction = null
                showAddTransactionSheet = false
            }
        )
    }

    // User Authentication & Account Switcher Modal
    if (showAuthModal) {
        UserAuthModal(
            currentUser = currentUser,
            allUsers = allUsers,
            sheetState = authSheetState,
            onDismiss = { showAuthModal = false },
            onSwitchUser = { user ->
                viewModel.switchUser(user)
            },
            onRegisterUser = { username, email, displayName, emoji, colorHex, imagePath, onResult ->
                viewModel.registerNewUser(
                    username = username,
                    email = email,
                    displayName = displayName,
                    avatarEmoji = emoji,
                    avatarColorHex = colorHex,
                    avatarImagePath = imagePath,
                    onSuccess = { onResult(null) },
                    onError = { onResult(it) }
                )
            }
        )
    }

    // Transaction Detail View (GPU accelerated parallax slide animation matching Instagram/iOS push physics)
    if (detailSlideProgress > 0f || viewingTransaction != null) {
        activeDetailTransaction?.let { snapshot ->
            // The stored entry rather than the one tapped, so an edit made from this page shows on
            // it straight away and a second edit starts from the saved values. The snapshot only
            // remains for the slide-out after a delete.
            val tx = transactions.find { it.id == snapshot.id && it.type == snapshot.type } ?: snapshot
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = (1f - detailSlideProgress) * size.width
                        shadowElevation = 16.dp.toPx()
                    }
            ) {
                TransactionDetailScreen(
                    item = tx,
                    currency = currentUser?.currencySymbol ?: "₹",
                    onBack = { viewingTransaction = null },
                    onEdit = {
                        editingTransaction = tx
                        showAddTransactionSheet = true
                    },
                    onDelete = {
                        transactionToDelete = tx
                    }
                )
            }
        }
    }

    // Delete Confirmation Dialog
    transactionToDelete?.let { tx ->
        AlertDialog(
            onDismissRequest = { transactionToDelete = null },
            title = { Text("Delete Transaction?", fontWeight = FontWeight.Bold, color = Color.White) },
            text = {
                Text(
                    text = "Are you sure you want to remove \"${tx.title}\" (${formatMoney(currentUser?.currencySymbol ?: "₹", tx.amount)})? This cannot be undone.",
                    color = Color(0xFFF4F4F6)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteTransaction(tx)
                        deleteAttachmentsOf(listOf(tx))
                        transactionToDelete = null
                        viewingTransaction = null // Close detail if deleting from there
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF0C0F14)
                    )
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold, color = Color(0xFF0C0F14))
                }
            },
            dismissButton = {
                TextButton(onClick = { transactionToDelete = null }) {
                    Text("Cancel", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun ScreenRouter(
    pagerState: PagerState,
    pageSwipeEnabled: Boolean,
    currentUser: UserEntity?,
    summary: DashboardSummaryUiState,
    transactions: List<TransactionItem>,
    moneyFlows: List<MoneyFlowEntity>,
    wishlist: List<WishlistItemEntity>,
    savingsTransactions: List<SavingsTransactionEntity>,
    budgets: List<BudgetEntity>,
    budgetsSummary: BudgetsSummary,
    goalsSummary: GoalsSummary,
    notificationCenter: NotificationCenterUiState,
    notificationActions: NotificationActions,
    exportMonths: List<ExportMonth>,
    excelFileNameFor: (Set<ExportMonth>) -> String,
    onBuildExcel: suspend (Set<ExportMonth>) -> ByteArray?,
    allUsersCount: Int,
    onNavigateTo: (String) -> Unit,
    onOpenAddTransaction: () -> Unit,
    onOpenAuthModal: () -> Unit,
    onDeleteTransaction: (TransactionItem) -> Unit,
    onEditTransaction: (TransactionItem) -> Unit,
    onUpdateSalaryAndPayday: (Double, Int, Boolean) -> Unit,
    onAddMoneyFlow: (MoneyFlowInput) -> Unit,
    onUpdateMoneyFlow: (Long, MoneyFlowInput) -> Unit,
    onDeleteMoneyFlow: (MoneyFlowEntity) -> Unit,
    onToggleMoneyFlow: (MoneyFlowEntity) -> Unit,
    onAddWishlistItem: (WishlistItemInput) -> Unit,
    onUpdateWishlistItem: (Long, WishlistItemInput) -> Unit,
    onDeleteWishlistItem: (WishlistItemEntity) -> Unit,
    onLookupProduct: suspend (String) -> ProductLookupResult,
    onToggleWishlist: (WishlistItemEntity) -> Unit,
    onAddSavingsTransaction: (SavingsTransactionInput) -> Unit,
    onUpdateSavingsTransaction: (Long, SavingsTransactionInput) -> Unit,
    onDeleteSavingsTransaction: (Long) -> Unit,
    onAddBudget: (BudgetInput) -> Unit,
    onUpdateBudget: (Long, BudgetInput) -> Unit,
    onDeleteBudget: (Long) -> Unit,
    onAddGoal: (SavingsGoalInput, Double) -> Unit,
    onUpdateGoal: (Long, SavingsGoalInput) -> Unit,
    onDeleteGoal: (Long) -> Unit,
    onContributeToGoal: (Long, String, Double, String) -> String?,
    onUpdateCurrency: (String) -> Unit,
    onExportData: suspend () -> String?,
    onImportData: suspend (String) -> Boolean,
    onRemoveAccount: () -> Unit,
    onUpdateProfile: (String, String, String?, (String?) -> Unit) -> Unit,
    onClearData: () -> Unit,
    pageBackEnabled: Boolean,
    dockBottomPadding: Dp = 0.dp,
    onOpenDrawer: () -> Unit = {},
    dockAddRequest: AppDestination? = null,
    onDockAddRequestHandled: () -> Unit = {},
    onWishlistDetailToggle: (Boolean) -> Unit = {}
) {
    val screen: @Composable (AppDestination) -> Unit = { destination ->
        when (destination) {
            AppDestination.HOME -> HomeScreen(
                currentUser = currentUser,
                summary = summary,
                budgetsSummary = budgetsSummary,
                goalsSummary = goalsSummary,
                onNavigateTo = onNavigateTo,
                onOpenAddTransaction = onOpenAddTransaction,
                onEditTransaction = onEditTransaction,
                onOpenAuthModal = onOpenAuthModal,
                onOpenDrawer = onOpenDrawer,
                unreadNotificationCount = notificationCenter.unreadCount
            )
            AppDestination.TRANSACTIONS -> TransactionsScreen(
                currentUser = currentUser,
                transactions = transactions,
                onDeleteTransaction = onDeleteTransaction,
                onEditTransaction = onEditTransaction,
                onOpenAddTransaction = onOpenAddTransaction
            )
            AppDestination.MONEY_FLOW -> MoneyFlowScreen(
                currentUser = currentUser,
                moneyFlows = moneyFlows,
                onAddMoneyFlow = onAddMoneyFlow,
                onUpdateMoneyFlow = onUpdateMoneyFlow,
                onDeleteMoneyFlow = onDeleteMoneyFlow,
                onToggleSettled = onToggleMoneyFlow,
                addRequested = dockAddRequest == AppDestination.MONEY_FLOW,
                onAddRequestHandled = onDockAddRequestHandled
            )
            AppDestination.WISHLIST -> WishlistScreen(
                currentUser = currentUser,
                wishlistItems = wishlist,
                adultMoneyBalance = summary.adultMoneyBalance,
                onAddWishlistItem = onAddWishlistItem,
                onUpdateWishlistItem = onUpdateWishlistItem,
                onDeleteWishlistItem = onDeleteWishlistItem,
                onLookupProduct = onLookupProduct,
                onTogglePurchased = onToggleWishlist,
                addRequested = dockAddRequest == AppDestination.WISHLIST,
                onAddRequestHandled = onDockAddRequestHandled,
                onDetailViewToggle = onWishlistDetailToggle,
                backEnabled = pageBackEnabled &&
                    PagerDestinations[pagerState.currentPage] == AppDestination.WISHLIST
            )
            AppDestination.SAVINGS -> SavingsScreen(
                currentUser = currentUser,
                savingsTransactions = savingsTransactions,
                adultMoneyBalance = summary.adultMoneyBalance,
                emergencyFundBalance = summary.emergencyFundBalance,
                goalsSummary = goalsSummary,
                onAddSavingsTransaction = onAddSavingsTransaction,
                onUpdateSavingsTransaction = onUpdateSavingsTransaction,
                onDeleteSavingsTransaction = onDeleteSavingsTransaction,
                onAddGoal = onAddGoal,
                onUpdateGoal = onUpdateGoal,
                onDeleteGoal = onDeleteGoal,
                onContributeToGoal = onContributeToGoal
            )
            AppDestination.BUDGETS -> BudgetsScreen(
                currentUser = currentUser,
                budgets = budgets,
                summary = budgetsSummary,
                suggestedCategories = BudgetCalculator.categoriesWithoutBudget(budgets, transactions),
                onAddBudget = onAddBudget,
                onUpdateBudget = onUpdateBudget,
                onDeleteBudget = onDeleteBudget,
                addRequested = dockAddRequest == AppDestination.BUDGETS,
                onAddRequestHandled = onDockAddRequestHandled
            )
            AppDestination.NOTIFICATIONS -> NotificationsScreen(
                center = notificationCenter,
                actions = notificationActions,
                onNavigateTo = onNavigateTo,
                onBack = { onNavigateTo(AppDestination.HOME.route) },
                dockBottomPadding = dockBottomPadding
            )
            AppDestination.EXPORT -> ExportExcelScreen(
                months = exportMonths,
                fileNameFor = excelFileNameFor,
                onBuildFile = onBuildExcel,
                onBack = { onNavigateTo(AppDestination.HOME.route) },
                dockBottomPadding = dockBottomPadding
            )
            AppDestination.PROFILE -> ProfileScreen(
                currentUser = currentUser,
                transactions = transactions,
                onOpenAuthModal = onOpenAuthModal,
                onRemoveAccount = onRemoveAccount,
                onUpdateProfile = onUpdateProfile,
                onBackToHome = { onNavigateTo(AppDestination.HOME.route) }
            )
            AppDestination.SETTINGS -> SettingsScreen(
                currentUser = currentUser,
                onOpenAuthModal = onOpenAuthModal,
                onUpdateSalaryAndPayday = onUpdateSalaryAndPayday,
                onUpdateCurrency = onUpdateCurrency,
                onExportData = onExportData,
                onImportData = onImportData,
                onRemoveAccount = onRemoveAccount,
                onUpdateProfile = { name, email, pfp -> onUpdateProfile(name, email, pfp) {} },
                onClearData = onClearData,
                onBackToHome = { onNavigateTo(AppDestination.HOME.route) },
                dockBottomPadding = dockBottomPadding
            )
        }
    }

    val screenState = rememberSaveableStateHolder()
    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize(),
        userScrollEnabled = pageSwipeEnabled,
        key = { PagerDestinations[it].route }
    ) { pageIndex ->
        val destination = PagerDestinations[pageIndex]
        screenState.SaveableStateProvider(destination.route) { screen(destination) }
    }
}

/**
 * A sliding page strip with a fixed add button and profile avatar over the [BottomFadeScrim].
 */
@Composable
private fun FloatingDock(
    pagerState: PagerState,
    currentDestination: AppDestination,
    currentUser: UserEntity?,
    onNavigate: (Int) -> Unit,
    onDockAdd: () -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DockItemSpacing)
    ) {
        DockPageStrip(pagerState, currentDestination, onNavigate)
        DockAddMorphButton(
            currentDestination = currentDestination,
            onClick = onDockAdd,
            size = DockItemSize,
            modifier = Modifier.testTag("dock_add_flow_button")
        )

        Spacer(modifier = Modifier.weight(1f))

        ProfileAvatar(
            currentUser = currentUser,
            size = DockItemSize,
            onClick = onOpenProfile,
            contentDescription = "Open profile",
            modifier = Modifier.testTag("dock_profile_button")
        )
    }
}

private const val DockPageCount = 3
private val DockItemSize = 42.dp
private val DockItemSpacing = 10.dp
private val DockEdgeFadeWidth = 56.dp

@Composable
private fun DockPageStrip(
    pagerState: PagerState,
    currentDestination: AppDestination,
    onNavigate: (Int) -> Unit
) {
    Layout(
        modifier = Modifier
            .width(DockItemSize * DockPageCount + DockItemSpacing * (DockPageCount - 1))
            .height(DockItemSize)
            .graphicsLayer {
                clip = true
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()

                // Soften only the tabs crossing an edge, using the same positions as placement.
                val firstPage = pagerState.firstDockPage()
                val leadingPage = firstPage.toInt()
                val iconWidth = DockItemSize.roundToPx().toFloat()
                val stride = (DockItemSize + DockItemSpacing).toPx()
                val leadingWidth = iconWidth + dockItemX(leadingPage, firstPage, stride)
                val trailingWidth = size.width - dockItemX(leadingPage + DockPageCount, firstPage, stride)
                val startsOnLeft = layoutDirection == LayoutDirection.Ltr
                drawDockEdgeFade(leadingWidth, iconWidth, onLeft = startsOnLeft)
                drawDockEdgeFade(trailingWidth, iconWidth, onLeft = !startsOnLeft)
            }
            .selectableGroup(),
        content = {
            PagerDestinations.forEachIndexed { page, destination ->
                DockCircleItem(
                    icon = destination.icon,
                    title = destination.title,
                    isSelected = currentDestination == destination,
                    onClick = { onNavigate(page) },
                    modifier = Modifier.testTag("nav_item_${destination.route}")
                )
            }
        }
    ) { measurables, constraints ->
        val iconSize = DockItemSize.roundToPx()
        val stride = (DockItemSize + DockItemSpacing).toPx()
        val icons = measurables.map { it.measure(Constraints.fixed(iconSize, iconSize)) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            // Read the live offset during placement so the strip moves with the pager.
            val firstPage = pagerState.firstDockPage()
            icons.forEachIndexed { index, icon ->
                val x = dockItemX(index, firstPage, stride)
                if (x < constraints.maxWidth && x + icon.width > 0) {
                    icon.placeRelative(x, 0)
                }
            }
        }
    }
}

private fun PagerState.firstDockPage(): Float =
    (currentPage + currentPageOffsetFraction - (DockPageCount - 1))
        .coerceIn(0f, (PagerDestinations.size - DockPageCount).toFloat())

private fun dockItemX(page: Int, firstPage: Float, stride: Float): Int =
    ((page - firstPage) * stride).roundToInt()

private fun DrawScope.drawDockEdgeFade(visibleWidth: Float, iconWidth: Float, onLeft: Boolean) {
    if (visibleWidth <= 0f || visibleWidth >= iconWidth) return

    val visibleFraction = visibleWidth / iconWidth
    val opacity = visibleFraction * visibleFraction * (3f - 2f * visibleFraction)
    // Let the gradient extend beyond the visible fragment so slivers stay faint.
    val fadeWidth = DockEdgeFadeWidth.toPx() * sqrt(1f - visibleFraction)
    val edge = if (onLeft) 0f else size.width
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(Color.Transparent, Color.Black.copy(alpha = opacity)),
            startX = edge,
            endX = if (onLeft) edge + fadeWidth else edge - fadeWidth
        ),
        topLeft = Offset(if (onLeft) 0f else size.width - visibleWidth, 0f),
        size = Size(visibleWidth, size.height),
        blendMode = BlendMode.DstIn
    )
}

// Accent of the page's own add FAB; null for pages without one (dock button shows the "O").
private fun AppDestination.dockAddAccent(): Color? = when (this) {
    AppDestination.TRANSACTIONS,
    AppDestination.WISHLIST,
    AppDestination.MONEY_FLOW,
    AppDestination.BUDGETS -> Color(0xFF87CEEB)
    AppDestination.HOME, AppDestination.SAVINGS, AppDestination.PROFILE, AppDestination.SETTINGS,
    AppDestination.NOTIFICATIONS, AppDestination.EXPORT -> null
}

@Composable
private fun DockAddMorphButton(
    currentDestination: AppDestination,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp
) {
    val accent = currentDestination.dockAddAccent()

    // 0 = hollow "O", 1 = plus-shaped cutout
    val morph by animateFloatAsState(
        targetValue = if (accent != null) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 240f),
        label = "dock_add_morph"
    )
    val tint by animateColorAsState(
        targetValue = accent ?: Color.White,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "dock_add_tint"
    )

    Canvas(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .clickable(enabled = accent != null, onClick = onClick)
            .semantics { contentDescription = "Add Flow" }
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    ) {
        drawCircle(color = tint)

        // The hole is two rounded bars. As full circles of holeDiameter they form the "O";
        // shrinking to long thin bars they become the "+". Thickness eases out faster than
        // length so the circle pinches into arms rather than just scaling down.
        // Proportions are fractions of the button so the shape survives any size.
        val canvasSize = this.size.minDimension
        val holeDiameter = canvasSize * (32f / 42f)
        val plusLength = canvasSize * (16f / 42f)
        val plusThickness = canvasSize * (3f / 42f)
        val maxHole = canvasSize - 2.dp.toPx()

        val thicknessProgress = if (morph in 0f..1f) 1f - (1f - morph) * (1f - morph) else morph
        val thickness = (holeDiameter + (plusThickness - holeDiameter) * thicknessProgress)
            .coerceIn(0f, maxHole)
        val length = (holeDiameter + (plusLength - holeDiameter) * morph)
            .coerceIn(thickness, maxHole)
        val corner = CornerRadius(thickness / 2f)

        drawRoundRect(
            color = Color.Black,
            topLeft = Offset(center.x - length / 2f, center.y - thickness / 2f),
            size = Size(length, thickness),
            cornerRadius = corner,
            blendMode = BlendMode.Clear
        )
        drawRoundRect(
            color = Color.Black,
            topLeft = Offset(center.x - thickness / 2f, center.y - length / 2f),
            size = Size(thickness, length),
            cornerRadius = corner,
            blendMode = BlendMode.Clear
        )
    }
}

/**
 * One dock circle. Selected reads as a solid light disc with a dark glyph; unselected is a
 * hairline ring over the darkened background.
 */
@Composable
private fun DockCircleItem(
    icon: ImageVector,
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            Color.White.copy(alpha = 0.06f)
        },
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "dock_item_container"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            Color.White.copy(alpha = 0.78f)
        },
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "dock_item_tint"
    )
    val borderAlpha by animateFloatAsState(
        targetValue = if (isSelected) 0f else 0.16f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "dock_item_border"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isSelected) 1.08f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = 400f
        ),
        label = "dock_item_scale"
    )

    Box(
        modifier = modifier
            .size(DockItemSize)
            .clip(CircleShape)
            .background(containerColor)
            .border(width = 1.5.dp, color = Color.White.copy(alpha = borderAlpha), shape = CircleShape)
            .selectable(selected = isSelected, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = title },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier
                .size(18.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                }
        )
    }
}
