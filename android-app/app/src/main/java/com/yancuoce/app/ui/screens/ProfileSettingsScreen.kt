package com.yancuoce.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.EnhancedEncryption
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.yancuoce.app.BuildConfig
import com.yancuoce.app.data.prefs.LlmProviderPreset
import com.yancuoce.app.data.prefs.UserSettings
import com.yancuoce.app.system.OtaCheckResult
import com.yancuoce.app.system.OtaDownloadState
import com.yancuoce.app.system.OtaReleaseManifest
import com.yancuoce.app.ui.theme.LocalEditorialColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProfileSettingsScreen(
    settings: UserSettings,
    mistakeCount: Int,
    nodeCount: Int,
    isSyncing: Boolean,
    onToggleTheme: () -> Unit,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String, String, String) -> Unit,
    onLogout: () -> Unit,
    onSyncNow: () -> Unit,
    onSaveLlm: (LlmProviderPreset, String, String, String, String) -> Unit,
    onSaveUrls: (String, String) -> Unit,
    onExportPdf: () -> Unit,
    onExportEncryptedBackup: (String) -> Unit,
    onRestoreEncryptedBackup: (String) -> Unit,
    onCheckOtaUpdate: () -> Unit,
) {
    val palette = LocalEditorialColors.current

    var cloudUrl by remember(settings.cloudBaseUrl) { mutableStateOf(settings.cloudBaseUrl) }
    var otaUrl by remember(settings.otaManifestUrl) { mutableStateOf(settings.otaManifestUrl) }

    var selectedPreset by remember(settings.llmPreset) { mutableStateOf(settings.llmPreset) }
    var llmApiKey by remember(settings.llmApiKey) { mutableStateOf(settings.llmApiKey) }
    var llmBaseUrl by remember(settings.llmBaseUrl) { mutableStateOf(settings.llmBaseUrl) }
    var llmModel by remember(settings.llmModel) { mutableStateOf(settings.llmModel) }
    var llmVisionModel by remember(settings.llmVisionModel) { mutableStateOf(settings.llmVisionModel) }

    var showAuthDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf<String?>(null) } // "export" | "restore"

    val lastSyncLabel = remember(settings.lastSyncEpochMs) {
        if (settings.lastSyncEpochMs <= 0L) "尚未同步"
        else SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(settings.lastSyncEpochMs))
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paperCanvas),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("云端账号与系统工坊", style = MaterialTheme.typography.headlineMedium, color = palette.inkPrimary)
                    Text("版本 v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})", style = MaterialTheme.typography.labelSmall, color = palette.inkSecondary)
                }
                OutlinedButton(onClick = onToggleTheme, shape = RoundedCornerShape(8.dp)) {
                    Icon(Icons.Outlined.DarkMode, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (palette.isDark) "切换浅色纸感" else "切换深曜石暗黑", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        // 1. Cloud Account & Multi-Device Sync Card
        item {
            SettingsCard(title = "云端账号与多设备同步") {
                if (settings.isLoggedIn) {
                    Text(
                        text = "${settings.displayName} (@${settings.username}) · ${settings.targetExam}",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary,
                    )
                    Text(
                        text = "本地精研 $mistakeCount 题 / $nodeCount 个三级考点 · 上次同步：$lastSyncLabel",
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
                            Text("立即双向同步 & 拉取新真题")
                        }
                        OutlinedButton(onClick = onLogout, shape = RoundedCornerShape(8.dp)) {
                            Text("退出")
                        }
                    }
                } else {
                    Text(
                        text = "当前以本地优先模式运行（数据全部安全存储在手机本地）。登录云端账号即可开启多设备同步、云端真题库自动推送与托管大模型调度。",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary,
                    )
                    Button(
                        onClick = { showAuthDialog = true },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.prussianCobalt),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("登录 / 注册研错策云端账号")
                    }
                }
            }
        }

        // 2. Multimodal LLM Engine Selector
        item {
            SettingsCard(title = "云端多模态大模型接口配置") {
                Text(
                    "支持云端中转统一调度，或直连 DeepSeek / 通义千问 Qwen-VL / 智谱 GLM-4V / Gemini / 自定义 OpenAI 兼容接口。",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(LlmProviderPreset.entries) { preset ->
                        FilterChip(
                            selected = selectedPreset == preset,
                            onClick = {
                                selectedPreset = preset
                                if (preset.defaultBaseUrl.isNotBlank()) llmBaseUrl = preset.defaultBaseUrl
                                llmModel = preset.defaultModel
                                llmVisionModel = preset.defaultVisionModel
                            },
                            label = { Text(preset.displayName, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                if (selectedPreset != LlmProviderPreset.CLOUD_MANAGED) {
                    OutlinedTextField(
                        value = llmBaseUrl,
                        onValueChange = { llmBaseUrl = it },
                        label = { Text("Base URL (OpenAI 兼容)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = llmApiKey,
                        onValueChange = { llmApiKey = it },
                        label = { Text("API Key（仅加密存于本机）") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = llmModel,
                            onValueChange = { llmModel = it },
                            label = { Text("推理归类模型") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = llmVisionModel,
                            onValueChange = { llmVisionModel = it },
                            label = { Text("多模态识图模型") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Button(
                    onClick = { onSaveLlm(selectedPreset, llmApiKey, llmBaseUrl, llmModel, llmVisionModel) },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("保存大模型配置")
                }
            }
        }

        // 3. Print-Ready PDF & AES-256 Encrypted Local Backup
        item {
            SettingsCard(title = "隐私安全备份与 PDF 错题卷打印") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onExportPdf,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.sealVermilion),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("导出 PDF 错题卷", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { showBackupDialog = "export" },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.EnhancedEncryption, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("AES-256 备份", style = MaterialTheme.typography.labelMedium)
                    }
                }
                OutlinedButton(
                    onClick = { showBackupDialog = "restore" },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("从本地加密文件 (.yccbak) 解密还原")
                }
            }
        }

        // 4. In-App OTA Auto-Update Channel (GitHub Releases + Domestic Mirror Fallback)
        item {
            SettingsCard(title = "APK 应用内自动更新通道（OTA）") {
                Text(
                    "当你确认发布新版本后，手机端将通过 GitHub Releases（并内置国内加速镜像自动回退）拉取 version.json、校验 SHA-256 完整性并无缝原地覆盖安装，无需反复手工下载 APK。",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                )
                OutlinedTextField(
                    value = otaUrl,
                    onValueChange = { otaUrl = it },
                    label = { Text("OTA 清单地址 (GitHub Releases version.json)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = cloudUrl,
                    onValueChange = { cloudUrl = it },
                    label = { Text("云端同步后端地址 (FastAPI)") },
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
                        Text("保存通道地址")
                    }
                    Button(
                        onClick = {
                            onSaveUrls(cloudUrl, otaUrl)
                            onCheckOtaUpdate()
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.jadeMastery),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.SystemUpdate, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("检查最新版本")
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAuthDialog) {
        CloudAuthDialog(
            onDismiss = { showAuthDialog = false },
            onLogin = { acc, pwd ->
                onLogin(acc, pwd)
                showAuthDialog = false
            },
            onRegister = { user, email, pwd, exam ->
                onRegister(user, email, pwd, exam)
                showAuthDialog = false
            },
        )
    }

    showBackupDialog?.let { mode ->
        var passphrase by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBackupDialog = null },
            title = { Text(if (mode == "export") "设置 AES-256 加密备份口令" else "输入备份口令以解密还原") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("采用 PBKDF2-HMAC-SHA256 (120,000次迭代) + AES-256-GCM 认证加密。", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text("备份密码（至少 6 位）") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                    )
                }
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
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val palette = LocalEditorialColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.paperElevated,
        border = BorderStroke(1.dp, palette.hairline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary)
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

/**
 * Editorial OTA Update Dialog with mirror-aware download progress & SHA-256 verification status.
 */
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
                if (manifest.sha256.isNotBlank()) {
                    Text(
                        "SHA-256 校验摘要：${manifest.sha256.take(16)}…",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.jadeMastery,
                    )
                }
                when (downloadState) {
                    is OtaDownloadState.Downloading -> {
                        LinearProgressIndicator(
                            progress = { downloadState.progress },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            "正在从 ${downloadState.mirrorHost} 拉取更新包 (${(downloadState.progress * 100).toInt()}%)…",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.prussianCobalt,
                        )
                    }
                    is OtaDownloadState.VerifyingChecksum -> {
                        Text("正在校验 APK SHA-256 签名完整性…", style = MaterialTheme.typography.labelSmall, color = palette.jadeMastery)
                    }
                    is OtaDownloadState.ReadyToInstall -> {
                        Text("校验通过！已唤起系统安装器。", style = MaterialTheme.typography.labelSmall, color = palette.jadeMastery)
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
                enabled = downloadState !is OtaDownloadState.Downloading && downloadState !is OtaDownloadState.VerifyingChecksum,
                colors = ButtonDefaults.buttonColors(containerColor = palette.prussianCobalt),
            ) {
                Text(if (downloadState is OtaDownloadState.ReadyToInstall) "再次唤起安装" else "立即拉取更新")
            }
        },
        dismissButton = {
            if (!manifest.mandatory) {
                TextButton(onClick = onDismiss) { Text("稍后更新") }
            }
        },
    )
}
