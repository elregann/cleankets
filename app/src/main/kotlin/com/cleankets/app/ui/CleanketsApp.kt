package com.cleankets.app.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.core.content.edit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cleankets.app.R
import com.cleankets.app.core.CleanupController
import com.cleankets.app.data.CacheScanner
import com.cleankets.app.data.InstalledAppRepository

@Composable
fun CleanketsApp() {
    val context = LocalContext.current
    val appContext = context.applicationContext

    // Dependencies are created once and reused so the scanner used by the UI is
    // the same instance that reports Usage access state.
    val repository = remember { InstalledAppRepository(appContext) }
    val scanner = remember { CacheScanner(appContext) }
    val factory = object : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            @Suppress("UNCHECKED_CAST")
            return CleanketsViewModel(repository, scanner) as T
        }
    }
    val viewModel: CleanketsViewModel = viewModel(factory = factory)

    val preferences = remember {
        appContext.getSharedPreferences("cleankets", Context.MODE_PRIVATE)
    }
    var consentGiven by remember { mutableStateOf(preferences.getBoolean("consent", false)) }
    var restrictedConfirmed by remember {
        mutableStateOf(preferences.getBoolean("restricted_confirmed", false))
    }

    // Compute the first screen from persisted state only. Permission values are
    // read synchronously here so returning users are not bounced through setup.
    val initiallyReady = restrictedConfirmed &&
        CleanupController.isServiceEnabled(appContext) &&
        scanner.hasUsageAccess()
    var screen by remember {
        mutableStateOf(
            when {
                !consentGiven -> CleanketsScreen.DISCLOSURE
                !initiallyReady -> CleanketsScreen.SETUP
                else -> CleanketsScreen.HOME
            },
        )
    }

    // Secondary screens remember where they were opened from, so the menu and
    // back navigation never strand the user in an unexpected place.
    var settingsReturn by remember { mutableStateOf(CleanketsScreen.HOME) }
    var logsReturn by remember { mutableStateOf(CleanketsScreen.HOME) }
    var setupReturn by remember { mutableStateOf(CleanketsScreen.HOME) }
    val openSettings: (CleanketsScreen) -> Unit = { from ->
        settingsReturn = from
        screen = CleanketsScreen.SETTINGS
    }
    val openLogs: (CleanketsScreen) -> Unit = { from ->
        logsReturn = from
        screen = CleanketsScreen.LOGS
    }
    val openSetup: (CleanketsScreen) -> Unit = { from ->
        setupReturn = from
        screen = CleanketsScreen.SETUP
    }

    // System Back must agree with the top-left arrow. Root screens are left to
    // the platform; PROGRESS stops the batch instead of leaving it unattended.
    BackHandler(enabled = screen in setOf(
        CleanketsScreen.SETTINGS,
        CleanketsScreen.LOGS,
        CleanketsScreen.SETUP,
        CleanketsScreen.SUMMARY,
        CleanketsScreen.PROGRESS,
    )) {
        when (screen) {
            CleanketsScreen.PROGRESS -> viewModel.stop()
            CleanketsScreen.SUMMARY -> {
                viewModel.reset()
                screen = CleanketsScreen.HOME
            }
            else -> AppNavigation.backTarget(
                screen = screen,
                settingsReturn = settingsReturn,
                logsReturn = logsReturn,
                setupReturn = setupReturn,
            )?.let { screen = it }
        }
    }

    val cacheInfos by viewModel.cacheInfos.collectAsStateWithLifecycle()
    val selected by viewModel.selected.collectAsStateWithLifecycle()
    val hasScanned by viewModel.hasScanned.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val usageAccess by viewModel.usageAccess.collectAsStateWithLifecycle()
    val accessibility by viewModel.accessibility.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val finished by viewModel.finished.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    // Android Settings changes permissions outside Compose. Refresh whenever the
    // activity comes back, otherwise a toggle can look stale after returning.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshPermissions(appContext)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) { viewModel.refreshPermissions(appContext) }

    LaunchedEffect(finished) {
        if (finished != null) screen = CleanketsScreen.SUMMARY
    }

    // If the accessibility service dies mid-batch, recover so Progress doesn't hang.
    LaunchedEffect(accessibility, screen) {
        if (screen == CleanketsScreen.PROGRESS) {
            viewModel.recoverIfBatchInterrupted()
        }
    }

    // Tokens stay out of composables: string resolution belongs at the router.
    val resolvedError = when (error) {
        "service_unavailable" -> stringResource(R.string.error_service_unavailable)
        "batch_interrupted" -> stringResource(R.string.error_batch_interrupted)
        null -> null
        else -> error
    }

    when (screen) {
        CleanketsScreen.DISCLOSURE -> DisclosureScreen(
            onAccept = {
                preferences.edit { putBoolean("consent", true) }
                consentGiven = true
                // Show the checklist once after consent, even if permissions are
                // already on, so the user sees exactly what Cleankets can do.
                screen = CleanketsScreen.SETUP
            },
            onOpenSettings = { CleanupController.openAccessibilitySettings(context) },
            onOpenAppInfo = { CleanupController.openOwnAppInfo(context) },
        )

        CleanketsScreen.SETUP -> SetupScreen(
            restrictedConfirmed = restrictedConfirmed,
            accessibilityOn = accessibility,
            usageAccessOn = usageAccess,
            onConfirmRestricted = {
                preferences.edit { putBoolean("restricted_confirmed", true) }
                restrictedConfirmed = true
            },
            onOpenAppInfo = { CleanupController.openOwnAppInfo(context) },
            onOpenAccessibility = { CleanupController.openAccessibilitySettings(context) },
            onOpenUsageAccess = { scanner.openUsageAccessSettings() },
            onRefresh = { viewModel.refreshPermissions(appContext) },
            onOpenSettings = { openSettings(CleanketsScreen.SETUP) },
            onContinue = { screen = setupReturn },
        )

        CleanketsScreen.HOME -> HomeScreen(
            cacheInfos = cacheInfos,
            selected = selected,
            hasScanned = hasScanned,
            isScanning = isScanning,
            usageAccess = usageAccess,
            accessibility = accessibility,
            error = resolvedError,
            onScan = viewModel::scan,
            onToggle = viewModel::toggle,
            onSelectAll = viewModel::selectAll,
            onClearSelection = viewModel::clearSelection,
            onStart = {
                if (viewModel.start()) screen = CleanketsScreen.PROGRESS
            },
            onOpenAccessibility = { CleanupController.openAccessibilitySettings(context) },
            onOpenUsageAccess = { scanner.openUsageAccessSettings() },
            onOpenAppInfo = { CleanupController.openOwnAppInfo(context) },
            onOpenSetup = { openSetup(CleanketsScreen.HOME) },
            onOpenLogs = { openLogs(CleanketsScreen.HOME) },
            onOpenSettings = { openSettings(CleanketsScreen.HOME) },
        )

        CleanketsScreen.PROGRESS -> ProgressScreen(
            results = progress,
            total = selected.size,
            onStop = viewModel::stop,
        )

        CleanketsScreen.SUMMARY -> SummaryScreen(
            results = finished.orEmpty(),
            onOpenSettings = { openSettings(CleanketsScreen.SUMMARY) },
            onBack = {
                viewModel.reset()
                screen = CleanketsScreen.HOME
            },
        )

        CleanketsScreen.LOGS -> LogScreen(
            onOpenSettings = { openSettings(CleanketsScreen.LOGS) },
            onBack = { screen = logsReturn },
        )

        CleanketsScreen.SETTINGS -> SettingsScreen(
            accessibilityOn = accessibility,
            usageAccessOn = usageAccess,
            onBack = { screen = settingsReturn },
            onOpenSetup = { openSetup(CleanketsScreen.SETTINGS) },
            onOpenLogs = { openLogs(CleanketsScreen.SETTINGS) },
            onOpenAccessibility = { CleanupController.openAccessibilitySettings(context) },
            onOpenUsageAccess = { scanner.openUsageAccessSettings() },
            onResetRestricted = {
                preferences.edit { putBoolean("restricted_confirmed", false) }
                restrictedConfirmed = false
            },
        )
    }
}
