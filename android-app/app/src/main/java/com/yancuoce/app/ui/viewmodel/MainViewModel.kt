package com.yancuoce.app.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.util.Base64
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yancuoce.app.YanCuoCeApp
import com.yancuoce.app.data.local.ExamPaperEntity
import com.yancuoce.app.data.local.ExamQuestionEntity
import com.yancuoce.app.data.local.MistakeEntity
import com.yancuoce.app.data.local.ReviewLogEntity
import com.yancuoce.app.data.local.StudyDailyStatEntity
import com.yancuoce.app.data.local.TaxonomyNodeEntity
import com.yancuoce.app.data.prefs.LlmProviderPreset
import com.yancuoce.app.data.prefs.ThemeMode
import com.yancuoce.app.data.prefs.UserSettings
import com.yancuoce.app.data.repository.CollectMistakeOutcome
import com.yancuoce.app.domain.DiagnosisDraft
import com.yancuoce.app.domain.FsrsEngine
import com.yancuoce.app.domain.VariantProblemDraft
import com.yancuoce.app.network.AdminDualLlmConfig
import com.yancuoce.app.network.AnnualReportHighlight
import com.yancuoce.app.network.AnnualReportResult
import com.yancuoce.app.system.EncryptedBackupManager
import com.yancuoce.app.system.OtaCheckResult
import com.yancuoce.app.system.OtaDownloadState
import com.yancuoce.app.system.OtaReleaseManifest
import com.yancuoce.app.system.OtaUpdateManager
import com.yancuoce.app.system.PdfMistakeExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

data class AchievementItem(
    val id: String,
    val tier: String, // 短线 | 中线 | 长线 | 彩蛋
    val title: String,
    val description: String,
    val unlocked: Boolean,
    val progressLabel: String,
    val progressFraction: Float = if (unlocked) 1f else 0f,
)

