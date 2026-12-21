package com.yancuoce.app.system

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.yancuoce.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

@Serializable
data class OtaReleaseManifest(
    val versionCode: Int,
    val versionName: String,
    val releaseDate: String = "",
    val mandatory: Boolean = false,
    val changelog: List<String> = emptyList(),
    val sha256: String = "",
    val fileSizeBytes: Long = 0L,
    val downloadUrls: List<String> = emptyList(),
)

sealed interface OtaCheckResult {
    data class UpdateAvailable(val manifest: OtaReleaseManifest, val sourceUsed: String) : OtaCheckResult
    data class UpToDate(val currentVersionName: String, val remoteVersionName: String) : OtaCheckResult
    data class Failed(val reason: String) : OtaCheckResult
}

sealed interface OtaDownloadState {
    data class Connecting(val mirrorHost: String) : OtaDownloadState
    data class Downloading(
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val mirrorHost: String,
        val speedBytesPerSec: Long = 0L,
    ) : OtaDownloadState
    data object VerifyingChecksum : OtaDownloadState
    data class ReadyToInstall(val apkFile: File) : OtaDownloadState
    data class Error(val message: String) : OtaDownloadState
}

/**
 * Self-Updating In-App OTA Engine:
 *  - Checks GitHub Releases `version.json` with automatic domestic acceleration mirror fallback
 *    (ghfast.top / gh-proxy.com) + Cloud Backend `/api/v1/ota/latest` fallback
 *  - Streams signed APK with progress bar
 *  - Enforces SHA-256 checksum integrity verification
 *  - Triggers system package installer via FileProvider (seamless in-place upgrade!)
 */
class OtaUpdateManager {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val domesticMirrors = listOf(
        "https://ghfast.top/",
        "https://gh-proxy.com/",
    )

    fun buildCandidateUrls(primaryUrl: String, cloudBaseUrl: String): List<String> {
        val candidates = mutableListOf<String>()
        val clean = primaryUrl.trim()
        val cleanCloud = cloudBaseUrl.trim().trimEnd('/')
        // Prioritize self-hosted HTTPS cloud server FIRST for instant (<200ms) checks on Mainland China networks
        if (cleanCloud.isNotBlank()) {
            candidates += "$cleanCloud/api/v1/ota/latest"
        }
        if (clean.isNotBlank()) {
            if (clean.startsWith("https://github.com/")) {
                domesticMirrors.forEach { prefix -> candidates += "$prefix$clean" }
                candidates += clean
            } else {
                candidates += clean
            }
        }
        return candidates.distinct()
    }

    suspend fun checkForUpdate(
        primaryManifestUrl: String,
        cloudBaseUrl: String,
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
        currentVersionName: String = BuildConfig.VERSION_NAME,
    ): OtaCheckResult = withContext(Dispatchers.IO) {
        val candidates = buildCandidateUrls(primaryManifestUrl, cloudBaseUrl)
        var lastError = "未配置更新源"
        for (url in candidates) {
            try {
                val req = Request.Builder().url(url).get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        lastError = "HTTP ${resp.code} ($url)"
                        return@use
                    }
                    val body = resp.body?.string().orEmpty()
                    val manifest = json.decodeFromString<OtaReleaseManifest>(body)
                    return@withContext if (manifest.versionCode > currentVersionCode) {
                        OtaCheckResult.UpdateAvailable(manifest, url)
                    } else {
                        OtaCheckResult.UpToDate(currentVersionName, manifest.versionName)
                    }
                }
            } catch (e: Exception) {
                lastError = "${e.javaClass.simpleName}: ${e.message?.take(80)}"
            }
        }
        OtaCheckResult.Failed("所有更新源均暂不可达（$lastError）")
    }

    fun downloadAndVerifyApk(
        context: Context,
        manifest: OtaReleaseManifest,
    ): Flow<OtaDownloadState> = flow {
        val cacheDir = File(context.cacheDir, "ota_updates").apply { mkdirs() }
        val targetApk = File(cacheDir, "yancuoce_v${manifest.versionName}_${manifest.versionCode}.apk")

        val urlsToTry = manifest.downloadUrls.flatMap { raw ->
            if (raw.startsWith("https://github.com/")) {
                // On Mainland China 5G, try fast domestic mirror first, then direct GitHub
                domesticMirrors.map { "$it$raw" } + listOf(raw)
            } else {
                listOf(raw)
            }
        }.distinct()

        if (urlsToTry.isEmpty()) {
            emit(OtaDownloadState.Error("发布清单中未包含有效的 APK 下载地址"))
            return@flow
        }

        var downloadedOk = false
        var lastError = "下载失败"

        for (url in urlsToTry) {
            try {
                val host = runCatching { Uri.parse(url).host ?: url }.getOrDefault(url)
                emit(OtaDownloadState.Connecting(host))
                val req = Request.Builder().url(url).get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        lastError = "镜像 $host 返回 HTTP ${resp.code}"
                        return@use
                    }
                    val body = resp.body ?: return@use
                    val total = body.contentLength().takeIf { it > 0 } ?: manifest.fileSizeBytes
                    var downloaded = 0L
                    val buf = ByteArray(32 * 1024)
                    val startNs = System.nanoTime()
                    var lastEmitNs = 0L
                    // Immediately show 0% progress bar the moment HTTP 200 headers arrive
                    emit(OtaDownloadState.Downloading(0f, 0L, total, host, 0L))
                    body.byteStream().use { input ->
                        FileOutputStream(targetApk).use { output ->
                            while (true) {
                                val read = input.read(buf)
                                if (read == -1) break
                                output.write(buf, 0, read)
                                downloaded += read
                                val nowNs = System.nanoTime()
                                val shouldEmit = (nowNs - lastEmitNs) >= 80_000_000L || (total > 0 && downloaded >= total)
                                if (shouldEmit) {
                                    lastEmitNs = nowNs
                                    val elapsedSec = ((nowNs - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
                                    val speed = (downloaded / elapsedSec).toLong()
                                    val progress = if (total > 0) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                                    emit(OtaDownloadState.Downloading(progress, downloaded, total, host, speed))
                                }
                            }
                        }
                    }
                    val finalElapsed = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
                    emit(
                        OtaDownloadState.Downloading(
                            progress = 1f,
                            downloadedBytes = downloaded,
                            totalBytes = if (total > 0) total else downloaded,
                            mirrorHost = host,
                            speedBytesPerSec = (downloaded / finalElapsed).toLong(),
                        )
                    )
                    downloadedOk = true
                }
                if (downloadedOk) break
            } catch (e: Exception) {
                lastError = "${e.message?.take(80)}"
                targetApk.delete()
            }
        }

        if (!downloadedOk || !targetApk.exists()) {
            emit(OtaDownloadState.Error("APK 下载失败：$lastError"))
            return@flow
        }

        emit(OtaDownloadState.VerifyingChecksum)
        if (manifest.sha256.isNotBlank()) {
            val actualSha = computeSha256(targetApk)
            if (!actualSha.equals(manifest.sha256.trim(), ignoreCase = true)) {
                targetApk.delete()
                emit(OtaDownloadState.Error("安装包 SHA-256 完整性校验失败，已自动清理以防篡改"))
                return@flow
            }
        }

        emit(OtaDownloadState.ReadyToInstall(targetApk))
    }.flowOn(Dispatchers.IO)

    fun computeSha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val r = input.read(buf)
                if (r == -1) break
                md.update(buf, 0, r)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun launchApkInstall(context: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permIntent)
            return false
        }
        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
        return true
    }
}
