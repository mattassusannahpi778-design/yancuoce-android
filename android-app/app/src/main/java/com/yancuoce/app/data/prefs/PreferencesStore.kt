package com.yancuoce.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.yancuoce.app.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "yancuoce_prefs")

enum class ThemeMode { LIGHT, DARK, SYSTEM }

enum class LlmProviderPreset(
    val displayName: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val defaultVisionModel: String,
) {
    CLOUD_MANAGED(
        "云端中转统一调度（推荐）",
        "",
        "deepseek-chat",
        "qwen-vl-max",
    ),
    DEEPSEEK(
        "DeepSeek 官方接口",
        "https://api.deepseek.com/v1",
        "deepseek-chat",
        "deepseek-chat",
    ),
    QWEN_VL(
        "通义千问 Qwen-VL（国内直连识图）",
        "https://dashscope.aliyuncs.com/compatible-mode/v1",
        "qwen-plus",
        "qwen-vl-max",
    ),
    ZHIPU_GLM(
        "智谱 GLM-4V（国内直连识图）",
        "https://open.bigmodel.cn/api/paas/v4",
        "glm-4-plus",
        "glm-4v-plus",
    ),
    GEMINI(
        "Google Gemini 多模态",
        "https://generativelanguage.googleapis.com/v1beta/openai",
        "gemini-2.5-flash",
        "gemini-2.5-flash",
    ),
    CUSTOM(
        "自定义 OpenAI 兼容接口",
        "https://api.openai.com/v1",
        "gpt-4o-mini",
        "gpt-4o",
    ),
}

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val cloudBaseUrl: String = BuildConfig.DEFAULT_CLOUD_URL,
    val authToken: String = "",
    val username: String = "",
    val displayName: String = "考研行者",
    val targetExam: String = "考研数学二 + 408",
    val userRole: String = "user", // admin | user
    val llmPreset: LlmProviderPreset = LlmProviderPreset.CLOUD_MANAGED,
    val llmApiKey: String = "",
    val llmBaseUrl: String = LlmProviderPreset.DEEPSEEK.defaultBaseUrl,
    val llmModel: String = LlmProviderPreset.DEEPSEEK.defaultModel,
    val llmVisionModel: String = LlmProviderPreset.QWEN_VL.defaultVisionModel,
    val otaManifestUrl: String = BuildConfig.OTA_MANIFEST_URL,
    val lastSyncEpochMs: Long = 0L,
    val examCategory: String = "考研", // 考研 | 高考 | 自定义
    val targetSchool: String = "", // 用户自行填写的目标大学/学校（默认留空，不预填任何名校）
    val examTargetDate: String = "", // empty -> auto next upcoming 考研/高考 date; or user-set YYYY-MM-DD
    val dioramaWeatherMode: String = "auto", // auto | storm | calm
    val onlineDailySecondsJson: String = "{}", // {"2026-12-21": 420, ...} 自动统计的真实前台在线秒数
) {
    val isLoggedIn: Boolean get() = authToken.isNotBlank()
    val isAdmin: Boolean get() = userRole == "admin"
}

class PreferencesStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CLOUD_BASE_URL = stringPreferencesKey("cloud_base_url")
        val AUTH_TOKEN = stringPreferencesKey("auth_token")
        val USERNAME = stringPreferencesKey("username")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val TARGET_EXAM = stringPreferencesKey("target_exam")
        val USER_ROLE = stringPreferencesKey("user_role")
        val LLM_PRESET = stringPreferencesKey("llm_preset")
        val LLM_API_KEY = stringPreferencesKey("llm_api_key")
        val LLM_BASE_URL = stringPreferencesKey("llm_base_url")
        val LLM_MODEL = stringPreferencesKey("llm_model")
        val LLM_VISION_MODEL = stringPreferencesKey("llm_vision_model")
        val OTA_MANIFEST_URL = stringPreferencesKey("ota_manifest_url")
        val LAST_SYNC_MS = longPreferencesKey("last_sync_ms")
        val EXAM_CATEGORY = stringPreferencesKey("exam_category")
        val TARGET_SCHOOL = stringPreferencesKey("target_school")
        val EXAM_TARGET_DATE = stringPreferencesKey("exam_target_date")
        val DIORAMA_WEATHER_MODE = stringPreferencesKey("diorama_weather_mode")
        val ONLINE_DAILY_SECONDS_JSON = stringPreferencesKey("online_daily_seconds_json")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { p: Preferences ->
        val rawCloudUrl = p[Keys.CLOUD_BASE_URL] ?: BuildConfig.DEFAULT_CLOUD_URL
        // Auto-migrate any legacy raw IP / loopback URL to the clean HTTPS domain
        val cleanCloudUrl = if (
            rawCloudUrl.startsWith("http://127.0.0.1") ||
            rawCloudUrl.startsWith("http://10.0.2.2") ||
            rawCloudUrl.startsWith("http://172.") ||
            rawCloudUrl.startsWith("http://202.")
        ) {
            BuildConfig.DEFAULT_CLOUD_URL
        } else {
            rawCloudUrl
        }
        UserSettings(
            themeMode = runCatching {
                ThemeMode.valueOf(p[Keys.THEME_MODE] ?: ThemeMode.LIGHT.name)
            }.getOrDefault(ThemeMode.LIGHT),
            cloudBaseUrl = cleanCloudUrl,
            authToken = p[Keys.AUTH_TOKEN] ?: "",
            username = p[Keys.USERNAME] ?: "",
            displayName = p[Keys.DISPLAY_NAME] ?: "考研行者",
            targetExam = p[Keys.TARGET_EXAM] ?: "考研数学二 + 408",
            userRole = p[Keys.USER_ROLE] ?: "user",
            llmPreset = runCatching {
                LlmProviderPreset.valueOf(p[Keys.LLM_PRESET] ?: LlmProviderPreset.CLOUD_MANAGED.name)
            }.getOrDefault(LlmProviderPreset.CLOUD_MANAGED),
            llmApiKey = p[Keys.LLM_API_KEY] ?: "",
            llmBaseUrl = p[Keys.LLM_BASE_URL] ?: LlmProviderPreset.DEEPSEEK.defaultBaseUrl,
            llmModel = p[Keys.LLM_MODEL] ?: LlmProviderPreset.DEEPSEEK.defaultModel,
            llmVisionModel = p[Keys.LLM_VISION_MODEL] ?: LlmProviderPreset.QWEN_VL.defaultVisionModel,
            otaManifestUrl = p[Keys.OTA_MANIFEST_URL] ?: BuildConfig.OTA_MANIFEST_URL,
            lastSyncEpochMs = p[Keys.LAST_SYNC_MS] ?: 0L,
            examCategory = p[Keys.EXAM_CATEGORY] ?: "考研",
            targetSchool = (p[Keys.TARGET_SCHOOL] ?: "").let { raw ->
                if (raw == "清华大学" || raw == "目标院校未设置") "" else raw
            },
            examTargetDate = p[Keys.EXAM_TARGET_DATE] ?: "",
            dioramaWeatherMode = p[Keys.DIORAMA_WEATHER_MODE] ?: "auto",
            onlineDailySecondsJson = p[Keys.ONLINE_DAILY_SECONDS_JSON] ?: "{}",
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun saveAuth(token: String, username: String, displayName: String, targetExam: String, role: String = "user") {
        context.dataStore.edit {
            it[Keys.AUTH_TOKEN] = token
            it[Keys.USERNAME] = username
            it[Keys.DISPLAY_NAME] = displayName
            it[Keys.TARGET_EXAM] = targetExam
            it[Keys.USER_ROLE] = role
        }
    }

    suspend fun clearAuth() {
        context.dataStore.edit {
            it[Keys.AUTH_TOKEN] = ""
            it[Keys.USERNAME] = ""
            it[Keys.USER_ROLE] = "user"
        }
    }

    suspend fun saveCloudConfig(cloudBaseUrl: String, otaManifestUrl: String) {
        context.dataStore.edit {
            it[Keys.CLOUD_BASE_URL] = cloudBaseUrl.trim().trimEnd('/')
            it[Keys.OTA_MANIFEST_URL] = otaManifestUrl.trim()
        }
    }

    suspend fun saveLlmConfig(
        preset: LlmProviderPreset,
        apiKey: String,
        baseUrl: String,
        model: String,
        visionModel: String,
    ) {
        context.dataStore.edit {
            it[Keys.LLM_PRESET] = preset.name
            it[Keys.LLM_API_KEY] = apiKey.trim()
            it[Keys.LLM_BASE_URL] = baseUrl.trim().trimEnd('/')
            it[Keys.LLM_MODEL] = model.trim()
            it[Keys.LLM_VISION_MODEL] = visionModel.trim()
        }
    }

    suspend fun updateLastSync(epochMs: Long) {
        context.dataStore.edit { it[Keys.LAST_SYNC_MS] = epochMs }
    }

    suspend fun saveExamGoal(category: String, targetSchool: String, targetDateIso: String) {
        context.dataStore.edit {
            it[Keys.EXAM_CATEGORY] = category.trim().ifBlank { "考研" }
            it[Keys.TARGET_SCHOOL] = targetSchool.trim().ifBlank { "目标院校" }
            it[Keys.EXAM_TARGET_DATE] = targetDateIso.trim()
        }
    }

    suspend fun setDioramaWeatherMode(mode: String) {
        context.dataStore.edit { it[Keys.DIORAMA_WEATHER_MODE] = mode }
    }

    suspend fun addOnlineSeconds(dateIso: String, deltaSec: Int) {
        if (deltaSec <= 0) return
        context.dataStore.edit { prefs ->
            val raw = prefs[Keys.ONLINE_DAILY_SECONDS_JSON] ?: "{}"
            val map = runCatching {
                val obj = org.json.JSONObject(raw)
                val out = linkedMapOf<String, Int>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    out[k] = obj.optInt(k, 0)
                }
                out
            }.getOrDefault(linkedMapOf())
            map[dateIso] = (map[dateIso] ?: 0) + deltaSec
            // Strictly retain ALL multi-year history without pruning!
            val nextJson = org.json.JSONObject().apply {
                map.entries.sortedBy { it.key }.forEach { (k, v) -> put(k, v) }
            }.toString()
            prefs[Keys.ONLINE_DAILY_SECONDS_JSON] = nextJson
        }
    }
}
