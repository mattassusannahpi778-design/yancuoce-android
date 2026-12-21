package com.yancuoce.app.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yancuoce.app.data.repository.CollectMistakeOutcome
import com.yancuoce.app.ui.theme.LocalEditorialColors
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Bespoke Swiss-drafting vector Mastery Dial for the editorial home header.
 */
@Composable
fun MasteryArcDial(
    progress: Float,
    centerLabel: String,
    caption: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalEditorialColors.current
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 850),
        label = "mastery_arc",
    )

    Box(modifier = modifier.size(104.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 7.dp.toPx()
            val inset = stroke / 2f + 4.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)

            // Precision drafting ticks around outer perimeter
            val cx = size.width / 2f
            val cy = size.height / 2f
            val rOuter = size.minDimension / 2f
            val rInner = rOuter - 3.dp.toPx()
            for (deg in 135..405 step 30) {
                val rad = Math.toRadians(deg.toDouble())
                drawLine(
                    color = palette.hairline,
                    start = Offset(cx + (rInner * cos(rad)).toFloat(), cy + (rInner * sin(rad)).toFloat()),
                    end = Offset(cx + (rOuter * cos(rad)).toFloat(), cy + (rOuter * sin(rad)).toFloat()),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            // Track
            drawArc(
                color = palette.paperRecessed,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            // Value sweep
            drawArc(
                color = if (animatedProgress >= 0.7f) palette.jadeMastery else palette.prussianCobalt,
                startAngle = 135f,
                sweepAngle = 270f * animatedProgress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.titleLarge,
                color = palette.inkPrimary,
            )
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkSecondary,
            )
        }
    }
}

/**
 * Signature Vermilion Seal-Stamp Button ("认定好错题 · 收藏归类").
 */
@Composable
fun SealStampCollectButton(
    isLoading: Boolean,
    alreadyCollected: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalEditorialColors.current
    val scale by animateFloatAsState(
        targetValue = if (isLoading) 0.97f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "seal_scale",
    )

    Button(
        onClick = onClick,
        enabled = !isLoading,
        modifier = modifier
            .scale(scale)
            .height(50.dp),
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (alreadyCollected) palette.jadeMastery else palette.sealVermilion,
            contentColor = Color.White,
        ),
    ) {
        AnimatedContent(targetState = isLoading, label = "seal_content") { loading ->
            if (loading) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = Color.White,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("云端校准三级考点 & 语义查重中…", style = MaterialTheme.typography.labelLarge)
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (alreadyCollected) Icons.Outlined.CheckCircle else Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (alreadyCollected) "已收录 · 再次收藏归类" else "认定好错题 · 收藏并 AI 归类",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

/**
 * 3-Level Calibrated Taxonomy Breadcrumb Ribbon.
 */
@Composable
fun TaxonomyHierarchyStrip(
    chapter: String,
    coreTopic: String,
    specificPattern: String,
    recurrenceCount: Int,
    modifier: Modifier = Modifier,
) {
    val palette = LocalEditorialColors.current
    val isHighRisk = recurrenceCount >= 2

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = if (isHighRisk) palette.sealVermilionSoft else palette.prussianCobaltSoft,
        border = BorderStroke(
            width = 1.dp,
            color = if (isHighRisk) palette.sealVermilion.copy(alpha = 0.35f) else palette.prussianCobalt.copy(alpha = 0.25f),
        ),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "$chapter  ›  $coreTopic",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isHighRisk) palette.sealVermilion else palette.prussianCobalt,
                    modifier = Modifier.weight(1f),
                )
                if (isHighRisk) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = palette.sealVermilion,
                    ) {
                        Text(
                            text = "同类再错 ${recurrenceCount} 次",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = specificPattern,
                style = MaterialTheme.typography.titleMedium,
                color = palette.inkPrimary,
            )
        }
    }
}

