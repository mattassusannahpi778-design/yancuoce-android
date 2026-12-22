package com.yancuoce.app.ui.screens

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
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
import com.yancuoce.app.network.CloudChatSession
import com.yancuoce.app.ui.components.LatexMathView
import com.yancuoce.app.ui.theme.LocalEditorialColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiChatScreen(
    settings: UserSettings,
    api: CloudApiClient,
) {
    val palette = LocalEditorialColors.current
    val scope = rememberCoroutineScope()

    var personas by remember { mutableStateOf<List<CloudAiPersona>>(emptyList()) }
    var activePersonaId by remember { mutableStateOf<String?>(null) }
    var sessions by remember { mutableStateOf<List<CloudChatSession>>(emptyList()) }
    var activeSessionId by remember { mutableStateOf<String?>(null) }
    var messages by remember { mutableStateOf<List<CloudChatMessage>>(emptyList()) }
    var inputText by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var fullscreenHtml by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, isSending) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem((messages.size - 1).coerceAtLeast(0))
        }
    }

    LaunchedEffect(settings.authToken, settings.cloudBaseUrl) {
        if (!settings.isLoggedIn) return@LaunchedEffect
        runCatching { api.fetchChatPersonas(settings) }.onSuccess { list ->
            personas = list
            if (activePersonaId == null) activePersonaId = list.firstOrNull()?.id
        }
        runCatching { api.fetchChatSessions(settings) }.onSuccess { sessions = it }
    }

    LaunchedEffect(activeSessionId) {
        val sid = activeSessionId ?: run {
            messages = emptyList()
            return@LaunchedEffect
        }
        runCatching { api.fetchChatMessages(settings, sid) }
            .onSuccess { messages = it }
            .onFailure { errorMsg = it.message }
    }

    val currentPersona = personas.firstOrNull { it.id == activePersonaId } ?: personas.firstOrNull()

    fun sendPrompt(raw: String) {
        val text = raw.trim()
        if (text.isBlank() || isSending) return
        scope.launch {
            isSending = true
            errorMsg = null
            inputText = ""
            try {
                var sid = activeSessionId
                if (sid == null) {
                    val created = api.createChatSession(
                        settings = settings,
                        title = text.take(24),
                        personaId = currentPersona?.id,
                    )
                    sid = created.id
                    sessions = listOf(created) + sessions
                    activeSessionId = sid
                }
                val tempMsg = CloudChatMessage(
                    id = "temp-${System.currentTimeMillis()}",
                    sessionId = sid,
                    role = "user",
                    content = text,
                )
                messages = messages + tempMsg
                val (updatedSession, pair) = api.sendChatMessage(
                    settings = settings,
                    sessionId = sid,
                    content = text,
                    personaId = currentPersona?.id,
                )
                messages = messages.filterNot { it.id == tempMsg.id } + pair.first + pair.second
                sessions = listOf(updatedSession) + sessions.filterNot { it.id == updatedSession.id }
            } catch (e: Exception) {
                errorMsg = "发送失败：${e.message}"
            } finally {
                isSending = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paperCanvas),
    ) {
        // Top Action Bar: History drawer + Active Persona + New Chat
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showHistorySheet = true }) {
                    Icon(Icons.Outlined.History, contentDescription = "历史对话", tint = palette.inkPrimary)
                }
                Text(
                    text = currentPersona?.name ?: "AI 问答助手",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(onClick = {
                activeSessionId = null
                messages = emptyList()
            }) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("新对话")
            }
        }

        // Persona Switcher Chips
        if (personas.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                personas.forEach { p ->
                    val selected = p.id == currentPersona?.id
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) palette.prussianCobaltSoft else palette.paperElevated,
                        border = BorderStroke(
                            1.dp,
                            if (selected) palette.prussianCobalt else palette.hairline,
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { activePersonaId = p.id },
                    ) {
                        Text(
                            text = if (p.renderMode == "interactive_html") "${p.name} · HTML" else p.name,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) palette.prussianCobalt else palette.inkSecondary,
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        // Chat Body
        if (messages.isEmpty() && !isSending) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(palette.prussianCobaltSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = palette.prussianCobalt)
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = currentPersona?.name ?: "研错策 AI",
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.inkPrimary,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = currentPersona?.description?.ifBlank { "多端同步历史问答，支持 LaTeX 推导与交互式 HTML 画布" }
                        ?: "多端同步历史问答，支持 LaTeX 推导与交互式 HTML 画布",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                )
                Spacer(Modifier.height(16.dp))
                currentPersona?.starterPrompts?.take(3)?.forEach { sp ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { sendPrompt(sp) },
                        shape = RoundedCornerShape(12.dp),
                        color = palette.paperElevated,
                        border = BorderStroke(1.dp, palette.hairline),
                    ) {
                        Text(
                            text = sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkPrimary,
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
                                Text(
                                    text = msg.content,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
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
                                Text(
                                    text = msg.personaName.ifBlank { "研错策 AI" },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.prussianCobalt,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(Modifier.height(6.dp))
                                val cleanedProse = if (msg.htmlArtifact != null) {
                                    msg.content.replace(Regex("```html[\\s\\S]*?```", RegexOption.IGNORE_CASE), "")
                                        .trim()
                                } else {
                                    msg.content
                                }
                                if (cleanedProse.isNotBlank()) {
                                    LatexMathView(content = cleanedProse, fontSizePx = 14)
                                }
                                if (!msg.htmlArtifact.isNullOrBlank()) {
                                    Spacer(Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "实时交互 HTML 画布",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.jadeMastery,
                                        )
                                        TextButton(onClick = { fullscreenHtml = msg.htmlArtifact }) {
                                            Icon(Icons.Outlined.Fullscreen, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("全屏交互")
                                        }
                                    }
                                    SandboxedHtmlWebView(
                                        html = msg.htmlArtifact,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(300.dp)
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
                            Text("AI 正在思考回答…", style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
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

        // Bottom Composer (WorkspaceHubScreen already reserves bottom dock clearance)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("提问或让 AI 画交互式 HTML…", fontSize = 13.sp) },
                maxLines = 3,
                shape = RoundedCornerShape(22.dp),
            )
            IconButton(
                onClick = { sendPrompt(inputText) },
                enabled = !isSending && inputText.isNotBlank(),
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(palette.prussianCobalt),
            ) {
                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "发送", tint = Color.White)
            }
        }
    }

    // Cloud Chat History Bottom Sheet
    if (showHistorySheet) {
        ModalBottomSheet(onDismissRequest = { showHistorySheet = false }) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text("全部历史对话（手机与电脑互通）", style = MaterialTheme.typography.titleMedium)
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

    // Fullscreen Interactive HTML Dialog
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

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SandboxedHtmlWebView(html: String, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.cacheMode = WebSettings.LOAD_NO_CACHE
            }
        },
        update = { wv ->
            if (wv.tag != html) {
                wv.tag = html
                wv.loadDataWithBaseURL("https://artifact.local/", html, "text/html", "UTF-8", null)
            }
        },
    )
}
