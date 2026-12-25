package com.yancuoce.app.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yancuoce.app.data.prefs.UserSettings
import com.yancuoce.app.network.CloudAiPersona
import com.yancuoce.app.network.CloudApiClient
import com.yancuoce.app.network.CloudChatMessage
import com.yancuoce.app.network.CloudChatModelOption
import com.yancuoce.app.network.CloudChatSession
import com.yancuoce.app.ui.components.LatexMathView
import com.yancuoce.app.ui.theme.LocalEditorialColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

private val DEFAULT_TWO_MODES = listOf(
    CloudAiPersona(
        id = "mode-standard",
        name = "常规模式",
        description = "不附加任何预设提示词，直接请求所选云端模型，由模型原样自由作答。",
        systemPrompt = "",
        renderMode = "markdown",
        preferredChannel = "chat",
    ),
    CloudAiPersona(
        id = "mode-concise",
        name = "简介重点模式",
        description = "采用 answer-me-with-html 精简结构化提示词：结论先行、分块拆解、表格与步骤提炼核心重点、剔除废话，无需 HTML 沙箱直接输出高密度要点。",
        systemPrompt = "",
        renderMode = "markdown",
        preferredChannel = "chat",
    ),
)

private fun formatThinkingBadge(level: String): String = when (level.trim().lowercase()) {
    "minimal" -> "思考:极低"
    "low" -> "思考:低"
    "medium" -> "思考:中"
    "high" -> "思考:高"
    else -> "思考:默认"
}

private fun formatModelDisplayName(opt: CloudChatModelOption): String {
    val desc = opt.description.trim()
    return if (desc.isNotBlank()) "${opt.label}（$desc）" else opt.label
}