/**
 * Post-Collection AI Result & Recurrence Alert Bottom Sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectOutcomeSheet(
    outcome: CollectMistakeOutcome,
    onDismiss: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onCompareSimilar: (String) -> Unit,
) {
    val palette = LocalEditorialColors.current
    val alert = outcome.recurrenceAlert
    val node = outcome.taxonomyNode

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.paperElevated,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (alert.isRecurring) palette.sealVermilionSoft else palette.jadeSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (alert.isRecurring) Icons.Outlined.WarningAmber else Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = if (alert.isRecurring) palette.sealVermilion else palette.jadeMastery,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (alert.isRecurring) "发现同类题再次做错！" else "已精准归入三级考点库",
                        style = MaterialTheme.typography.headlineSmall,
                        color = if (alert.isRecurring) palette.sealVermilion else palette.inkPrimary,
                    )
                    Text(
                        text = if (outcome.usedLiveCloudAi) {
                            "云端多模态模型精准定级 · 语义置信度 ${(alert.matchConfidence * 100).toInt()}%"
                        } else {
                            "本地校准引擎已完成定级 · 语义匹配度 ${(alert.matchConfidence * 100).toInt()}%"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            TaxonomyHierarchyStrip(
                chapter = node.chapter,
                coreTopic = node.coreTopic,
                specificPattern = node.specificPattern,
                recurrenceCount = alert.recurrenceCount,
            )

            Spacer(Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.paperRecessed,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "核心易错陷阱提示",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.inkPrimary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = alert.trapSummary.ifBlank { alert.warningMessage },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary,
                    )
                }
            }

            if (alert.isRecurring && alert.previousMistakes.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "此前你在同一考点失手过 ${alert.previousMistakes.size} 道题，立即并排复盘可彻底打破重复踩坑：",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.sealVermilion,
                    fontWeight = FontWeight.Medium,
                )
            }

            Spacer(Modifier.height(20.dp))
            HorizontalDivider(color = palette.hairline)
            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (alert.isRecurring) {
                    Button(
                        onClick = {
                            onDismiss()
                            onCompareSimilar(node.id)
                        },
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.sealVermilion),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("并排对比同类错题")
                    }
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenDetail(outcome.mistake.id)
                    },
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.prussianCobalt),
                ) {
                    Text("进入错题精研", color = palette.prussianCobalt)
                }
            }
        }
    }
}

/**
 * Interactive Darkroom Photo Cropper (drag 4 corner handles with rule-of-thirds guides).
 */