data class DioramaStats(
    val examCategory: String = "考研",
    val examShortTag: String = "28考研",
    val targetSchool: String = "",
    val examTargetDate: String = "2027-12-20",
    val daysRemaining: Int = 364,
    val streakDays: Int = 0,
    val sessionSeconds: Int = 0,
    val todayOnlineSeconds: Int = 0,
    val todayMinutes: Int = 0,
    val weekMinutes: Int = 0,
    val totalOnlineMinutes: Int = 0,
    val todayReviews: Int = 0,
    val totalMistakes: Int = 0,
    val dueCount: Int = 0,
    val recurringCount: Int = 0,
    val clearedCount: Int = 0,
    val weatherMode: String = "auto",
    val dailyHistory: List<Pair<String, Int>> = emptyList(),
    val achievements: List<AchievementItem> = emptyList(),
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as YanCuoCeApp
    val repo = app.repository
    val otaManager = OtaUpdateManager()

    val settings: StateFlow<UserSettings> = repo.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        UserSettings(),
    )
    val mistakes: StateFlow<List<MistakeEntity>> = repo.mistakesFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList(),
    )
    val taxonomyNodes: StateFlow<List<TaxonomyNodeEntity>> = repo.taxonomyFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList(),
    )
    val exams: StateFlow<List<ExamPaperEntity>> = repo.examsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList(),
    )
    val allExamQuestions: StateFlow<List<ExamQuestionEntity>> = repo.allExamQuestionsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList(),
    )
    val reviewLogs: StateFlow<List<ReviewLogEntity>> = repo.reviewLogsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList(),
    )
    val studyDailyStats: StateFlow<List<StudyDailyStatEntity>> = repo.studyDailyStatsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList(),
    )

    private val _pipeEasterEggUnlocked = MutableStateFlow(false)
    // Isolated 1-second session clock so YanCuoCeRoot & 3D Diorama NEVER recompose every second!
    private val _liveSessionSeconds = MutableStateFlow(0)
    val liveSessionSeconds = _liveSessionSeconds.asStateFlow()
    private var unflushedSeconds = 0
    private var sessionCountedForToday = false

    private val _publishedAnnualReports = MutableStateFlow<Map<Int, AnnualReportResult>>(emptyMap())
    val publishedAnnualReports = _publishedAnnualReports.asStateFlow()

    private val _activeAnnualReport = MutableStateFlow<AnnualReportResult?>(null)
    val annualReport = _activeAnnualReport.asStateFlow()

    private val _isPublishingAnnualReport = MutableStateFlow(false)
    val isPublishingAnnualReport = _isPublishingAnnualReport.asStateFlow()

    val dioramaStats: StateFlow<DioramaStats> = combine(
        combine(settings, mistakes, taxonomyNodes) { s, mList, nodes -> Triple(s, mList, nodes) },
        reviewLogs,
        studyDailyStats,
        _pipeEasterEggUnlocked,
    ) { (s, mList, nodes), logs, dailyList, pipeUnlocked ->
        computeDioramaStats(s, mList, nodes, logs, dailyList, pipeUnlocked)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        DioramaStats(),
    )

    private val _isCollecting = MutableStateFlow(false)
    val isCollecting = _isCollecting.asStateFlow()

    private val _latestOutcome = MutableStateFlow<CollectMistakeOutcome?>(null)
    val latestOutcome = _latestOutcome.asStateFlow()

    private val _isOcrBusy = MutableStateFlow(false)
    val isOcrBusy = _isOcrBusy.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage = _toastMessage.asStateFlow()

    private val _diagnosisMap = MutableStateFlow<Map<String, DiagnosisDraft>>(emptyMap())
    val diagnosisMap = _diagnosisMap.asStateFlow()

    private val _variantMap = MutableStateFlow<Map<String, VariantProblemDraft>>(emptyMap())
    val variantMap = _variantMap.asStateFlow()

    private val _isAiDetailBusy = MutableStateFlow(false)
    val isAiDetailBusy = _isAiDetailBusy.asStateFlow()

    private val _otaCheckResult = MutableStateFlow<OtaCheckResult?>(null)
    val otaCheckResult = _otaCheckResult.asStateFlow()

    private val _otaDownloadState = MutableStateFlow<OtaDownloadState?>(null)
    val otaDownloadState = _otaDownloadState.asStateFlow()

    private val _isCheckingOta = MutableStateFlow(false)
    val isCheckingOta = _isCheckingOta.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing = _isSyncing.asStateFlow()

    private val _loginError = MutableStateFlow<String?>(null)
    val loginError = _loginError.asStateFlow()

    private val _adminLlmConfig = MutableStateFlow(AdminDualLlmConfig())
    val adminLlmConfig = _adminLlmConfig.asStateFlow()

    private val _isAdminSaving = MutableStateFlow(false)
    val isAdminSaving = _isAdminSaving.asStateFlow()

    private val _ocrModels = MutableStateFlow<List<String>>(emptyList())
    val ocrModels = _ocrModels.asStateFlow()

    private val _analysisModels = MutableStateFlow<List<String>>(emptyList())
    val analysisModels = _analysisModels.asStateFlow()

    private val _chatModels = MutableStateFlow<List<String>>(emptyList())
    val chatModels = _chatModels.asStateFlow()

    private val _isFetchingOcrModels = MutableStateFlow(false)
    val isFetchingOcrModels = _isFetchingOcrModels.asStateFlow()

    private val _isFetchingAnalysisModels = MutableStateFlow(false)
    val isFetchingAnalysisModels = _isFetchingAnalysisModels.asStateFlow()

    private val _isFetchingChatModels = MutableStateFlow(false)
    val isFetchingChatModels = _isFetchingChatModels.asStateFlow()

    init {
        viewModelScope.launch {
            repo.ensureSeedData()
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun dismissOutcome() {
        _latestOutcome.value = null
    }

    fun dismissOtaDialog() {
        _otaCheckResult.value = null
        _otaDownloadState.value = null
    }

    fun toggleTheme() {
        viewModelScope.launch {
            val next = if (settings.value.themeMode == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK
            repo.prefs.setThemeMode(next)
        }
    }

    fun saveExamGoal(category: String, targetSchool: String, targetDateIso: String) {
        val parsed = runCatching { LocalDate.parse(targetDateIso.trim()) }.getOrNull()
        if (parsed == null) {
            _toastMessage.value = "日期格式不正确，请使用 YYYY-MM-DD（如 2027-12-20）"
            return
        }
        viewModelScope.launch {
            repo.prefs.saveExamGoal(category, targetSchool, parsed.toString())
            _toastMessage.value = "目标院校与考试倒计时已更新，灯箱已同步点亮"
            syncInBackground()
        }
    }

    fun setDioramaWeatherMode(mode: String) {
        val clean = if (mode in setOf("auto", "sunny", "calm", "storm", "hail", "snow")) mode else "auto"
        viewModelScope.launch {
            repo.prefs.setDioramaWeatherMode(clean)
            val label = when (clean) {
                "sunny" -> "晴朗暖阳"
                "calm" -> "静夜微雨"
                "storm" -> "暴雨雷电"
                "hail" -> "风暴冰雹"
                "snow" -> "静谧飘雪"
                else -> "自动（跟随学习进度）"
            }
            _toastMessage.value = "天气已切换：$label"
            syncInBackground()
        }
    }

    fun cycleDioramaWeatherMode() {
        val order = listOf("auto", "sunny", "calm", "storm", "hail", "snow")
        val cur = settings.value.dioramaWeatherMode
        val next = order[(order.indexOf(cur).coerceAtLeast(0) + 1) % order.size]
        setDioramaWeatherMode(next)
    }

    /**
     * Called once per second while MainActivity is in foreground (ON_RESUME).
     * Isolated from DioramaStats so UI never recomposes every second; flushes to Room every 15s & on pause.
     */
    fun onForegroundSecondTick() {
        _liveSessionSeconds.value += 1
        unflushedSeconds += 1
        if (unflushedSeconds >= 15) {
            flushOnlineTime()
        }
    }

    fun flushOnlineTime() {
        val delta = unflushedSeconds
        if (delta <= 0) return
        unflushedSeconds = 0
        val zone = ZoneId.systemDefault()
        val todayIso = LocalDate.now(zone).toString()
        val hourKey = LocalTime.now(zone).hour.toString().padStart(2, '0')
        val incSession = !sessionCountedForToday
        sessionCountedForToday = true
        viewModelScope.launch {
            repo.recordStudySeconds(todayIso, hourKey, delta, incrementSession = incSession)
        }
    }

    fun loadPublishedAnnualReports() {
        viewModelScope.launch {
            val s = settings.value
            if (!s.isLoggedIn) return@launch
            runCatching { repo.api.fetchPublishedAnnualReports(s) }
                .onSuccess { list ->
                    _publishedAnnualReports.value = list.associateBy { it.reportKey }
                }
        }
    }

    fun refreshCloudExams() {
        viewModelScope.launch {
            runCatching { repo.refreshExamsFromCloud() }
        }
    }

    fun openPublishedAnnualReport(yearOrKey: Int) {
        val key = if (yearOrKey < 10000) yearOrKey * 100 else yearOrKey
        val report = _publishedAnnualReports.value[key]
        if (report != null) {
            _activeAnnualReport.value = report
        } else {
            val y = key / 100
            val m = key % 100
            _toastMessage.value = if (m > 0) {
                "${y}年${m}月 月度报告尚未由管理员签发，数据正在持续留存"
            } else {
                "${y} 年度学习报告尚未由管理员签发，全年数据正在永久严格留存"
            }
        }
    }

    fun dismissAnnualReport() {
        _activeAnnualReport.value = null
    }

    /**
     * Admin-only trigger: synchronizes latest study archive and invokes Channel 2 cloud LLM
     * to generate & publish personalized Annual Study Wrapped Reports for users.
     */
    fun adminPublishAnnualReports(year: Int, targetUsername: String? = null, month: Int? = null) {
        if (!settings.value.isAdmin) {
            _toastMessage.value = "仅管理员有权签发学习总结报告"
            return
        }
        viewModelScope.launch {
            flushOnlineTime()
            _isPublishingAnnualReport.value = true
            try {
                // Ensure admin's own latest study archive is pushed before generation
                runCatching { repo.syncWithCloud() }
                val msg = repo.api.adminPublishAnnualReports(settings.value, year, targetUsername, month)
                loadPublishedAnnualReports()
                _toastMessage.value = msg
            } catch (e: Exception) {
                _toastMessage.value = "签发学习报告失败：${e.message}"
            } finally {
                _isPublishingAnnualReport.value = false
            }
        }
    }

    fun unlockPipeEasterEgg() {
        _pipeEasterEggUnlocked.value = true
    }

    private fun computeDioramaStats(
        s: UserSettings,
        mList: List<MistakeEntity>,
        nodes: List<TaxonomyNodeEntity>,
        logs: List<ReviewLogEntity>,
        dailyList: List<StudyDailyStatEntity>,
        pipeUnlocked: Boolean,
    ): DioramaStats {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val todayIso = today.toString()
        val nowMs = System.currentTimeMillis()
        val targetDate = (
            if (s.examTargetDate.isNotBlank()) {
                runCatching { LocalDate.parse(s.examTargetDate) }.getOrNull()
            } else {
                null
            }
        ) ?: if (s.examCategory == "高考") {
            LocalDate.of(today.year, 6, 7).let { if (!it.isAfter(today)) it.plusYears(1) else it }
        } else {
            LocalDate.of(today.year, 12, 20).let { if (!it.isAfter(today)) it.plusYears(1) else it }
        }
        val daysRemaining = ChronoUnit.DAYS.between(today, targetDate).toInt()
        // 考研初试在前一年12月、次年9月入学：2027年12月初试 = 28考研；高考在当年6月：2027年6月 = 27高考
        val cohortYear = if (s.examCategory == "考研" && targetDate.monthValue >= 7) {
            targetDate.year + 1
        } else {
            targetDate.year
        }
        val yearTwoDigits = (cohortYear % 100).toString().padStart(2, '0')
        val shortTag = when (s.examCategory) {
            "考研" -> "${yearTwoDigits}考研"
            "高考" -> "${yearTwoDigits}高考"
            else -> s.targetSchool.take(4).ifBlank { "目标冲刺" }
        }

        // Permanent Room study_daily_stats
        val dailyMap = linkedMapOf<String, Int>()
        dailyList.forEach { dailyMap[it.dateIso] = it.totalSeconds }

        // Filter out any legacy manual focus_session logs — ONLY real FSRS review records count as reviews
        val realReviews = logs.filter { it.mistakeId != "focus_session" }

        // Active dates: days with >= 60s real online study, OR a real FSRS review, OR a collected mistake
        val activeDates = buildSet {
            dailyMap.forEach { (k, sec) ->
                if (sec >= 60) runCatching { LocalDate.parse(k) }.getOrNull()?.let { add(it) }
            }
            realReviews.forEach { add(Instant.ofEpochMilli(it.reviewedAtEpochMs).atZone(zone).toLocalDate()) }
            mList.forEach { add(Instant.ofEpochMilli(it.createdAtEpochMs).atZone(zone).toLocalDate()) }
        }
        var streak = 0
        var cursor = if (activeDates.contains(today)) today else today.minusDays(1)
        while (activeDates.contains(cursor)) {
            streak++
            cursor = cursor.minusDays(1)
        }

        val todayOnlineSec = dailyMap[todayIso] ?: 0
        val todayMinutes = todayOnlineSec / 60
        val dailyHistory = (0..6).map { offset ->
            val d = today.minusDays(offset.toLong())
            val sec = dailyMap[d.toString()] ?: 0
            d.toString().substring(5) to (sec / 60)
        }
        val weekSec = (0..6).sumOf { offset ->
            dailyMap[today.minusDays(offset.toLong()).toString()] ?: 0
        }
        val weekMinutes = weekSec / 60
        val totalOnlineMinutes = dailyMap.values.sum() / 60
        val todayReviews = realReviews.count {
            Instant.ofEpochMilli(it.reviewedAtEpochMs).atZone(zone).toLocalDate() == today
        }

        val dueCount = mList.count { it.nextReviewAtEpochMs <= nowMs }
        val recurringCount = mList.count { it.isRecurringFlag }
        val clearedCount = mList.count { it.fsrsReps >= 2 && !it.isRecurringFlag }

        val totalOnlineSecondsAll = dailyMap.values.sum()
        val totalOnlineHours = totalOnlineSecondsAll / 3600f
        val totalActiveDays = activeDates.size
        val totalRealReviews = realReviews.size
        val distinctTaxonomyCount = nodes.size

        fun fmtHours(h: Float): String = if (h >= 10f) "${h.toInt()}" else String.format(java.util.Locale.US, "%.1f", h)

        val achievements = listOf(
            // ── 短线 · 破冰启程 ──
            AchievementItem(
                id = "first_mistake",
                tier = "短线",
                title = "点亮第一盏灯",
                description = "收藏并完成首次 AI 三级错题归类",
                unlocked = mList.isNotEmpty(),
                progressLabel = "${mList.size.coerceAtMost(1)}/1 题",
                progressFraction = (mList.size.coerceAtMost(1) / 1f),
            ),
            AchievementItem(
                id = "daily_clear",
                tier = "短线",
                title = "深夜清零",
                description = "今日有真实复习记录且待复习队列全部清零",
                unlocked = todayReviews > 0 && dueCount == 0,
                progressLabel = if (dueCount == 0 && todayReviews > 0) "已达成" else "待复习 $dueCount 题",
                progressFraction = if (todayReviews > 0 && dueCount == 0) 1f else if (todayReviews > 0) 0.5f else 0f,
            ),
            AchievementItem(
                id = "focus_30",
                tier = "短线",
                title = "夜站常客",
                description = "单日 App 真实在线学习时长达到 30 分钟",
                unlocked = todayMinutes >= 30,
                progressLabel = "${todayMinutes.coerceAtMost(30)}/30 分钟",
                progressFraction = (todayMinutes / 30f).coerceIn(0f, 1f),
            ),
            AchievementItem(
                id = "streak_7",
                tier = "短线",
                title = "七夜连胜",
                description = "连续 7 天保持真实在线学习或错题复习",
                unlocked = streak >= 7,
                progressLabel = "${streak.coerceAtMost(7)}/7 天",
                progressFraction = (streak / 7f).coerceIn(0f, 1f),
            ),

            // ── 中线 · 稳步深耕 ──
            AchievementItem(
                id = "streak_30",
                tier = "中线",
                title = "月度守夜人",
                description = "连续 30 天保持真实学习或复习打卡不断档",
                unlocked = streak >= 30,
                progressLabel = "${streak.coerceAtMost(30)}/30 天",
                progressFraction = (streak / 30f).coerceIn(0f, 1f),
            ),
            AchievementItem(
                id = "hours_100",
                tier = "中线",
                title = "百小时蓄能",
                description = "累计真实在线学习时长突破 100 小时",
                unlocked = totalOnlineHours >= 100f,
                progressLabel = "${fmtHours(totalOnlineHours.coerceAtMost(100f))}/100 小时",
                progressFraction = (totalOnlineHours / 100f).coerceIn(0f, 1f),
            ),
            AchievementItem(
                id = "taxonomy_25",
                tier = "中线",
                title = "考点测绘师",
                description = "累计建立 25 个精准三级高频考点坐标",
                unlocked = distinctTaxonomyCount >= 25,
                progressLabel = "${distinctTaxonomyCount.coerceAtMost(25)}/25 考点",
                progressFraction = (distinctTaxonomyCount / 25f).coerceIn(0f, 1f),
            ),
            AchievementItem(
                id = "reviews_100",
                tier = "中线",
                title = "百题斩将",
                description = "累计完成 100 次 FSRS 真实错题回炉复习",
                unlocked = totalRealReviews >= 100,
                progressLabel = "${totalRealReviews.coerceAtMost(100)}/100 次",
                progressFraction = (totalRealReviews / 100f).coerceIn(0f, 1f),
            ),

            // ── 长线 · 终局远征 ──
            AchievementItem(
                id = "streak_100",
                tier = "长线",
                title = "百日长征",
                description = "连续 100 天坚持真实学习或错题复习",
                unlocked = streak >= 100,
                progressLabel = "${streak.coerceAtMost(100)}/100 天",
                progressFraction = (streak / 100f).coerceIn(0f, 1f),
            ),
            AchievementItem(
                id = "hours_500",
                tier = "长线",
                title = "五百小时长明灯",
                description = "累计真实在线学习时长达到 500 小时",
                unlocked = totalOnlineHours >= 500f,
                progressLabel = "${fmtHours(totalOnlineHours.coerceAtMost(500f))}/500 小时",
                progressFraction = (totalOnlineHours / 500f).coerceIn(0f, 1f),
            ),
            AchievementItem(
                id = "hours_1000",
                tier = "长线",
                title = "千小时朝圣者",
                description = "累计真实在线学习时长突破 1000 小时",
                unlocked = totalOnlineHours >= 1000f,
                progressLabel = "${fmtHours(totalOnlineHours.coerceAtMost(1000f))}/1000 小时",
                progressFraction = (totalOnlineHours / 1000f).coerceIn(0f, 1f),
            ),
            AchievementItem(
                id = "year_breaker",
                tier = "长线",
                title = "全年破壁者",
                description = "累计活跃 240 天且沉淀 200 道高价值错题",
                unlocked = totalActiveDays >= 240 && mList.size >= 200,
                progressLabel = "${totalActiveDays.coerceAtMost(240)}/240天 · ${mList.size.coerceAtMost(200)}/200题",
                progressFraction = (
                    (totalActiveDays / 240f).coerceIn(0f, 1f) * 0.5f +
                        (mList.size / 200f).coerceIn(0f, 1f) * 0.5f
                    ),
            ),

            // ── 隐藏彩蛋 ──
            AchievementItem(
                id = "pipe_inspector",
                tier = "彩蛋",
                title = "地下管网巡检员",
                description = "隐藏彩蛋：发现并点击了底座地下的红色阀门",
                unlocked = pipeUnlocked,
                progressLabel = if (pipeUnlocked) "已解锁" else "探索剖面",
                progressFraction = if (pipeUnlocked) 1f else 0f,
            ),
        )

        return DioramaStats(
            examCategory = s.examCategory,
            examShortTag = shortTag,
            targetSchool = s.targetSchool,
            examTargetDate = targetDate.toString(),
            daysRemaining = daysRemaining,
            streakDays = streak,
            sessionSeconds = 0,
            todayOnlineSeconds = todayOnlineSec,
            todayMinutes = todayMinutes,
            weekMinutes = weekMinutes,
            totalOnlineMinutes = totalOnlineMinutes,
            todayReviews = todayReviews,
            totalMistakes = mList.size,
            dueCount = dueCount,
            recurringCount = recurringCount,
            clearedCount = clearedCount,
            weatherMode = s.dioramaWeatherMode,
            dailyHistory = dailyHistory,
            achievements = achievements,
        )
    }

    fun collectFromExamQuestion(question: ExamQuestionEntity, exam: ExamPaperEntity, userNote: String) {
        viewModelScope.launch {
            _isCollecting.value = true
            try {
                val outcome = repo.collectMistakeWithAi(
                    sourceType = "exam",
                    sourceExamId = exam.id,
                    sourceQuestionId = question.id,
                    subject = exam.subject,
                    stemLatex = question.stemLatex,
                    optionsJson = question.optionsJson,
                    userWrongNote = userNote,
                    correctAnswerLatex = question.answerLatex,
                    hintChapter = question.hintChapter,
                    hintCoreTopic = question.hintCoreTopic,
                    hintPattern = question.hintPattern,
                )
                _latestOutcome.value = outcome
                syncInBackground()
            } catch (e: Exception) {
                _toastMessage.value = "错题收藏归类失败：${e.message}"
            } finally {
                _isCollecting.value = false
            }
        }
    }

    fun collectManualOrPhotoMistake(
        subject: String,
        stemLatex: String,
        userNote: String,
        answerLatex: String,
        croppedBitmap: Bitmap?,
        onDone: () -> Unit,
    ) {
        if (stemLatex.isBlank()) {
            _toastMessage.value = "请先拍照识题或输入错题题干"
            return
        }
        viewModelScope.launch {
            _isCollecting.value = true
            try {
                var savedPath: String? = null
                var b64: String? = null
                if (croppedBitmap != null) {
                    withContext(Dispatchers.IO) {
                        val dir = File(app.filesDir, "mistake_images").apply { mkdirs() }
                        val file = File(dir, "crop_${System.currentTimeMillis()}.jpg")
                        FileOutputStream(file).use { out ->
                            croppedBitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
                        }
                        savedPath = file.absolutePath
                        b64 = bitmapToBase64(croppedBitmap)
                    }
                }
                val outcome = repo.collectMistakeWithAi(
                    sourceType = if (croppedBitmap != null) "camera" else "manual",
                    subject = subject,
                    stemLatex = stemLatex,
                    imagePath = savedPath,
                    imageBase64 = b64,
                    userWrongNote = userNote,
                    correctAnswerLatex = answerLatex,
                )
                _latestOutcome.value = outcome
                onDone()
                syncInBackground()
            } catch (e: Exception) {
                _toastMessage.value = "收藏失败：${e.message}"
            } finally {
                _isCollecting.value = false
            }
        }
    }

    fun runOcrOnBitmap(
        bitmap: Bitmap,
        subjectHint: String,
        onExtracted: (String, String, String, Bitmap?) -> Unit,
    ) {
        viewModelScope.launch {
            _isOcrBusy.value = true
            try {
                val b64 = withContext(Dispatchers.IO) { bitmapToBase64(bitmap) }
                val res = repo.extractQuestionFromImage(b64, subjectHint)
                val fullStem = buildString {
                    append(res.stemLatex.trim())
                    if (res.options.isNotEmpty() && !res.stemLatex.contains("A.")) {
                        append("\n\n")
                        append(res.options.joinToString("\n"))
                    }
                }
                val diagramBmp = withContext(Dispatchers.IO) {
                    cropDiagramFromBbox(bitmap, res.hasDiagram, res.diagramBbox)
                }
                onExtracted(res.subject, fullStem, res.diagramNote, diagramBmp)
                _toastMessage.value = if (res.usedLiveCloudAi) {
                    if (diagramBmp != null) "识图完成：已还原公式并精准提取原题配图" else "多模态视觉识图完成"
                } else {
                    "已载入识图草稿，可直接校对公式"
                }
            } catch (e: Exception) {
                _toastMessage.value = "识图异常：${e.message}"
            } finally {
                _isOcrBusy.value = false
            }
        }
    }

    private fun cropDiagramFromBbox(source: Bitmap, hasDiagram: Boolean, bbox: List<Int>?): Bitmap? {
        if (!hasDiagram || bbox == null || bbox.size != 4) return null
        val ymin = (bbox[0].coerceIn(0, 999) / 1000f * source.height).toInt()
        val xmin = (bbox[1].coerceIn(0, 999) / 1000f * source.width).toInt()
        val ymax = (bbox[2].coerceIn(1, 1000) / 1000f * source.height).toInt()
        val xmax = (bbox[3].coerceIn(1, 1000) / 1000f * source.width).toInt()
        val padY = (source.height * 0.02f).toInt()
        val padX = (source.width * 0.02f).toInt()
        val x = (xmin - padX).coerceIn(0, source.width - 1)
        val y = (ymin - padY).coerceIn(0, source.height - 1)
        val w = ((xmax + padX) - x).coerceIn(1, source.width - x)
        val h = ((ymax + padY) - y).coerceIn(1, source.height - y)
        if (w < 24 || h < 24) return null
        val rawCrop = runCatching { Bitmap.createBitmap(source, x, y, w, h) }.getOrNull() ?: return null
        return enhanceDiagramScan(rawCrop)
    }

    /**
     * Clean textbook-scan enhancer for cropped 408 / circuit / mechanical / math diagrams:
     * lifts dull gray/yellow paper shadows cleanly toward crisp white while preserving every
     * dark line, resistor symbol, circuit label, and colored highlight with zero AI hallucination.
     */
    private fun enhanceDiagramScan(src: Bitmap): Bitmap {
        return runCatching {
            val w = src.width
            val h = src.height
            val pixels = IntArray(w * h)
            src.getPixels(pixels, 0, w, 0, 0, w, h)
            // Sample luminance distribution to detect paper background level
            val hist = IntArray(256)
            for (i in pixels.indices step 3) {
                val c = pixels[i]
                val lum = (((c shr 16) and 0xFF) * 77 + ((c shr 8) and 0xFF) * 150 + (c and 0xFF) * 29) shr 8
                hist[lum.coerceIn(0, 255)]++
            }
            val totalSamples = (pixels.size + 2) / 3
            var acc = 0
            var whitePoint = 225
            for (v in 255 downTo 140) {
                acc += hist[v]
                if (acc >= totalSamples * 0.15) {
                    whitePoint = v.coerceIn(155, 240)
                    break
                }
            }
            val blackPoint = 30f
            val span = (whitePoint - blackPoint).coerceAtLeast(60f)
            for (i in pixels.indices) {
                val c = pixels[i]
                val a = (c ushr 24) and 0xFF
                var r = (((c shr 16) and 0xFF) - blackPoint) / span * 255f
                var g = (((c shr 8) and 0xFF) - blackPoint) / span * 255f
                var b = ((c and 0xFF) - blackPoint) / span * 255f
                // Soft paper-whitening for bright neutral pixels
                if (r > 228f && g > 228f && b > 228f) {
                    r = 255f; g = 255f; b = 255f
                }
                val ri = r.toInt().coerceIn(0, 255)
                val gi = g.toInt().coerceIn(0, 255)
                val bi = b.toInt().coerceIn(0, 255)
                pixels[i] = (a shl 24) or (ri shl 16) or (gi shl 8) or bi
            }
            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, w, 0, 0, w, h)
            }
        }.getOrDefault(src)
    }

    fun deleteMistake(mistakeId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            val ok = repo.deleteMistake(mistakeId)
            if (ok) {
                _toastMessage.value = "已删除该错题并同步至云端"
                onDeleted()
                syncInBackground()
            }
        }
    }

    fun submitFsrsReview(mistakeId: String, rating: Int) {
        viewModelScope.launch {
            val days = repo.recordReview(mistakeId, rating)
            _toastMessage.value = "FSRS 计划已更新：下次复习在 ${FsrsEngine.formatIntervalLabel(days)}"
            syncInBackground()
        }
    }

    fun triggerDeepDiagnosis(mistake: MistakeEntity) {
        viewModelScope.launch {
            _isAiDetailBusy.value = true
            try {
                val draft = repo.runDeepDiagnosis(mistake)
                _diagnosisMap.value = _diagnosisMap.value + (mistake.id to draft)
                _toastMessage.value = if (draft.usedLiveCloudAi) "云端名师错因诊断完成" else "已完成本地错因诊断与防再错清单"
            } catch (e: Exception) {
                _toastMessage.value = "诊断失败：${e.message}"
            } finally {
                _isAiDetailBusy.value = false
            }
        }
    }

    fun triggerVariantGeneration(mistake: MistakeEntity) {
        viewModelScope.launch {
            _isAiDetailBusy.value = true
            try {
                val variant = repo.generateVariant(mistake)
                _variantMap.value = _variantMap.value + (mistake.id to variant)
                _toastMessage.value = "已生成同考点变式巩固题"
            } catch (e: Exception) {
                _toastMessage.value = "变式题生成失败：${e.message}"
            } finally {
                _isAiDetailBusy.value = false
            }
        }
    }

    fun renameTaxonomy(nodeId: String, chapter: String, coreTopic: String, pattern: String, trap: String) {
        viewModelScope.launch {
            repo.renameTaxonomyNode(nodeId, chapter, coreTopic, pattern, trap)
            _toastMessage.value = "三级考点名称与陷阱注记已更新"
            syncInBackground()
        }
    }

    fun mergeTaxonomy(sourceId: String, targetId: String) {
        viewModelScope.launch {
            val moved = repo.mergeTaxonomyNodes(sourceId, targetId)
            _toastMessage.value = "已合并考点并迁移 $moved 道错题，同类复现统计已更新"
            syncInBackground()
        }
    }

    fun importExamMarkdown(title: String, subject: String, year: Int, markdown: String) {
        if (!settings.value.isAdmin) {
            _toastMessage.value = "仅管理员有权导入真题卷"
            return
        }
        viewModelScope.launch {
            runCatching {
                repo.importLocalMarkdownExam(title, subject, year, markdown)
            }.onSuccess { count ->
                _toastMessage.value = if (count > 0) "成功导入真题卷，共 $count 题" else "未解析到有效题目，请使用 ## 第1题 格式"
            }.onFailure { e ->
                _toastMessage.value = e.message ?: "导入失败"
            }
        }
    }

    fun deleteExamPaper(examId: String) {
        if (!settings.value.isAdmin) {
            _toastMessage.value = "仅管理员有权删除真题卷"
            return
        }
        viewModelScope.launch {
            runCatching { repo.deleteExamPaper(examId) }
                .onSuccess { _toastMessage.value = "已删除该试卷" }
                .onFailure { e -> _toastMessage.value = e.message ?: "删除失败" }
        }
    }

    fun saveLlmSettings(preset: LlmProviderPreset, apiKey: String, baseUrl: String, model: String, visionModel: String) {
        viewModelScope.launch {
            repo.prefs.saveLlmConfig(preset, apiKey, baseUrl, model, visionModel)
            _toastMessage.value = "大模型接口配置已保存"
        }
    }

    fun saveCloudUrls(cloudUrl: String, otaUrl: String) {
        viewModelScope.launch {
            repo.prefs.saveCloudConfig(cloudUrl, otaUrl)
            _toastMessage.value = "云端与自动更新通道地址已保存"
        }
    }

    fun loginCloud(account: String, password: String) {
        viewModelScope.launch {
            _isSyncing.value = true
            _loginError.value = null
            try {
                val msg = repo.loginAndSync(account, password)
                _toastMessage.value = msg
                loadAdminLlmConfig()
            } catch (e: Exception) {
                val err = "登录失败：${e.message}"
                _loginError.value = err
                _toastMessage.value = err
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun registerCloud(username: String, email: String, password: String, targetExam: String) {
        viewModelScope.launch {
            _isSyncing.value = true
            _loginError.value = null
            try {
                val msg = repo.registerAndSync(username, email, password, targetExam)
                _toastMessage.value = msg
            } catch (e: Exception) {
                val err = "注册失败：${e.message}"
                _loginError.value = err
                _toastMessage.value = err
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun loadAdminLlmConfig() {
        viewModelScope.launch {
            val s = settings.value
            if (!s.isAdmin || !s.isLoggedIn) return@launch
            runCatching { repo.api.fetchAdminLlmConfig(s) }
                .onSuccess { cfg ->
                    _adminLlmConfig.value = cfg
                    // Auto-fetch live model lists for configured channels
                    if (cfg.ocrHasKey && cfg.ocrBaseUrl.isNotBlank()) {
                        fetchModelsForChannel("ocr", cfg.ocrBaseUrl, "__SAVED__", silent = true)
                    }
                    if (cfg.analysisHasKey && cfg.analysisBaseUrl.isNotBlank()) {
                        fetchModelsForChannel("analysis", cfg.analysisBaseUrl, "__SAVED__", silent = true)
                    }
                    if (cfg.chatHasKey && cfg.chatBaseUrl.isNotBlank()) {
                        fetchModelsForChannel("chat", cfg.chatBaseUrl, "__SAVED__", silent = true)
                    }
                }
        }
    }

    fun fetchModelsForChannel(
        channel: String,
        baseUrl: String,
        apiKey: String,
        silent: Boolean = false,
    ) {
        viewModelScope.launch {
            when (channel) {
                "ocr" -> _isFetchingOcrModels.value = true
                "chat" -> _isFetchingChatModels.value = true
                else -> _isFetchingAnalysisModels.value = true
            }
            try {
                val list = repo.api.fetchAdminModels(settings.value, channel, baseUrl, apiKey)
                when (channel) {
                    "ocr" -> _ocrModels.value = list
                    "chat" -> _chatModels.value = list
                    else -> _analysisModels.value = list
                }
                if (!silent) {
                    _toastMessage.value = "已拉取 ${list.size} 个可用模型"
                }
            } catch (e: Exception) {
                if (!silent) {
                    _toastMessage.value = "拉取模型失败：${e.message?.take(64)}"
                }
            } finally {
                when (channel) {
                    "ocr" -> _isFetchingOcrModels.value = false
                    "chat" -> _isFetchingChatModels.value = false
                    else -> _isFetchingAnalysisModels.value = false
                }
            }
        }
    }

    fun saveAdminDualLlmConfig(
        ocrBaseUrl: String,
        ocrApiKey: String,
        ocrModel: String,
        ocrThinkingLevel: String,
        ocrIncludeInChat: Boolean,
        ocrModelDescription: String,
        analysisBaseUrl: String,
        analysisApiKey: String,
        analysisModel: String,
        analysisThinkingLevel: String,
        chatBaseUrl: String,
        chatApiKey: String,
        chatModels: List<com.yancuoce.app.network.AdminChatModelEntry>,
        tavilyApiKey: String,
    ) {
        viewModelScope.launch {
            _isAdminSaving.value = true
            try {
                val updated = repo.api.updateAdminLlmConfig(
                    settings = settings.value,
                    ocrBaseUrl = ocrBaseUrl,
                    ocrApiKey = ocrApiKey,
                    ocrModel = ocrModel,
                    ocrThinkingLevel = ocrThinkingLevel,
                    ocrIncludeInChat = ocrIncludeInChat,
                    ocrModelDescription = ocrModelDescription,
                    analysisBaseUrl = analysisBaseUrl,
                    analysisApiKey = analysisApiKey,
                    analysisModel = analysisModel,
                    analysisThinkingLevel = analysisThinkingLevel,
                    chatBaseUrl = chatBaseUrl,
                    chatApiKey = chatApiKey,
                    chatModels = chatModels,
                    tavilyApiKey = tavilyApiKey,
                )
                _adminLlmConfig.value = updated
                _toastMessage.value = "管理员三通道模型、简介与联网搜索配置已热更新"
            } catch (e: Exception) {
                _toastMessage.value = "更新云端模型失败：${e.message}"
            } finally {
                _isAdminSaving.value = false
            }
        }
    }

    fun changePassword(
        oldPassword: String,
        newPassword: String,
        newUsername: String? = null,
        displayName: String? = null,
    ) {
        viewModelScope.launch {
            try {
                val s = settings.value
                val (freshToken, updatedUser, updatedNick) = repo.api.changePassword(
                    settings = s,
                    oldPassword = oldPassword,
                    newPassword = newPassword,
                    newUsername = newUsername,
                    displayName = displayName,
                )
                // Immediately persist updated username/displayName/token locally so UI updates right away!
                repo.prefs.saveAuth(
                    token = freshToken,
                    username = updatedUser,
                    displayName = updatedNick,
                    targetExam = s.targetExam,
                    role = s.userRole,
                )
                _toastMessage.value = "账号资料已生效：$updatedNick (@$updatedUser)"
            } catch (e: Exception) {
                _toastMessage.value = "修改账号密码失败：${e.message}"
            }
        }
    }

    fun logoutCloud() {
        viewModelScope.launch {
            repo.prefs.clearAuth()
            _toastMessage.value = "已退出云端账号（本地错题安全保留）"
        }
    }

    fun syncInBackground() {
        if (!settings.value.isLoggedIn || _isSyncing.value) return
        viewModelScope.launch {
            flushOnlineTime()
            runCatching { repo.syncWithCloud() }
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            flushOnlineTime()
            _isSyncing.value = true
            try {
                val msg = repo.syncWithCloud()
                _toastMessage.value = msg
            } catch (e: Exception) {
                _toastMessage.value = "同步失败：${e.message}"
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun exportPdfBooklet(selectedMistakes: List<MistakeEntity> = mistakes.value) {
        if (selectedMistakes.isEmpty()) {
            _toastMessage.value = "当前暂无错题可导出，请先收藏错题"
            return
        }
        viewModelScope.launch {
            try {
                val file = PdfMistakeExporter.exportExamPaperPdf(
                    context = app,
                    title = "研错策 · 考研精准错题打印精编卷",
                    mistakes = selectedMistakes,
                    includeSolutions = true,
                )
                shareFile(file, "application/pdf", "导出 PDF 错题卷")
                _toastMessage.value = "PDF 错题卷已生成：${file.name}"
            } catch (e: Exception) {
                _toastMessage.value = "PDF 导出失败：${e.message}"
            }
        }
    }

    fun exportEncryptedVault(passphrase: String) {
        viewModelScope.launch {
            try {
                val file = EncryptedBackupManager.exportEncryptedBackup(app, repo.db, passphrase)
                shareFile(file, "application/octet-stream", "导出 AES-256 加密错题备份")
                _toastMessage.value = "加密备份已导出：${file.name}"
            } catch (e: Exception) {
                _toastMessage.value = "备份失败：${e.message}"
            }
        }
    }

    fun restoreLatestEncryptedVault(passphrase: String) {
        viewModelScope.launch {
            try {
                val dir = File(app.filesDir, "exports")
                val latest = dir.listFiles { f -> f.name.endsWith(".yccbak") }
                    ?.maxByOrNull { it.lastModified() }
                    ?: throw IllegalStateException("未在本地 exports 目录找到 .yccbak 备份文件")
                val (mCount, nCount) = EncryptedBackupManager.restoreEncryptedBackup(repo.db, latest, passphrase)
                _toastMessage.value = "解密还原成功：恢复 $mCount 道错题与 $nCount 个三级考点"
            } catch (e: Exception) {
                _toastMessage.value = "还原失败：${e.message}"
            }
        }
    }

    fun checkOtaUpdate(
        silentIfUpToDate: Boolean = false,
        cloudUrlOverride: String? = null,
        otaUrlOverride: String? = null,
    ) {
        if (_isCheckingOta.value) return
        viewModelScope.launch {
            _isCheckingOta.value = true
            try {
                val s = settings.value
                val manifestUrl = otaUrlOverride?.takeIf { it.isNotBlank() } ?: s.otaManifestUrl
                val cloudUrl = cloudUrlOverride?.takeIf { it.isNotBlank() } ?: s.cloudBaseUrl
                val result = otaManager.checkForUpdate(manifestUrl, cloudUrl)
                when (result) {
                    is OtaCheckResult.UpdateAvailable -> _otaCheckResult.value = result
                    is OtaCheckResult.UpToDate -> {
                        if (!silentIfUpToDate) {
                            _toastMessage.value = "当前已是最新版本 v${result.currentVersionName}"
                        }
                    }
                    is OtaCheckResult.Failed -> {
                        if (!silentIfUpToDate) {
                            _toastMessage.value = result.reason
                        }
                    }
                }
            } finally {
                _isCheckingOta.value = false
            }
        }
    }

    fun downloadAndInstallOta(manifest: OtaReleaseManifest, hostContext: android.content.Context = app) {
        // If already downloaded & verified, IMMEDIATELY launch installer instead of re-downloading!
        val currentState = _otaDownloadState.value
        if (currentState is OtaDownloadState.ReadyToInstall && currentState.apkFile.exists()) {
            val launched = otaManager.launchApkInstall(hostContext, currentState.apkFile)
            if (!launched) {
                _toastMessage.value = "请在系统设置开启「允许安装未知应用」，返回后将自动唤起安装"
            }
            return
        }
        viewModelScope.launch {
            otaManager.downloadAndVerifyApk(app, manifest).collect { state ->
                _otaDownloadState.value = state
                if (state is OtaDownloadState.ReadyToInstall) {
                    val launched = otaManager.launchApkInstall(hostContext, state.apkFile)
                    if (!launched) {
                        _toastMessage.value = "请在系统设置开启「允许安装未知应用」，返回后将自动唤起安装"
                    }
                }
            }
        }
    }

    fun tryResumePendingOtaInstall(hostContext: android.content.Context) {
        val currentState = _otaDownloadState.value
        if (currentState is OtaDownloadState.ReadyToInstall && currentState.apkFile.exists()) {
            if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O ||
                hostContext.packageManager.canRequestPackageInstalls()
            ) {
                otaManager.launchApkInstall(hostContext, currentState.apkFile)
            }
        }
    }

    private fun shareFile(file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        app.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun bitmapToBase64(bitmap: Bitmap): String {
        val scaled = if (bitmap.width > 1280) {
            val ratio = 1280f / bitmap.width
            Bitmap.createScaledBitmap(bitmap, 1280, (bitmap.height * ratio).toInt().coerceAtLeast(1), true)
        } else {
            bitmap
        }
        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 82, baos)
        return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
    }
}
