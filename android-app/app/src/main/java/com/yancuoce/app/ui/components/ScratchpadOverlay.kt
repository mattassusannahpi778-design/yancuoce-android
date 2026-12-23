package com.yancuoce.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BorderClear
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yancuoce.app.ui.theme.LocalEditorialColors
import kotlin.math.hypot

enum class ScratchTool {
    PEN,
    HIGHLIGHTER,
    ERASER,
    PAN_ZOOM,
}

enum class ScratchPaperStyle(val label: String) {
    DOT("点阵"),
    GRID("方格"),
    BLANK("空白"),
    TRANSLUCENT("半透覆写"),
}

data class ScratchStroke(
    val points: List<Offset>,
    val color: Color,
    val widthPx: Float,
    val alpha: Float = 1f,
)

class ScratchpadPageState {
    val strokes = mutableStateListOf<ScratchStroke>()
    val redoStack = mutableStateListOf<ScratchStroke>()
}

class ScratchpadNotebookState {
    val pages = mutableStateListOf(ScratchpadPageState())
    var currentPageIndex by mutableIntStateOf(0)

    val currentPage: ScratchpadPageState
        get() = pages[currentPageIndex.coerceIn(0, pages.lastIndex)]

    fun addPage() {
        pages.add(ScratchpadPageState())
        currentPageIndex = pages.lastIndex
    }

    fun prevPage() {
        if (currentPageIndex > 0) currentPageIndex--
    }

    fun nextPage() {
        if (currentPageIndex < pages.lastIndex) currentPageIndex++
    }

    fun deleteCurrentPage() {
        if (pages.size <= 1) {
            currentPage.strokes.clear()
            currentPage.redoStack.clear()
        } else {
            pages.removeAt(currentPageIndex)
            currentPageIndex = currentPageIndex.coerceAtMost(pages.lastIndex)
        }
    }
}

/**
 * High-precision Touch & Stylus Scratchpad Canvas designed for Android Tablets & Phones:
 *  - Smooth Bezier Pen, Highlighter, and proximity Stroke Eraser
 *  - Multi-page notebook (+ add page, prev/next, delete page)
 *  - Two-finger Pinch-to-Zoom (0.5x..4.0x) & Two-finger Pan right inside drawing mode
 *  - Dedicated Pan/Zoom hand tool + 100% Reset button
 *  - Dot grid / Graph grid / Blank / Translucent overlay (write directly over the question!)
 *  - Undo / Redo / Clear page + Fullscreen toggle
 */
