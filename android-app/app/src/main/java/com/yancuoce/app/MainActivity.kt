package com.yancuoce.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.yancuoce.app.system.OtaCheckResult
import com.yancuoce.app.ui.components.CollectOutcomeSheet
import com.yancuoce.app.ui.components.SilkyTwoTabDock
import com.yancuoce.app.ui.screens.AnnualWrappedReportDialog
import com.yancuoce.app.ui.screens.ComparePatternScreen
import com.yancuoce.app.ui.screens.DioramaFeedbackScreen
import com.yancuoce.app.ui.screens.LoginGateScreen
import com.yancuoce.app.ui.screens.MistakeDetailScreen
import com.yancuoce.app.ui.screens.OtaUpdateDialog
import com.yancuoce.app.ui.screens.ProfileSettingsScreen
import com.yancuoce.app.ui.screens.WorkspaceHubScreen
import com.yancuoce.app.ui.theme.LocalEditorialColors
import com.yancuoce.app.ui.theme.YanCuoCeTheme
import com.yancuoce.app.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by viewModel.settings.collectAsState()
            val isSyncing by viewModel.isSyncing.collectAsState()
            val loginError by viewModel.loginError.collectAsState()
            YanCuoCeTheme(themeMode = settings.themeMode) {
                if (!settings.isLoggedIn) {
                    LoginGateScreen(
                        defaultCloudUrl = settings.cloudBaseUrl,
                        isBusy = isSyncing,
                        errorHint = loginError,
                        onSaveCloudUrl = { url -> viewModel.saveCloudUrls(url, settings.otaManifestUrl) },
                        onLogin = viewModel::loginCloud,
                        onRegister = viewModel::registerCloud,
                    )
                } else {
                    YanCuoCeRoot(viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
private fun YanCuoCeRoot(viewModel: MainViewModel) {
    val palette = LocalEditorialColors.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val settings by viewModel.settings.collectAsState()
    val mistakes by viewModel.mistakes.collectAsState()
    val taxonomyNodes by viewModel.taxonomyNodes.collectAsState()
    val exams by viewModel.exams.collectAsState()
    val allQuestions by viewModel.allExamQuestions.collectAsState()
    val reviewLogs by viewModel.reviewLogs.collectAsState()
    val studyDailyStats by viewModel.studyDailyStats.collectAsState()
    val dioramaStats by viewModel.dioramaStats.collectAsState()
    val publishedAnnualReports by viewModel.publishedAnnualReports.collectAsState()
    val annualReport by viewModel.annualReport.collectAsState()
    val isPublishingAnnualReport by viewModel.isPublishingAnnualReport.collectAsState()
    val isCollecting by viewModel.isCollecting.collectAsState()
    val isOcrBusy by viewModel.isOcrBusy.collectAsState()
    val latestOutcome by viewModel.latestOutcome.collectAsState()
    val toastMessage by viewModel.toastMessage.collectAsState()
    val diagnosisMap by viewModel.diagnosisMap.collectAsState()
    val variantMap by viewModel.variantMap.collectAsState()
    val isAiDetailBusy by viewModel.isAiDetailBusy.collectAsState()
    val otaCheckResult by viewModel.otaCheckResult.collectAsState()
    val otaDownloadState by viewModel.otaDownloadState.collectAsState()
    val isCheckingOta by viewModel.isCheckingOta.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val adminLlmConfig by viewModel.adminLlmConfig.collectAsState()
    val isAdminSaving by viewModel.isAdminSaving.collectAsState()
    val ocrModels by viewModel.ocrModels.collectAsState()
    val analysisModels by viewModel.analysisModels.collectAsState()
    val chatModels by viewModel.chatModels.collectAsState()
    val isFetchingOcrModels by viewModel.isFetchingOcrModels.collectAsState()
    val isFetchingAnalysisModels by viewModel.isFetchingAnalysisModels.collectAsState()
    val isFetchingChatModels by viewModel.isFetchingChatModels.collectAsState()

    val lifecycleOwner = LocalLifecycleOwner.current
    var isAppInForeground by remember { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isAppInForeground = true
                    viewModel.syncInBackground()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    isAppInForeground = false
                    viewModel.flushOnlineTime()
                    viewModel.syncInBackground()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            viewModel.flushOnlineTime()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Automatic foreground online study time tracker (ticks once per second while active)
    LaunchedEffect(isAppInForeground) {
        while (isActive && isAppInForeground) {
            delay(1000L)
            viewModel.onForegroundSecondTick()
        }
    }

    LaunchedEffect(settings.isAdmin, settings.authToken) {
        viewModel.checkOtaUpdate(silentIfUpToDate = true)
        viewModel.loadPublishedAnnualReports()
        viewModel.refreshCloudExams()
        viewModel.syncInBackground()
        if (settings.isAdmin) {
            viewModel.loadAdminLlmConfig()
        }
    }

    // Periodic 90s silent cloud sync so phone & Windows desktop stay seamlessly aligned
    LaunchedEffect(isAppInForeground, settings.authToken) {
        if (!isAppInForeground || settings.authToken.isBlank()) return@LaunchedEffect
        while (isActive) {
            delay(90_000L)
            viewModel.syncInBackground()
        }
    }

    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = palette.paperCanvas,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = 78.dp),
            )
        },
    ) { _ ->
        Box(
            modifier = Modifier.fillMaxSize(),
        ) {
            NavHost(navController = navController, startDestination = "main") {
                composable("main") {
                    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
                    val continuousFraction = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                        .coerceIn(0f, 1f)
                    var allowExitOnNextBack by remember { mutableStateOf(false) }

                    LaunchedEffect(allowExitOnNextBack) {
                        if (allowExitOnNextBack) {
                            delay(2000L)
                            allowExitOnNextBack = false
                        }
                    }

                    // Page 2 (功能) back -> smoothly return to Page 1 (反馈)
                    // (Inner BackHandler inside ExamPracticeView takes higher priority and returns to exam list!)
                    BackHandler(enabled = pagerState.currentPage != 0) {
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(0)
                        }
                    }

                    // Page 1 (反馈) back -> require double-back within 2s so accidental edge swipes never exit app
                    BackHandler(enabled = pagerState.currentPage == 0 && !allowExitOnNextBack) {
                        allowExitOnNextBack = true
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("再返回一次退出研错策")
                        }
                    }

                    val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

                    Box(modifier = Modifier.fillMaxSize()) {
                        HorizontalPager(
                            state = pagerState,
                            // Disable horizontal pager drag on Page 0 so 3D OrbitControls owns full 360° touch!
                            userScrollEnabled = pagerState.currentPage != 0,
                            modifier = Modifier.fillMaxSize(),
                        ) { page ->
                            when (page) {
                                0 -> DioramaFeedbackScreen(
                                    settings = settings,
                                    stats = dioramaStats,
                                    liveSessionSecondsFlow = viewModel.liveSessionSeconds,
                                    studyDailyStats = studyDailyStats,
                                    mistakes = mistakes,
                                    reviewLogs = reviewLogs,
                                    publishedAnnualReports = publishedAnnualReports,
                                    annualReport = annualReport,
                                    isPageActive = pagerState.currentPage == 0,
                                    onSaveExamGoal = viewModel::saveExamGoal,
                                    onSelectWeatherMode = viewModel::setDioramaWeatherMode,
                                    onOpenPublishedReport = viewModel::openPublishedAnnualReport,
                                    onDismissAnnualReport = viewModel::dismissAnnualReport,
                                    onUnlockPipeEasterEgg = viewModel::unlockPipeEasterEgg,
                                    onJumpToWorkspace = {
                                        coroutineScope.launch {
                                            pagerState.animateScrollToPage(1)
                                        }
                                    },
                                    onOpenMistake = { id -> navController.navigate("mistake/$id") },
                                )
                                else -> Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .statusBarsPadding()
                                        .imePadding()
                                        .padding(bottom = if (isImeVisible) 0.dp else 76.dp),
                                ) {
                                    WorkspaceHubScreen(
                                        settings = settings,
                                        api = viewModel.repo.api,
                                        exams = exams,
                                        allQuestions = allQuestions,
                                        mistakes = mistakes,
                                        taxonomyNodes = taxonomyNodes,
                                        isCollecting = isCollecting,
                                        isOcrBusy = isOcrBusy,
                                        onToggleTheme = viewModel::toggleTheme,
                                        onOpenSettings = { navController.navigate("settings") },
                                        onCollectExamQuestion = viewModel::collectFromExamQuestion,
                                        onImportMarkdown = viewModel::importExamMarkdown,
                                        onDeleteExam = viewModel::deleteExamPaper,
                                        onRunOcr = viewModel::runOcrOnBitmap,
                                        onCollectManualOrPhoto = viewModel::collectManualOrPhotoMistake,
                                        onOpenMistake = { id -> navController.navigate("mistake/$id") },
                                        onOpenComparePattern = { nodeId -> navController.navigate("compare/$nodeId") },
                                        onRenameNode = viewModel::renameTaxonomy,
                                        onMergeNodes = viewModel::mergeTaxonomy,
                                    )
                                }
                            }
                        }

                        // Floating Silky 2-Tab Capsule Dock (auto-hides when soft keyboard is open so input box is never obscured!)
                        if (!isImeVisible) {
                            SilkyTwoTabDock(
                                selectedIndex = pagerState.currentPage,
                                pageFraction = continuousFraction,
                                forceDarkGlass = pagerState.currentPage == 0,
                                onSelect = { target ->
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(target)
                                    }
                                },
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        }
                    }
                }

                composable("settings") {
                    Box(modifier = Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
                        ProfileSettingsScreen(
                        settings = settings,
                        adminLlmConfig = adminLlmConfig,
                        ocrModels = ocrModels,
                        analysisModels = analysisModels,
                        chatModels = chatModels,
                        isFetchingOcrModels = isFetchingOcrModels,
                        isFetchingAnalysisModels = isFetchingAnalysisModels,
                        isFetchingChatModels = isFetchingChatModels,
                        isAdminSaving = isAdminSaving,
                        isPublishingAnnualReport = isPublishingAnnualReport,
                        publishedReportKeys = publishedAnnualReports.keys,
                        mistakeCount = mistakes.size,
                        nodeCount = taxonomyNodes.size,
                        isSyncing = isSyncing,
                        isCheckingOta = isCheckingOta,
                        onRefreshAdminConfig = viewModel::loadAdminLlmConfig,
                        onFetchModels = { ch, url, key -> viewModel.fetchModelsForChannel(ch, url, key, silent = false) },
                        onAdminPublishAnnualReports = { y, u, m -> viewModel.adminPublishAnnualReports(y, u, m) },
                        onPreviewAnnualReport = viewModel::openPublishedAnnualReport,
                        onBack = { navController.popBackStack() },
                        onToggleTheme = viewModel::toggleTheme,
                        onLogin = viewModel::loginCloud,
                        onRegister = viewModel::registerCloud,
                        onChangePassword = viewModel::changePassword,
                        onLogout = viewModel::logoutCloud,
                        onSyncNow = viewModel::syncNow,
                        onSaveAdminDualLlm = viewModel::saveAdminDualLlmConfig,
                        onSaveUrls = viewModel::saveCloudUrls,
                        onExportPdf = { viewModel.exportPdfBooklet() },
                        onExportEncryptedBackup = viewModel::exportEncryptedVault,
                        onRestoreEncryptedBackup = viewModel::restoreLatestEncryptedVault,
                        onCheckOtaUpdate = { cUrl, oUrl ->
                            viewModel.saveCloudUrls(cUrl, oUrl)
                            viewModel.checkOtaUpdate(
                                silentIfUpToDate = false,
                                cloudUrlOverride = cUrl,
                                otaUrlOverride = oUrl,
                            )
                        },
                        )
                    }
                }

                composable("mistake/{mistakeId}") { backStack ->
                    val id = backStack.arguments?.getString("mistakeId").orEmpty()
                    val mistake = mistakes.firstOrNull { it.id == id }
                    val sameCount = if (mistake != null) {
                        mistakes.count { it.taxonomyNodeId == mistake.taxonomyNodeId }
                    } else 1
                    Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                        MistakeDetailScreen(
                            mistake = mistake,
                            samePatternCount = sameCount,
                            diagnosis = diagnosisMap[id],
                            variant = variantMap[id],
                            isAiBusy = isAiDetailBusy,
                            onBack = { navController.popBackStack() },
                            onCompareSimilar = { nodeId -> navController.navigate("compare/$nodeId") },
                            onRunDiagnosis = viewModel::triggerDeepDiagnosis,
                            onGenerateVariant = viewModel::triggerVariantGeneration,
                            onSubmitFsrs = viewModel::submitFsrsReview,
                            onDeleteMistake = { mid ->
                                viewModel.deleteMistake(mid) { navController.popBackStack() }
                            },
                        )
                    }
                }

                composable("compare/{nodeId}") { backStack ->
                    val nodeId = backStack.arguments?.getString("nodeId").orEmpty()
                    val node = taxonomyNodes.firstOrNull { it.id == nodeId }
                    val cluster = mistakes.filter { it.taxonomyNodeId == nodeId }
                    Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                        ComparePatternScreen(
                            node = node,
                            patternMistakes = cluster,
                            onBack = { navController.popBackStack() },
                            onOpenMistake = { id -> navController.navigate("mistake/$id") },
                        )
                    }
                }
            }
        }
    }

    latestOutcome?.let { outcome ->
        CollectOutcomeSheet(
            outcome = outcome,
            onDismiss = viewModel::dismissOutcome,
            onOpenDetail = { id -> navController.navigate("mistake/$id") },
            onCompareSimilar = { nodeId -> navController.navigate("compare/$nodeId") },
        )
    }

    annualReport?.let { report ->
        AnnualWrappedReportDialog(
            report = report,
            targetSchool = dioramaStats.targetSchool,
            onDismiss = viewModel::dismissAnnualReport,
        )
    }

    val updateResult = otaCheckResult
    if (updateResult is OtaCheckResult.UpdateAvailable) {
        val activityContext = LocalContext.current
        val lifecycleOwner = LocalLifecycleOwner.current
        // Automatically launch installer the moment user returns from "Allow Unknown Sources" settings!
        // Key ONLY on lifecycleOwner (NOT otaDownloadState) so download progress updates never churn observers!
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    viewModel.tryResumePendingOtaInstall(activityContext)
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
        OtaUpdateDialog(
            checkResult = updateResult,
            downloadState = otaDownloadState,
            onStartDownload = { manifest -> viewModel.downloadAndInstallOta(manifest, activityContext) },
            onDismiss = viewModel::dismissOtaDialog,
        )
    }
}
