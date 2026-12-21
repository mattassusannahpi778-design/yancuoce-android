package com.yancuoce.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.yancuoce.app.ui.theme.LocalEditorialColors
import kotlin.math.roundToInt

/**
 * Silky 2-Tab Floating Capsule Dock:
 * - Real-time pager-coupled indicator (`pageFraction` in 0f..1f) so both taps AND horizontal
 *   swipes glide the inner capsule smoothly with zero frame jumps.
 * - Subtle tactile haptic tick + micro scale spring on selection.
 * - Restraint & craftsmanship: floating centered pill, 1dp hairline border, soft ambient depth.
 */
@Composable
fun SilkyTwoTabDock(
    selectedIndex: Int,
    pageFraction: Float, // continuous 0f..1f from HorizontalPager
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalEditorialColors.current
    val haptic = LocalHapticFeedback.current

    val smoothFraction by animateFloatAsState(
        targetValue = pageFraction.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = 460f,
        ),
        label = "dock_slide",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 14.dp, top = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .width(236.dp)
                .height(56.dp)
                .shadow(
                    elevation = if (palette.isDark) 14.dp else 10.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.14f),
                    spotColor = Color.Black.copy(alpha = 0.16f),
                ),
            shape = CircleShape,
            color = palette.paperElevated.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, palette.hairline),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(5.dp),
            ) {
                val tabWidthPx = constraints.maxWidth / 2f
                val tabWidthDp = maxWidth / 2

                // Sliding active pill indicator
                Box(
                    modifier = Modifier
                        .offset { IntOffset((smoothFraction * tabWidthPx).roundToInt(), 0) }
                        .width(tabWidthDp)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(palette.inkPrimary),
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    DockTabItem(
                        label = "反馈",
                        icon = Icons.Outlined.AutoGraph,
                        selected = selectedIndex == 0,
                        activeContentColor = palette.paperElevated,
                        inactiveContentColor = palette.inkSecondary,
                        onClick = {
                            if (selectedIndex != 0) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(0)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    DockTabItem(
                        label = "功能",
                        icon = Icons.Outlined.GridView,
                        selected = selectedIndex == 1,
                        activeContentColor = palette.paperElevated,
                        inactiveContentColor = palette.inkSecondary,
                        onClick = {
                            if (selectedIndex != 1) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(1)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DockTabItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    activeContentColor: Color,
    inactiveContentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor by animateColorAsState(
        targetValue = if (selected) activeContentColor else inactiveContentColor,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dock_tint",
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.0f else 0.94f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "dock_scale",
    )

    Row(
        modifier = modifier
            .fillMaxHeight()
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .scale(scale),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
        )
    }
}