@Composable
fun ScratchpadPanel(
    notebook: ScratchpadNotebookState,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalEditorialColors.current
    var activeTool by remember { mutableStateOf(ScratchTool.PEN) }
    var paperStyle by remember { mutableStateOf(ScratchPaperStyle.DOT) }

    val inkColors = remember(palette.isDark) {
        listOf(
            if (palette.isDark) Color(0xFFF3EFE8) else Color(0xFF141518),
            Color(0xFF1A4B8C),
            Color(0xFFC02C20),
            Color(0xFF1F6E52),
            Color(0xFFE09F1F),
        )
    }
    var selectedColorIndex by remember { mutableIntStateOf(0) }
    var strokeWidthPx by remember { mutableFloatStateOf(4.5f) }

    var scale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    var activePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }

    val currentPage = notebook.currentPage
    val selectedColor = inkColors[selectedColorIndex.coerceIn(0, inkColors.lastIndex)]
    val canvasBg = when (paperStyle) {
        ScratchPaperStyle.TRANSLUCENT -> palette.paperElevated.copy(alpha = 0.38f)
        else -> if (palette.isDark) Color(0xFF141821) else Color(0xFFFCFBF7)
    }

    fun screenToCanvas(screenPt: Offset): Offset {
        return Offset(
            x = (screenPt.x - panOffset.x) / scale,
            y = (screenPt.y - panOffset.y) / scale,
        )
    }

    fun eraseNear(canvasPt: Offset) {
        val radius = 22f / scale
        val toRemove = currentPage.strokes.filter { stroke ->
            stroke.points.any { pt -> hypot(pt.x - canvasPt.x, pt.y - canvasPt.y) <= radius }
        }
        if (toRemove.isNotEmpty()) {
            currentPage.strokes.removeAll(toRemove)
            currentPage.redoStack.addAll(toRemove)
        }
    }

    Surface(
        modifier = modifier,
        shape = if (isFullscreen) RoundedCornerShape(0.dp) else RoundedCornerShape(16.dp),
        color = if (paperStyle == ScratchPaperStyle.TRANSLUCENT) Color.Transparent else palette.paperElevated,
        border = if (isFullscreen) null else BorderStroke(1.dp, palette.hairline),
        shadowElevation = if (isFullscreen) 0.dp else 6.dp,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Toolbar: Page Controls + Paper Style + Zoom + Fullscreen + Close
            Surface(
                color = palette.paperElevated.copy(alpha = 0.96f),
                border = BorderStroke(0.5.dp, palette.hairline),
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        // Multi-page controls
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "草稿纸",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = palette.inkPrimary,
                            )
                            Spacer(Modifier.width(6.dp))
                            IconButton(
                                onClick = { notebook.prevPage() },
                                enabled = notebook.currentPageIndex > 0,
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(Icons.Outlined.ChevronLeft, contentDescription = "上一页", modifier = Modifier.size(18.dp))
                            }
                            Text(
                                text = "${notebook.currentPageIndex + 1}/${notebook.pages.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.inkSecondary,
                            )
                            IconButton(
                                onClick = { notebook.nextPage() },
                                enabled = notebook.currentPageIndex < notebook.pages.lastIndex,
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(Icons.Outlined.ChevronRight, contentDescription = "下一页", modifier = Modifier.size(18.dp))
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = palette.prussianCobaltSoft,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { notebook.addPage() },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = "加一页草稿纸", tint = palette.prussianCobalt, modifier = Modifier.size(13.dp))
                                    Text("加页", style = MaterialTheme.typography.labelSmall, color = palette.prussianCobalt)
                                }
                            }
                        }

                        // Zoom + Fullscreen + Close
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = palette.paperRecessed,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable {
                                        scale = 1f
                                        panOffset = Offset.Zero
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text("${(scale * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = palette.inkSecondary)
                                    Icon(Icons.Outlined.Refresh, contentDescription = "重置缩放", modifier = Modifier.size(12.dp), tint = palette.inkSecondary)
                                }
                            }
                            IconButton(onClick = onToggleFullscreen, modifier = Modifier.size(30.dp)) {
                                Icon(
                                    if (isFullscreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                                    contentDescription = "切换全屏草稿纸",
                                    tint = palette.inkPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(onClick = onClose, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Outlined.Close, contentDescription = "收起草稿纸", tint = palette.inkPrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    // Drawing Tools + Colors + Widths + Undo/Redo/Clear + Paper Style
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ToolChip(
                            selected = activeTool == ScratchTool.PEN,
                            label = "笔",
                            icon = { Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            onClick = { activeTool = ScratchTool.PEN },
                        )
                        ToolChip(
                            selected = activeTool == ScratchTool.HIGHLIGHTER,
                            label = "荧光",
                            icon = { Icon(Icons.Outlined.Brush, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            onClick = { activeTool = ScratchTool.HIGHLIGHTER },
                        )
                        ToolChip(
                            selected = activeTool == ScratchTool.ERASER,
                            label = "擦除",
                            icon = { Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            onClick = { activeTool = ScratchTool.ERASER },
                        )
                        ToolChip(
                            selected = activeTool == ScratchTool.PAN_ZOOM,
                            label = "拖缩",
                            icon = { Icon(Icons.Outlined.OpenWith, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            onClick = { activeTool = ScratchTool.PAN_ZOOM },
                        )

                        Spacer(Modifier.width(2.dp))

                        // Ink color dots
                        inkColors.forEachIndexed { idx, col ->
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(col)
                                    .border(
                                        width = if (selectedColorIndex == idx) 2.5.dp else 1.dp,
                                        color = if (selectedColorIndex == idx) palette.prussianCobalt else palette.hairline,
                                        shape = CircleShape,
                                    )
                                    .clickable {
                                        selectedColorIndex = idx
                                        if (activeTool == ScratchTool.ERASER || activeTool == ScratchTool.PAN_ZOOM) {
                                            activeTool = ScratchTool.PEN
                                        }
                                    },
                            )
                        }

                        Spacer(Modifier.width(2.dp))

                        // Stroke thickness chips
                        listOf("细" to 2.8f, "中" to 5.0f, "粗" to 9.5f).forEach { (lbl, w) ->
                            val sel = strokeWidthPx == w
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (sel) palette.inkPrimary else palette.paperRecessed,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { strokeWidthPx = w },
                            ) {
                                Text(
                                    text = lbl,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (sel) palette.paperElevated else palette.inkSecondary,
                                )
                            }
                        }

                        // Paper Style Cycle
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = palette.paperRecessed,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    val all = ScratchPaperStyle.entries
                                    paperStyle = all[(all.indexOf(paperStyle) + 1) % all.size]
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    if (paperStyle == ScratchPaperStyle.BLANK) Icons.Outlined.BorderClear else Icons.Outlined.GridOn,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp),
                                    tint = palette.inkSecondary,
                                )
                                Text(paperStyle.label, style = MaterialTheme.typography.labelSmall, color = palette.inkSecondary)
                            }
                        }

                        IconButton(
                            onClick = {
                                if (currentPage.strokes.isNotEmpty()) {
                                    val last = currentPage.strokes.removeAt(currentPage.strokes.lastIndex)
                                    currentPage.redoStack.add(last)
                                }
                            },
                            enabled = currentPage.strokes.isNotEmpty(),
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "撤销", modifier = Modifier.size(17.dp))
                        }
                        IconButton(
                            onClick = {
                                if (currentPage.redoStack.isNotEmpty()) {
                                    val popped = currentPage.redoStack.removeAt(currentPage.redoStack.lastIndex)
                                    currentPage.strokes.add(popped)
                                }
                            },
                            enabled = currentPage.redoStack.isNotEmpty(),
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "重做", modifier = Modifier.size(17.dp))
                        }
                        IconButton(
                            onClick = {
                                currentPage.strokes.clear()
                                currentPage.redoStack.clear()
                            },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "清空本页", tint = palette.sealVermilion, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }

            HorizontalDivider(color = palette.hairline)

            // Interactive Touch & Stylus Drawing + Pinch-Zoom/Pan Canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(canvasBg)
                    .clipToBounds()
                    .pointerInput(activeTool, selectedColor, strokeWidthPx, notebook.currentPageIndex) {
                        awaitEachGesture {
                            val firstDown = awaitFirstDown(requireUnconsumed = false)
                            var isMultiTouch = false
                            var lastSingle = firstDown.position

                            if (activeTool == ScratchTool.PEN || activeTool == ScratchTool.HIGHLIGHTER) {
                                activePoints = listOf(screenToCanvas(firstDown.position))
                            } else if (activeTool == ScratchTool.ERASER) {
                                eraseNear(screenToCanvas(firstDown.position))
                            }

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break

                                if (pressed.size >= 2) {
                                    // Two-finger pinch-to-zoom & pan works in EVERY tool mode!
                                    if (!isMultiTouch) {
                                        isMultiTouch = true
                                        activePoints = emptyList()
                                    }
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    val centroid = event.calculateCentroid()
                                    val newScale = (scale * zoomChange).coerceIn(0.5f, 4.0f)
                                    val scaleFactor = newScale / scale
                                    panOffset = (panOffset - centroid) * scaleFactor + centroid + panChange
                                    scale = newScale
                                    event.changes.forEach { it.consume() }
                                } else if (!isMultiTouch) {
                                    val ch = pressed.first()
                                    val pos = ch.position
                                    when (activeTool) {
                                        ScratchTool.PAN_ZOOM -> {
                                            panOffset += (pos - lastSingle)
                                            lastSingle = pos
                                        }
                                        ScratchTool.ERASER -> {
                                            eraseNear(screenToCanvas(pos))
                                        }
                                        ScratchTool.PEN, ScratchTool.HIGHLIGHTER -> {
                                            val cp = screenToCanvas(pos)
                                            if (activePoints.isEmpty() || hypot(cp.x - activePoints.last().x, cp.y - activePoints.last().y) >= 1.5f) {
                                                activePoints = activePoints + cp
                                            }
                                        }
                                    }
                                    ch.consume()
                                }
                            }

                            if (!isMultiTouch && activePoints.isNotEmpty() && (activeTool == ScratchTool.PEN || activeTool == ScratchTool.HIGHLIGHTER)) {
                                val finalWidth = if (activeTool == ScratchTool.HIGHLIGHTER) strokeWidthPx * 3.4f else strokeWidthPx
                                val finalAlpha = if (activeTool == ScratchTool.HIGHLIGHTER) 0.34f else 1f
                                currentPage.strokes.add(
                                    ScratchStroke(
                                        points = activePoints,
                                        color = selectedColor,
                                        widthPx = finalWidth,
                                        alpha = finalAlpha,
                                    )
                                )
                                currentPage.redoStack.clear()
                                activePoints = emptyList()
                            }
                        }
                    },
            ) {
                val gridColor = palette.hairline.copy(alpha = if (palette.isDark) 0.38f else 0.65f)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    withTransform({
                        translate(panOffset.x, panOffset.y)
                        scale(scale, scale, pivot = Offset.Zero)
                    }) {
                        // Draw infinite-feel math paper grid/dots in world space
                        if (paperStyle == ScratchPaperStyle.DOT || paperStyle == ScratchPaperStyle.GRID) {
                            val step = 44f
                            val left = (-panOffset.x / scale) - step
                            val top = (-panOffset.y / scale) - step
                            val right = left + (size.width / scale) + step * 2
                            val bottom = top + (size.height / scale) + step * 2
                            val startX = (left / step).toInt() * step
                            val startY = (top / step).toInt() * step
                            if (paperStyle == ScratchPaperStyle.GRID) {
                                var x = startX
                                while (x <= right) {
                                    drawLine(gridColor, Offset(x, top), Offset(x, bottom), strokeWidth = 1f / scale)
                                    x += step
                                }
                                var y = startY
                                while (y <= bottom) {
                                    drawLine(gridColor, Offset(left, y), Offset(right, y), strokeWidth = 1f / scale)
                                    y += step
                                }
                            } else {
                                var x = startX
                                while (x <= right) {
                                    var y = startY
                                    while (y <= bottom) {
                                        drawCircle(gridColor, radius = 2.1f / scale, center = Offset(x, y))
                                        y += step
                                    }
                                    x += step
                                }
                            }
                        }

                        // Committed strokes
                        currentPage.strokes.forEach { st ->
                            drawSmoothStroke(st.points, st.color.copy(alpha = st.alpha), st.widthPx)
                        }

                        // Active live stroke
                        if (activePoints.isNotEmpty()) {
                            val w = if (activeTool == ScratchTool.HIGHLIGHTER) strokeWidthPx * 3.4f else strokeWidthPx
                            val a = if (activeTool == ScratchTool.HIGHLIGHTER) 0.34f else 1f
                            drawSmoothStroke(activePoints, selectedColor.copy(alpha = a), w)
                        }
                    }
                }

                if (currentPage.strokes.isEmpty() && activePoints.isEmpty()) {
                    Text(
                        text = "单指/触控笔直接书写 · 双指自由缩放与平移 · 顶部可「加页」或切「半透覆写」",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted.copy(alpha = 0.72f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp),
                    )
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSmoothStroke(
    points: List<Offset>,
    color: Color,
    widthPx: Float,
) {
    if (points.isEmpty()) return
    if (points.size == 1) {
        drawCircle(color = color, radius = widthPx / 2f, center = points.first())
        return
    }
    val path = Path().apply {
        moveTo(points[0].x, points[0].y)
        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val cur = points[i]
            val midX = (prev.x + cur.x) / 2f
            val midY = (prev.y + cur.y) / 2f
            quadraticTo(prev.x, prev.y, midX, midY)
        }
        lineTo(points.last().x, points.last().y)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = widthPx, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

@Composable
private fun ToolChip(
    selected: Boolean,
    label: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    val palette = LocalEditorialColors.current
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) palette.prussianCobalt else palette.paperRecessed,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides if (selected) Color.White else palette.inkSecondary
            ) {
                icon()
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) Color.White else palette.inkSecondary,
                )
            }
        }
    }
}
