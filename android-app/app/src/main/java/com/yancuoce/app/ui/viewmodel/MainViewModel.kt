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
import com.yancuoce.app.data.local.TaxonomyNodeEntity
import com.yancuoce.app.data.prefs.LlmProviderPreset
import com.yancuoce.app.data.prefs.ThemeMode
import com.yancuoce.app.data.prefs.UserSettings
import com.yancuoce.app.data.repository.CollectMistakeOutcome
import com.yancuoce.app.domain.DiagnosisDraft
import com.yancuoce.app.domain.FsrsEngine
import com.yancuoce.app.domain.VariantProblemDraft
import com.yancuoce.app.network.AdminDualLlmConfig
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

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

    private val _isFetchingOcrModels = MutableStateFlow(false)
    val isFetchingOcrModels = _isFetchingOcrModels.asStateFlow()

    private val _isFetchingAnalysisModels = MutableStateFlow(false)
    val isFetchingAnalysisModels = _isFetchingAnalysisModels.asStateFlow()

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
                        append(res.options.joinToString("   "))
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
        return runCatching { Bitmap.createBitmap(source, x, y, w, h) }.getOrNull()
    }

    fun submitFsrsReview(mistakeId: String, rating: Int) {
        viewModelScope.launch {
            val days = repo.recordReview(mistakeId, rating)
            _toastMessage.value = "FSRS 计划已更新：下次复习在 ${FsrsEngine.formatIntervalLabel(days)}"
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
        }
    }

    fun mergeTaxonomy(sourceId: String, targetId: String) {
        viewModelScope.launch {
            val moved = repo.mergeTaxonomyNodes(sourceId, targetId)
            _toastMessage.value = "已合并考点并迁移 $moved 道错题，同类复现统计已更新"
        }
    }

    fun importExamMarkdown(title: String, subject: String, year: Int, markdown: String) {
        viewModelScope.launch {
            val count = repo.importLocalMarkdownExam(title, subject, year, markdown)
            _toastMessage.value = if (count > 0) "成功导入真题卷，共 $count 题" else "未解析到有效题目，请使用 ## 第1题 格式"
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
            if (channel == "ocr") _isFetchingOcrModels.value = true else _isFetchingAnalysisModels.value = true
            try {
                val list = repo.api.fetchAdminModels(settings.value, channel, baseUrl, apiKey)
                if (channel == "ocr") _ocrModels.value = list else _analysisModels.value = list
                if (!silent) {
                    _toastMessage.value = "已拉取 ${list.size} 个可用模型"
                }
            } catch (e: Exception) {
                if (!silent) {
                    _toastMessage.value = "拉取模型失败：${e.message?.take(64)}"
                }
            } finally {
                if (channel == "ocr") _isFetchingOcrModels.value = false else _isFetchingAnalysisModels.value = false
            }
        }
    }

    fun saveAdminDualLlmConfig(
        ocrBaseUrl: String,
        ocrApiKey: String,
        ocrModel: String,
        ocrThinkingLevel: String,
        analysisBaseUrl: String,
        analysisApiKey: String,
        analysisModel: String,
        analysisThinkingLevel: String,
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
                    analysisBaseUrl = analysisBaseUrl,
                    analysisApiKey = analysisApiKey,
                    analysisModel = analysisModel,
                    analysisThinkingLevel = analysisThinkingLevel,
                )
                _adminLlmConfig.value = updated
                _toastMessage.value = "管理员双模型与思考强度已热更新，全员立即生效"
            } catch (e: Exception) {
                _toastMessage.value = "更新云端模型失败：${e.message}"
            } finally {
                _isAdminSaving.value = false
            }
        }
    }

    fun changePassword(oldPassword: String, newPassword: String, displayName: String? = null) {
        viewModelScope.launch {
            try {
                val msg = repo.api.changePassword(settings.value, oldPassword, newPassword, displayName)
                _toastMessage.value = msg
            } catch (e: Exception) {
                _toastMessage.value = "修改密码失败：${e.message}"
            }
        }
    }

    fun logoutCloud() {
        viewModelScope.launch {
            repo.prefs.clearAuth()
            _toastMessage.value = "已退出云端账号（本地错题安全保留）"
        }
    }

    fun syncNow() {
        viewModelScope.launch {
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

    fun checkOtaUpdate(silentIfUpToDate: Boolean = false) {
        viewModelScope.launch {
            val s = settings.value
            val result = otaManager.checkForUpdate(s.otaManifestUrl, s.cloudBaseUrl)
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
