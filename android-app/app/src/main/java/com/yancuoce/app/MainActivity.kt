package com.yancuoce.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.yancuoce.app.system.OtaCheckResult
import com.yancuoce.app.ui.components.CollectOutcomeSheet
import com.yancuoce.app.ui.screens.CaptureMistakeScreen
import com.yancuoce.app.ui.screens.ComparePatternScreen
import com.yancuoce.app.ui.screens.ExamLibraryScreen
import com.yancuoce.app.ui.screens.HomeDeskScreen
import com.yancuoce.app.ui.screens.MistakeDetailScreen
import com.yancuoce.app.ui.screens.OtaUpdateDialog
import com.yancuoce.app.ui.screens.ProfileSettingsScreen
import com.yancuoce.app.ui.screens.TaxonomyAtlasScreen
import com.yancuoce.app.ui.theme.LocalEditorialColors
import com.yancuoce.app.ui.theme.YanCuoCeTheme
import com.yancuoce.app.ui.viewmodel.MainViewModel

private data class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

private val bottomTabs = listOf(
    BottomTab("home", "案头", Icons.Outlined.Dashboard),
    BottomTab("exams", "真题", Icons.Outlined.AutoStories),
    BottomTab("capture", "录题", Icons.Outlined.CameraAlt),
    BottomTab("taxonomy", "图谱", Icons.Outlined.AccountTree),
    BottomTab("settings", "系统", Icons.Outlined.Tune),
)

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by viewModel.settings.collectAsState()
            YanCuoCeTheme(themeMode = settings.themeMode) {
                YanCuoCeRoot(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun YanCuoCeRoot(viewModel: MainViewModel) {
    val palette = LocalEditorialColors.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsState()
    val mistakes by viewModel.mistakes.collectAsState()
    val taxonomyNodes by viewModel.taxonomyNodes.collectAsState()
    val exams by viewModel.exams.collectAsState()
    val allQuestions by viewModel.allExamQuestions.collectAsState()
    val isCollecting by viewModel.isCollecting.collectAsState()
    val isOcrBusy by viewModel.isOcrBusy.collectAsState()
    val latestOutcome by viewModel.latestOutcome.collectAsState()
    val toastMessage by viewModel.toastMessage.collectAsState()
    val diagnosisMap by viewModel.diagnosisMap.collectAsState()
    val variantMap by viewModel.variantMap.collectAsState()
    val isAiDetailBusy by viewModel.isAiDetailBusy.collectAsState()
    val otaCheckResult by viewModel.otaCheckResult.collectAsState()
    val otaDownloadState by viewModel.otaDownloadState.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()

    // Silent OTA update check on cold start
    LaunchedEffect(Unit) {
        viewModel.checkOtaUpdate(silentIfUpToDate = true)
    }

    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    val navBackStack by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStack?.destination?.route
    val showBottomBar = currentRoute in bottomTabs.map { it.route }

    fun switchTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = palette.paperCanvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                Surface(
                    color = palette.paperElevated,
                    border = BorderStroke(1.dp, palette.hairline),
                ) {
                    NavigationBar(
                        containerColor = palette.paperElevated,
                        tonalElevation = 0.dp,
                    ) {
                        bottomTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { switchTab(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = palette.prussianCobalt,
                                    selectedTextColor = palette.prussianCobalt,
                                    indicatorColor = palette.prussianCobaltSoft,
                                    unselectedIconColor = palette.inkMuted,
                                    unselectedTextColor = palette.inkMuted,
                                ),
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(innerPadding),
        ) {
            NavHost(navController = navController, startDestination = "home") {
                composable("home") {
                    HomeDeskScreen(
                        settings = settings,
                        mistakes = mistakes,
                        taxonomyNodes = taxonomyNodes,
                        onToggleTheme = viewModel::toggleTheme,
                        onOpenMistake = { id -> navController.navigate("mistake/$id") },
                        onOpenComparePattern = { nodeId -> navController.navigate("compare/$nodeId") },
                        onNavigateExams = { switchTab("exams") },
                        onNavigateCapture = { switchTab("capture") },
                        onExportPdf = { viewModel.exportPdfBooklet() },
                    )
                }

                composable("exams") {
                    ExamLibraryScreen(
                        exams = exams,
                        allQuestions = allQuestions,
                        collectedMistakes = mistakes,
                        isCollecting = isCollecting,
                        onCollectQuestion = viewModel::collectFromExamQuestion,
                        onImportMarkdown = viewModel::importExamMarkdown,
                    )
                }

                composable("capture") {
                    CaptureMistakeScreen(
                        isOcrBusy = isOcrBusy,
                        isCollecting = isCollecting,
                        onRunOcr = viewModel::runOcrOnBitmap,
                        onCollectMistake = viewModel::collectManualOrPhotoMistake,
                    )
                }

                composable("taxonomy") {
                    TaxonomyAtlasScreen(
                        nodes = taxonomyNodes,
                        mistakes = mistakes,
                        onOpenMistake = { id -> navController.navigate("mistake/$id") },
                        onOpenComparePattern = { nodeId -> navController.navigate("compare/$nodeId") },
                        onRenameNode = viewModel::renameTaxonomy,
                        onMergeNodes = viewModel::mergeTaxonomy,
                    )
                }

                composable("settings") {
                    ProfileSettingsScreen(
                        settings = settings,
                        mistakeCount = mistakes.size,
                        nodeCount = taxonomyNodes.size,
                        isSyncing = isSyncing,
                        onToggleTheme = viewModel::toggleTheme,
                        onLogin = viewModel::loginCloud,
                        onRegister = viewModel::registerCloud,
                        onLogout = viewModel::logoutCloud,
                        onSyncNow = viewModel::syncNow,
                        onSaveLlm = viewModel::saveLlmSettings,
                        onSaveUrls = viewModel::saveCloudUrls,
                        onExportPdf = { viewModel.exportPdfBooklet() },
                        onExportEncryptedBackup = viewModel::exportEncryptedVault,
                        onRestoreEncryptedBackup = viewModel::restoreLatestEncryptedVault,
                        onCheckOtaUpdate = { viewModel.checkOtaUpdate(silentIfUpToDate = false) },
                    )
                }

                composable("mistake/{mistakeId}") { backStack ->
                    val id = backStack.arguments?.getString("mistakeId").orEmpty()
                    val mistake = mistakes.firstOrNull { it.id == id }
                    val sameCount = if (mistake != null) {
                        mistakes.count { it.taxonomyNodeId == mistake.taxonomyNodeId }
                    } else 1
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
                    )
                }

                composable("compare/{nodeId}") { backStack ->
                    val nodeId = backStack.arguments?.getString("nodeId").orEmpty()
                    val node = taxonomyNodes.firstOrNull { it.id == nodeId }
                    val cluster = mistakes.filter { it.taxonomyNodeId == nodeId }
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

    // Global AI Classification + Recurrence Alert Bottom Sheet
    latestOutcome?.let { outcome ->
        CollectOutcomeSheet(
            outcome = outcome,
            onDismiss = viewModel::dismissOutcome,
            onOpenDetail = { id -> navController.navigate("mistake/$id") },
            onCompareSimilar = { nodeId -> navController.navigate("compare/$nodeId") },
        )
    }

    // Global OTA Update Dialog
    val updateResult = otaCheckResult
    if (updateResult is OtaCheckResult.UpdateAvailable) {
        OtaUpdateDialog(
            checkResult = updateResult,
            downloadState = otaDownloadState,
            onStartDownload = viewModel::downloadAndInstallOta,
            onDismiss = viewModel::dismissOtaDialog,
        )
    }
}
