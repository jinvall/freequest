package com.example

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Troubleshoot
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Troubleshoot
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.freequest.core.model.ResourceItem
import com.example.freequest.platform.android.ExportFormat
import com.example.freequest.platform.android.FreeQuestNotifier
import com.example.freequest.platform.android.configureAppCheck
import com.example.freequest.ui.FreeQuestViewModel
import com.example.freequest.ui.screens.CrawlerScreen
import com.example.freequest.ui.screens.DashboardScreen
import com.example.freequest.ui.screens.DiagnosticsScreen
import com.example.freequest.ui.screens.ResourceDetailSheet
import com.example.freequest.ui.screens.SavedScreen
import com.example.freequest.ui.screens.SearchScreen
import com.example.ui.theme.FreeQuestTheme

sealed class FreeQuestDest(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    data object Discover : FreeQuestDest("discover", "Discover", Icons.Filled.Dashboard, Icons.Outlined.Dashboard)
    data object Search : FreeQuestDest("search", "Search", Icons.Filled.Search, Icons.Outlined.Search)
    data object Crawler : FreeQuestDest("crawler", "Crawler", Icons.Filled.Radar, Icons.Outlined.Radar)
    data object Saved : FreeQuestDest("saved", "Saved", Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder)
    data object Diagnostics : FreeQuestDest("diagnostics", "System", Icons.Filled.Troubleshoot, Icons.Outlined.Troubleshoot)

    companion object {
        val all = listOf(Discover, Search, Crawler, Saved, Diagnostics)
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or Firebase calls.
        configureAppCheck(this, intent)
        FreeQuestNotifier.ensureChannel(this)

        enableEdgeToEdge()

        // STEP 2: Render Compose UI
        setContent {
            FreeQuestTheme {
                FreeQuestApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FreeQuestApp(vm: FreeQuestViewModel = viewModel()) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: FreeQuestDest.Discover.route

    val resources by vm.allResources.collectAsStateWithLifecycle()
    val savedEntries by vm.savedEntries.collectAsStateWithLifecycle()
    val connectors by vm.connectors.collectAsStateWithLifecycle()
    val crawlLogs by vm.crawlLogs.collectAsStateWithLifecycle()
    val savedSearches by vm.savedSearches.collectAsStateWithLifecycle()
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val progress by vm.crawlProgress.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val searchFilters by vm.searchFilters.collectAsStateWithLifecycle()
    val searchResults by vm.searchResults.collectAsStateWithLifecycle()
    val diagnostics by vm.diagnostics.collectAsStateWithLifecycle()
    val testResults by vm.testResults.collectAsStateWithLifecycle()
    val aiAuditState by vm.aiAuditState.collectAsStateWithLifecycle()
    val huntQuery by vm.huntQuery.collectAsStateWithLifecycle()
    val selectedHuntCategory by vm.selectedHuntCategory.collectAsStateWithLifecycle()
    val huntTipLoading by vm.huntTipLoading.collectAsStateWithLifecycle()
    val huntTip by vm.huntTip.collectAsStateWithLifecycle()
    val huntTipError by vm.huntTipError.collectAsStateWithLifecycle()
    val nameCrawlState by vm.nameCrawlState.collectAsStateWithLifecycle()
    val snackbarMessage by vm.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var openSearchInNameMode by remember { mutableStateOf(false) }
    var selectedResourceId by remember { mutableStateOf<String?>(null) }
    val selectedResource: ResourceItem? = remember(selectedResourceId, resources) {
        selectedResourceId?.let { id -> resources.firstOrNull { it.id == id } }
    }

    var pendingExportFormat by remember { mutableStateOf<ExportFormat?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val fmt = pendingExportFormat
        if (uri != null && fmt != null) {
            vm.exportSavedToUri(uri, fmt)
        }
        pendingExportFormat = null
    }

    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) vm.exportBackupToUri(uri)
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.restoreBackupFromUri(uri)
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.clearSnackbar()
        }
    }

    val openUrl: (String) -> Unit = { url ->
        if (url.startsWith("http://") || url.startsWith("https://")) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = when (currentRoute) {
                                FreeQuestDest.Discover.route -> "FreeQuest"
                                FreeQuestDest.Search.route -> "Unified Search"
                                FreeQuestDest.Crawler.route -> "Sources & Crawler"
                                FreeQuestDest.Saved.route -> "Saved Ledger"
                                else -> "Diagnostics"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar {
                        FreeQuestDest.all.filterNotNull().forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(FreeQuestDest.Discover.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail {
                        FreeQuestDest.all.filterNotNull().forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(FreeQuestDest.Discover.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = FreeQuestDest.Discover.route
                    ) {
                        composable(FreeQuestDest.Discover.route) {
                            DashboardScreen(
                                resources = resources,
                                savedEntries = savedEntries,
                                diagnostics = diagnostics,
                                progress = progress,
                                lastScanEpochMs = prefs.lastScanEpochMs,
                                huntQuery = huntQuery,
                                selectedHuntCategory = selectedHuntCategory,
                                huntTipLoading = huntTipLoading,
                                huntTip = huntTip,
                                huntTipError = huntTipError,
                                showOnboardingGuide = prefs.showOnboardingGuide,
                                wishlist = prefs.wishlist,
                                onHuntQueryChange = vm::updateHuntQuery,
                                onSelectHuntCategory = vm::selectHuntCategory,
                                onFindFree = vm::findProductFree,
                                onRequestAiTips = vm::requestAiHuntTips,
                                onClearAiTips = vm::clearHuntTips,
                                onAddWish = vm::addProductWish,
                                onRemoveWish = vm::removeProductWish,
                                onDismissGuide = vm::dismissOnboardingGuide,
                                onScanNow = { vm.startScan() },
                                onStopScan = { vm.stopScan() },
                                onSelectCategory = { cat ->
                                    vm.selectHuntCategory(cat)
                                    vm.updateSearchFilters { it.copy(categories = setOf(cat)) }
                                    navController.navigate(FreeQuestDest.Search.route) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenCrawler = {
                                    navController.navigate(FreeQuestDest.Crawler.route) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenNameSearch = {
                                    openSearchInNameMode = true
                                    navController.navigate(FreeQuestDest.Search.route) {
                                        launchSingleTop = true
                                    }
                                },
                                onSelectResource = { selectedResourceId = it.id },
                                onToggleSave = { item, saved -> vm.toggleBookmark(item, saved) },
                                onOpenUrl = openUrl
                            )
                        }
                        composable(FreeQuestDest.Search.route) {
                            SearchScreen(
                                query = searchQuery,
                                filters = searchFilters,
                                results = searchResults,
                                savedEntries = savedEntries,
                                savedSearches = savedSearches,
                                nameCrawlState = nameCrawlState,
                                initialNameMode = openSearchInNameMode,
                                onConsumeInitialNameMode = { openSearchInNameMode = false },
                                onQueryChange = vm::updateSearchQuery,
                                onUpdateFilters = vm::updateSearchFilters,
                                onResetFilters = vm::resetSearchFilters,
                                onSaveSearch = vm::saveCurrentSearch,
                                onDeleteSavedSearch = vm::deleteSavedSearch,
                                onSelectResource = { selectedResourceId = it.id },
                                onToggleSave = { item, saved -> vm.toggleBookmark(item, saved) },
                                onOpenUrl = openUrl,
                                onNameChange = vm::updateNameSearchQuery,
                                onNameLocationChange = vm::updateNameLocationHint,
                                onToggleNameScope = vm::toggleNameScope,
                                onSetNameDepth = vm::setNameCrawlDepth,
                                onStartNameCrawl = vm::startNameCrawl,
                                onStopNameCrawl = vm::stopNameCrawl,
                                onClearNameCrawl = vm::clearNameCrawl,
                                onSaveNameMatch = vm::saveNameMatch
                            )
                        }
                        composable(FreeQuestDest.Crawler.route) {
                            CrawlerScreen(
                                progress = progress,
                                connectors = connectors,
                                preferences = prefs,
                                onStartScan = vm::startScan,
                                onPauseScan = vm::pauseScan,
                                onResumeScan = vm::resumeScan,
                                onStopScan = vm::stopScan,
                                onSubmitMultipleUrls = vm::submitMultipleUrls,
                                onToggleConnector = vm::toggleConnector,
                                onAddMultipleConnectors = vm::addMultiplePresetsAsConnectors,
                                onResetToDefaults = vm::resetToProductAndCashConnectors,
                                onDeleteConnector = vm::deleteConnector,
                                onSetSchedule = vm::setSchedule,
                                onSetStrategy = vm::setCrawlStrategy,
                                onSetMaxDepth = vm::setMaxDepth,
                                onSetMaxPages = vm::setMaxPages,
                                onSetRespectRobots = vm::setRespectRobots
                            )
                        }
                        composable(FreeQuestDest.Saved.route) {
                            SavedScreen(
                                resources = resources,
                                savedEntries = savedEntries,
                                onSelectResource = { selectedResourceId = it.id },
                                onUpdateSaved = vm::updateSavedEntry,
                                onRemoveSaved = { item -> vm.toggleBookmark(item, currentlySaved = true) },
                                onExport = { format ->
                                    pendingExportFormat = format
                                    exportLauncher.launch("freequest_ledger.${format.extension}")
                                },
                                onBackup = { backupLauncher.launch("freequest_backup.json") },
                                onRestore = { restoreLauncher.launch(arrayOf("application/json")) }
                            )
                        }
                        composable(FreeQuestDest.Diagnostics.route) {
                            DiagnosticsScreen(
                                diagnostics = diagnostics,
                                logs = crawlLogs,
                                testResults = testResults,
                                notificationPrefs = prefs.notifications,
                                onRunTests = vm::runVerificationTestSuite,
                                onClearLogs = vm::clearLogs,
                                onUpdateNotifications = vm::updateNotifications,
                                onRequestNotificationPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    selectedResource?.let { item ->
        val isSaved = savedEntries.any { it.resourceId == item.id }
        ResourceDetailSheet(
            item = item,
            isSaved = isSaved,
            aiAuditState = aiAuditState,
            onDismiss = {
                selectedResourceId = null
                vm.clearAiAuditState()
            },
            onToggleSave = { vm.toggleBookmark(item, isSaved) },
            onOpenUrl = openUrl,
            onRunAiAudit = { vm.runAiAudit(item) }
        )
    }
}
