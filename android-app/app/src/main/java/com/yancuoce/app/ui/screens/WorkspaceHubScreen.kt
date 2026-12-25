package com.yancuoce.app.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.yancuoce.app.data.local.ExamPaperEntity
import com.yancuoce.app.data.local.ExamQuestionEntity
import com.yancuoce.app.data.local.MistakeEntity
import com.yancuoce.app.data.local.TaxonomyNodeEntity
import com.yancuoce.app.data.prefs.UserSettings
import com.yancuoce.app.network.CloudApiClient
import com.yancuoce.app.ui.theme.LocalEditorialColors

/**
 * Page 2 (Tab 2) — Adaptive Functional Workspace:
 *  - Phone (< 720.dp): Quiet top header + silky 4-segment capsule (真题 / 录题 / 图谱 / 问答)
 *  - Tablet / Large Screen (>= 720.dp): Desktop-class left navigation rail matching Windows client!
 */
@Composable
fun WorkspaceHubScreen(
    settings: UserSettings,
    api: CloudApiClient,
    exams: List<ExamPaperEntity>,
    allQuestions: List<ExamQuestionEntity>,
    mistakes: List<MistakeEntity>,
    taxonomyNodes: List<TaxonomyNodeEntity>,
    isCollecting: Boolean,
    isOcrBusy: Boolean,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onCollectExamQuestion: (ExamQuestionEntity, ExamPaperEntity, String) -> Unit,
    onImportMarkdown: (String, String, Int, String) -> Unit,
    onDeleteExam: (String) -> Unit,
    onRunOcr: (Bitmap, String, (String, String, String, Bitmap?) -> Unit) -> Unit,
    onCollectManualOrPhoto: (String, String, String, String, Bitmap?, () -> Unit) -> Unit,
    onOpenMistake: (String) -> Unit,
    onOpenComparePattern: (String) -> Unit,
    onRenameNode: (String, String, String, String, String) -> Unit,
    onMergeNodes: (String, String) -> Unit,
) {
    val palette = LocalEditorialColors.current
    var activeSegment by rememberSaveable { mutableIntStateOf(0) } // 0=真题, 1=公式, 2=录题, 3=图谱, 4=问答
    val segments = listOf("真题", "公式", "录题", "图谱", "问答")

    @Composable
    fun WorkspaceContent(modifier: Modifier = Modifier) {
        AnimatedContent(
            targetState = activeSegment,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "workspace_segment",
            modifier = modifier,
        ) { seg ->
            when (seg) {
                0 -> ExamLibraryScreen(
                    exams = exams,
                    allQuestions = allQuestions,
                    collectedMistakes = mistakes,
                    cloudBaseUrl = settings.cloudBaseUrl,
                    isAdmin = settings.isAdmin,
                    isCollecting = isCollecting,
                    onCollectQuestion = onCollectExamQuestion,
                    onImportMarkdown = onImportMarkdown,
                    onDeleteExam = onDeleteExam,
                )

                1 -> FormulaMemoScreen()

                2 -> CaptureMistakeScreen(
                    isOcrBusy = isOcrBusy,
                    isCollecting = isCollecting,
                    onRunOcr = onRunOcr,
                    onCollectMistake = onCollectManualOrPhoto,
                )

                3 -> TaxonomyAtlasScreen(
                    nodes = taxonomyNodes,
                    mistakes = mistakes,
                    onOpenMistake = onOpenMistake,
                    onOpenComparePattern = onOpenComparePattern,
                    onRenameNode = onRenameNode,
                    onMergeNodes = onMergeNodes,
                )

                else -> AiChatScreen(
                    settings = settings,
                    api = api,
                )
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paperCanvas),
    ) {
        val isTablet = maxWidth >= 720.dp

        if (isTablet) {
            // iOS 26 Liquid Glass Floating Navigation Rail for Android Tablets!
            val railItems = listOf<Pair<String, ImageVector>>(
                "真题" to Icons.AutoMirrored.Outlined.MenuBook,
                "公式" to Icons.Outlined.Functions,
                "录题" to Icons.Outlined.CameraAlt,
                "图谱" to Icons.Outlined.AccountTree,
                "问答" to Icons.Outlined.ChatBubbleOutline,
            )
            val pillOffsetY by animateDpAsState(
                targetValue = (activeSegment * 60).dp,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
                label = "tablet_liquid_pill",
            )
            val auraBrush = Brush.verticalGradient(
                colors = if (palette.isDark) {
                    listOf(Color(0x382868D8), Color(0x2E5840C8), Color(0x30189888))
                } else {
                    listOf(Color(0x423884FF), Color(0x347C60FF), Color(0x382DCEB4))
                },
            )
            val glassShellBrush = Brush.verticalGradient(
                colors = if (palette.isDark) {
                    listOf(Color(0xB8263044), Color(0x96182030), Color(0xB01E283A))
                } else {
                    listOf(Color(0xCCFFFFFF), Color(0x9EF5F8FF), Color(0xBAEEF3FC))
                },
            )
            val glassPillBrush = Brush.verticalGradient(
                colors = if (palette.isDark) {
                    listOf(Color(0x5C74AEFF), Color(0x38588CE6))
                } else {
                    listOf(Color(0xF5FFFFFF), Color(0xD8DEECFF))
                },
            )

            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .width(88.dp)
                        .fillMaxHeight()
                        .background(auraBrush)
                        .padding(horizontal = 10.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(68.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(
                            modifier = Modifier
                                .shadow(
                                    elevation = if (palette.isDark) 14.dp else 10.dp,
                                    shape = RoundedCornerShape(26.dp),
                                    ambientColor = Color(0x331A4B8C),
                                    spotColor = Color(0x2A1A4B8C),
                                )
                                .clip(RoundedCornerShape(26.dp))
                                .background(glassShellBrush)
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .offset(y = pillOffsetY)
                                    .size(width = 56.dp, height = 54.dp)
                                    .shadow(6.dp, RoundedCornerShape(18.dp), ambientColor = Color(0x281A4B8C))
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(glassPillBrush),
                            )
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                railItems.forEachIndexed { idx, (label, icon) ->
                                    val selected = idx == activeSegment
                                    Box(
                                        modifier = Modifier
                                            .size(width = 56.dp, height = 54.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                            ) { activeSegment = idx },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = label,
                                                tint = if (selected) palette.prussianCobalt else palette.inkSecondary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) palette.prussianCobalt else palette.inkSecondary,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .shadow(8.dp, RoundedCornerShape(22.dp), ambientColor = Color(0x241A4B8C))
                                .clip(RoundedCornerShape(22.dp))
                                .background(glassShellBrush)
                                .padding(vertical = 6.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            IconButton(
                                onClick = onToggleTheme,
                                modifier = Modifier.size(40.dp).clip(CircleShape),
                            ) {
                                Icon(
                                    imageVector = if (palette.isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                    contentDescription = "切换主题",
                                    tint = palette.inkPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.size(40.dp).clip(CircleShape),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Tune,
                                    contentDescription = "系统与模型设置",
                                    tint = palette.inkPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
                WorkspaceContent(modifier = Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            // Compact Phone Layout
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "工作台",
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.inkPrimary,
                        )
                        Text(
                            text = if (settings.isAdmin) "管理员 · ${settings.displayName}" else settings.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.paperElevated),
                        ) {
                            Icon(
                                imageVector = if (palette.isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                contentDescription = "切换主题",
                                tint = palette.inkPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.paperElevated),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = "系统与模型设置",
                                tint = palette.inkPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = palette.paperRecessed,
                        border = BorderStroke(1.dp, palette.hairline),
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(3.dp),
                        ) {
                            val segWidth = maxWidth / segments.size
                            val offsetX by animateDpAsState(
                                targetValue = segWidth * activeSegment,
                                animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
                                label = "seg_slide",
                            )

                            Box(
                                modifier = Modifier
                                    .offset(x = offsetX)
                                    .width(segWidth)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(palette.paperElevated),
                            )

                            Row(modifier = Modifier.fillMaxSize()) {
                                segments.forEachIndexed { idx, label ->
                                    val selected = idx == activeSegment
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = { activeSegment = idx },
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = if (idx == 3 && mistakes.isNotEmpty()) "$label(${mistakes.size})" else label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) palette.inkPrimary else palette.inkSecondary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = palette.hairline.copy(alpha = 0.7f))
                WorkspaceContent(modifier = Modifier.weight(1f))
            }
        }
    }
}
