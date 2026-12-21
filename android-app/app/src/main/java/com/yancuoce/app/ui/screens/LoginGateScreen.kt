package com.yancuoce.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.yancuoce.app.ui.theme.LocalEditorialColors

/**
 * Mandatory Account Login / Registration Gate.
 * Regular users sign in to sync mistakes & call managed Dual-LLM APIs;
 * Admin accounts unlock the Cloud Dual-Model Hot-Swap Console.
 */
@Composable
fun LoginGateScreen(
    defaultCloudUrl: String,
    isBusy: Boolean,
    errorHint: String?,
    onSaveCloudUrl: (String) -> Unit,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String, String, String) -> Unit,
) {
    val palette = LocalEditorialColors.current
    var isRegisterMode by remember { mutableStateOf(false) }
    var account by remember { mutableStateOf("admin") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("admin123456") }
    var targetExam by remember { mutableStateOf("考研数学二 + 408") }
    var cloudUrl by remember(defaultCloudUrl) { mutableStateOf(defaultCloudUrl) }
    var showServerField by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paperCanvas)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "KAOYAN MISTAKE INTELLIGENCE",
            style = MaterialTheme.typography.labelSmall,
            color = palette.prussianCobalt,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "研错策",
            style = MaterialTheme.typography.displaySmall,
            color = palette.inkPrimary,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "登录后开启云端双模型引擎（视觉图文识题 + 三级考点归类预警）与多端同步。",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.inkSecondary,
        )

        Spacer(Modifier.height(24.dp))

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = palette.paperElevated,
            border = BorderStroke(1.dp, palette.hairline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isRegisterMode) "注册新账号" else "账号登录",
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.inkPrimary,
                    )
                    TextButton(onClick = { isRegisterMode = !isRegisterMode }) {
                        Text(
                            text = if (isRegisterMode) "已有账号？去登录" else "没有账号？去注册",
                            color = palette.prussianCobalt,
                        )
                    }
                }

                OutlinedTextField(
                    value = account,
                    onValueChange = { account = it },
                    label = { Text(if (isRegisterMode) "用户名" else "用户名或邮箱") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (isRegisterMode) {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("邮箱") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = targetExam,
                        onValueChange = { targetExam = it },
                        label = { Text("考研目标科目") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("密码（至少 6 位）") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (showServerField) {
                    OutlinedTextField(
                        value = cloudUrl,
                        onValueChange = { cloudUrl = it },
                        label = { Text("云端后端地址") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (!errorHint.isNullOrBlank()) {
                    Text(
                        text = errorHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.sealVermilion,
                    )
                }

                Button(
                    onClick = {
                        onSaveCloudUrl(cloudUrl)
                        if (isRegisterMode) {
                            onRegister(account, email, password, targetExam)
                        } else {
                            onLogin(account, password)
                        }
                    },
                    enabled = !isBusy && account.isNotBlank() && password.length >= 6,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.prussianCobalt),
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("正在验证账号并连接云端…")
                    } else {
                        Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isRegisterMode) "注册并进入研错策" else "安全登录")
                    }
                }

                HorizontalDivider(color = palette.hairline)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.AdminPanelSettings,
                            contentDescription = null,
                            tint = palette.inkMuted,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "管理员：admin / admin123456",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted,
                        )
                    }
                    TextButton(onClick = { showServerField = !showServerField }) {
                        Text(
                            text = if (showServerField) "隐藏服务器" else "服务器设置",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        }
    }
}
