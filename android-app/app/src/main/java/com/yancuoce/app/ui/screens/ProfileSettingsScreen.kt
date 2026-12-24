package com.yancuoce.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EnhancedEncryption
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.yancuoce.app.BuildConfig
import com.yancuoce.app.data.prefs.UserSettings
import com.yancuoce.app.network.AdminChatModelEntry
import com.yancuoce.app.network.AdminDualLlmConfig
import com.yancuoce.app.system.OtaCheckResult
import com.yancuoce.app.system.OtaDownloadState
import com.yancuoce.app.system.OtaReleaseManifest
import com.yancuoce.app.ui.theme.LocalEditorialColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val SAVED_KEY_SENTINEL = "________________"

@Composable
fun ProfileSettingsScreen(
    settings: UserSettings,
    adminLlmConfig: AdminDualLlmConfig,
    ocrModels: List<String>,
    analysisModels: List<String>,
    chatModels: List<String>,
    isFetchingOcrModels: Boolean,
    isFetchingAnalysisModels: Boolean,
    isFetchingChatModels: Boolean,
    isAdminSaving: Boolean,
    isPublishingAnnualReport: Boolean,
    publishedReportKeys: Set<Int>,
    mistakeCount: Int,
    nodeCount: Int,
    isSyncing: Boolean,
    isCheckingOta: Boolean,
    onRefreshAdminConfig: () -> Unit,
    onFetchModels: (String, String, String) -> Unit,
    onAdminPublishAnnualReports: (Int, String?, Int?) -> Unit,
    onPreviewAnnualReport: (Int) -> Unit,
    onBack: () -> Unit,
    onToggleTheme: () -> Unit,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String, String, String) -> Unit,
    onChangePassword: (String, String, String?, String?) -> Unit,
    onLogout: () -> Unit,
    onSyncNow: () -> Unit,
    onSaveAdminDualLlm: (
        String, String, String, String, Boolean, String,
        String, String, String, String,
        String, String, List<AdminChatModelEntry>, String,
    ) -> Unit,
    onSaveUrls: (String, String) -> Unit,
    onExportPdf: () -> Unit,
    onExportEncryptedBackup: (String) -> Unit,
    onRestoreEncryptedBackup: (String) -> Unit,
    onCheckOtaUpdate: (String, String) -> Unit,
) {
    val palette = LocalEditorialColors.current

    // Always pull fresh cloud Dual-LLM config + auto-fetch model lists when entering Settings
    LaunchedEffect(Unit) {
        onRefreshAdminConfig()
    }

    var cloudUrl by remember(settings.cloudBaseUrl) { mutableStateOf(settings.cloudBaseUrl) }
    var otaUrl by remember(settings.otaManifestUrl) { mutableStateOf(settings.otaManifestUrl) }

    var ocrBaseUrl by remember(adminLlmConfig.ocrBaseUrl) { mutableStateOf(adminLlmConfig.ocrBaseUrl) }
    var ocrApiKey by remember(adminLlmConfig.ocrHasKey) {
        mutableStateOf(if (adminLlmConfig.ocrHasKey) SAVED_KEY_SENTINEL else "")
    }
    var ocrModel by remember(adminLlmConfig.ocrModel) { mutableStateOf(adminLlmConfig.ocrModel) }
    var ocrThinking by remember(adminLlmConfig.ocrThinkingLevel) { mutableStateOf(adminLlmConfig.ocrThinkingLevel) }
    var ocrIncludeInChat by remember(adminLlmConfig.ocrIncludeInChat) { mutableStateOf(adminLlmConfig.ocrIncludeInChat) }
    var ocrModelDescription by remember(adminLlmConfig.ocrModelDescription) { mutableStateOf(adminLlmConfig.ocrModelDescription) }

    var analysisBaseUrl by remember(adminLlmConfig.analysisBaseUrl) { mutableStateOf(adminLlmConfig.analysisBaseUrl) }
    var analysisApiKey by remember(adminLlmConfig.analysisHasKey) {
        mutableStateOf(if (adminLlmConfig.analysisHasKey) SAVED_KEY_SENTINEL else "")
    }
    var analysisModel by remember(adminLlmConfig.analysisModel) { mutableStateOf(adminLlmConfig.analysisModel) }
    var analysisThinking by remember(adminLlmConfig.analysisThinkingLevel) { mutableStateOf(adminLlmConfig.analysisThinkingLevel) }

    var chatBaseUrl by remember(adminLlmConfig.chatBaseUrl) { mutableStateOf(adminLlmConfig.chatBaseUrl) }
    var chatApiKey by remember(adminLlmConfig.chatHasKey) {
        mutableStateOf(if (adminLlmConfig.chatHasKey) SAVED_KEY_SENTINEL else "")
    }
    var enabledChatModels by remember(adminLlmConfig.chatModels) { mutableStateOf(adminLlmConfig.chatModels) }
    var tavilyApiKey by remember(adminLlmConfig.tavilyHasKey) {
        mutableStateOf(if (adminLlmConfig.tavilyHasKey) SAVED_KEY_SENTINEL else "")
    }

    var showAuthDialog by remember { mutableStateOf(false) }
    var showChangePwdDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf<String?>(null) }

    val lastSyncLabel = remember(settings.lastSyncEpochMs) {
        if (settings.lastSyncEpochMs <= 0L) "尚未同步"
        else SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(settings.lastSyncEpochMs))
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paperCanvas),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "返回工作台",
                            tint = palette.inkPrimary,
                        )
                    }
                    Column {
                        Text("系统与模型控制台", style = MaterialTheme.typography.headlineSmall, color = palette.inkPrimary)
                        Text(
                            "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted,
                        )
                    }
                }
                OutlinedButton(onClick = onToggleTheme, shape = RoundedCornerShape(8.dp)) {
                    Icon(Icons.Outlined.DarkMode, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (palette.isDark) "浅色" else "深色", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        // 1. Admin-Only Three-Channel Cloud LLM Hot-Swap Console
        item {
            if (settings.isAdmin) {
                SettingsCard(title = "云端三通道模型配置（管理员）") {
                    LlmChannelEditor(
                        channelLabel = "通道一 · 拍照识题与图文提取",
                        accent = palette.prussianCobalt,
                        baseUrl = ocrBaseUrl,
                        onBaseUrlChange = { ocrBaseUrl = it },
                        apiKey = ocrApiKey,
                        onApiKeyChange = { ocrApiKey = it },
                        selectedModel = ocrModel,
                        onModelChange = { ocrModel = it },
                        thinkingLevel = ocrThinking,
                        onThinkingChange = { ocrThinking = it },
                        availableModels = ocrModels,
                        isFetchingModels = isFetchingOcrModels,
                        onFetchModels = {
                            val keyArg = if (ocrApiKey == SAVED_KEY_SENTINEL) "__SAVED__" else ocrApiKey
                            onFetchModels("ocr", ocrBaseUrl, keyArg)
                        },
                    )

                    // Allow Channel 1 model to also appear in AI Q&A model dropdown with custom capability description
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("允许通道一模型加入问答下拉框", style = MaterialTheme.typography.labelLarge, color = palette.inkPrimary)
                            Text("开启后，问答页模型列表中将同时展示通道一模型及其思考强度", style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                        }
                        Switch(checked = ocrIncludeInChat, onCheckedChange = { ocrIncludeInChat = it })
                    }
                    if (ocrIncludeInChat) {
                        OutlinedTextField(
                            value = ocrModelDescription,
                            onValueChange = { ocrModelDescription = it },
                            label = { Text("通道一模型能力介绍（括号展示，如：视觉识图/综合推导）") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    HorizontalDivider(color = palette.hairline)

                    LlmChannelEditor(
                        channelLabel = "通道二 · 错题归类分析与年度报告",
                        accent = palette.jadeMastery,
                        baseUrl = analysisBaseUrl,
                        onBaseUrlChange = { analysisBaseUrl = it },
                        apiKey = analysisApiKey,
                        onApiKeyChange = { analysisApiKey = it },
                        selectedModel = analysisModel,
                        onModelChange = { analysisModel = it },
                        thinkingLevel = analysisThinking,
                        onThinkingChange = { analysisThinking = it },
                        availableModels = analysisModels,
                        isFetchingModels = isFetchingAnalysisModels,
                        onFetchModels = {
                            val keyArg = if (analysisApiKey == SAVED_KEY_SENTINEL) "__SAVED__" else analysisApiKey
                            onFetchModels("analysis", analysisBaseUrl, keyArg)
                        },
                    )

                    HorizontalDivider(color = palette.hairline)

                    ChatMultiModelChannelEditor(
                        accent = palette.ochreCaution,
                        baseUrl = chatBaseUrl,
                        onBaseUrlChange = { chatBaseUrl = it },
                        apiKey = chatApiKey,
                        onApiKeyChange = { chatApiKey = it },
                        enabledModels = enabledChatModels,
                        onEnabledModelsChange = { enabledChatModels = it },
                        availableModels = chatModels,
                        isFetchingModels = isFetchingChatModels,
                        onFetchModels = {
                            val keyArg = if (chatApiKey == SAVED_KEY_SENTINEL) "__SAVED__" else chatApiKey
                            onFetchModels("chat", chatBaseUrl, keyArg)
                        },
                    )

                    HorizontalDivider(color = palette.hairline)

                    // Tavily Real-Time Web Search Configuration (Admin-only, server-side secret)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("联网搜索增强 · Tavily API（全模型通用）", style = MaterialTheme.typography.titleSmall, color = palette.prussianCobalt)
                        Text(
                            "填入 Tavily API Key（tvly-...）后，问答页底部将解锁「联网搜索」开关，所有模型均支持实时查资料并附带来源链接。",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary,
                        )
                        OutlinedTextField(
                            value = tavilyApiKey,
                            onValueChange = { newVal ->
                                if (tavilyApiKey == SAVED_KEY_SENTINEL && newVal.startsWith(SAVED_KEY_SENTINEL)) {
                                    tavilyApiKey = newVal.removePrefix(SAVED_KEY_SENTINEL)
                                } else {
                                    tavilyApiKey = newVal
                                }
                            },
                            label = { Text("Tavily API Key") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            trailingIcon = {
                                if (tavilyApiKey.isNotEmpty()) {
                                    IconButton(onClick = { tavilyApiKey = "" }) {
                                        Icon(Icons.Outlined.Close, contentDescription = "清空重填", modifier = Modifier.size(16.dp))
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Button(
                        onClick = {
                            onSaveAdminDualLlm(
                                ocrBaseUrl,
                                if (ocrApiKey == SAVED_KEY_SENTINEL) "" else ocrApiKey,
                                ocrModel,
                                ocrThinking,
                                ocrIncludeInChat,
                                ocrModelDescription,
                                analysisBaseUrl,
                                if (analysisApiKey == SAVED_KEY_SENTINEL) "" else analysisApiKey,
                                analysisModel,
                                analysisThinking,
                                chatBaseUrl,
                                if (chatApiKey == SAVED_KEY_SENTINEL) "" else chatApiKey,
                                enabledChatModels,
                                if (tavilyApiKey == SAVED_KEY_SENTINEL) "" else if (tavilyApiKey.isBlank() && adminLlmConfig.tavilyHasKey) "__CLEAR__" else tavilyApiKey,
                            )
                        },
                        enabled = !isAdminSaving,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.inkPrimary),
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                    ) {
                        Text(
                            text = if (isAdminSaving) "正在保存并热更新…" else "保存三通道与联网搜索配置",
                            color = palette.paperElevated,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            } else {
                SettingsCard(title = "云端多通道模型引擎") {
                    Text(
                        "识题提取、错题归类与问答模型池均由管理员在云端统一调度维护。",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary,
                    )
                }
            }
        }

        // 1.5 Admin-Only Annual & Monthly Study Report Publisher (strictly isolates year/month!)
        if (settings.isAdmin) {
            item {
                val nowDate = remember { java.time.LocalDate.now() }
                val currentYear = nowDate.year
                var isMonthlyScope by remember { mutableStateOf(true) }
                var selectedMonth by remember { mutableStateOf(nowDate.monthValue) }
                var targetUserFilter by remember { mutableStateOf("") }
                val currentKey = if (isMonthlyScope) currentYear * 100 + selectedMonth else currentYear * 100
                val hasPublishedCurrent = currentKey in publishedReportKeys

                SettingsCard(title = "学习报告签发台（年报 / 月报 · 仅管理员）") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(true to "月度签发", false to "年度签发").forEach { (monthly, lbl) ->
                            val active = isMonthlyScope == monthly
                            Surface(
                                onClick = { isMonthlyScope = monthly },
                                shape = RoundedCornerShape(999.dp),
                                color = if (active) palette.prussianCobalt else palette.paperRecessed,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = lbl,
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) Color.White else palette.inkSecondary,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                )
                            }
                        }
                    }

                    Text(
                        text = if (isMonthlyScope) {
                            "调用通道二模型，严格仅读取 ${currentYear} 年 ${selectedMonth} 月单月的在线时长、错题与复习记录，绝不与其他月份混淆。"
                        } else {
                            "调用通道二模型，严格仅读取 ${currentYear} 年当年（${currentYear}-01-01 至 ${currentYear}-12-31）的在线时长、错题与复习记录，绝不与往年数据混淆。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary,
                    )

                    if (isMonthlyScope) {
                        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(12) { idx ->
                                val m = idx + 1
                                val sel = m == selectedMonth
                                Surface(
                                    onClick = { selectedMonth = m },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (sel) palette.prussianCobaltSoft else palette.paperRecessed,
                                    border = BorderStroke(1.dp, if (sel) palette.prussianCobalt else palette.hairline),
                                ) {
                                    Text(
                                        text = "${m}月",
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (sel) palette.prussianCobalt else palette.inkSecondary,
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = targetUserFilter,
                        onValueChange = { targetUserFilter = it },
                        label = { Text("指定用户名（留空 = 为全体用户统一签发）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                onAdminPublishAnnualReports(
                                    currentYear,
                                    targetUserFilter.ifBlank { null },
                                    if (isMonthlyScope) selectedMonth else null,
                                )
                            },
                            enabled = !isPublishingAnnualReport,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.inkPrimary),
                            modifier = Modifier.weight(1.3f),
                        ) {
                            if (isPublishingAnnualReport) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = palette.paperElevated, strokeWidth = 2.dp)
                                Spacer(Modifier.width(6.dp))
                                Text("通道二生成签发中…")
                            } else {
                                Text(
                                    if (isMonthlyScope) "签发 ${currentYear}年${selectedMonth}月 月报"
                                    else "签发今年（${currentYear}年）年报",
                                )
                            }
                        }
                        if (hasPublishedCurrent) {
                            OutlinedButton(
                                onClick = { onPreviewAnnualReport(currentKey) },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(0.9f),
                            ) {
                                Text(if (isMonthlyScope) "预览本月报" else "预览今年报")
                            }
                        }
                    }
                }
            }
        }

        // 2. Cloud Account & Sync
        item {
            SettingsCard(title = "云端账号与同步") {
                if (settings.isLoggedIn) {
                    Text(
                        text = "${settings.displayName} (@${settings.username}) · ${settings.targetExam}",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary,
                    )
                    Text(
                        text = "错题 $mistakeCount 道 · 考点 $nodeCount 个 · 上次同步：$lastSyncLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onSyncNow,
                            enabled = !isSyncing,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.prussianCobalt),
                            modifier = Modifier.weight(1f),
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Outlined.CloudSync, contentDescription = null, modifier = Modifier.size(17.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("立即双向同步")
                        }
                        OutlinedButton(onClick = { showChangePwdDialog = true }, shape = RoundedCornerShape(8.dp)) {
                            Text("改密码")
                        }
                        OutlinedButton(onClick = onLogout, shape = RoundedCornerShape(8.dp)) {
                            Text("退出")
                        }
                    }
                } else {
                    Button(
                        onClick = { showAuthDialog = true },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("登录 / 注册")
                    }
                }
            }
        }

        // 3. PDF & Encrypted Local Backup
        item {
            SettingsCard(title = "PDF 错题卷与加密备份") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onExportPdf,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("导出 PDF 卷", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { showBackupDialog = "export" },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.EnhancedEncryption, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("AES-256 备份", style = MaterialTheme.typography.labelMedium)
                    }
                }
                OutlinedButton(
                    onClick = { showBackupDialog = "restore" },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("从加密备份 (.yccbak) 还原")
                }
            }
        }

        // 4. OTA Auto-Update Channel
        item {
            SettingsCard(title = "应用内自动更新（OTA）") {
                OutlinedTextField(
                    value = otaUrl,
                    onValueChange = { otaUrl = it },
                    label = { Text("OTA 清单地址 (version.json)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = cloudUrl,
                    onValueChange = { cloudUrl = it },
                    label = { Text("云端后端地址") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { onSaveUrls(cloudUrl, otaUrl) },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("保存地址")
                    }
                    Button(
                        onClick = { onCheckOtaUpdate(cloudUrl, otaUrl) },
                        enabled = !isCheckingOta,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.jadeMastery),
                        modifier = Modifier.weight(1f),
                    ) {
                        if (isCheckingOta) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("检查中…")
                        } else {
                            Icon(Icons.Outlined.SystemUpdate, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("检查更新")
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAuthDialog) {
        CloudAuthDialog(
            onDismiss = { showAuthDialog = false },
            onLogin = { acc, pwd -> onLogin(acc, pwd); showAuthDialog = false },
            onRegister = { u, e, p, ex -> onRegister(u, e, p, ex); showAuthDialog = false },
        )
    }

    if (showChangePwdDialog) {
        var oldPwd by remember { mutableStateOf("") }
        var newPwd by remember { mutableStateOf("") }
        var newUser by remember { mutableStateOf(settings.username) }
        var nick by remember { mutableStateOf(settings.displayName) }
        AlertDialog(
            onDismissRequest = { showChangePwdDialog = false },
            title = { Text("修改登录账号、昵称与密码") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newUser,
                        onValueChange = { newUser = it },
                        label = { Text("登录账号（用户名）") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = nick,
                        onValueChange = { nick = it },
                        label = { Text("显示昵称") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = oldPwd,
                        onValueChange = { oldPwd = it },
                        label = { Text("原密码（必填）") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = newPwd,
                        onValueChange = { newPwd = it },
                        label = { Text("新密码（留空则不修改密码）") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onChangePassword(oldPwd, newPwd, newUser, nick)
                        showChangePwdDialog = false
                    },
                    enabled = oldPwd.length >= 6 && (newPwd.isEmpty() || newPwd.length >= 6) && newUser.isNotBlank(),
                ) {
                    Text("确认修改")
                }
            },
            dismissButton = {
                TextButton(onClick = { showChangePwdDialog = false }) { Text("取消") }
            },
        )
    }

    showBackupDialog?.let { mode ->
        var passphrase by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBackupDialog = null },
            title = { Text(if (mode == "export") "设置加密备份口令" else "输入备份口令还原") },
            text = {
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("备份密码（至少 6 位）") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (mode == "export") onExportEncryptedBackup(passphrase)
                        else onRestoreEncryptedBackup(passphrase)
                        showBackupDialog = null
                    },
                    enabled = passphrase.length >= 6,
                ) {
                    Text(if (mode == "export") "加密导出" else "立即还原")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBackupDialog = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun LlmChannelEditor(
    channelLabel: String,
    accent: Color,
    baseUrl: String,
    onBaseUrlChange: (String) -> Unit,
    apiKey: String,
    onApiKeyChange: (String) -> Unit,
    selectedModel: String,
    onModelChange: (String) -> Unit,
    thinkingLevel: String,
    onThinkingChange: (String) -> Unit,
    availableModels: List<String>,
    isFetchingModels: Boolean,
    onFetchModels: () -> Unit,
) {
    val palette = LocalEditorialColors.current
    var dropdownExpanded by remember { mutableStateOf(false) }
    val thinkingOptions = listOf(
        "default" to "默认",
        "minimal" to "极低",
        "low" to "低",
        "medium" to "中",
        "high" to "高",
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(channelLabel, style = MaterialTheme.typography.titleSmall, color = accent)

        // Base URL — normal clear display
        OutlinedTextField(
            value = baseUrl,
            onValueChange = onBaseUrlChange,
            label = { Text("API Base URL") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        // API Key — pure black dots only (PasswordVisualTransformation), with quick clear to replace
        OutlinedTextField(
            value = apiKey,
            onValueChange = { newVal ->
                if (apiKey == SAVED_KEY_SENTINEL && newVal.startsWith(SAVED_KEY_SENTINEL)) {
                    onApiKeyChange(newVal.removePrefix(SAVED_KEY_SENTINEL))
                } else {
                    onApiKeyChange(newVal)
                }
            },
            label = { Text("API Key") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            trailingIcon = {
                if (apiKey.isNotEmpty()) {
                    IconButton(onClick = { onApiKeyChange("") }) {
                        Icon(Icons.Outlined.Close, contentDescription = "清空重填", modifier = Modifier.size(16.dp))
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )

        // Model picker row: active model (normal display) + dropdown + auto-fetch button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                OutlinedTextField(
                    value = selectedModel,
                    onValueChange = onModelChange,
                    label = {
                        Text(
                            if (availableModels.isNotEmpty()) "当前模型（已拉取 ${availableModels.size} 个）"
                            else "当前模型"
                        )
                    },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                if (availableModels.isEmpty()) onFetchModels()
                                else dropdownExpanded = true
                            },
                        ) {
                            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "选择模型")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                DropdownMenu(
                    expanded = dropdownExpanded && availableModels.isNotEmpty(),
                    onDismissRequest = { dropdownExpanded = false },
                    modifier = Modifier
                        .background(palette.paperElevated)
                        .heightIn(max = 300.dp),
                ) {
                    availableModels.forEach { m ->
                        DropdownMenuItem(
                            text = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(m, style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
                                    if (m == selectedModel) {
                                        Spacer(Modifier.width(10.dp))
                                        Icon(
                                            Icons.Outlined.Check,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            },
                            onClick = {
                                onModelChange(m)
                                dropdownExpanded = false
                            },
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onFetchModels,
                enabled = !isFetchingModels,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, palette.hairline),
                modifier = Modifier.height(54.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                if (isFetchingModels) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Outlined.Refresh, contentDescription = "拉取模型列表", modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("拉取模型", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // Per-channel Thinking Strength Selector (默认 / 极低 / 低 / 中 / 高)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "思考强度",
                style = MaterialTheme.typography.labelMedium,
                color = palette.inkSecondary,
            )
            Spacer(Modifier.width(4.dp))
            thinkingOptions.forEach { (value, label) ->
                val selected = thinkingLevel.equals(value, ignoreCase = true)
                Surface(
                    onClick = { onThinkingChange(value) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (selected) palette.inkPrimary else palette.paperRecessed,
                    border = BorderStroke(1.dp, if (selected) palette.inkPrimary else palette.hairline),
                    modifier = Modifier.weight(1f).height(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) palette.paperElevated else palette.inkSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMultiModelChannelEditor(
    accent: Color,
    baseUrl: String,
    onBaseUrlChange: (String) -> Unit,
    apiKey: String,
    onApiKeyChange: (String) -> Unit,
    enabledModels: List<AdminChatModelEntry>,
    onEnabledModelsChange: (List<AdminChatModelEntry>) -> Unit,
    availableModels: List<String>,
    isFetchingModels: Boolean,
    onFetchModels: () -> Unit,
) {
    val palette = LocalEditorialColors.current
    var dropdownExpanded by remember { mutableStateOf(false) }
    var customModelInput by remember { mutableStateOf("") }
    val thinkingOptions = listOf(
        "default" to "默认",
        "minimal" to "极低",
        "low" to "低",
        "medium" to "中",
        "high" to "高",
    )

    fun addModel(raw: String) {
        val m = raw.trim()
        if (m.isBlank()) return
        if (enabledModels.any { it.model == m }) return
        onEnabledModelsChange(enabledModels + AdminChatModelEntry(model = m, label = m, thinkingLevel = "default"))
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("通道三 · AI 问答专用通道（多模型 + 独立思考强度）", style = MaterialTheme.typography.titleSmall, color = accent)
        Text(
            "用户在问答页顶部可自由切换以下启用的模型，后端会自动映射你为每个模型设定的思考强度。",
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary,
        )

        OutlinedTextField(
            value = baseUrl,
            onValueChange = onBaseUrlChange,
            label = { Text("问答通道 API Base URL") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = apiKey,
            onValueChange = { newVal ->
                if (apiKey == SAVED_KEY_SENTINEL && newVal.startsWith(SAVED_KEY_SENTINEL)) {
                    onApiKeyChange(newVal.removePrefix(SAVED_KEY_SENTINEL))
                } else {
                    onApiKeyChange(newVal)
                }
            },
            label = { Text("问答通道 API Key") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            trailingIcon = {
                if (apiKey.isNotEmpty()) {
                    IconButton(onClick = { onApiKeyChange("") }) {
                        Icon(Icons.Outlined.Close, contentDescription = "清空重填", modifier = Modifier.size(16.dp))
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )

        // Add model from fetched dropdown or manual input
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                OutlinedTextField(
                    value = customModelInput,
                    onValueChange = { customModelInput = it },
                    label = {
                        Text(
                            if (availableModels.isNotEmpty()) "选择或输入模型加入列表（共 ${availableModels.size} 个）"
                            else "输入模型 ID 或拉取列表"
                        )
                    },
                    singleLine = true,
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (customModelInput.isNotBlank()) {
                                IconButton(onClick = {
                                    addModel(customModelInput)
                                    customModelInput = ""
                                }) {
                                    Icon(Icons.Outlined.Add, contentDescription = "添加到列表", tint = accent)
                                }
                            }
                            IconButton(onClick = {
                                if (availableModels.isEmpty()) onFetchModels()
                                else dropdownExpanded = true
                            }) {
                                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "展开模型列表")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                DropdownMenu(
                    expanded = dropdownExpanded && availableModels.isNotEmpty(),
                    onDismissRequest = { dropdownExpanded = false },
                    modifier = Modifier
                        .background(palette.paperElevated)
                        .heightIn(max = 320.dp),
                ) {
                    availableModels.forEach { m ->
                        val isAdded = enabledModels.any { it.model == m }
                        DropdownMenuItem(
                            text = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(m, style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
                                    if (isAdded) {
                                        Spacer(Modifier.width(10.dp))
                                        Icon(Icons.Outlined.Check, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                                    }
                                }
                            },
                            onClick = {
                                if (isAdded) {
                                    onEnabledModelsChange(enabledModels.filterNot { it.model == m })
                                } else {
                                    addModel(m)
                                }
                            },
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onFetchModels,
                enabled = !isFetchingModels,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, palette.hairline),
                modifier = Modifier.height(54.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                if (isFetchingModels) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Outlined.Refresh, contentDescription = "拉取模型列表", modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("拉取模型", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // Enabled multi-model roster with individual Thinking Level mapping
        if (enabledModels.isEmpty()) {
            Text(
                "尚未添加问答模型（留空时问答页将临时回退到通道二模型）。",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkMuted,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                enabledModels.forEachIndexed { idx, entry ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = palette.paperCanvas,
                        border = BorderStroke(1.dp, palette.hairline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${idx + 1}. ${entry.model}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.inkPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { onEnabledModelsChange(enabledModels.filterNot { it.model == entry.model }) },
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.Delete,
                                        contentDescription = "移除模型",
                                        tint = palette.sealVermilion,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = entry.description,
                                onValueChange = { descVal ->
                                    onEnabledModelsChange(
                                        enabledModels.map { item ->
                                            if (item.model == entry.model) item.copy(description = descVal) else item
                                        }
                                    )
                                },
                                label = { Text("能力介绍（括号展示，如：深度推理/极速答疑）") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = "思考",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary,
                                )
                                thinkingOptions.forEach { (value, label) ->
                                    val selected = entry.thinkingLevel.equals(value, ignoreCase = true)
                                    Surface(
                                        onClick = {
                                            onEnabledModelsChange(
                                                enabledModels.map { item ->
                                                    if (item.model == entry.model) item.copy(thinkingLevel = value) else item
                                                }
                                            )
                                        },
                                        shape = RoundedCornerShape(7.dp),
                                        color = if (selected) palette.inkPrimary else palette.paperRecessed,
                                        border = BorderStroke(1.dp, if (selected) palette.inkPrimary else palette.hairline),
                                        modifier = Modifier.weight(1f).height(30.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) palette.paperElevated else palette.inkSecondary,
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
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val palette = LocalEditorialColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.paperElevated,
        border = BorderStroke(1.dp, palette.hairline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
            HorizontalDivider(color = palette.hairline)
            content()
        }
    }
}

@Composable
private fun CloudAuthDialog(
    onDismiss: () -> Unit,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String, String, String) -> Unit,
) {
    var isRegister by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var targetExam by remember { mutableStateOf("考研数学二 + 408") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isRegister) "注册研错策云端账号" else "登录研错策云端账号") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text(if (isRegister) "用户名" else "用户名或邮箱") },
                    singleLine = true,
                )
                if (isRegister) {
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("邮箱") }, singleLine = true)
                    OutlinedTextField(value = targetExam, onValueChange = { targetExam = it }, label = { Text("报考目标") }, singleLine = true)
                }
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("密码（至少 6 位）") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                )
                TextButton(onClick = { isRegister = !isRegister }) {
                    Text(if (isRegister) "已有账号？切换登录" else "没有账号？免费注册")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isRegister) onRegister(username, email, password, targetExam)
                    else onLogin(username, password)
                },
                enabled = username.isNotBlank() && password.length >= 6,
            ) {
                Text(if (isRegister) "注册并同步" else "登录并同步")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
fun OtaUpdateDialog(
    checkResult: OtaCheckResult.UpdateAvailable,
    downloadState: OtaDownloadState?,
    onStartDownload: (OtaReleaseManifest) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalEditorialColors.current
    val manifest = checkResult.manifest

    AlertDialog(
        onDismissRequest = { if (!manifest.mandatory) onDismiss() },
        title = {
            Column {
                Text("发现新版本 v${manifest.versionName}", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Build ${manifest.versionCode} · ${manifest.releaseDate}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.prussianCobalt,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                manifest.changelog.forEach { line ->
                    Text("• $line", style = MaterialTheme.typography.bodySmall, color = palette.inkPrimary)
                }
                when (downloadState) {
                    is OtaDownloadState.Connecting -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.paperRecessed,
                            border = BorderStroke(1.dp, palette.hairline),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        "正在建立下载通道…",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.prussianCobalt,
                                    )
                                    Text(
                                        downloadState.mirrorHost,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkMuted,
                                    )
                                }
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(CircleShape),
                                    color = palette.prussianCobalt,
                                    trackColor = palette.hairline,
                                )
                            }
                        }
                    }
                    is OtaDownloadState.Downloading -> {
                        val pct = (downloadState.progress * 100).toInt().coerceIn(0, 100)
                        val dlMb = String.format(Locale.US, "%.1f", downloadState.downloadedBytes / (1024.0 * 1024.0))
                        val totalMb = if (downloadState.totalBytes > 0L) {
                            String.format(Locale.US, "%.1f", downloadState.totalBytes / (1024.0 * 1024.0))
                        } else {
                            "?"
                        }
                        val speedLabel = when {
                            downloadState.speedBytesPerSec >= 1024 * 1024 ->
                                String.format(Locale.US, "%.1f MB/s", downloadState.speedBytesPerSec / (1024.0 * 1024.0))
                            downloadState.speedBytesPerSec >= 1024 ->
                                "${downloadState.speedBytesPerSec / 1024} KB/s"
                            else -> "测速中…"
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.paperRecessed,
                            border = BorderStroke(1.dp, palette.prussianCobalt.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "正在下载更新包 · $pct%",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.prussianCobalt,
                                    )
                                    Text(
                                        speedLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.jadeMastery,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { downloadState.progress.coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(CircleShape),
                                    color = palette.prussianCobalt,
                                    trackColor = palette.hairline,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        "$dlMb MB / $totalMb MB",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkSecondary,
                                    )
                                    Text(
                                        downloadState.mirrorHost,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkMuted,
                                    )
                                }
                            }
                        }
                    }
                    is OtaDownloadState.VerifyingChecksum -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.paperRecessed,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    "下载完成，正在校验 SHA-256 完整性…",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.jadeMastery,
                                )
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(CircleShape),
                                    color = palette.jadeMastery,
                                    trackColor = palette.hairline,
                                )
                            }
                        }
                    }
                    is OtaDownloadState.ReadyToInstall -> {
                        Text("校验通过，已唤起系统安装器。", style = MaterialTheme.typography.labelSmall, color = palette.jadeMastery)
                    }
                    is OtaDownloadState.Error -> {
                        Text(downloadState.message, style = MaterialTheme.typography.bodySmall, color = palette.sealVermilion)
                    }
                    null -> Unit
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onStartDownload(manifest) },
                enabled = downloadState !is OtaDownloadState.Connecting &&
                    downloadState !is OtaDownloadState.Downloading &&
                    downloadState !is OtaDownloadState.VerifyingChecksum,
            ) {
                Text(
                    when (downloadState) {
                        is OtaDownloadState.Connecting -> "连接中…"
                        is OtaDownloadState.Downloading -> "下载中…"
                        is OtaDownloadState.ReadyToInstall -> "再次安装"
                        else -> "立即更新"
                    }
                )
            }
        },
        dismissButton = {
            if (!manifest.mandatory) {
                TextButton(onClick = onDismiss) { Text("稍后") }
            }
        },
    )
}
