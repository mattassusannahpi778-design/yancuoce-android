package com.yancuoce.app.ui.screens

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.yancuoce.app.data.local.MistakeEntity
import com.yancuoce.app.data.local.ReviewLogEntity
import com.yancuoce.app.data.local.StudyDailyStatEntity
import com.yancuoce.app.data.prefs.UserSettings
import com.yancuoce.app.network.AnnualReportResult
import com.yancuoce.app.ui.viewmodel.DioramaStats
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.Locale

private val NightBg = Color(0xFF04050A)
private val GlassSurface = Color(0xB80E1420)
private val GlassBorder = Color(0x28F4EFE6)
private val SheetSurface = Color(0xFF10151F)
private val SheetCard = Color(0xFF171E2C)
private val InkWarm = Color(0xFFF3EFE8)
private val InkSubtle = Color(0xFFA7B0C0)
private val AmberGlow = Color(0xFFFFCF6E)
private val MintGlow = Color(0xFF63F2B6)
private val CoralGlow = Color(0xFFFF7A6B)

private class DioramaJsBridge(
    private val onReady: () -> Unit,
    private val onHotspot: (String) -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onDioramaReady() {
        mainHandler.post { onReady() }
    }

    @JavascriptInterface
    fun onHotspotTapped(hotspotId: String) {
        mainHandler.post { onHotspot(hotspotId) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DioramaFeedbackScreen(
    settings: UserSettings,
    stats: DioramaStats,
    liveSessionSecondsFlow: StateFlow<Int>,
    studyDailyStats: List<StudyDailyStatEntity>,
    mistakes: List<MistakeEntity>,
    reviewLogs: List<ReviewLogEntity>,
    publishedAnnualReports: Map<Int, AnnualReportResult>,
    annualReport: AnnualReportResult?,
    isPageActive: Boolean,
    onSaveExamGoal: (category: String, targetSchool: String, targetDateIso: String) -> Unit,
    onSelectWeatherMode: (String) -> Unit,
    onOpenPublishedReport: (Int) -> Unit,
    onDismissAnnualReport: () -> Unit,
    onUnlockPipeEasterEgg: () -> Unit,
    onJumpToWorkspace: () -> Unit,
    onOpenMistake: (String) -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isWebReady by remember { mutableStateOf(false) }
    var isAppResumed by remember { mutableStateOf(true) }
    var showWeatherPicker by remember { mutableStateOf(false) }
    var showPins by remember { mutableStateOf(true) }
    var audioEnabled by remember { mutableStateOf(true) }
    var activeHotspot by remember { mutableStateOf<String?>(null) }

    val stateJson = remember(
        stats.examCategory,
        stats.examShortTag,
        stats.targetSchool,
        stats.daysRemaining,
        stats.streakDays,
        stats.dueCount,
        stats.recurringCount,
        stats.todayMinutes,
        stats.todayReviews,
        stats.totalMistakes,
        stats.weatherMode,
        showPins,
    ) {
        JSONObject().apply {
            put("examCategory", stats.examCategory)
            put("examShortTag", stats.examShortTag)
            put("targetSchool", stats.targetSchool)
            put("daysRemaining", stats.daysRemaining)
            put("streakDays", stats.streakDays)
            put("dueCount", stats.dueCount)
            put("recurringCount", stats.recurringCount)
            put("todayOnlineSeconds", stats.todayOnlineSeconds)
            put("todayMinutes", stats.todayMinutes)
            put("todayReviews", stats.todayReviews)
            put("totalMistakes", stats.totalMistakes)
            put("weatherMode", stats.weatherMode)
            put("showPins", showPins)
        }.toString()
    }

    fun pushStateToJs(wv: WebView?) {
        wv ?: return
        val escaped = JSONObject.quote(stateJson)
        wv.evaluateJavascript("window.updateDioramaState && window.updateDioramaState($escaped);", null)
    }

    LaunchedEffect(stateJson, isWebReady) {
        if (isWebReady) {
            pushStateToJs(webViewRef)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isAppResumed = true
                Lifecycle.Event.ON_PAUSE -> isAppResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    // Pause WebGL2 RAF whenever a bottom sheet or dialog is open so UI clicks/scrolls stay 100% silky
    // with ZERO 3D clarity reduction! (The crisp last WebGL2 frame stays visible behind the frosted sheet.)
    val isOverlayOpen = activeHotspot != null || annualReport != null
    LaunchedEffect(isPageActive, isAppResumed, isWebReady, isOverlayOpen) {
        if (isWebReady) {
            val shouldPause = !(isPageActive && isAppResumed && !isOverlayOpen)
            webViewRef?.evaluateJavascript("window.setDioramaPaused && window.setDioramaPaused($shouldPause);", null)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NightBg),
    ) {
        // 1. Full-bleed offline Hardware-Accelerated WebGL2 3D Diorama
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    setBackgroundColor(AndroidColor.parseColor("#04050A"))
                    // WebGL2 requires hardware acceleration (isolated from KaTeX software WebViews)
                    setLayerType(View.LAYER_TYPE_HARDWARE, null)
                    overScrollMode = View.OVER_SCROLL_NEVER
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false

                    this.settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        cacheMode = WebSettings.LOAD_NO_CACHE
                        allowFileAccess = true
                        mediaPlaybackRequiresUserGesture = false
                        // Let Three.js OrbitControls handle 2-finger pinch zoom natively without WebView stealing it
                        setSupportZoom(false)
                        builtInZoomControls = false
                        displayZoomControls = false
                    }

                    addJavascriptInterface(
                        DioramaJsBridge(
                            onReady = {
                                isWebReady = true
                                pushStateToJs(this)
                            },
                            onHotspot = { id ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (id == "pipes") {
                                    onUnlockPipeEasterEgg()
                                }
                                activeHotspot = id
                            },
                        ),
                        "YanCuoCeBridge",
                    )

                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): WebResourceResponse? {
                            val uri: Uri = request?.url ?: return null
                            if (uri.host != "diorama.local") return null
                            val assetPath = uri.path?.removePrefix("/") ?: return null
                            val mime = when {
                                assetPath.endsWith(".html") -> "text/html"
                                assetPath.endsWith(".js") -> "application/javascript"
                                assetPath.endsWith(".css") -> "text/css"
                                assetPath.endsWith(".json") -> "application/json"
                                else -> "application/octet-stream"
                            }
                            return runCatching {
                                val stream = ctx.assets.open(assetPath)
                                WebResourceResponse(
                                    mime,
                                    "utf-8",
                                    200,
                                    "OK",
                                    mapOf("Access-Control-Allow-Origin" to "*"),
                                    stream,
                                )
                            }.getOrNull()
                        }
                    }

                    webViewRef = this
                    loadUrl("https://diorama.local/diorama/index.html")
                }
            },
            onRelease = { wv ->
                wv.evaluateJavascript("window.setDioramaPaused && window.setDioramaPaused(true);", null)
                wv.removeJavascriptInterface("YanCuoCeBridge")
                wv.destroy()
                if (webViewRef == wv) webViewRef = null
            },
        )

        // Subtle atmospheric top & bottom edge vignettes so floating HUD feels cinematic
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xB004050A), Color.Transparent),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0xD804050A)),
                    ),
                ),
        )

        // 2. Top Editorial Glass HUD: Exam Goal Countdown (left) + Tactile Controls (right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            // Left: Exam Goal & Customizable Countdown Capsule
            Surface(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        activeHotspot = "sign"
                    },
                shape = RoundedCornerShape(18.dp),
                color = GlassSurface,
                border = BorderStroke(1.dp, GlassBorder),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0x38C3221A))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = stats.examCategory,
                                color = Color(0xFFFFA89E),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        val countdownText = when {
                            stats.daysRemaining > 0 -> "D-${stats.daysRemaining}"
                            stats.daysRemaining == 0 -> "今日决战"
                            else -> "已过目标日"
                        }
                        Text(
                            text = countdownText,
                            color = AmberGlow,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "设置考试目标",
                            tint = InkSubtle.copy(alpha = 0.75f),
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${stats.targetSchool.ifBlank { "你的目标院校" }} · ${stats.examTargetDate}",
                        color = InkWarm.copy(alpha = 0.88f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.width(10.dp))

            // Right: Restrained 36dp Circular Glass Micro-Interaction Controls
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassIconButton(
                    icon = if (audioEnabled) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff,
                    tint = if (audioEnabled) MintGlow else InkSubtle,
                    contentDescription = "开关环境音效",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        audioEnabled = !audioEnabled
                        webViewRef?.evaluateJavascript("window.setDioramaAudioEnabled && window.setDioramaAudioEnabled($audioEnabled);", null)
                    },
                )
                GlassIconButton(
                    icon = Icons.Outlined.Bolt,
                    tint = AmberGlow,
                    contentDescription = "召雷",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        webViewRef?.evaluateJavascript("window.triggerLightning && window.triggerLightning();", null)
                    },
                )
                Box {
                    GlassIconButton(
                        icon = when (stats.weatherMode) {
                            "sunny" -> Icons.Outlined.WbSunny
                            "storm", "hail" -> Icons.Outlined.WaterDrop
                            "snow" -> Icons.Outlined.AcUnit
                            "calm" -> Icons.Outlined.NightsStay
                            else -> Icons.Outlined.Cloud
                        },
                        tint = when (stats.weatherMode) {
                            "sunny" -> AmberGlow
                            "snow" -> Color(0xFF9ED8FF)
                            "calm" -> MintGlow
                            else -> InkWarm
                        },
                        contentDescription = "选择天气",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showWeatherPicker = !showWeatherPicker
                        },
                    )
                    androidx.compose.material3.DropdownMenu(
                        expanded = showWeatherPicker,
                        onDismissRequest = { showWeatherPicker = false },
                        modifier = Modifier.background(Color(0xF0121826)),
                    ) {
                        listOf(
                            "auto" to "自动 · 随学习进度",
                            "sunny" to "晴天 · 暖阳微风",
                            "calm" to "微雨 · 静谧夜雨",
                            "storm" to "暴雨 · 闪电雷鸣",
                            "hail" to "冰雹 · 风暴冰晶",
                            "snow" to "飘雪 · 冬夜飞雪",
                        ).forEach { (key, label) ->
                            val active = stats.weatherMode == key
                            androidx.compose.material3.DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (active) "✓ $label" else label,
                                        color = if (active) AmberGlow else InkWarm,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                    )
                                },
                                onClick = {
                                    showWeatherPicker = false
                                    onSelectWeatherMode(key)
                                },
                            )
                        }
                    }
                }
                GlassIconButton(
                    icon = if (showPins) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                    tint = if (showPins) InkWarm else InkSubtle,
                    contentDescription = "显隐建筑锚点",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showPins = !showPins
                    },
                )
                GlassIconButton(
                    icon = Icons.Outlined.Refresh,
                    tint = InkWarm,
                    contentDescription = "视角复位",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        webViewRef?.evaluateJavascript("window.resetDioramaCamera && window.resetDioramaCamera();", null)
                    },
                )
            }
        }

        // 2.5 Right-edge Zoom In / Zoom Out Controls (works seamlessly on both phones & LDPlayer)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GlassIconButton(
                icon = Icons.Outlined.Add,
                tint = InkWarm,
                contentDescription = "放大",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    webViewRef?.evaluateJavascript("window.zoomDiorama && window.zoomDiorama(0.72);", null)
                },
            )
            GlassIconButton(
                icon = Icons.Outlined.Remove,
                tint = InkWarm,
                contentDescription = "缩小",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    webViewRef?.evaluateJavascript("window.zoomDiorama && window.zoomDiorama(1.38);", null)
                },
            )
        }

        // 3. Bottom Concrete Status Strip (strictly real auto-tracked numbers — zero fake check-ins)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 84.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiniStatPill(
                label = "连胜",
                value = "${stats.streakDays}天",
                accent = MintGlow,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    activeHotspot = "sign"
                },
            )
            MiniStatPill(
                label = "今日在线",
                value = formatShortDuration(stats.todayOnlineSeconds),
                accent = AmberGlow,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    activeHotspot = "store"
                },
            )
            MiniStatPill(
                label = if (stats.dueCount > 0) "待复习" else "复习队列",
                value = if (stats.dueCount > 0) "${stats.dueCount}题" else "已清零",
                accent = if (stats.dueCount > 0) CoralGlow else MintGlow,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    activeHotspot = "pump"
                },
            )
        }
    }

    // 4. Native Editorial Frosted Bottom Sheets for 3D Building Interactions
    val hotspot = activeHotspot
    if (hotspot != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeHotspot = null },
            sheetState = sheetState,
            containerColor = SheetSurface,
            contentColor = InkWarm,
        ) {
            when (hotspot) {
                "sign" -> SignGoalAndAchievementsSheet(
                    stats = stats,
                    onSaveGoal = { cat, school, date ->
                        onSaveExamGoal(cat, school, date)
                        webViewRef?.evaluateJavascript("window.triggerRefuelBoost && window.triggerRefuelBoost();", null)
                    },
                    onFocusCloseup = {
                        activeHotspot = null
                        webViewRef?.evaluateJavascript("window.focusSignCloseup && window.focusSignCloseup();", null)
                    },
                    onClose = { activeHotspot = null },
                )

                "store" -> StudyArchiveAndAnnualSheet(
                    stats = stats,
                    liveSessionSecondsFlow = liveSessionSecondsFlow,
                    studyDailyStats = studyDailyStats,
                    mistakes = mistakes,
                    reviewLogs = reviewLogs.filter { it.mistakeId != "focus_session" },
                    publishedAnnualReports = publishedAnnualReports,
                    onOpenPublishedReport = onOpenPublishedReport,
                )

                "pump" -> PumpProgressSheet(
                    stats = stats,
                    mistakes = mistakes,
                    onRefuelPulseOnly = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        webViewRef?.evaluateJavascript("window.triggerRefuelBoost && window.triggerRefuelBoost();", null)
                        activeHotspot = null
                    },
                    onOpenMistake = { id ->
                        activeHotspot = null
                        onOpenMistake(id)
                    },
                )

                "car" -> CarQuickStartSheet(
                    stats = stats,
                    onFlashHeadlights = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        webViewRef?.evaluateJavascript("window.triggerCarFlash && window.triggerCarFlash();", null)
                    },
                    onGoWorkspace = {
                        activeHotspot = null
                        onJumpToWorkspace()
                    },
                )

                else -> PipeEasterEggSheet(
                    settings = settings,
                    stats = stats,
                    onStrikeLightning = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        webViewRef?.evaluateJavascript("window.triggerLightning && window.triggerLightning();", null)
                    },
                )
            }
        }
    }
}

