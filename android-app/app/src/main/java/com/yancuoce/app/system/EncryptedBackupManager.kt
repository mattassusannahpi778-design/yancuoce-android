package com.yancuoce.app.system

import android.content.Context
import android.util.Base64
import com.yancuoce.app.data.local.AppDatabase
import com.yancuoce.app.data.local.MistakeEntity
import com.yancuoce.app.data.local.ReviewLogEntity
import com.yancuoce.app.data.local.StudyDailyStatEntity
import com.yancuoce.app.data.local.TaxonomyNodeEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@Serializable
data class BackupPayload(
    val formatVersion: Int = 2,
    val exportedAtEpochMs: Long,
    val taxonomyNodes: List<TaxonomyNodeEntity>,
    val mistakes: List<MistakeEntity>,
    val reviewLogs: List<ReviewLogEntity>,
    val studyDailyStats: List<StudyDailyStatEntity> = emptyList(),
)

@Serializable
private data class EncryptedEnvelope(
    val magic: String = "YANCUOCE_ENC_V1",
    val saltB64: String,
    val ivB64: String,
    val ciphertextB64: String,
)

/**
 * Local Privacy Vault: AES-256-GCM + PBKDF2-HMAC-SHA256 (120,000 iterations) encrypted `.yccbak` export & restore.
 */
object EncryptedBackupManager {
    private val json = Json { ignoreUnknownKeys = true }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, 120_000, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }

    suspend fun exportEncryptedBackup(
        context: Context,
        db: AppDatabase,
        passphrase: String,
    ): File = withContext(Dispatchers.IO) {
        require(passphrase.length >= 6) { "备份密码至少需要 6 位字符" }
        val payload = BackupPayload(
            exportedAtEpochMs = System.currentTimeMillis(),
            taxonomyNodes = db.taxonomyDao().getAllNodesOnce(),
            mistakes = db.mistakeDao().getAllOnce(),
            reviewLogs = db.reviewLogDao().getAllOnce(),
            studyDailyStats = db.studyDailyStatDao().getAllOnce(),
        )
        val plaintext = json.encodeToString(payload).toByteArray(Charsets.UTF_8)

        val rng = SecureRandom()
        val salt = ByteArray(16).also { rng.nextBytes(it) }
        val iv = ByteArray(12).also { rng.nextBytes(it) }
        val key = deriveKey(passphrase, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val ciphertext = cipher.doFinal(plaintext)

        val envelope = EncryptedEnvelope(
            saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP),
            ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP),
            ciphertextB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP),
        )

        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        val file = File(dir, "yancuoce_vault_${System.currentTimeMillis()}.yccbak")
        file.writeText(json.encodeToString(envelope), Charsets.UTF_8)
        file
    }

    suspend fun restoreEncryptedBackup(
        db: AppDatabase,
        backupFile: File,
        passphrase: String,
    ): Pair<Int, Int> = withContext(Dispatchers.IO) {
        val envelope = json.decodeFromString<EncryptedEnvelope>(backupFile.readText(Charsets.UTF_8))
        require(envelope.magic == "YANCUOCE_ENC_V1") { "无效的研错策加密备份文件" }

        val salt = Base64.decode(envelope.saltB64, Base64.NO_WRAP)
        val iv = Base64.decode(envelope.ivB64, Base64.NO_WRAP)
        val ciphertext = Base64.decode(envelope.ciphertextB64, Base64.NO_WRAP)
        val key = deriveKey(passphrase, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        val plaintext = try {
            cipher.doFinal(ciphertext)
        } catch (e: Exception) {
            throw IllegalArgumentException("解密失败：密码错误或备份文件已损坏")
        }

        val payload = json.decodeFromString<BackupPayload>(String(plaintext, Charsets.UTF_8))
        db.taxonomyDao().upsertAll(payload.taxonomyNodes)
        db.mistakeDao().upsertAll(payload.mistakes)
        db.reviewLogDao().upsertAll(payload.reviewLogs)
        if (payload.studyDailyStats.isNotEmpty()) {
            db.studyDailyStatDao().upsertAll(payload.studyDailyStats)
        }
        payload.mistakes.size to payload.taxonomyNodes.size
    }
}
