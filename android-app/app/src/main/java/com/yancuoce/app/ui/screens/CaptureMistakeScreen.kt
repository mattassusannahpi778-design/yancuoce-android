package com.yancuoce.app.ui.screens

import android.Manifest
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.yancuoce.app.ui.components.InteractivePhotoCropDialog
import com.yancuoce.app.ui.components.LatexMathView
import com.yancuoce.app.ui.components.SealStampCollectButton
import com.yancuoce.app.ui.theme.LocalEditorialColors
import java.io.File

@Composable
fun CaptureMistakeScreen(
    isOcrBusy: Boolean,
    isCollecting: Boolean,
    onRunOcr: (Bitmap, String, (String, String, String, Bitmap?) -> Unit) -> Unit,
    onCollectMistake: (String, String, String, String, Bitmap?, () -> Unit) -> Unit,
) {
    val palette = LocalEditorialColors.current
    val context = LocalContext.current

    var subject by remember { mutableStateOf("考研数学") }
    var stemLatex by remember { mutableStateOf("") }
    var wrongNote by remember { mutableStateOf("") }
    var answerLatex by remember { mutableStateOf("") }
    var diagramHint by remember { mutableStateOf("") }
    var showLivePreview by remember { mutableStateOf(true) }

    var pendingCropBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var croppedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var extractedDiagramBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    fun decodeSampledBitmap(uri: Uri, maxDim: Int = 2048): Bitmap? = runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        var sample = 1
        while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
    }.getOrNull()

    val openDocumentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            decodeSampledBitmap(uri)?.let { bmp -> pendingCropBitmap = bmp }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            decodeSampledBitmap(uri)?.let { bmp -> pendingCropBitmap = bmp }
        }
    }

    fun launchSafeGallery() {
        runCatching {
            galleryLauncher.launch("image/*")
        }.onFailure {
            runCatching {
                openDocumentLauncher.launch(arrayOf("image/*"))
            }.onFailure {
                Toast.makeText(context, "未找到可用的相册或文件选择器", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) {
            decodeSampledBitmap(uri)?.let { bmp -> pendingCropBitmap = bmp }
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            Toast.makeText(context, "未授予相机权限，已切换为相册选图", Toast.LENGTH_SHORT).show()
            launchSafeGallery()
            return@rememberLauncherForActivityResult
        }
        val captureIntent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        val hasCameraApp = captureIntent.resolveActivity(context.packageManager) != null
        if (!hasCameraApp) {
            Toast.makeText(context, "当前设备/模拟器未安装系统相机，已自动切换为相册选图", Toast.LENGTH_SHORT).show()
            launchSafeGallery()
            return@rememberLauncherForActivityResult
        }
        runCatching {
            val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
            val photoFile = File(dir, "cap_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        }.onFailure {
            Toast.makeText(context, "唤起相机失败，已切换为相册选图", Toast.LENGTH_SHORT).show()
            launchSafeGallery()
        }
    }

    val subjects = listOf("考研数学", "线性代数", "408 计算机专业基础", "考研英语/政治")
    val quickFormulas = listOf(
        "二重积分" to " \$\\iint_D f(x,y)\\,dx\\,dy\$ ",
        "分式" to " \$\\frac{a}{b}\$ ",
        "偏心圆" to " \$x^2 + y^2 \\le 2x\$ ",
        "极限" to " \$\\lim_{x \\to 0}\$ ",
        "矩阵" to " \$\\begin{pmatrix} a & b \\\\ c & d \\end{pmatrix}\$ ",
        "PV信号量" to " `P(empty)` `P(mutex)` ",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paperCanvas)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            "拍照或相册裁切识图（通道一提取公式与配图），收藏后由通道二精准归类",
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary,
        )

        // Camera & Gallery Capture Deck
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                onClick = { cameraPermLauncher.launch(Manifest.permission.CAMERA) },
                modifier = Modifier.weight(1f).height(88.dp),
                shape = RoundedCornerShape(14.dp),
                color = palette.paperElevated,
                border = BorderStroke(1.dp, palette.prussianCobalt.copy(alpha = 0.4f)),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Outlined.CameraAlt, contentDescription = null, tint = palette.prussianCobalt, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.height(6.dp))
                    Text("拍照裁切识题", style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
                }
            }
            Surface(
                onClick = { launchSafeGallery() },
                modifier = Modifier.weight(1f).height(88.dp),
                shape = RoundedCornerShape(14.dp),
                color = palette.paperElevated,
                border = BorderStroke(1.dp, palette.sealVermilion.copy(alpha = 0.4f)),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, tint = palette.sealVermilion, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.height(6.dp))
                    Text("相册截图裁切", style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
                }
            }
        }

        // Extracted diagram / cropped photo preview & OCR progress
        val previewBmp = extractedDiagramBitmap ?: croppedBitmap
        if (previewBmp != null || isOcrBusy) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.paperElevated,
                border = BorderStroke(1.dp, palette.hairline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (extractedDiagramBitmap != null) {
                        Text(
                            text = "已自动提取原题配图",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.jadeMastery,
                        )
                    }
                    previewBmp?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "题目配图预览",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(8.dp)),
                        )
                    }
                    if (isOcrBusy) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("通道一多模态模型正在还原公式与提取配图…", style = MaterialTheme.typography.bodySmall, color = palette.prussianCobalt)
                        }
                    } else if (diagramHint.isNotBlank()) {
                        Text(diagramHint, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                    }
                }
            }
        }

        // Subject selector
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(subjects) { s ->
                FilterChip(
                    selected = subject == s,
                    onClick = { subject = s },
                    label = { Text(s, style = MaterialTheme.typography.labelMedium) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.inkPrimary,
                        selectedLabelColor = palette.paperElevated,
                        containerColor = palette.paperElevated,
                        labelColor = palette.inkSecondary,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = subject == s,
                        borderColor = palette.hairline,
                        selectedBorderColor = palette.inkPrimary,
                    ),
                )
            }
        }

        // Quick LaTeX formula chips + demo preset
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("快捷插入公式", style = MaterialTheme.typography.labelMedium, color = palette.inkSecondary)
            OutlinedButton(
                onClick = {
                    subject = "考研数学"
                    stemLatex = "计算二重积分 \$I = \\iint_D (2x - y)\\,dx\\,dy\$，其中 \$D = \\{(x,y) \\mid x^2 + y^2 \\le 4x\\}\$。"
                    wrongNote = "极坐标上限又忘记乘 cos(theta)"
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                shape = RoundedCornerShape(6.dp),
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("填入示例偏心圆题", style = MaterialTheme.typography.labelSmall)
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(quickFormulas) { (label, snippet) ->
                Surface(
                    onClick = { stemLatex += snippet },
                    shape = RoundedCornerShape(6.dp),
                    color = palette.paperElevated,
                    border = BorderStroke(1.dp, palette.hairline),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.prussianCobalt,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // Stem LaTeX editor
        OutlinedTextField(
            value = stemLatex,
            onValueChange = { stemLatex = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("错题题干（支持 Markdown 与 \$LaTeX\$ 公式）") },
            placeholder = { Text("粘贴题干，或点击上方拍照/相册自动识别…") },
            minLines = 4,
        )

        // Live KaTeX Preview toggle & box
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("离线 KaTeX 实时公式渲染预览", style = MaterialTheme.typography.labelMedium, color = palette.inkSecondary)
            Switch(checked = showLivePreview, onCheckedChange = { showLivePreview = it })
        }

        if (showLivePreview && stemLatex.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.paperElevated,
                border = BorderStroke(1.dp, palette.hairline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(modifier = Modifier.padding(14.dp)) {
                    LatexMathView(content = stemLatex, fontSizePx = 15)
                }
            }
        }

        OutlinedTextField(
            value = wrongNote,
            onValueChange = { wrongNote = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("我的失误原因与卡壳点（强烈推荐填写）") },
            placeholder = { Text("写下当时错在哪一步，AI 将结合它生成专属错因诊断") },
            minLines = 2,
        )

        OutlinedTextField(
            value = answerLatex,
            onValueChange = { answerLatex = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("标准答案（选填，留空则由 AI 生成分步解析）") },
            singleLine = true,
        )

        SealStampCollectButton(
            isLoading = isCollecting,
            onClick = {
                onCollectMistake(subject, stemLatex, wrongNote, answerLatex, extractedDiagramBitmap ?: croppedBitmap) {
                    stemLatex = ""
                    wrongNote = ""
                    answerLatex = ""
                    diagramHint = ""
                    croppedBitmap = null
                    extractedDiagramBitmap = null
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(24.dp))
    }

    pendingCropBitmap?.let { bmp ->
        InteractivePhotoCropDialog(
            sourceBitmap = bmp,
            onCancel = { pendingCropBitmap = null },
            onCropped = { cropped ->
                pendingCropBitmap = null
                croppedBitmap = cropped
                extractedDiagramBitmap = null
                onRunOcr(cropped, subject) { detectedSubj, extractedStem, note, diagramBmp ->
                    if (detectedSubj.isNotBlank()) subject = detectedSubj
                    if (extractedStem.isNotBlank()) stemLatex = extractedStem
                    diagramHint = note
                    extractedDiagramBitmap = diagramBmp
                }
            },
        )
    }
}
