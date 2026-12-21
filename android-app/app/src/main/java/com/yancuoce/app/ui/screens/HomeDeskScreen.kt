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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yancuoce.app.data.local.MistakeEntity
import com.yancuoce.app.data.local.TaxonomyNodeEntity
import com.yancuoce.app.data.prefs.UserSettings
import com.yancuoce.app.ui.components.LatexMathView
import com.yancuoce.app.ui.components.MasteryArcDial
import com.yancuoce.app.ui.theme.LocalEditorialColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeDeskScreen(
    settings: UserSettings,
    mistakes: List<MistakeEntity>,
    taxonomyNodes: List<TaxonomyNodeEntity>,
    onToggleTheme: () -> Unit,
    onOpenMistake: (String) -> Unit,
    onOpenComparePattern: (String) -> Unit,
    onNavigateExams: () -> Unit,
    onNavigateCapture: () -> Unit,
    onExportPdf: () -> Unit,
) {
    val palette = LocalEditorialColors.current
    val now = remember { System.currentTimeMillis() }
    val dueMistakes = remember(mistakes, now) {
        mistakes.filter { it.nextReviewAtEpochMs <= now + 86_400_000L }
            .sortedBy { it.nextReviewAtEpochMs }
    }
    val highRiskNodes = remember(taxonomyNodes) {
        taxonomyNodes.filter { it.mistakeCount >= 2 }.sortedByDescending { it.mistakeCount }
    }
    val avgMastery = remember(mistakes) {
        if (mistakes.isEmpty()) 0f else mistakes.map { it.masteryLevel }.average().toFloat()
    }
    val dateHeader = remember {
        SimpleDateFormat("M月d日 · EEEE", Locale.CHINA).format(Date())
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paperCanvas),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Editorial Masthead
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$dateHeader  ·  ${settings.targetExam}",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.inkSecondary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "研错策",
                        style = MaterialTheme.typography.displaySmall,
                        color = palette.inkPrimary,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (settings.isLoggedIn) palette.jadeSoft else palette.paperRecessed,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (settings.isLoggedIn) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                                contentDescription = null,
                                tint = if (settings.isLoggedIn) palette.jadeMastery else palette.inkSecondary,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (settings.isLoggedIn) "云端已联" else "本地离线",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (settings.isLoggedIn) palette.jadeMastery else palette.inkSecondary,
                            )
                        }
                    }
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(palette.paperElevated),
                    ) {
                        Icon(
                            imageVector = if (palette.isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = "切换浅色/深色主题",
                            tint = palette.inkPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // Asymmetric Mastery & Telemetry Sheet
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = palette.paperElevated,
                border = BorderStroke(1.dp, palette.hairline),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MasteryArcDial(
                        progress = avgMastery,
                        centerLabel = "${(avgMastery * 100).toInt()}%",
                        caption = "综合掌握度",
                    )
                    Spacer(Modifier.width(18.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MetricRow(
                            label = "今日 FSRS 待复习",
                            value = "${dueMistakes.size} 题",
                            accent = palette.prussianCobalt,
                        )
                        HorizontalDivider(color = palette.hairline)
                        MetricRow(
                            label = "高频再错警戒考点",
                            value = "${highRiskNodes.size} 类",
                            accent = if (highRiskNodes.isNotEmpty()) palette.sealVermilion else palette.jadeMastery,
                        )
                        HorizontalDivider(color = palette.hairline)
                        MetricRow(
                            label = "已归档三级考点",
                            value = "${taxonomyNodes.size} 个 · ${mistakes.size} 题",
                            accent = palette.inkPrimary,
                        )
                    }
                }
            }
        }

        // Quick Action Strip (Asymmetric editorial pills)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickDeskAction(
                    title = "真题刷题收藏",
                    subtitle = "一键触发精准归类",
                    icon = Icons.Outlined.AutoStories,
                    accent = palette.prussianCobalt,
                    softBg = palette.prussianCobaltSoft,
                    onClick = onNavigateExams,
                    modifier = Modifier.weight(1f),
                )
                QuickDeskAction(
                    title = "拍题裁切识图",
                    subtitle = "多模态公式还原",
                    icon = Icons.Outlined.CameraAlt,
                    accent = palette.sealVermilion,
                    softBg = palette.sealVermilionSoft,
                    onClick = onNavigateCapture,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    onClick = onExportPdf,
                    shape = RoundedCornerShape(12.dp),
                    color = palette.paperElevated,
                    border = BorderStroke(1.dp, palette.hairline),
                    modifier = Modifier.height(74.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            Icons.Outlined.PictureAsPdf,
                            contentDescription = "导出 PDF 错题卷",
                            tint = palette.inkPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text("打印卷", style = MaterialTheme.typography.labelSmall, color = palette.inkSecondary)
                    }
                }
            }
        }

        // High-Recurrence Alert Shelf
        if (highRiskNodes.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = palette.sealVermilion,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "高频同类再错警戒线",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.inkPrimary,
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(highRiskNodes, key = { it.id }) { node ->
                            Surface(
                                onClick = { onOpenComparePattern(node.id) },
                                shape = RoundedCornerShape(12.dp),
                                color = palette.sealVermilionSoft,
                                border = BorderStroke(1.dp, palette.sealVermilion.copy(alpha = 0.35f)),
                                modifier = Modifier.width(268.dp),
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = node.chapter,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.sealVermilion,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = palette.sealVermilion,
                                        ) {
                                            Text(
                                                text = "失手 ${node.mistakeCount} 次",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = node.specificPattern,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.inkPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.AutoMirrored.Outlined.CompareArrows,
                                            contentDescription = null,
                                            tint = palette.sealVermilion,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "点击进入并排对比复盘",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.sealVermilion,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Today's Review Queue Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = if (dueMistakes.isNotEmpty()) "案头待攻克错题" else "开启你的精准错题研习",
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.inkPrimary,
                )
                if (mistakes.isNotEmpty()) {
                    Text(
                        text = "按 FSRS 遗忘曲线排序",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted,
                    )
                }
            }
        }

        if (mistakes.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.paperElevated,
                    border = BorderStroke(1.dp, palette.hairline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "尚未收录任何好错题",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.inkPrimary,
                        )
                        Text(
                            text = "去「真题」挑选一道 2023/2024 考研数学二或 408 真题点击「认定好错题 · 收藏归类」，体验云端大模型校准三级考点；再收藏一道同考点不同年份的题，即可亲眼见证“同类题再次做错”自动预警与并排对比复盘。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            onClick = onNavigateExams,
                            shape = RoundedCornerShape(8.dp),
                            color = palette.prussianCobalt,
                        ) {
                            Text(
                                text = "前往真题演练库",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
            }
        } else {
            val displayList = if (dueMistakes.isNotEmpty()) dueMistakes else mistakes
            items(displayList, key = { it.id }) { mistake ->
                MistakeEditorialCard(
                    mistake = mistake,
                    onClick = { onOpenMistake(mistake.id) },
                )
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun MetricRow(label: String, value: String, accent: Color) {
    val palette = LocalEditorialColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
        Text(text = value, style = MaterialTheme.typography.labelLarge, color = accent)
    }
}

@Composable
private fun QuickDeskAction(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    softBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalEditorialColors.current
    Surface(
        onClick = onClick,
        modifier = modifier.height(74.dp),
        shape = RoundedCornerShape(12.dp),
        color = palette.paperElevated,
        border = BorderStroke(1.dp, palette.hairline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(softBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary, maxLines = 1)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = palette.inkMuted, maxLines = 1)
            }
        }
    }
}

@Composable
fun MistakeEditorialCard(
    mistake: MistakeEntity,
    onClick: () -> Unit,
) {
    val palette = LocalEditorialColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = palette.paperElevated,
        border = BorderStroke(
            width = 1.dp,
            color = if (mistake.isRecurringFlag) palette.sealVermilion.copy(alpha = 0.45f) else palette.hairline,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${mistake.chapter}  ›  ${mistake.coreTopic}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.prussianCobalt,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                if (mistake.isRecurringFlag || mistake.recurrenceCountSnapshot >= 2) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = palette.sealVermilion,
                    ) {
                        Text(
                            text = "再错 ${mistake.recurrenceCountSnapshot} 次",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                } else {
                    Text(
                        text = "掌握 ${(mistake.masteryLevel * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.jadeMastery,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = mistake.specificPattern,
                style = MaterialTheme.typography.titleMedium,
                color = palette.inkPrimary,
            )
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.paperRecessed)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                LatexMathView(
                    content = mistake.stemLatex,
                    fontSizePx = 14,
                    maxHeightPx = 92,
                )
            }
            if (mistake.userWrongNote.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "错因注记：${mistake.userWrongNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
