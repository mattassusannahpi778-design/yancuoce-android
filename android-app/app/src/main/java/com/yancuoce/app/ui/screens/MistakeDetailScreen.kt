package com.yancuoce.app.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.yancuoce.app.data.local.MistakeEntity
import com.yancuoce.app.domain.DiagnosisDraft
import com.yancuoce.app.domain.VariantProblemDraft
import com.yancuoce.app.ui.components.LatexMathView
import com.yancuoce.app.ui.components.TaxonomyHierarchyStrip
import com.yancuoce.app.ui.theme.LocalEditorialColors
import java.io.File

@Composable
fun MistakeDetailScreen(
    mistake: MistakeEntity?,
    samePatternCount: Int,
    diagnosis: DiagnosisDraft?,
    variant: VariantProblemDraft?,
    isAiBusy: Boolean,
    onBack: () -> Unit,
    onCompareSimilar: (String) -> Unit,
    onRunDiagnosis: (MistakeEntity) -> Unit,
    onGenerateVariant: (MistakeEntity) -> Unit,
    onSubmitFsrs: (String, Int) -> Unit,
    onDeleteMistake: (String) -> Unit = {},
) {
    val palette = LocalEditorialColors.current
    var showVariantAnswer by remember(variant) { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (mistake == null) {
        Box(Modifier.fillMaxSize().background(palette.paperCanvas), contentAlignment = Alignment.Center) {
            Text("未找到该错题记录", color = palette.inkSecondary)
        }
        return
    }

    val croppedPhoto = remember(mistake.imagePath) {
        mistake.imagePath?.let { p ->
            val f = File(p)
            if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paperCanvas),
    ) {
        // Editorial Top Bar
        Surface(
            color = palette.paperElevated,
            border = BorderStroke(1.dp, palette.hairline),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回", tint = palette.inkPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("错题精研工坊", style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary)
                    Text(
                        "已复盘 ${mistake.fsrsReps} 次 · 失手 ${mistake.wrongCount} 次",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary,
                    )
                }
                if (samePatternCount >= 2) {
                    OutlinedButton(
                        onClick = { onCompareSimilar(mistake.taxonomyNodeId) },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, palette.sealVermilion),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.CompareArrows, contentDescription = null, tint = palette.sealVermilion, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("对比同类", color = palette.sealVermilion, style = MaterialTheme.typography.labelSmall)
                    }
                }
                IconButton(onClick = { showDeleteConfirm = true }) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = "删除此错题",
                        tint = palette.sealVermilion,
                    )
                }
            }
        }

        if (showDeleteConfirm) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                title = { Text("确认删除此错题？") },
                text = { Text("删除后将从 FSRS 复习队列和错题图谱移除，并同步到云端与电脑端。") },
                confirmButton = {
                    Button(
                        onClick = {
                            showDeleteConfirm = false
                            onDeleteMistake(mistake.id)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.sealVermilion),
                    ) {
                        Text("确认删除")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirm = false }) {
                        Text("取消")
                    }
                },
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TaxonomyHierarchyStrip(
                chapter = mistake.chapter,
                coreTopic = mistake.coreTopic,
                specificPattern = mistake.specificPattern,
                recurrenceCount = samePatternCount,
            )

            // Main Question Sheet
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.paperElevated,
                border = BorderStroke(1.dp, palette.hairline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("原题题干", style = MaterialTheme.typography.labelLarge, color = palette.prussianCobalt)
                    LatexMathView(content = mistake.stemLatex, fontSizePx = 16)
                    if (croppedPhoto != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, palette.hairline),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Image(
                                bitmap = croppedPhoto.asImageBitmap(),
                                contentDescription = "原题配图",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                                    .padding(8.dp),
                            )
                        }
                    }
                    if (mistake.userWrongNote.isNotBlank()) {
                        HorizontalDivider(color = palette.hairline)
                        Text("我的错因笔记", style = MaterialTheme.typography.labelMedium, color = palette.sealVermilion)
                        Text(mistake.userWrongNote, style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
                    }
                }
            }

            // AI Coach Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { onRunDiagnosis(mistake) },
                    enabled = !isAiBusy,
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.prussianCobalt),
                ) {
                    Icon(Icons.Outlined.Psychology, contentDescription = null, tint = palette.prussianCobalt, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("AI 深度错因诊断", color = palette.prussianCobalt, style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = { onGenerateVariant(mistake) },
                    enabled = !isAiBusy,
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.prussianCobalt),
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("生成同考点变式题", style = MaterialTheme.typography.labelMedium)
                }
            }

            if (isAiBusy) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("云端考研名师引擎推导中…", style = MaterialTheme.typography.bodySmall, color = palette.prussianCobalt)
                }
            }

            // AI Diagnosis & Step-by-Step Solution Sheet
            val diagText = diagnosis?.errorCause ?: mistake.errorCauseDiagnosis
            val solText = diagnosis?.stepByStepLatex ?: mistake.aiSolutionLatex
            if (diagText.isNotBlank() || solText.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.paperElevated,
                    border = BorderStroke(1.dp, palette.hairline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (diagText.isNotBlank()) {
                            Text("AI 错因诊断", style = MaterialTheme.typography.labelLarge, color = palette.sealVermilion)
                            LatexMathView(content = diagText, fontSizePx = 14)
                        }
                        if (diagnosis != null && diagnosis.checklist.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = palette.paperRecessed,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("下次遇此类题必检清单", style = MaterialTheme.typography.labelMedium, color = palette.inkPrimary)
                                    diagnosis.checklist.forEachIndexed { idx, item ->
                                        Text("${idx + 1}. $item", style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                                    }
                                }
                            }
                        }
                        if (solText.isNotBlank()) {
                            HorizontalDivider(color = palette.hairline)
                            Text("分步标准解析", style = MaterialTheme.typography.labelLarge, color = palette.jadeMastery)
                            LatexMathView(content = solText, fontSizePx = 14)
                        }
                    }
                }
            }

            // Generated Isomorphic Variant Problem Card
            if (variant != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.prussianCobaltSoft,
                    border = BorderStroke(1.dp, palette.prussianCobalt.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "同构巩固变式题 · 靶向「${variant.targetPattern}」",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.prussianCobalt,
                        )
                        LatexMathView(content = variant.stemLatex, fontSizePx = 15)
                        OutlinedButton(
                            onClick = { showVariantAnswer = !showVariantAnswer },
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(if (showVariantAnswer) "隐藏变式题解析" else "核对变式题答案与解析")
                        }
                        AnimatedVisibility(visible = showVariantAnswer) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                HorizontalDivider(color = palette.hairline)
                                Text("参考答案", style = MaterialTheme.typography.labelMedium, color = palette.jadeMastery)
                                LatexMathView(content = variant.answerLatex, fontSizePx = 14)
                                Text("分步解析", style = MaterialTheme.typography.labelMedium, color = palette.prussianCobalt)
                                LatexMathView(content = variant.analysisLatex, fontSizePx = 14)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }

        // Anchored FSRS-4.5 Spaced Repetition Rating Bar
        Surface(
            color = palette.paperElevated,
            border = BorderStroke(1.dp, palette.hairline),
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    text = "重做打卡（FSRS-4.5 自动推算下次最佳复习时间）",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FsrsRatingButton("不会", "6h", palette.sealVermilion, Modifier.weight(1f)) { onSubmitFsrs(mistake.id, 1) }
                    FsrsRatingButton("模糊", "短间隔", palette.ochreCaution, Modifier.weight(1f)) { onSubmitFsrs(mistake.id, 2) }
                    FsrsRatingButton("掌握", "标准", palette.prussianCobalt, Modifier.weight(1f)) { onSubmitFsrs(mistake.id, 3) }
                    FsrsRatingButton("秒杀", "长间隔", palette.jadeMastery, Modifier.weight(1f)) { onSubmitFsrs(mistake.id, 4) }
                }
            }
        }
    }
}

@Composable
private fun FsrsRatingButton(
    label: String,
    hint: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = color)
            Text(hint, style = MaterialTheme.typography.labelSmall, color = color.copy(alpha = 0.85f))
        }
    }
}
