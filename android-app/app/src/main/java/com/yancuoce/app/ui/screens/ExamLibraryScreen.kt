package com.yancuoce.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.yancuoce.app.data.local.ExamPaperEntity
import com.yancuoce.app.data.local.ExamQuestionEntity
import com.yancuoce.app.data.local.MistakeEntity
import com.yancuoce.app.ui.components.LatexMathView
import com.yancuoce.app.ui.components.LatexOptionsView
import com.yancuoce.app.ui.components.SealStampCollectButton
import com.yancuoce.app.ui.theme.LocalEditorialColors
import kotlinx.serialization.json.Json

@Composable
fun ExamLibraryScreen(
    exams: List<ExamPaperEntity>,
    allQuestions: List<ExamQuestionEntity>,
    collectedMistakes: List<MistakeEntity>,
    cloudBaseUrl: String = "",
    isAdmin: Boolean,
    isCollecting: Boolean,
    onCollectQuestion: (ExamQuestionEntity, ExamPaperEntity, String) -> Unit,
    onImportMarkdown: (String, String, Int, String) -> Unit,
    onDeleteExam: (String) -> Unit = {},
) {
    val palette = LocalEditorialColors.current
    var selectedExam by remember { mutableStateOf<ExamPaperEntity?>(null) }
    var selectedPatternDeck by remember { mutableStateOf<Pair<String, List<ExamQuestionEntity>>?>(null) }
    var browseMode by remember { mutableIntStateOf(0) } // 0 = 按年份套卷, 1 = 按题型分类
    var subjectFilter by remember { mutableStateOf("全部") }
    var chapterFilter by remember { mutableStateOf("全部章节") }
    var showImportDialog by remember { mutableStateOf(false) }
    var pendingDeleteExam by remember { mutableStateOf<ExamPaperEntity?>(null) }

    val examsById = remember(exams) { exams.associateBy { it.id } }

    val activePatternDeck = selectedPatternDeck
    if (activePatternDeck != null) {
        val (deckTitle, deckQuestions) = activePatternDeck
        val virtualPaper = remember(deckTitle) {
            ExamPaperEntity(
                id = "pattern-deck",
                title = deckTitle,
                subject = "考研数学二",
                year = 2026,
                examType = "题型专题",
                description = "",
            )
        }
        ExamPracticeView(
            exam = virtualPaper,
            questions = deckQuestions,
            examsById = examsById,
            cloudBaseUrl = cloudBaseUrl,
            collectedQuestionIds = remember(collectedMistakes) {
                collectedMistakes.mapNotNull { it.sourceQuestionId }.toSet()
            },
            isCollecting = isCollecting,
            onBack = { selectedPatternDeck = null },
            onCollect = { q, note ->
                val realExam = examsById[q.examId] ?: virtualPaper
                onCollectQuestion(q, realExam, note)
            },
        )
        return
    }

    val activeExam = selectedExam
    if (activeExam != null) {
        val questions = remember(allQuestions, activeExam.id) {
            allQuestions.filter { it.examId == activeExam.id }.sortedBy { it.orderNum }
        }
        ExamPracticeView(
            exam = activeExam,
            questions = questions,
            examsById = examsById,
            cloudBaseUrl = cloudBaseUrl,
            collectedQuestionIds = remember(collectedMistakes) {
                collectedMistakes.mapNotNull { it.sourceQuestionId }.toSet()
            },
            isCollecting = isCollecting,
            onBack = { selectedExam = null },
            onCollect = { q, note -> onCollectQuestion(q, activeExam, note) },
        )
        return
    }

    val subjects = remember(exams) { listOf("全部") + exams.map { it.subject }.distinct() }
    val filteredExams = remember(exams, subjectFilter) {
        if (subjectFilter == "全部") exams else exams.filter { it.subject == subjectFilter }
    }
    val filteredExamIds = remember(filteredExams) { filteredExams.map { it.id }.toSet() }
    val classifiedQuestions = remember(allQuestions, filteredExamIds) {
        allQuestions.filter { it.examId in filteredExamIds && it.hintPattern.isNotBlank() }
    }
    val chapters = remember(classifiedQuestions) {
        listOf("全部章节") + classifiedQuestions.map { it.hintChapter.ifBlank { "未分章" } }.distinct()
    }
    val patternGroups = remember(classifiedQuestions, chapterFilter, examsById) {
        classifiedQuestions
            .filter { chapterFilter == "全部章节" || it.hintChapter.ifBlank { "未分章" } == chapterFilter }
            .groupBy { Triple(it.hintChapter.ifBlank { "未分章" }, it.hintCoreTopic, it.hintPattern) }
            .entries
            .map { (key, qs) ->
                val sortedQs = qs.sortedWith(
                    compareByDescending<ExamQuestionEntity> { examsById[it.examId]?.year ?: 0 }
                        .thenBy { it.orderNum }
                )
                key to sortedQs
            }
            .sortedByDescending { it.second.size }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paperCanvas),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "历年真题库",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkSecondary,
                )
                if (isAdmin) {
                    OutlinedButton(
                        onClick = { showImportDialog = true },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, palette.hairline),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, tint = palette.inkPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("导入真题", color = palette.inkPrimary, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        if (exams.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("按年份套卷 (${filteredExams.size}套)", "按题型分类 (${patternGroups.size}类)").forEachIndexed { idx, label ->
                        val selected = browseMode == idx
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { browseMode = idx },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) palette.inkPrimary else palette.paperElevated,
                            border = BorderStroke(1.dp, if (selected) palette.inkPrimary else palette.hairline),
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) palette.paperElevated else palette.inkSecondary,
                                )
                            }
                        }
                    }
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(subjects) { subj ->
                        FilterChip(
                            selected = subjectFilter == subj,
                            onClick = { subjectFilter = subj },
                            label = { Text(subj, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.inkPrimary,
                                selectedLabelColor = palette.paperElevated,
                                containerColor = palette.paperElevated,
                                labelColor = palette.inkSecondary,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = subjectFilter == subj,
                                borderColor = palette.hairline,
                                selectedBorderColor = palette.inkPrimary,
                            ),
                        )
                    }
                }
            }
            if (browseMode == 1 && chapters.size > 1) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(chapters) { ch ->
                            FilterChip(
                                selected = chapterFilter == ch,
                                onClick = { chapterFilter = ch },
                                label = { Text(ch, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.prussianCobalt,
                                    selectedLabelColor = Color.White,
                                    containerColor = palette.paperRecessed,
                                    labelColor = palette.inkSecondary,
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = chapterFilter == ch,
                                    borderColor = palette.hairline,
                                    selectedBorderColor = palette.prussianCobalt,
                                ),
                            )
                        }
                    }
                }
            }
        }

        if (filteredExams.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = palette.paperElevated,
                    border = BorderStroke(1.dp, palette.hairline),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 38.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                            contentDescription = null,
                            tint = palette.inkMuted,
                            modifier = Modifier.size(34.dp),
                        )
                        Text(
                            text = "暂无已上传的真题卷",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.inkPrimary,
                        )
                        Text(
                            text = if (isAdmin) {
                                "点击右上角「+ 导入真题」即可上传历年真题并同步至全体用户；平时也可直接切换到「录题」拍照收录错题。"
                            } else {
                                "真题卷将由管理员统一审核上传并自动同步至本页；你现在可以直接切换到「录题」拍照上传错题。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkMuted,
                        )
                        if (isAdmin) {
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = { showImportDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = palette.inkPrimary),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("导入第一套真题")
                            }
                        }
                    }
                }
            }
        }

        if (browseMode == 1 && filteredExams.isNotEmpty()) {
            items(patternGroups, key = { "${it.first.first}|${it.first.second}|${it.first.third}" }) { (key, qs) ->
                val (ch, topic, pattern) = key
                val yearsText = qs.mapNotNull { examsById[it.examId]?.year }.distinct().sortedDescending().take(5).joinToString("·")
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedPatternDeck = "$pattern（共${qs.size}题）" to qs },
                    shape = RoundedCornerShape(14.dp),
                    color = palette.paperElevated,
                    border = BorderStroke(1.dp, palette.hairline),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "$ch · $topic",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.prussianCobalt,
                                modifier = Modifier.weight(1f),
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = palette.prussianCobaltSoft,
                            ) {
                                Text(
                                    text = "历年 ${qs.size} 题",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.prussianCobalt,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = pattern,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.inkPrimary,
                        )
                        if (yearsText.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "考查年份：$yearsText${if (qs.size > 5) " 等" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkMuted,
                            )
                        }
                    }
                }
            }
        } else items(filteredExams, key = { it.id }) { exam ->
            val qCount = allQuestions.count { it.examId == exam.id }
            val collectedInExam = collectedMistakes.count { it.sourceExamId == exam.id }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { selectedExam = exam },
                shape = RoundedCornerShape(14.dp),
                color = palette.paperElevated,
                border = BorderStroke(1.dp, palette.hairline),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = palette.prussianCobaltSoft,
                            ) {
                                Text(
                                    text = "${exam.year}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.prussianCobalt,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = palette.paperRecessed,
                            ) {
                                Text(
                                    text = exam.subject,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "共 $qCount 题 · 已藏 $collectedInExam 错题",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (collectedInExam > 0) palette.sealVermilion else palette.inkMuted,
                            )
                            if (isAdmin) {
                                IconButton(
                                    onClick = { pendingDeleteExam = exam },
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "删除试卷",
                                        tint = palette.inkMuted,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = exam.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.inkPrimary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = exam.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary,
                    )
                }
            }
        }
    }

    if (showImportDialog && isAdmin) {
        ImportExamMarkdownDialog(
            onDismiss = { showImportDialog = false },
            onConfirm = { title, subj, year, md ->
                onImportMarkdown(title, subj, year, md)
                showImportDialog = false
            },
        )
    }

    val delTarget = pendingDeleteExam
    if (delTarget != null && isAdmin) {
        AlertDialog(
            onDismissRequest = { pendingDeleteExam = null },
            title = { Text("删除真题卷") },
            text = { Text("确认删除「${delTarget.title}」吗？已收藏到错题本的题目不会被删除。") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteExam(delTarget.id)
                        pendingDeleteExam = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.sealVermilion),
                ) { Text("确认删除") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteExam = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun ExamPracticeView(
    exam: ExamPaperEntity,
    questions: List<ExamQuestionEntity>,
    examsById: Map<String, ExamPaperEntity> = emptyMap(),
    cloudBaseUrl: String = "",
    collectedQuestionIds: Set<String>,
    isCollecting: Boolean,
    onBack: () -> Unit,
    onCollect: (ExamQuestionEntity, String) -> Unit,
) {
    val palette = LocalEditorialColors.current
    var currentIndex by remember { mutableIntStateOf(0) }
    var showSolution by remember(currentIndex) { mutableStateOf(false) }
    var wrongNote by remember(currentIndex) { mutableStateOf("") }
    var zoomImageUrl by remember { mutableStateOf<String?>(null) }

    // Intercept system edge-swipe / back button so it cleanly returns to the exam list instead of exiting the app
    BackHandler(onBack = onBack)

    val question = questions.getOrNull(currentIndex)
    val options = remember(question?.optionsJson) {
        runCatching {
            Json.decodeFromString<List<String>>(question?.optionsJson ?: "[]")
        }.getOrDefault(emptyList())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paperCanvas),
    ) {
        // Editorial Practice Top Bar
        Surface(
            color = palette.paperElevated,
            border = BorderStroke(1.dp, palette.hairline),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回真题列表", tint = palette.inkPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(exam.title, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary, maxLines = 1)
                    Text(
                        "第 ${currentIndex + 1} / ${questions.size} 题  ·  ${question?.questionType.orEmpty()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary,
                    )
                }
            }
        }

        if (question == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("本试卷暂无题目", color = palette.inkSecondary)
            }
            return
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Question Strip Switcher
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(questions.indices.toList()) { idx ->
                    val q = questions[idx]
                    val isCurrent = idx == currentIndex
                    val isDone = q.id in collectedQuestionIds
                    Surface(
                        onClick = { currentIndex = idx },
                        shape = RoundedCornerShape(6.dp),
                        color = when {
                            isCurrent -> palette.prussianCobalt
                            isDone -> palette.sealVermilionSoft
                            else -> palette.paperElevated
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isDone) palette.sealVermilion else palette.hairline,
                        ),
                    ) {
                        Text(
                            text = "第 ${idx + 1} 题",
                            style = MaterialTheme.typography.labelMedium,
                            color = when {
                                isCurrent -> Color.White
                                isDone -> palette.sealVermilion
                                else -> palette.inkPrimary
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            // Question Sheet
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.paperElevated,
                border = BorderStroke(1.dp, palette.hairline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    val qSourceYear = examsById[question.examId]?.year ?: exam.year
                    Text(
                        text = "${qSourceYear}年 · 第 ${question.orderNum} 题 · ${question.questionType}",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.prussianCobalt,
                    )
                    Spacer(Modifier.height(10.dp))
                    key(question.id) {
                        LatexMathView(content = question.stemLatex, fontSizePx = 16)
                    }

                    if (question.imageUrl.isNotBlank()) {
                        val fullImgUrl = remember(question.imageUrl, cloudBaseUrl) {
                            if (question.imageUrl.startsWith("http")) question.imageUrl
                            else "${cloudBaseUrl.trimEnd('/')}${question.imageUrl}"
                        }
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, palette.hairline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { zoomImageUrl = fullImgUrl },
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                AsyncImage(
                                    model = fullImgUrl,
                                    contentDescription = "原题配图（点击放大）",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(190.dp),
                                )
                                Text(
                                    text = "原题示意图 · 点击查看大图",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkMuted,
                                )
                            }
                        }
                    }

                    if (options.isNotEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        HorizontalDivider(color = palette.hairline)
                        Spacer(Modifier.height(12.dp))
                        key(question.id) {
                            LatexOptionsView(
                                options = options,
                                fontSizePx = 15,
                            )
                        }
                    }
                }
            }

            // Toggle Official Answer & Analysis
            OutlinedButton(
                onClick = { showSolution = !showSolution },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, palette.hairline),
            ) {
                Icon(
                    imageVector = if (showSolution) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = null,
                    tint = palette.inkPrimary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (showSolution) "收起参考答案与解析" else "核对答案与标准解析",
                    color = palette.inkPrimary,
                )
            }

            AnimatedVisibility(visible = showSolution) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.paperRecessed,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (question.hintPattern.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = palette.prussianCobaltSoft,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                                    Text(
                                        text = "题型归属 · ${question.hintChapter} › ${question.hintCoreTopic}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.prussianCobalt,
                                    )
                                    Text(
                                        text = question.hintPattern,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.inkPrimary,
                                    )
                                }
                            }
                        }
                        Text("参考答案", style = MaterialTheme.typography.labelLarge, color = palette.jadeMastery)
                        key(question.id, showSolution) {
                            LatexMathView(content = question.answerLatex.ifBlank { "见下方分步解析" }, fontSizePx = 15)
                        }
                        if (question.analysisLatex.isNotBlank()) {
                            HorizontalDivider(color = palette.hairline)
                            Text("标准解析", style = MaterialTheme.typography.labelLarge, color = palette.prussianCobalt)
                            key(question.id, showSolution) {
                                LatexMathView(content = question.analysisLatex, fontSizePx = 14)
                            }
                        }
                    }
                }
            }

            // Personal Mistake Reflection Note + Seal-Stamp Collect CTA
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.paperElevated,
                border = BorderStroke(1.dp, palette.hairline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "觉得这道题极具复盘价值？",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary,
                    )
                    OutlinedTextField(
                        value = wrongNote,
                        onValueChange = { wrongNote = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("随手记下你的失误点（可选，将辅助 AI 更精准诊断）") },
                        placeholder = { Text("例如：极坐标上限错写成常数 2 / 忘了雅可比因子 r / PV 互斥锁放早了") },
                        minLines = 2,
                    )
                    SealStampCollectButton(
                        isLoading = isCollecting,
                        alreadyCollected = question.id in collectedQuestionIds,
                        onClick = { onCollect(question, wrongNote) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                OutlinedButton(
                    onClick = { if (currentIndex > 0) currentIndex-- },
                    enabled = currentIndex > 0,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text("上一题")
                }
                Button(
                    onClick = { if (currentIndex < questions.lastIndex) currentIndex++ },
                    enabled = currentIndex < questions.lastIndex,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.prussianCobalt),
                ) {
                    Text("下一题")
                }
            }
        }
    }

    zoomImageUrl?.let { url ->
        AlertDialog(
            onDismissRequest = { zoomImageUrl = null },
            title = { Text("原题配图预览") },
            text = {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AsyncImage(
                        model = url,
                        contentDescription = "放大原题配图",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .padding(8.dp),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { zoomImageUrl = null }) { Text("关闭") }
            },
        )
    }
}