@Composable
fun InteractivePhotoCropDialog(
    sourceBitmap: Bitmap,
    onCancel: () -> Unit,
    onCropped: (Bitmap) -> Unit,
) {
    val palette = LocalEditorialColors.current
    var leftNorm by remember { mutableStateOf(0.06f) }
    var topNorm by remember { mutableStateOf(0.12f) }
    var rightNorm by remember { mutableStateOf(0.94f) }
    var bottomNorm by remember { mutableStateOf(0.86f) }
    var boxSize by remember { mutableStateOf(IntSize(1, 1)) }
    var activeHandle by remember { mutableStateOf(-1) } // 0=TL, 1=TR, 2=BL, 3=BR, 4=MOVE

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF0A0C10),
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Crop, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "拖动四角精准框选错题区域",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                        )
                    }
                    TextButton(onClick = onCancel) {
                        Text("取消", color = Color(0xFFB4B9C2))
                    }
                }

                Spacer(Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    val aspect = (sourceBitmap.width.toFloat() / sourceBitmap.height.coerceAtLeast(1)).coerceIn(0.45f, 2.2f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspect)
                            .onSizeChanged { boxSize = it }
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { pos ->
                                        val w = boxSize.width.coerceAtLeast(1).toFloat()
                                        val h = boxSize.height.coerceAtLeast(1).toFloat()
                                        val corners = listOf(
                                            Offset(leftNorm * w, topNorm * h),
                                            Offset(rightNorm * w, topNorm * h),
                                            Offset(leftNorm * w, bottomNorm * h),
                                            Offset(rightNorm * w, bottomNorm * h),
                                        )
                                        val nearest = corners.withIndex().minByOrNull {
                                            hypot(it.value.x - pos.x, it.value.y - pos.y)
                                        }
                                        activeHandle = if (nearest != null && hypot(nearest.value.x - pos.x, nearest.value.y - pos.y) < 110f) {
                                            nearest.index
                                        } else {
                                            4
                                        }
                                    },
                                    onDragEnd = { activeHandle = -1 },
                                    onDrag = { change, drag ->
                                        change.consume()
                                        val dx = drag.x / boxSize.width.coerceAtLeast(1)
                                        val dy = drag.y / boxSize.height.coerceAtLeast(1)
                                        val minSpan = 0.14f
                                        when (activeHandle) {
                                            0 -> {
                                                leftNorm = (leftNorm + dx).coerceIn(0f, rightNorm - minSpan)
                                                topNorm = (topNorm + dy).coerceIn(0f, bottomNorm - minSpan)
                                            }
                                            1 -> {
                                                rightNorm = (rightNorm + dx).coerceIn(leftNorm + minSpan, 1f)
                                                topNorm = (topNorm + dy).coerceIn(0f, bottomNorm - minSpan)
                                            }
                                            2 -> {
                                                leftNorm = (leftNorm + dx).coerceIn(0f, rightNorm - minSpan)
                                                bottomNorm = (bottomNorm + dy).coerceIn(topNorm + minSpan, 1f)
                                            }
                                            3 -> {
                                                rightNorm = (rightNorm + dx).coerceIn(leftNorm + minSpan, 1f)
                                                bottomNorm = (bottomNorm + dy).coerceIn(topNorm + minSpan, 1f)
                                            }
                                            4 -> {
                                                val spanX = rightNorm - leftNorm
                                                val spanY = bottomNorm - topNorm
                                                val nl = (leftNorm + dx).coerceIn(0f, 1f - spanX)
                                                val nt = (topNorm + dy).coerceIn(0f, 1f - spanY)
                                                leftNorm = nl
                                                rightNorm = nl + spanX
                                                topNorm = nt
                                                bottomNorm = nt + spanY
                                            }
                                        }
                                    },
                                )
                            },
                    ) {
                        Image(
                            bitmap = sourceBitmap.asImageBitmap(),
                            contentDescription = "待裁切错题图片",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val l = leftNorm * size.width
                            val t = topNorm * size.height
                            val r = rightNorm * size.width
                            val b = bottomNorm * size.height
                            val scrim = Color.Black.copy(alpha = 0.56f)

                            // Outer dimmed scrim
                            drawRect(scrim, Offset.Zero, Size(size.width, t))
                            drawRect(scrim, Offset(0f, b), Size(size.width, size.height - b))
                            drawRect(scrim, Offset(0f, t), Size(l, b - t))
                            drawRect(scrim, Offset(r, t), Size(size.width - r, b - t))

                            // Rule-of-thirds grid
                            val thirdW = (r - l) / 3f
                            val thirdH = (b - t) / 3f
                            val gridColor = Color.White.copy(alpha = 0.32f)
                            for (i in 1..2) {
                                drawLine(gridColor, Offset(l + thirdW * i, t), Offset(l + thirdW * i, b), 1.dp.toPx())
                                drawLine(gridColor, Offset(l, t + thirdH * i), Offset(r, t + thirdH * i), 1.dp.toPx())
                            }

                            // Crisp border & corner handles
                            drawRect(
                                color = Color.White,
                                topLeft = Offset(l, t),
                                size = Size(r - l, b - t),
                                style = Stroke(width = 2.dp.toPx()),
                            )
                            val handleR = 9.dp.toPx()
                            listOf(Offset(l, t), Offset(r, t), Offset(l, b), Offset(r, b)).forEach { pt ->
                                drawCircle(palette.sealVermilion, radius = handleR, center = pt)
                                drawCircle(Color.White, radius = handleR * 0.45f, center = pt)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        val x = (leftNorm * sourceBitmap.width).toInt().coerceIn(0, sourceBitmap.width - 1)
                        val y = (topNorm * sourceBitmap.height).toInt().coerceIn(0, sourceBitmap.height - 1)
                        val w = ((rightNorm - leftNorm) * sourceBitmap.width).toInt().coerceIn(1, sourceBitmap.width - x)
                        val h = ((bottomNorm - topNorm) * sourceBitmap.height).toInt().coerceIn(1, sourceBitmap.height - y)
                        onCropped(Bitmap.createBitmap(sourceBitmap, x, y, w, h))
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.sealVermilion),
                ) {
                    Text("确认裁切并调用多模态 AI 识题", style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
            }
        }
    }
}
