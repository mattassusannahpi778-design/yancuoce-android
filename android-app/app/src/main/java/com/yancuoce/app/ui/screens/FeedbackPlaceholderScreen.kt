package com.yancuoce.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.yancuoce.app.data.prefs.UserSettings
import com.yancuoce.app.ui.theme.LocalEditorialColors

/**
 * Page 1 (Tab 1) — Clean minimalist canvas reserved for the user's upcoming custom feedback/stats demo
 * (study records, achievements, duration, etc. backed by cloud user account data).
 */
@Composable
fun FeedbackPlaceholderScreen(
    settings: UserSettings,
) {
    val palette = LocalEditorialColors.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paperCanvas)
            .padding(horizontal = 28.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "研错策",
                style = MaterialTheme.typography.displaySmall,
                color = palette.inkPrimary,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "${settings.displayName} · 数据反馈页预留区",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "待接入你的定制 Demo（学习记录 · 成就 · 时长）",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkMuted,
            )
        }
    }
}