private fun encodeBitmapToBase64(bmp: Bitmap): String {
    val maxDim = 1600
    val scaled = if (bmp.width > maxDim || bmp.height > maxDim) {
        val ratio = maxDim.toFloat() / maxOf(bmp.width, bmp.height).toFloat()
        Bitmap.createScaledBitmap(bmp, (bmp.width * ratio).toInt().coerceAtLeast(1), (bmp.height * ratio).toInt().coerceAtLeast(1), true)
    } else {
        bmp
    }
    val bos = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, 85, bos)
    return Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiChatScreen(
    settings: UserSettings,
    api: CloudApiClient,
) {
    val palette = LocalEditorialColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var personas by remember { mutableStateOf(DEFAULT_TWO_MODES) }
    var activePersonaId by remember { mutableStateOf(DEFAULT_TWO_MODES.first().id) }
    var availableModels by remember { mutableStateOf<List<CloudChatModelOption>>(emptyList()) }
    var selectedModelOption by remember { mutableStateOf<CloudChatModelOption?>(null) }
    var modelDropdownExpanded by remember { mutableStateOf(false) }

    var webSearchServerReady by remember { mutableStateOf(false) }
    var enableWebSearch by remember { mutableStateOf(false) }

    var sessions by remember { mutableStateOf<List<CloudChatSession>>(emptyList()) }
    var activeSessionId by remember { mutableStateOf<String?>(null) }
    var skipNextHistoryFetchFor by remember { mutableStateOf<String?>(null) }
    var messages by remember { mutableStateOf<List<CloudChatMessage>>(emptyList()) }
    var inputText by remember { mutableStateOf("") }
    var attachedImageBase64 by remember { mutableStateOf<String?>(null) }
    var attachedImagePreview by remember { mutableStateOf<Bitmap?>(null) }
    var isSending by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var fullscreenHtml by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val (bmp, b64) = withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("无法读取所选图片")
                    val decoded = stream.use { BitmapFactory.decodeStream(it) }
                        ?: throw IllegalStateException("图片格式不支持")
                    decoded to encodeBitmapToBase64(decoded)
                }
                attachedImagePreview = bmp
                attachedImageBase64 = b64
                errorMsg = null
            } catch (e: Exception) {
                errorMsg = "加载图片失败：${e.message}"
            }
        }
    }

    LaunchedEffect(messages.size, isSending) {
        val totalItems = messages.size + if (isSending) 1 else 0
        if (totalItems > 0) {
            listState.animateScrollToItem((totalItems - 1).coerceAtLeast(0))
        }
    }

    LaunchedEffect(settings.authToken, settings.cloudBaseUrl) {
        if (!settings.isLoggedIn) return@LaunchedEffect
        runCatching { api.fetchChatPersonas(settings) }.onSuccess { list ->
            val filtered = list.take(2)
            if (filtered.isNotEmpty()) {
                personas = filtered
                if (filtered.none { it.id == activePersonaId }) {
                    activePersonaId = filtered.first().id
                }
            }
        }
        runCatching { api.fetchChatModels(settings) }.onSuccess { res ->
            availableModels = res.models
            webSearchServerReady = res.webSearchEnabled
            val cur = selectedModelOption
            if (cur == null || res.models.none { it.model == cur.model && it.sourceChannel == cur.sourceChannel }) {
                selectedModelOption = res.models.firstOrNull()
            } else {
                selectedModelOption = res.models.firstOrNull { it.model == cur.model && it.sourceChannel == cur.sourceChannel }
            }
        }
        runCatching { api.fetchChatSessions(settings) }.onSuccess { sessions = it }
    }

    LaunchedEffect(activeSessionId) {
        val sid = activeSessionId ?: run {
            if (!isSending) messages = emptyList()
            return@LaunchedEffect
        }
        if (skipNextHistoryFetchFor == sid) {
            skipNextHistoryFetchFor = null
            return@LaunchedEffect
        }
        runCatching { api.fetchChatMessages(settings, sid) }
            .onSuccess { fetched ->
                if (!isSending) {
                    messages = fetched
                }
            }
            .onFailure { errorMsg = it.message }
    }

    val currentPersona = personas.firstOrNull { it.id == activePersonaId } ?: personas.first()
    val currentOpt = selectedModelOption ?: availableModels.firstOrNull()

    fun sendPrompt(raw: String) {
        val text = raw.trim()
        val imgB64 = attachedImageBase64
        if ((text.isBlank() && imgB64.isNullOrBlank()) || isSending) return
        val tempId = "temp-${System.currentTimeMillis()}"
        val tempMsg = CloudChatMessage(
            id = tempId,
            sessionId = activeSessionId ?: "pending",
            role = "user",
            content = text,
            imageBase64 = imgB64,
        )
        // Show user's own bubble IMMEDIATELY (0ms) and keep it visible throughout AI thinking!
        messages = messages + tempMsg
        isSending = true
        errorMsg = null
        inputText = ""
        attachedImageBase64 = null
        attachedImagePreview = null

        scope.launch {
            try {
                var sid = activeSessionId
                if (sid == null) {
                    val created = api.createChatSession(
                        settings = settings,
                        title = text.take(24).ifBlank { "识图问答" },
                        personaId = currentPersona.id,
                    )
                    sid = created.id
                    skipNextHistoryFetchFor = sid
                    sessions = listOf(created) + sessions
                    activeSessionId = sid
                }
                val (updatedSession, pair) = api.sendChatMessage(
                    settings = settings,
                    sessionId = sid,
                    content = text,
                    imageBase64 = imgB64,
                    personaId = currentPersona.id,
                    modelName = currentOpt?.model,
                    sourceChannel = currentOpt?.sourceChannel,
                    enableWebSearch = enableWebSearch,
                )
                messages = messages.filterNot { it.id == tempId } + pair.first + pair.second
                sessions = listOf(updatedSession) + sessions.filterNot { it.id == updatedSession.id }
            } catch (e: Exception) {
                errorMsg = "发送失败：${e.message}"
            } finally {
                isSending = false
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paperCanvas),
    ) {
        val isTablet = maxWidth >= 720.dp

        Row(modifier = Modifier.fillMaxSize()) {
            // Desktop-Class Left History Sidebar on Tablets!
            if (isTablet) {
                Column(
                    modifier = Modifier
                        .width(268.dp)
                        .fillMaxHeight()
                        .background(palette.paperElevated)
                        .padding(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("AI 问答", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.inkPrimary)
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = palette.prussianCobaltSoft,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    activeSessionId = null
                                    messages = emptyList()
                                    errorMsg = null
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, tint = palette.prussianCobalt, modifier = Modifier.size(14.dp))
                                Text("新对话", style = MaterialTheme.typography.labelSmall, color = palette.prussianCobalt)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = palette.hairline)
                    Spacer(Modifier.height(8.dp))
                    Text("历史对话（全端互通）", style = MaterialTheme.typography.labelSmall, color = palette.inkMuted)
                    Spacer(Modifier.height(6.dp))
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(sessions, key = { it.id }) { s ->
                            val isCur = s.id == activeSessionId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (isCur) palette.paperRecessed else Color.Transparent)
                                    .clickable { activeSessionId = s.id }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = s.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkPrimary,
                                    fontWeight = if (isCur) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (isCur) {
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                runCatching { api.deleteChatSession(settings, s.id) }
                                                sessions = sessions.filterNot { it.id == s.id }
                                                activeSessionId = null
                                                messages = emptyList()
                                            }
                                        },
                                        modifier = Modifier.size(24.dp),
                                    ) {
                                        Icon(Icons.Outlined.Delete, contentDescription = "删除", tint = palette.sealVermilion, modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                VerticalDivider(color = palette.hairline)
            }

            // Main Chat Column
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                // Top Action Bar: History (phone) + Model Selector + New Chat
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!isTablet) {
                        IconButton(
                            onClick = { showHistorySheet = true },
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(Icons.Outlined.History, contentDescription = "历史对话", tint = palette.inkPrimary)
                        }
                    }

                    // Model Selector Pill (Channel 3 + optional Channel 1, showing thinking strength & capability)
                    Box(modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = palette.paperElevated,
                            border = BorderStroke(1.dp, palette.hairline),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    if (availableModels.isNotEmpty()) {
                                        modelDropdownExpanded = true
                                    }
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = currentOpt?.let { formatModelDisplayName(it) } ?: "默认模型",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (currentOpt != null) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = palette.prussianCobaltSoft,
                                    ) {
                                        Text(
                                            text = formatThinkingBadge(currentOpt.thinkingLevel),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = palette.prussianCobalt,
                                        )
                                    }
                                }
                                if (availableModels.size > 1) {
                                    Icon(
                                        Icons.Outlined.KeyboardArrowDown,
                                        contentDescription = "切换模型",
                                        tint = palette.inkSecondary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }

                        DropdownMenu(
                            expanded = modelDropdownExpanded && availableModels.isNotEmpty(),
                            onDismissRequest = { modelDropdownExpanded = false },
                            modifier = Modifier
                                .background(palette.paperElevated)
                                .heightIn(max = 340.dp),
                        ) {
                            availableModels.forEach { opt ->
                                val isCurrent = currentOpt != null && opt.model == currentOpt.model && opt.sourceChannel == currentOpt.sourceChannel
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f, fill = false),
                                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                            ) {
                                                Text(
                                                    text = formatModelDisplayName(opt),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = if (isCurrent) palette.prussianCobalt else palette.inkPrimary,
                                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                                )
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = palette.paperRecessed,
                                                    ) {
                                                        Text(
                                                            text = formatThinkingBadge(opt.thinkingLevel),
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = palette.inkSecondary,
                                                        )
                                                    }
                                                    if (opt.sourceChannel == "ocr") {
                                                        Surface(
                                                            shape = RoundedCornerShape(6.dp),
                                                            color = palette.jadeSoft,
                                                        ) {
                                                            Text(
                                                                text = "通道一",
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = palette.jadeMastery,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            if (isCurrent) {
                                                Spacer(Modifier.width(10.dp))
                                                Icon(
                                                    Icons.Outlined.Check,
                                                    contentDescription = null,
                                                    tint = palette.prussianCobalt,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    },
                                    onClick = {
                                        selectedModelOption = opt
                                        modelDropdownExpanded = false
                                    },
                                )
                            }
                        }
                    }

                    TextButton(
                        onClick = {
                            activeSessionId = null
                            messages = emptyList()
                            errorMsg = null
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("新对话", style = MaterialTheme.typography.labelMedium)
                    }
                }

                // Exactly TWO Mode Chips: 常规模式 / 简介重点模式
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    personas.forEach { mode ->
                        val selected = mode.id == currentPersona.id
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) palette.prussianCobaltSoft else palette.paperElevated,
                            border = BorderStroke(
                                1.dp,
                                if (selected) palette.prussianCobalt else palette.hairline,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    if (activePersonaId != mode.id) {
                                        activePersonaId = mode.id
                                        if (activeSessionId != null || messages.isNotEmpty()) {
                                            activeSessionId = null
                                            messages = emptyList()
                                            errorMsg = null
                                        }
                                    }
                                },
                        ) {
                            Text(
                                text = mode.name,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) palette.prussianCobalt else palette.inkSecondary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                // Chat Body: clean mode explanation ONLY before first question, disappears immediately once chatting
                if (messages.isEmpty() && !isSending) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = palette.paperElevated,
                            border = BorderStroke(1.dp, palette.hairline),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = currentPersona.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.inkPrimary,
                                )
                                Text(
                                    text = currentPersona.description.ifBlank {
                                        if (currentPersona.id == "mode-concise") {
                                            "结论先行、分块拆解、表格与步骤提炼核心重点，剔除冗余废话。"
                                        } else {
                                            "不附加任何预设提示词，直接请求所选模型自由回答。"
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 20.sp,
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            val isUser = msg.role == "user"
                            if (isUser) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp),
                                        color = palette.prussianCobalt,
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            if (!msg.imageBase64.isNullOrBlank()) {
                                                val decoded = remember(msg.imageBase64) {
                                                    runCatching {
                                                        val bytes = Base64.decode(msg.imageBase64, Base64.DEFAULT)
                                                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                                                    }.getOrNull()
                                                }
                                                if (decoded != null) {
                                                    Image(
                                                        bitmap = decoded,
                                                        contentDescription = "上传的图片",
                                                        contentScale = ContentScale.Fit,
                                                        modifier = Modifier
                                                            .heightIn(max = 200.dp)
                                                            .clip(RoundedCornerShape(10.dp)),
                                                    )
                                                }
                                            }
                                            if (msg.content.isNotBlank()) {
                                                Text(
                                                    text = msg.content,
                                                    color = Color.White,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    color = palette.paperElevated,
                                    border = BorderStroke(1.dp, palette.hairline),
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = msg.personaName.ifBlank { currentPersona.name },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = palette.prussianCobalt,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            if (msg.modelUsed.isNotBlank()) {
                                                Text(
                                                    text = "· ${msg.modelUsed}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.inkMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        if (msg.sandboxSummary.isNotBlank()) {
                                            Spacer(Modifier.height(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = palette.jadeMastery.copy(alpha = 0.12f),
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Text(
                                                    text = ">_ ${msg.sandboxSummary}",
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.jadeMastery,
                                                )
                                            }
                                        }
                                        if (msg.searchQueries.isNotEmpty()) {
                                            Spacer(Modifier.height(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = palette.prussianCobaltSoft,
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Text(
                                                    text = "已实时联网检索（${msg.sources.size} 篇网页）：${msg.searchQueries.joinToString(" / ")}",
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.prussianCobalt,
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        val cleanedProse = if (msg.htmlArtifact != null) {
                                            msg.content
                                                .replace(Regex("```html[\\s\\S]*?```", RegexOption.IGNORE_CASE), "")
                                                .replace(Regex("<!DOCTYPE\\s+html[\\s\\S]*?</html>", RegexOption.IGNORE_CASE), "")
                                                .trim()
                                        } else {
                                            msg.content
                                        }
                                        if (cleanedProse.isNotBlank()) {
                                            val chunks = remember(cleanedProse) { splitMarkdownIntoSafeChunks(cleanedProse) }
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                chunks.forEach { chunk ->
                                                    LatexMathView(content = chunk, fontSizePx = 14)
                                                }
                                            }
                                        }
                                        if (msg.sources.isNotEmpty()) {
                                            Spacer(Modifier.height(10.dp))
                                            Text(
                                                text = "联网参考来源",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.inkMuted,
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                msg.sources.forEachIndexed { idx, src ->
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = palette.paperCanvas,
                                                        border = BorderStroke(1.dp, palette.hairline),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .clickable {
                                                                runCatching {
                                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(src.url)))
                                                                }
                                                            },
                                                    ) {
                                                        Text(
                                                            text = "[${idx + 1}] ${src.title}",
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = palette.prussianCobalt,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        if (!msg.htmlArtifact.isNullOrBlank()) {
                                            Spacer(Modifier.height(10.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = "交互预览",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = palette.jadeMastery,
                                                )
                                                TextButton(onClick = { fullscreenHtml = msg.htmlArtifact }) {
                                                    Icon(Icons.Outlined.Fullscreen, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("全屏")
                                                }
                                            }
                                            SandboxedHtmlWebView(
                                                html = msg.htmlArtifact,
                                                autoHeight = true,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp)),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (isSending) {
                            item {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(8.dp),
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Text(
                                        text = if (enableWebSearch) "正在多路联网深搜并生成回答…" else "正在等待模型回答…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkSecondary,
                                    )
                                }
                            }
                        }
                    }
                }

                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg!!,
                        color = palette.sealVermilion,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }

                // Bottom Composer: Image Upload Preview + Image Picker + Tavily Web Search Toggle + Input
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val previewBmp = attachedImagePreview
                    if (previewBmp != null) {
                        Box(modifier = Modifier.padding(bottom = 2.dp)) {
                            Image(
                                bitmap = previewBmp.asImageBitmap(),
                                contentDescription = "待发送图片",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                            )
                            IconButton(
                                onClick = {
                                    attachedImagePreview = null
                                    attachedImageBase64 = null
                                },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(palette.sealVermilion),
                            ) {
                                Icon(Icons.Outlined.Close, contentDescription = "移除图片", tint = Color.White, modifier = Modifier.size(13.dp))
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // Image Upload Chip
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (attachedImageBase64 != null) palette.jadeSoft else palette.paperElevated,
                            border = BorderStroke(
                                1.dp,
                                if (attachedImageBase64 != null) palette.jadeMastery else palette.hairline,
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { imagePickerLauncher.launch("image/*") },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.AddPhotoAlternate,
                                    contentDescription = "添加图片",
                                    tint = if (attachedImageBase64 != null) palette.jadeMastery else palette.inkSecondary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = if (attachedImageBase64 != null) "已选图片" else "上传图片",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (attachedImageBase64 != null) palette.jadeMastery else palette.inkSecondary,
                                )
                            }
                        }

                        // Tavily Web Search Toggle
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (enableWebSearch) palette.prussianCobaltSoft else palette.paperElevated,
                            border = BorderStroke(
                                1.dp,
                                if (enableWebSearch) palette.prussianCobalt else palette.hairline,
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    if (!webSearchServerReady && !enableWebSearch) {
                                        errorMsg = "管理员尚未在设置页填入 Tavily API Key，配置后即可开启实时联网搜索。"
                                    } else {
                                        errorMsg = null
                                        enableWebSearch = !enableWebSearch
                                    }
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.Language,
                                    contentDescription = "联网搜索",
                                    tint = if (enableWebSearch) palette.prussianCobalt else palette.inkSecondary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = if (enableWebSearch) "联网搜索 · 已开启" else "联网搜索",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (enableWebSearch) palette.prussianCobalt else palette.inkSecondary,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text(if (enableWebSearch) "联网提问…" else "输入你的问题…", fontSize = 13.sp) },
                            maxLines = 3,
                            shape = RoundedCornerShape(22.dp),
                        )
                        IconButton(
                            onClick = { sendPrompt(inputText) },
                            enabled = !isSending && (inputText.isNotBlank() || attachedImageBase64 != null),
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(palette.prussianCobalt),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "发送", tint = Color.White)
                        }
                    }
                }
            }
        }
    }

    // Cloud Chat History Bottom Sheet (Phone)
    if (showHistorySheet) {
        ModalBottomSheet(onDismissRequest = { showHistorySheet = false }) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text("历史对话（手机与电脑互通）", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                if (sessions.isEmpty()) {
                    Text("暂无云端历史对话", color = palette.inkMuted, modifier = Modifier.padding(vertical = 20.dp))
                } else {
                    sessions.forEach { s ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    activeSessionId = s.id
                                    showHistorySheet = false
                                }
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = s.title,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            IconButton(onClick = {
                                scope.launch {
                                    runCatching { api.deleteChatSession(settings, s.id) }
                                    sessions = sessions.filterNot { it.id == s.id }
                                    if (activeSessionId == s.id) {
                                        activeSessionId = null
                                        messages = emptyList()
                                    }
                                }
                            }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "删除", tint = palette.sealVermilion, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (!fullscreenHtml.isNullOrBlank()) {
        Dialog(
            onDismissRequest = { fullscreenHtml = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0F141E))) {
                SandboxedHtmlWebView(html = fullscreenHtml!!, modifier = Modifier.fillMaxSize())
                IconButton(
                    onClick = { fullscreenHtml = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .clip(CircleShape)
                        .background(Color(0x99000000)),
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "关闭全屏", tint = Color.White)
                }
            }
        }
    }
}

/**
 * Split very long Markdown AI responses into section-bounded chunks so no single Android
 * WebView ever grows past GPU/software backing texture limits (guarantees zero blank cards).
 */
private fun splitMarkdownIntoSafeChunks(raw: String, softLimit: Int = 950): List<String> {
    if (raw.length <= softLimit) return listOf(raw)
    val lines = raw.split("\n")
    val chunks = mutableListOf<String>()
    val buf = StringBuilder()
    var inCodeFence = false
    var inDisplayMath = false
    var inTable = false

    fun flush() {
        val s = buf.toString().trim()
        if (s.isNotEmpty()) chunks.add(s)
        buf.clear()
    }

    for (line in lines) {
        val t = line.trim()
        if (t.startsWith("```")) inCodeFence = !inCodeFence
        if (t == "$$") inDisplayMath = !inDisplayMath
        val isTableLine = t.startsWith("|") && t.contains("|")
        val canSplitBefore = !inCodeFence && !inDisplayMath && !isTableLine && buf.length >= softLimit &&
            (t == "---" || t == "***" || t.startsWith("## ") || t.startsWith("### ") || (t.isEmpty() && !inTable))
        if (canSplitBefore) {
            flush()
        }
        inTable = isTableLine
        if (buf.isNotEmpty()) buf.append('\n')
        buf.append(line)
    }
    flush()
    return if (chunks.isEmpty()) listOf(raw) else chunks
}

private fun injectSandboxKaTeXAndAutoHeight(rawHtml: String): String {
    val headInject = """
        <link rel="stylesheet" href="https://katex.local/katex/katex.min.css" />
        <script src="https://katex.local/katex/katex.min.js"></script>
        <script src="https://katex.local/katex/auto-render.min.js"></script>
        <style>
          html, body { box-sizing: border-box; max-width: 100%; overflow-x: auto; }
          *, *::before, *::after { box-sizing: border-box; }
          .katex-mathml { display: none !important; }
          .katex-display { overflow-x: auto; overflow-y: hidden; padding: 3px 0; }
          table { border-collapse: collapse; width: 100%; }
          svg, img { max-width: 100%; height: auto; }
        </style>
    """.trimIndent()
    val bridgeScript = """
        <script>
          (function() {
            function reportH() {
              try {
                var h = Math.max(
                  document.body ? document.body.scrollHeight : 0,
                  document.documentElement ? document.documentElement.scrollHeight : 0
                );
                if (h > 40 && window.AndroidSandboxBridge) {
                  window.AndroidSandboxBridge.onHeight(Math.ceil(h));
                }
              } catch (e) {}
            }
            function renderAll() {
              try {
                if (typeof renderMathInElement === 'function') {
                  renderMathInElement(document.body, {
                    delimiters: [
                      { left: '$$', right: '$$', display: true },
                      { left: '$', right: '$', display: false },
                      { left: '\\(', right: '\\)', display: false },
                      { left: '\\[', right: '\\]', display: true }
                    ],
                    output: 'html',
                    throwOnError: false,
                    strict: false
                  });
                }
              } catch (e) {}
              reportH();
              setTimeout(reportH, 160);
              setTimeout(reportH, 500);
            }
            window.addEventListener('load', renderAll);
            if (document.readyState === 'complete') renderAll();
            if (typeof ResizeObserver !== 'undefined') {
              try { new ResizeObserver(reportH).observe(document.documentElement); } catch (e) {}
            }
          })();
        </script>
    """.trimIndent()
    var doc = rawHtml
    doc = when {
        Regex("<head[\\s>]", RegexOption.IGNORE_CASE).containsMatchIn(doc) ->
            doc.replaceFirst(Regex("<head([\\s>])", RegexOption.IGNORE_CASE), "<head$1$headInject")
        Regex("<html[\\s>]", RegexOption.IGNORE_CASE).containsMatchIn(doc) ->
            doc.replaceFirst(Regex("<html([^>]*)>", RegexOption.IGNORE_CASE), "<html$1><head>$headInject</head>")
        else ->
            "<!DOCTYPE html><html lang='zh-CN'><head><meta charset='utf-8'/><meta name='viewport' content='width=device-width,initial-scale=1'/>$headInject</head><body>$doc</body></html>"
    }
    doc = if (Regex("</body>", RegexOption.IGNORE_CASE).containsMatchIn(doc)) {
        doc.replaceFirst(Regex("</body>", RegexOption.IGNORE_CASE), "$bridgeScript</body>")
    } else {
        "$doc$bridgeScript"
    }
    return doc
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SandboxedHtmlWebView(
    html: String,
    modifier: Modifier = Modifier,
    autoHeight: Boolean = false,
) {
    val enhanced = remember(html) { injectSandboxKaTeXAndAutoHeight(html) }
    var measuredDp by remember(enhanced) { mutableStateOf(320) }
    val mainHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    val bridge = remember(enhanced) {
        object {
            @android.webkit.JavascriptInterface
            fun onHeight(px: Int) {
                if (px <= 40) return
                val clamped = px.coerceIn(180, 1400)
                mainHandler.post {
                    if (kotlin.math.abs(measuredDp - clamped) >= 4) {
                        measuredDp = clamped
                    }
                }
            }
        }
    }

    AndroidView(
        modifier = if (autoHeight) modifier.height(measuredDp.dp) else modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) {
                    setLayerType(android.view.View.LAYER_TYPE_SOFTWARE, null)
                }
                webViewClient = object : android.webkit.WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: android.webkit.WebResourceRequest?,
                    ): android.webkit.WebResourceResponse? {
                        val url = request?.url ?: return null
                        if (url.host == "katex.local") {
                            val assetPath = url.path?.trimStart('/') ?: return null
                            return runCatching {
                                val mime = when {
                                    assetPath.endsWith(".js") -> "application/javascript"
                                    assetPath.endsWith(".css") -> "text/css"
                                    assetPath.endsWith(".woff2") -> "font/woff2"
                                    assetPath.endsWith(".woff") -> "font/woff"
                                    assetPath.endsWith(".ttf") -> "font/ttf"
                                    else -> "application/octet-stream"
                                }
                                android.webkit.WebResourceResponse(mime, "UTF-8", ctx.assets.open(assetPath))
                            }.getOrNull()
                        }
                        return super.shouldInterceptRequest(view, request)
                    }
                }
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.cacheMode = WebSettings.LOAD_NO_CACHE
            }
        },
        update = { wv ->
            wv.removeJavascriptInterface("AndroidSandboxBridge")
            wv.addJavascriptInterface(bridge, "AndroidSandboxBridge")
            if (wv.tag != enhanced) {
                wv.tag = enhanced
                wv.loadDataWithBaseURL("https://katex.local/katex/", enhanced, "text/html", "UTF-8", null)
            }
        },
        onRelease = { wv ->
            runCatching {
                wv.removeJavascriptInterface("AndroidSandboxBridge")
                wv.stopLoading()
                wv.destroy()
            }
        },
    )
}
