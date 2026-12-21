package com.yancuoce.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import java.io.File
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.automirrored.outlined.MergeType
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.unit.dp
import com.yancuoce.app.data.local.MistakeEntity
import com.yancuoce.app.data.local.TaxonomyNodeEntity
import com.yancuoce.app.ui.components.LatexMathView
import com.yancuoce.app.ui.theme.LocalEditorialColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TaxonomyAtlasScreen(
    nodes: List<TaxonomyNodeEntity>,
    mistakes: List<MistakeEntity>,
    onOpenMistake: (String) -> Unit,
    onOpenComparePattern: (String) -> Unit,
    onRenameNode: (String, String, String, String, String) -> Unit,
    onMergeNodes: (String, String) -> Unit,
) {
    val palette = LocalEditorialColors.current
    var editingNode by remember { mutableStateOf<TaxonomyNodeEntity?>(null) }
    var mergingSourceNode by remember { mutableStateOf<TaxonomyNodeEntity?>(null) }
    var expandedNodeId by remember { mutableStateOf<String?>(null) }

    val groupedByChapter = remember(nodes) {
        nodes.groupBy { it.chapter }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paperCanvas),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                "章节 › 核心考点 › 具体题型与易错陷阱（支持微调与合并）",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary,
            )
        }

        if (nodes.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.paperElevated,
                    border = BorderStroke(1.dp, palette.hairline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("考点图谱正在等待你的第一道好错题", style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary)
                        Text(
                            "当你点击「错题收藏」时，云端模型会自动校准粒度并在此沉淀你的个人弱点地图。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary,
                        )
                    }
                }
            }
        } else {
            groupedByChapter.forEach { (chapter, chapterNodes) ->
                item(key = "header_$chapter") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(chapter, style = MaterialTheme.typography.titleLarge, color = palette.prussianCobalt)
                        Text(
                            "${chapterNodes.size} 个精准题型",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted,
                        )
                    }
                }

                items(chapterNodes, key = { it.id }) { node ->
                    val nodeMistakes = remember(mistakes, node.id) {
                        mistakes.filter { it.taxonomyNodeId == node.id }
                    }
                    val isRecurring = nodeMistakes.size >= 2 || node.mistakeCount >= 2
                    val isExpanded = expandedNodeId == node.id

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.paperElevated,
                        border = BorderStroke(
                            1.dp,
                            if (isRecurring) palette.sealVermilion.copy(alpha = 0.45f) else palette.hairline,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                expandedNodeId = if (isExpanded) null else node.id
                            },
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = node.coreTopic,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.inkSecondary,
                                    modifier = Modifier.weight(1f),
                                )
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = if (isRecurring) palette.sealVermilion else palette.prussianCobaltSoft,
                                ) {
                                    Text(
                                        text = if (isRecurring) "高频再错 ${nodeMistakes.size} 题" else "${nodeMistakes.size} 题",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isRecurring) Color.White else palette.prussianCobalt,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = node.specificPattern,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.inkPrimary,
                            )
                            if (node.trapSummary.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "通用陷阱：${node.trapSummary}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary,
                                )
                            }

                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (nodeMistakes.size >= 2) {
                                    Button(
                                        onClick = { onOpenComparePattern(node.id) },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = palette.sealVermilion),
                                    ) {
                                        Icon(Icons.AutoMirrored.Outlined.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("并排对比复盘", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { editingNode = node },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("微调", style = MaterialTheme.typography.labelSmall)
                                }
                                if (nodes.size >= 2) {
                                    OutlinedButton(
                                        onClick = { mergingSourceNode = node },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    ) {
                                        Icon(Icons.AutoMirrored.Outlined.MergeType, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("合并", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }

                            if (isExpanded && nodeMistakes.isNotEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                HorizontalDivider(color = palette.hairline)
                                Spacer(Modifier.height(10.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    nodeMistakes.forEachIndexed { idx, m ->
                                        Surface(
                                            onClick = { onOpenMistake(m.id) },
                                            shape = RoundedCornerShape(8.dp),
                                            color = palette.paperRecessed,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Text(
                                                    text = "错题 #${idx + 1} · 掌握度 ${(m.masteryLevel * 100).toInt()}%",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.prussianCobalt,
                                                )
                                                Spacer(Modifier.height(4.dp))
                                                LatexMathView(content = m.stemLatex, fontSizePx = 13, maxHeightPx = 110)
                                                if (!m.imagePath.isNullOrBlank()) {
                                                    val imgFile = remember(m.imagePath) { File(m.imagePath) }
                                                    if (imgFile.exists()) {
                                                        Spacer(Modifier.height(8.dp))
                                                        Surface(
                                                            shape = RoundedCornerShape(8.dp),
                                                            color = Color.White,
                                                            border = BorderStroke(1.dp, palette.hairline),
                                                            modifier = Modifier.fillMaxWidth(),
                                                        ) {
                                                            AsyncImage(
                                                                model = imgFile,
                                                                contentDescription = "原题配图",
                                                                contentScale = ContentScale.Fit,
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .height(160.dp)
                                                                    .padding(6.dp),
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
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    editingNode?.let { node ->
        RenameTaxonomyDialog(
            node = node,
            onDismiss = { editingNode = null },
            onSave = { c, t, p, trap ->
                onRenameNode(node.id, c, t, p, trap)
                editingNode = null
            },
        )
    }

    mergingSourceNode?.let { src ->
        val candidates = nodes.filter { it.id != src.id }
        MergeTaxonomyDialog(
            source = src,
            candidates = candidates,
            onDismiss = { mergingSourceNode = null },
            onMerge = { targetId ->
                onMergeNodes(src.id, targetId)
                mergingSourceNode = null
            },
        )
    }
}

/**
 * Side-by-Side Recurrence Comparison View ("同类错题并排复盘视图").
 * Displays two recurring mistakes under the same calibrated Level-3 pattern in parallel columns
 * so the student immediately spots the invariant mathematical/CS trigger & personal blind spot.
 */
@Composable
fun ComparePatternScreen(
    node: TaxonomyNodeEntity?,
    patternMistakes: List<MistakeEntity>,
    onBack: () -> Unit,
    onOpenMistake: (String) -> Unit,
) {
    val palette = LocalEditorialColors.current
    val dateFmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.CHINA) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paperCanvas),
    ) {
        Surface(
            color = palette.paperElevated,
            border = BorderStroke(1.dp, palette.hairline),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回", tint = palette.inkPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("同类错题并排对比复盘", style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary)
                    Text(
                        text = node?.specificPattern ?: "同考点对比",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.sealVermilion,
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (node != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.sealVermilionSoft,
                    border = BorderStroke(1.dp, palette.sealVermilion.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = palette.sealVermilion,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "共同陷阱铁律 · 累计失手 ${patternMistakes.size} 次",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.sealVermilion,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = node.trapSummary.ifBlank { "这两道题虽外衣不同，但均触发同一核心解法与边界陷阱。" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkPrimary,
                            )
                        }
                    }
                }
            }

            if (patternMistakes.size >= 2) {
                val left = patternMistakes[0]
                val right = patternMistakes[1]

                // True Side-by-Side Dual-Column Parallel Sheet
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ParallelCompareColumn(
                        badge = "最近失手 · ${dateFmt.format(Date(left.createdAtEpochMs))}",
                        accent = palette.sealVermilion,
                        mistake = left,
                        onOpen = { onOpenMistake(left.id) },
                        modifier = Modifier.weight(1f),
                    )
                    ParallelCompareColumn(
                        badge = "历史同类 · ${dateFmt.format(Date(right.createdAtEpochMs))}",
                        accent = palette.prussianCobalt,
                        mistake = right,
                        onOpen = { onOpenMistake(right.id) },
                        modifier = Modifier.weight(1f),
                    )
                }

                // Additional mistakes in the same cluster if > 2
                if (patternMistakes.size > 2) {
                    Text(
                        text = "同考点更多历史记录（${patternMistakes.size - 2} 题）",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary,
                    )
                    patternMistakes.drop(2).forEach { extra ->
                        MistakeEditorialCard(mistake = extra, onClick = { onOpenMistake(extra.id) })
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.paperElevated,
                    border = BorderStroke(1.dp, palette.hairline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(Modifier.padding(20.dp)) {
                        Text("当前该考点仅有 ${patternMistakes.size} 道错题，收录 2 道以上即可启用双列并排对比。", color = palette.inkSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ParallelCompareColumn(
    badge: String,
    accent: Color,
    mistake: MistakeEntity,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalEditorialColors.current
    Surface(
        onClick = onOpen,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = palette.paperElevated,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(shape = RoundedCornerShape(4.dp), color = accent.copy(alpha = 0.14f)) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                )
            }
            LatexMathView(content = mistake.stemLatex, fontSizePx = 13)
            if (!mistake.imagePath.isNullOrBlank()) {
                val imgFile = remember(mistake.imagePath) { File(mistake.imagePath) }
                if (imgFile.exists()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, palette.hairline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        AsyncImage(
                            model = imgFile,
                            contentDescription = "原题配图",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .padding(4.dp),
                        )
                    }
                }
            }
            HorizontalDivider(color = palette.hairline)
            Text("当时错因", style = MaterialTheme.typography.labelSmall, color = palette.inkMuted)
            Text(
                text = mistake.userWrongNote.ifBlank { "（未填写个人错因）" },
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkPrimary,
            )
            HorizontalDivider(color = palette.hairline)
            Text(
                text = "点击进入精研 →",
                style = MaterialTheme.typography.labelSmall,
                color = accent,
            )
        }
    }
}

@Composable
private fun RenameTaxonomyDialog(
    node: TaxonomyNodeEntity,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit,
) {
    var chapter by remember { mutableStateOf(node.chapter) }
    var topic by remember { mutableStateOf(node.coreTopic) }
    var pattern by remember { mutableStateOf(node.specificPattern) }
    var trap by remember { mutableStateOf(node.trapSummary) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("微调三级考点名称") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = chapter, onValueChange = { chapter = it }, label = { Text("一级章节") }, singleLine = true)
                OutlinedTextField(value = topic, onValueChange = { topic = it }, label = { Text("二级核心考点") }, singleLine = true)
                OutlinedTextField(value = pattern, onValueChange = { pattern = it }, label = { Text("三级精准题型与陷阱") })
                OutlinedTextField(value = trap, onValueChange = { trap = it }, label = { Text("易错陷阱铁律") }, minLines = 2)
            }
        },
        confirmButton = {
            Button(onClick = { onSave(chapter, topic, pattern, trap) }) { Text("保存修改") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
private fun MergeTaxonomyDialog(
    source: TaxonomyNodeEntity,
    candidates: List<TaxonomyNodeEntity>,
    onDismiss: () -> Unit,
    onMerge: (String) -> Unit,
) {
    var selectedTargetId by remember { mutableStateOf(candidates.firstOrNull()?.id ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("合并同类考点") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    "将「${source.specificPattern}」下的全部错题合并到以下哪个目标考点？",
                    style = MaterialTheme.typography.bodySmall,
                )
                candidates.forEach { cand ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedTargetId = cand.id }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = selectedTargetId == cand.id, onClick = { selectedTargetId = cand.id })
                        Spacer(Modifier.width(6.dp))
                        Column {
                            Text(cand.specificPattern, style = MaterialTheme.typography.titleSmall)
                            Text("${cand.chapter} · ${cand.coreTopic}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (selectedTargetId.isNotBlank()) onMerge(selectedTargetId) },
                enabled = selectedTargetId.isNotBlank(),
            ) {
                Text("确认合并")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}