@Composable
private fun ImportExamMarkdownDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, Int, String) -> Unit,
) {
    var title by remember { mutableStateOf("2025 考研数学二模拟精选卷") }
    var subject by remember { mutableStateOf("考研数学") }
    var yearText by remember { mutableStateOf("2025") }
    var markdown by remember {
        mutableStateOf(
            """
            ## 第1题 [解答题]
            计算二重积分 ${'$'}I = \iint_D x\sqrt{x^2+y^2}\,dx\,dy${'$'}，其中 ${'$'}D = \{(x,y)\mid x^2+y^2 \le 4x\}${'$'}。
            **答案**：${'$'}\frac{512}{15}${'$'}
            **解析**：偏心圆极坐标定限 ${'$'}0 \le r \le 4\cos\theta${'$'}，注意雅可比因子 ${'$'}r${'$'}。
            """.trimIndent()
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("导入真题卷（Markdown / LaTeX）") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("试卷标题") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text("学科") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f),
                    )
                    OutlinedTextField(
                        value = yearText,
                        onValueChange = { yearText = it },
                        label = { Text("年份") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f),
                    )
                }
                OutlinedTextField(
                    value = markdown,
                    onValueChange = { markdown = it },
                    label = { Text("真题内容（使用 ## 第N题 分隔）") },
                    minLines = 6,
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(title, subject, yearText.toIntOrNull() ?: 2025, markdown) }) {
                Text("确认导入")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}
