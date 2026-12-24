package com.yancuoce.app.ui.screens

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yancuoce.app.ui.components.LatexMathView
import com.yancuoce.app.ui.components.ScratchpadNotebookState
import com.yancuoce.app.ui.components.ScratchpadPanel
import com.yancuoce.app.ui.theme.LocalEditorialColors
import org.json.JSONArray
import org.json.JSONObject

data class FormulaCardItem(
    val id: String,
    val no: Int,
    val module: String,
    val tag: String,
    val title: String,
    val prompt: String,
    val answer: String,
)

data class FormulaDeckData(
    val id: String,
    val title: String,
    val subtitle: String,
    val items: List<FormulaCardItem>,
)

private fun loadOfflineFormulaDecks(context: Context): List<FormulaDeckData> {
    return runCatching {
        val raw = context.assets.open("formula_decks.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val arr = JSONArray(raw)
        List(arr.length()) { i ->
            val obj = arr.getJSONObject(i)
            val itemsArr = obj.getJSONArray("items")
            FormulaDeckData(
                id = obj.getString("id"),
                title = obj.getString("title"),
                subtitle = obj.optString("subtitle", ""),
                items = List(itemsArr.length()) { j ->
                    val it = itemsArr.getJSONObject(j)
                    FormulaCardItem(
                        id = it.getString("id"),
                        no = it.getInt("no"),
                        module = it.optString("module", ""),
                        tag = it.optString("tag", "通用"),
                        title = it.optString("title", ""),
                        prompt = it.optString("prompt", ""),
                        answer = it.optString("answer", ""),
                    )
                },
            )
        }
    }.getOrDefault(emptyList())
}

private const val PREF_NAME = "yancuoce_formula_mastery_v1"

private fun readMasteryMap(context: Context): Map<String, String> {
    val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    val raw = prefs.getString("map", "{}") ?: "{}"
    return runCatching {
        val obj = JSONObject(raw)
        buildMap {
            obj.keys().forEach { k -> put(k, obj.optString(k, "")) }
        }
    }.getOrDefault(emptyMap())
}

private fun saveMasteryMap(context: Context, map: Map<String, String>) {
    val obj = JSONObject()
    map.forEach { (k, v) -> obj.put(k, v) }
    context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString("map", obj.toString())
        .apply()
}

@Composable
fun FormulaMemoScreen() {
    val context = LocalContext.current
    val palette = LocalEditorialColors.current
    val decks = remember { loadOfflineFormulaDecks(context) }
    if (decks.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("公式库加载失败", color = palette.inkMuted)
        }
        return
    }

    var selectedDeckId by remember { mutableStateOf(decks.first().id) }
    var moduleFilter by remember { mutableStateOf("全部") }
    var statusFilter by remember { mutableStateOf("all") } // all | unmastered | mastered
    var searchText by remember { mutableStateOf("") }
    var shuffleMode by remember { mutableStateOf(false) }
    var shuffleSeed by remember { mutableIntStateOf(1) }
    var activeIndex by remember { mutableIntStateOf(0) }
    var showAnswer by remember { mutableStateOf(false) }
    var masteryMap by remember { mutableStateOf(readMasteryMap(context)) }
    var showScratchpad by remember { mutableStateOf(false) }
    var scratchpadFullscreen by remember { mutableStateOf(false) }
    var scratchpadRatio by remember { mutableFloatStateOf(0.45f) }
    val scratchpadState = remember { ScratchpadNotebookState() }

    val deck = decks.firstOrNull { it.id == selectedDeckId } ?: decks.first()
    val modules = remember(deck) { listOf("全部") + deck.items.map { it.module }.distinct() }

    val filteredCards = remember(deck, moduleFilter, statusFilter, searchText, masteryMap, shuffleMode, shuffleSeed) {
        val q = searchText.trim().lowercase()
        val base = deck.items.filter { item ->
            val matchMod = moduleFilter == "全部" || item.module == moduleFilter
            val st = masteryMap[item.id]
            val matchSt = when (statusFilter) {
                "mastered" -> st == "mastered"
                "unmastered" -> st != "mastered"
                else -> true
            }
            val matchQ = q.isEmpty() ||
                "${item.no} ${item.title} ${item.module} ${item.tag} ${item.prompt} ${item.answer}".lowercase().contains(q)
            matchMod && matchSt && matchQ
        }
        if (shuffleMode && base.size > 1) {
            base.shuffled(kotlin.random.Random(shuffleSeed))
        } else {
            base
        }
    }

    val safeIndex = if (filteredCards.isNotEmpty()) activeIndex.coerceIn(0, filteredCards.lastIndex) else 0
    val currentCard = filteredCards.getOrNull(safeIndex)

    LaunchedEffect(currentCard?.id) {
        showAnswer = false
    }

    val masteredCount = remember(deck, masteryMap) {
        deck.items.count { masteryMap[it.id] == "mastered" }
    }
    val progress = if (deck.items.isNotEmpty()) masteredCount.toFloat() / deck.items.size else 0f

    fun markCard(cardId: String, state: String) {
        val next = masteryMap.toMutableMap().apply { put(cardId, state) }
        masteryMap = next
        saveMasteryMap(context, next)
        if (safeIndex < filteredCards.lastIndex) {
            activeIndex = safeIndex + 1
        }
    }

    @Composable
    fun PracticeArea(modifier: Modifier = Modifier) {
        if (currentCard == null) {
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("当前筛选下暂无公式卡片", color = palette.inkMuted)
            }
            return
        }

        Column(
            modifier = modifier
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Card Header & Scratchpad toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(shape = RoundedCornerShape(8.dp), color = palette.prussianCobaltSoft) {
                        Text(
                            text = "第 ${currentCard.no} 题",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.prussianCobalt,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Surface(shape = RoundedCornerShape(8.dp), color = palette.paperRecessed) {
                        Text(
                            text = currentCard.tag,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                        )
                    }
                    Text(
                        text = "${safeIndex + 1}/${filteredCards.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (showScratchpad) palette.prussianCobalt else palette.prussianCobaltSoft,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { showScratchpad = !showScratchpad },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.Outlined.Draw,
                            contentDescription = "默写草稿纸",
                            tint = if (showScratchpad) Color.White else palette.prussianCobalt,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (showScratchpad) "收起默写板" else "手写默写",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (showScratchpad) Color.White else palette.prussianCobalt,
                        )
                    }
                }
            }

            // Prompt Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = palette.paperElevated,
                border = BorderStroke(1.dp, palette.hairline),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "【${currentCard.title}】",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary,
                    )
                    LatexMathView(content = currentCard.prompt, fontSizePx = 15)
                }
            }

            // Reveal Toggle
            Button(
                onClick = { showAnswer = !showAnswer },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (showAnswer) palette.paperRecessed else palette.prussianCobalt,
                    contentColor = if (showAnswer) palette.inkPrimary else Color.White,
                ),
            ) {
                Icon(
                    if (showAnswer) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(if (showAnswer) "隐藏标准公式" else "揭晓标准公式")
            }

            // Revealed Answer + Mastery Actions
            AnimatedVisibility(visible = showAnswer) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = palette.paperElevated,
                        border = BorderStroke(1.5.dp, palette.jadeMastery),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "标准公式答案",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.jadeMastery,
                                fontWeight = FontWeight.Bold,
                            )
                            LatexMathView(content = currentCard.answer, fontSizePx = 15)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = { markCard(currentCard.id, "fuzzy") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, palette.sealVermilion),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.sealVermilion),
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("还模糊")
                        }
                        Button(
                            onClick = { markCard(currentCard.id, "mastered") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.jadeMastery),
                        ) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("已背熟")
                        }
                    }
                }
            }

            // Prev / Next Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { activeIndex = (safeIndex - 1).coerceAtLeast(0) },
                    enabled = safeIndex > 0,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Icon(Icons.Outlined.ChevronLeft, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("上一条")
                }
                OutlinedButton(
                    onClick = { activeIndex = (safeIndex + 1).coerceAtMost(filteredCards.lastIndex) },
                    enabled = safeIndex < filteredCards.lastIndex,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("下一条")
                    Icon(Icons.Outlined.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }

            Spacer(Modifier.height(72.dp))
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paperCanvas),
    ) {
        val isTablet = maxWidth >= 680.dp
        val density = LocalDensity.current

        if (showScratchpad && scratchpadFullscreen) {
            ScratchpadPanel(
                notebook = scratchpadState,
                isFullscreen = true,
                onToggleFullscreen = { scratchpadFullscreen = false },
                onClose = {
                    scratchpadFullscreen = false
                    showScratchpad = false
                },
                modifier = Modifier.fillMaxSize(),
            )
            return@BoxWithConstraints
        }

        if (isTablet) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Tablet Left Column: Deck switcher + module + card list
                Column(
                    modifier = Modifier
                        .width(290.dp)
                        .fillMaxHeight()
                        .background(palette.paperElevated)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("公式默写库", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("$masteredCount/${deck.items.size}", style = MaterialTheme.typography.labelMedium, color = palette.jadeMastery)
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(99.dp)),
                        color = palette.jadeMastery,
                        trackColor = palette.paperRecessed,
                    )
                    decks.forEach { d ->
                        val active = d.id == deck.id
                        Surface(
                            onClick = {
                                selectedDeckId = d.id
                                moduleFilter = "全部"
                                activeIndex = 0
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) palette.prussianCobaltSoft else palette.paperCanvas,
                            border = BorderStroke(1.dp, if (active) palette.prussianCobalt else palette.hairline),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(10.dp)) {
                                Text(d.title, style = MaterialTheme.typography.labelLarge, color = if (active) palette.prussianCobalt else palette.inkPrimary)
                                Text(d.subtitle, style = MaterialTheme.typography.labelSmall, color = palette.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = searchText,
                        onValueChange = { searchText = it; activeIndex = 0 },
                        placeholder = { Text("搜索公式…", style = MaterialTheme.typography.bodySmall) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(modules) { mod ->
                            val sel = mod == moduleFilter
                            Surface(
                                onClick = { moduleFilter = mod; activeIndex = 0 },
                                shape = RoundedCornerShape(999.dp),
                                color = if (sel) palette.prussianCobalt else palette.paperRecessed,
                            ) {
                                Text(
                                    text = mod,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (sel) Color.White else palette.inkSecondary,
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = palette.hairline)
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        itemsIndexed(filteredCards, key = { _, it -> it.id }) { idx, item ->
                            val isCur = idx == safeIndex
                            val st = masteryMap[item.id]
                            Surface(
                                onClick = { activeIndex = idx },
                                shape = RoundedCornerShape(9.dp),
                                color = if (isCur) palette.prussianCobaltSoft else palette.paperCanvas,
                                border = BorderStroke(1.dp, if (isCur) palette.prussianCobalt else palette.hairline),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${item.no}. ${item.title}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isCur) palette.prussianCobalt else palette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (st == "mastered") {
                                        Icon(Icons.Outlined.CheckCircle, null, tint = palette.jadeMastery, modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                VerticalDivider(color = palette.hairline)

                // Right Area: Practice Card + optional draggable side-by-side Scratchpad
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    val totalW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                    if (!showScratchpad) {
                        PracticeArea(Modifier.fillMaxSize())
                    } else {
                        Row(Modifier.fillMaxSize()) {
                            PracticeArea(Modifier.weight((1f - scratchpadRatio).coerceIn(0.28f, 0.72f)).fillMaxHeight())
                            Box(
                                modifier = Modifier
                                    .width(14.dp)
                                    .fillMaxHeight()
                                    .background(palette.paperRecessed)
                                    .pointerInput(totalW) {
                                        detectDragGestures { change, drag ->
                                            change.consume()
                                            scratchpadRatio = (scratchpadRatio - drag.x / totalW).coerceIn(0.28f, 0.72f)
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(Modifier.width(4.dp).height(44.dp).clip(RoundedCornerShape(99.dp)).background(palette.inkMuted))
                            }
                            ScratchpadPanel(
                                notebook = scratchpadState,
                                isFullscreen = false,
                                onToggleFullscreen = { scratchpadFullscreen = true },
                                onClose = { showScratchpad = false },
                                modifier = Modifier.weight(scratchpadRatio.coerceIn(0.28f, 0.72f)).fillMaxHeight(),
                            )
                        }
                    }
                }
            }
        } else {
            // Compact Phone Layout
            Column(modifier = Modifier.fillMaxSize()) {
                // Compact Deck & Filter Header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.paperElevated)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        decks.forEach { d ->
                            val active = d.id == deck.id
                            Surface(
                                onClick = {
                                    selectedDeckId = d.id
                                    moduleFilter = "全部"
                                    activeIndex = 0
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) palette.prussianCobaltSoft else palette.paperCanvas,
                                border = BorderStroke(1.dp, if (active) palette.prussianCobalt else palette.hairline),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = if (d.id.contains("108")) "核心公式 108 题" else "一见一想 53 题",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) palette.prussianCobalt else palette.inkPrimary,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(99.dp)),
                            color = palette.jadeMastery,
                            trackColor = palette.paperRecessed,
                        )
                        Text(
                            text = "已背熟 $masteredCount/${deck.items.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.jadeMastery,
                        )
                        Surface(
                            onClick = {
                                if (shuffleMode) shuffleMode = false else { shuffleSeed++; shuffleMode = true }
                                activeIndex = 0
                            },
                            shape = RoundedCornerShape(999.dp),
                            color = if (shuffleMode) palette.prussianCobalt else palette.paperRecessed,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(Icons.Outlined.Shuffle, null, tint = if (shuffleMode) Color.White else palette.inkSecondary, modifier = Modifier.size(13.dp))
                                Text("抽背", style = MaterialTheme.typography.labelSmall, color = if (shuffleMode) Color.White else palette.inkSecondary)
                            }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(modules) { mod ->
                            val sel = mod == moduleFilter
                            Surface(
                                onClick = { moduleFilter = mod; activeIndex = 0 },
                                shape = RoundedCornerShape(999.dp),
                                color = if (sel) palette.prussianCobalt else palette.paperRecessed,
                            ) {
                                Text(
                                    text = mod,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (sel) Color.White else palette.inkSecondary,
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = palette.hairline)

                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val totalH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
                    if (!showScratchpad) {
                        PracticeArea(Modifier.fillMaxSize())
                    } else {
                        Column(Modifier.fillMaxSize()) {
                            PracticeArea(Modifier.weight((1f - scratchpadRatio).coerceIn(0.30f, 0.70f)).fillMaxWidth())
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(14.dp)
                                    .background(palette.paperRecessed)
                                    .pointerInput(totalH) {
                                        detectDragGestures { change, drag ->
                                            change.consume()
                                            scratchpadRatio = (scratchpadRatio - drag.y / totalH).coerceIn(0.28f, 0.72f)
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(Modifier.width(44.dp).height(4.dp).clip(RoundedCornerShape(99.dp)).background(palette.inkMuted))
                            }
                            ScratchpadPanel(
                                notebook = scratchpadState,
                                isFullscreen = false,
                                onToggleFullscreen = { scratchpadFullscreen = true },
                                onClose = { showScratchpad = false },
                                modifier = Modifier.weight(scratchpadRatio.coerceIn(0.28f, 0.72f)).fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}