@Composable
private fun GlassIconButton(
    icon: ImageVector,
    tint: Color,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = GlassSurface,
        border = BorderStroke(1.dp, GlassBorder),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun MiniStatPill(
    label: String,
    value: String,
    accent: Color,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = GlassSurface,
        border = BorderStroke(1.dp, GlassBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = InkSubtle,
                fontSize = 11.5.sp,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = value,
                color = accent,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun SignGoalAndAchievementsSheet(
    stats: DioramaStats,
    onSaveGoal: (category: String, targetSchool: String, targetDateIso: String) -> Unit,
    onFocusCloseup: () -> Unit,
    onClose: () -> Unit,
) {
    var category by remember(stats.examCategory) { mutableStateOf(stats.examCategory) }
    var targetSchool by remember(stats.targetSchool) { mutableStateOf(stats.targetSchool) }
    var targetDate by remember(stats.examTargetDate) { mutableStateOf(stats.examTargetDate) }
    var showDatePicker by remember { mutableStateOf(false) }

    val today = remember { LocalDate.now() }
    val previewDays = remember(targetDate, today) {
        runCatching {
            ChronoUnit.DAYS.between(today, LocalDate.parse(targetDate.trim())).toInt()
        }.getOrNull()
    }

    // Native Compose Material 3 DatePickerDialog (works 100% reliably inside ModalBottomSheet on every phone & LDPlayer!)
    if (showDatePicker) {
        val initialUtcMillis = remember(targetDate) {
            val d = runCatching { LocalDate.parse(targetDate.trim()) }.getOrElse { today.plusMonths(6) }
            d.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { utcMs ->
                            // M3 DatePicker returns midnight UTC -> convert in ZoneOffset.UTC for zero off-by-one bug!
                            targetDate = Instant.ofEpochMilli(utcMs).atZone(ZoneOffset.UTC).toLocalDate().toString()
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("确定", color = AmberGlow, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("取消", color = InkSubtle)
                }
            },
            colors = DatePickerDefaults.colors(containerColor = SheetSurface),
        ) {
            DatePicker(
                state = datePickerState,
                colors = DatePickerDefaults.colors(
                    containerColor = SheetSurface,
                    titleContentColor = InkWarm,
                    headlineContentColor = AmberGlow,
                    weekdayContentColor = InkSubtle,
                    subheadContentColor = InkSubtle,
                    navigationContentColor = InkWarm,
                    yearContentColor = InkWarm,
                    currentYearContentColor = AmberGlow,
                    selectedYearContentColor = Color(0xFF14120E),
                    selectedYearContainerColor = AmberGlow,
                    dayContentColor = InkWarm,
                    selectedDayContentColor = Color(0xFF14120E),
                    selectedDayContainerColor = AmberGlow,
                    todayContentColor = MintGlow,
                    todayDateBorderColor = MintGlow,
                ),
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.School, contentDescription = null, tint = AmberGlow, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text("目标院校与倒计时 · 成就灯箱", style = MaterialTheme.typography.titleMedium, color = InkWarm)
            }
            OutlinedButton(
                onClick = onFocusCloseup,
                border = BorderStroke(1.dp, GlassBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = InkWarm),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                shape = CircleShape,
            ) {
                Text("灯箱特写", fontSize = 11.5.sp)
            }
        }
        Text(
            text = "填写你的目标大学与大考日期，3D 高立柱红灯箱和四面 LED 倒计时牌将实时超清重绘。",
            style = MaterialTheme.typography.bodySmall,
            color = InkSubtle,
        )

        // Category selector: 考研 / 高考 / 自定义
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("考研", "高考", "自定义").forEach { item ->
                val selected = category == item
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { category = item },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) Color(0xFFC3221A) else SheetCard,
                    border = BorderStroke(1.dp, if (selected) AmberGlow.copy(alpha = 0.7f) else GlassBorder),
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = item,
                            color = if (selected) Color.White else InkSubtle,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 13.5.sp,
                        )
                    }
                }
            }
        }

        val tfColors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = InkWarm,
            unfocusedTextColor = InkWarm,
            focusedBorderColor = AmberGlow,
            unfocusedBorderColor = GlassBorder,
            focusedLabelColor = AmberGlow,
            unfocusedLabelColor = InkSubtle,
            cursorColor = AmberGlow,
        )

        OutlinedTextField(
            value = targetSchool,
            onValueChange = { targetSchool = it },
            label = { Text("目标院校") },
            placeholder = { Text("输入你的目标院校", color = InkSubtle) },
            singleLine = true,
            colors = tfColors,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = targetDate,
                onValueChange = { targetDate = it },
                label = { Text("考试日期 (YYYY-MM-DD)") },
                singleLine = true,
                colors = tfColors,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = { showDatePicker = true },
                border = BorderStroke(1.dp, AmberGlow.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberGlow),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(5.dp))
                Text("选日期", fontSize = 13.sp)
            }
        }

        // Transparent live countdown preview based on current device date
        Text(
            text = when {
                previewDays == null -> "日期格式应为 YYYY-MM-DD"
                previewDays > 0 -> "当前系统日期 $today → 距离 $targetDate 还有 $previewDays 天（D-$previewDays）"
                previewDays == 0 -> "当前系统日期 $today → 就是今天！祝旗开得胜"
                else -> "当前系统日期 $today → $targetDate 已过去 ${-previewDays} 天，请点击「选日期」调整"
            },
            color = if (previewDays != null && previewDays >= 0) MintGlow else CoralGlow,
            fontSize = 11.5.sp,
            fontFamily = FontFamily.Monospace,
        )

        Button(
            onClick = {
                onSaveGoal(category, targetSchool.trim(), targetDate)
                onClose()
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = AmberGlow,
                contentColor = Color(0xFF14120E),
            ),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text("保存并点亮灯箱倒计时", fontWeight = FontWeight.Bold)
        }

        HorizontalDivider(color = GlassBorder)

        Text(
            text = "备考成就墙（已解锁 ${stats.achievements.count { it.unlocked }}/${stats.achievements.size}）",
            style = MaterialTheme.typography.titleSmall,
            color = InkWarm,
        )

        val tierSections = listOf(
            Triple("短线", "短线 · 破冰启程", MintGlow),
            Triple("中线", "中线 · 稳步深耕", AmberGlow),
            Triple("长线", "长线 · 终局远征", CoralGlow),
            Triple("彩蛋", "隐藏探索", Color(0xFFA7B8FF)),
        )

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            tierSections.forEach { (tierKey, tierHeading, tierColor) ->
                val tierItems = stats.achievements.filter { it.tier == tierKey }
                if (tierItems.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(tierColor),
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = tierHeading,
                                color = tierColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = "${tierItems.count { it.unlocked }}/${tierItems.size}",
                            color = InkSubtle,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        tierItems.forEach { ach ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (ach.unlocked) Color(0xFF1B2433) else SheetCard.copy(alpha = 0.65f),
                                border = BorderStroke(
                                    1.dp,
                                    if (ach.unlocked) tierColor.copy(alpha = 0.5f) else GlassBorder,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (ach.unlocked) Icons.Outlined.CheckCircle else Icons.Outlined.AutoAwesome,
                                            contentDescription = null,
                                            tint = if (ach.unlocked) tierColor else InkSubtle.copy(alpha = 0.5f),
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = ach.title,
                                                color = if (ach.unlocked) InkWarm else InkSubtle,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.5.sp,
                                            )
                                            Text(
                                                text = ach.description,
                                                color = InkSubtle.copy(alpha = 0.8f),
                                                fontSize = 11.5.sp,
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = ach.progressLabel,
                                            color = if (ach.unlocked) tierColor else AmberGlow,
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    if (ach.tier != "彩蛋") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp)
                                                .clip(CircleShape)
                                                .background(Color(0x22FFFFFF)),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(ach.progressFraction.coerceIn(0f, 1f))
                                                    .height(4.dp)
                                                    .clip(CircleShape)
                                                    .background(if (ach.unlocked) tierColor else tierColor.copy(alpha = 0.72f)),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PumpProgressSheet(
    stats: DioramaStats,
    mistakes: List<MistakeEntity>,
    onRefuelPulseOnly: () -> Unit,
    onOpenMistake: (String) -> Unit,
) {
    val nowMs = remember { System.currentTimeMillis() }
    val priorityMistakes = remember(mistakes) {
        mistakes
            .sortedWith(compareByDescending<MistakeEntity> { it.isRecurringFlag }.thenBy { it.nextReviewAtEpochMs })
            .take(3)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.LocalGasStation, contentDescription = null, tint = CoralGlow, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text("加油岛 · 错题攻坚状态", style = MaterialTheme.typography.titleMedium, color = InkWarm)
        }
        Text(
            text = if (stats.recurringCount > 0 || stats.dueCount > 0) {
                "左排雨棚灯管正在闪烁提醒：当前还有 ${stats.dueCount} 道待复习、${stats.recurringCount} 道复发预警错题，真实复习清零后灯管自动恢复常亮稳态。"
            } else {
                "雨棚全排灯管已进入稳态常亮！继续保持节奏，随时收集高价值新错题。"
            },
            color = InkSubtle,
            fontSize = 12.5.sp,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MetricTile("累计错题", "${stats.totalMistakes}", InkWarm, Modifier.weight(1f))
            MetricTile("待复习", "${stats.dueCount}", if (stats.dueCount > 0) CoralGlow else MintGlow, Modifier.weight(1f))
            MetricTile("复发预警", "${stats.recurringCount}", if (stats.recurringCount > 0) CoralGlow else InkSubtle, Modifier.weight(1f))
            MetricTile("已稳固", "${stats.clearedCount}", MintGlow, Modifier.weight(1f))
        }

        OutlinedButton(
            onClick = onRefuelPulseOnly,
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(1.dp, AmberGlow.copy(alpha = 0.65f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberGlow),
            shape = RoundedCornerShape(14.dp),
        ) {
            Icon(Icons.Outlined.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("点亮全场灯管互动特效（纯视觉反馈）", fontWeight = FontWeight.SemiBold)
        }

        if (priorityMistakes.isNotEmpty()) {
            Text("优先攻克队列", style = MaterialTheme.typography.titleSmall, color = InkWarm)
            priorityMistakes.forEach { m ->
                val isDue = m.nextReviewAtEpochMs <= nowMs
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenMistake(m.id) },
                    shape = RoundedCornerShape(12.dp),
                    color = SheetCard,
                    border = BorderStroke(1.dp, if (m.isRecurringFlag) CoralGlow.copy(alpha = 0.5f) else GlassBorder),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${m.chapter} · ${m.specificPattern}",
                                color = if (m.isRecurringFlag) CoralGlow else AmberGlow,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (m.isRecurringFlag) "复发警报" else if (isDue) "待复习" else "已排期",
                                color = if (m.isRecurringFlag || isDue) CoralGlow else MintGlow,
                                fontSize = 11.sp,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = m.stemLatex.replace("\$", "").take(70),
                            color = InkWarm.copy(alpha = 0.88f),
                            fontSize = 12.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CarQuickStartSheet(
    stats: DioramaStats,
    onFlashHeadlights: () -> Unit,
    onGoWorkspace: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.DirectionsCar, contentDescription = null, tint = MintGlow, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text("深夜发车 · 快捷入口", style = MaterialTheme.typography.titleMedium, color = InkWarm)
        }
        Text(
            text = if (stats.dueCount > 0) {
                "雨刷已就绪，车前还有 ${stats.dueCount} 道待复习错题等你清扫，准备发车去工作台？"
            } else {
                "引擎已预热！去工作台刷一套真题，或者拍一道新错题让云端大模型帮你精准归类。"
            },
            color = InkSubtle,
            fontSize = 13.sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onFlashHeadlights,
                modifier = Modifier.weight(1f),
                border = BorderStroke(1.dp, GlassBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = InkWarm),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("闪一下大灯")
            }
            Button(
                onClick = onGoWorkspace,
                modifier = Modifier.weight(1.4f),
                colors = ButtonDefaults.buttonColors(containerColor = MintGlow, contentColor = Color(0xFF0A1612)),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("立即发车去工作台", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun PipeEasterEggSheet(
    settings: UserSettings,
    stats: DioramaStats,
    onStrikeLightning: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("隐藏彩蛋 · 地下管网巡检员已解锁", style = MaterialTheme.typography.titleMedium, color = AmberGlow)
        Text(
            text = "你发现了地层剖面下的输油管红色阀门！就像这座加油站稳固的地下管网一样，研错策也在底层默默守护你的学习数据：",
            color = InkSubtle,
            fontSize = 13.sp,
        )
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = SheetCard,
            border = BorderStroke(1.dp, GlassBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("• 本地优先 Room 数据库：已稳妥保存 ${stats.totalMistakes} 道错题", color = InkWarm, fontSize = 12.5.sp)
                Text("• 云端 HTTPS 加密通道：${settings.cloudBaseUrl}", color = MintGlow, fontSize = 12.5.sp)
                Text("• AES-256-GCM 离线加密备份随时可导出", color = InkSubtle, fontSize = 12.5.sp)
            }
        }
        OutlinedButton(
            onClick = onStrikeLightning,
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(1.dp, AmberGlow.copy(alpha = 0.6f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberGlow),
            shape = RoundedCornerShape(14.dp),
        ) {
            Icon(Icons.Outlined.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("再召一道远空闪电")
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = SheetCard,
        border = BorderStroke(1.dp, GlassBorder),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                color = accent,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
            )
            Spacer(Modifier.height(3.dp))
            Text(text = label, color = InkSubtle, fontSize = 11.sp)
        }
    }
}

private fun formatShortDuration(totalSeconds: Int): String {
    val s = totalSeconds.coerceAtLeast(0)
    return when {
        s < 60 -> "${s}秒"
        s < 3600 -> "${s / 60}分"
        else -> "${s / 3600}h${(s % 3600) / 60}m"
    }
}

private fun formatClock(totalSeconds: Int): String {
    val s = totalSeconds.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) {
        String.format(Locale.US, "%02d:%02d:%02d", h, m, sec)
    } else {
        String.format(Locale.US, "%02d:%02d", m, sec)
    }
}
