package com.yancuoce.app.network

import com.yancuoce.app.BuildConfig
import com.yancuoce.app.data.local.ExamPaperEntity
import com.yancuoce.app.data.local.ExamQuestionEntity
import com.yancuoce.app.data.local.MistakeEntity
import com.yancuoce.app.data.local.ReviewLogEntity
import com.yancuoce.app.data.local.StudyDailyStatEntity
import com.yancuoce.app.data.local.TaxonomyNodeEntity
import com.yancuoce.app.data.prefs.LlmProviderPreset
import com.yancuoce.app.data.prefs.UserSettings
import com.yancuoce.app.domain.ClassificationDraft
import com.yancuoce.app.domain.DiagnosisDraft
import com.yancuoce.app.domain.TaxonomyEngine
import com.yancuoce.app.domain.VariantProblemDraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

data class AuthResponse(
    val accessToken: String,
    val username: String,
    val displayName: String,
    val targetExam: String,
    val role: String,
)

data class AdminChatModelEntry(
    val model: String,
    val label: String = model,
    val description: String = "",
    val thinkingLevel: String = "default",
)

data class CloudChatModelOption(
    val model: String,
    val label: String = model,
    val description: String = "",
    val thinkingLevel: String = "default",
    val sourceChannel: String = "chat",
)

data class CloudChatModelsResponse(
    val models: List<CloudChatModelOption> = emptyList(),
    val webSearchEnabled: Boolean = false,
)

data class CloudChatSource(
    val title: String,
    val url: String,
)

data class AdminDualLlmConfig(
    val ocrBaseUrl: String = "https://dashscope.aliyuncs.com/compatible-mode/v1",
    val ocrApiKeyMasked: String = "",
    val ocrHasKey: Boolean = false,
    val ocrModel: String = "qwen-vl-max",
    val ocrThinkingLevel: String = "low",
    val ocrIncludeInChat: Boolean = true,
    val ocrModelDescription: String = "",
    val analysisBaseUrl: String = "https://api.deepseek.com/v1",
    val analysisApiKeyMasked: String = "",
    val analysisHasKey: Boolean = false,
    val analysisModel: String = "deepseek-chat",
    val analysisThinkingLevel: String = "medium",
    val chatBaseUrl: String = "",
    val chatApiKeyMasked: String = "",
    val chatHasKey: Boolean = false,
    val chatModels: List<AdminChatModelEntry> = emptyList(),
    val tavilyApiKeyMasked: String = "",
    val tavilyHasKey: Boolean = false,
)

data class OcrExtractionResult(
    val subject: String,
    val stemLatex: String,
    val options: List<String>,
    val diagramNote: String,
    val hasDiagram: Boolean = false,
    val diagramBbox: List<Int>? = null,
    val usedLiveCloudAi: Boolean,
)

data class AnnualReportHighlight(
    val title: String,
    val metric: String,
    val note: String,
)

data class AnnualReportResult(
    val year: Int,
    val month: Int = 0,
    val reportType: String = "annual",
    val periodLabel: String = "",
    val yearKeyword: String,
    val personaTitle: String,
    val personaBadge: String,
    val headlineSummary: String,
    val timeStory: String,
    val mistakeBattleStory: String,
    val highlights: List<AnnualReportHighlight>,
    val letterToFuture: String,
    val usedLiveLlm: Boolean,
) {
    val reportKey: Int get() = year * 100 + month
}

data class CloudAiPersona(
    val id: String,
    val name: String,
    val description: String = "",
    val iconKey: String = "sparkles",
    val systemPrompt: String = "",
    val renderMode: String = "auto",
    val preferredChannel: String = "analysis",
    val temperature: Double = 0.45,
    val starterPrompts: List<String> = emptyList(),
)

data class CloudChatSession(
    val id: String,
    val personaId: String? = null,
    val title: String = "新对话",
    val pinned: Boolean = false,
    val updatedAt: String = "",
)

data class CloudChatMessage(
    val id: String,
    val sessionId: String,
    val role: String,
    val content: String,
    val imageBase64: String? = null,
    val htmlArtifact: String? = null,
    val personaName: String = "",
    val modelUsed: String = "",
    val sources: List<CloudChatSource> = emptyList(),
    val searchQueries: List<String> = emptyList(),
    val sandboxSummary: String = "",
)

data class SyncedUserProfile(
    val examCategory: String = "",
    val targetSchool: String = "",
    val examTargetDate: String = "",
    val dioramaWeatherMode: String = "",
)

data class PullSyncPayload(
    val nodes: List<TaxonomyNodeEntity>,
    val mistakes: List<MistakeEntity>,
    val studyStats: List<StudyDailyStatEntity>,
    val reviewLogs: List<ReviewLogEntity> = emptyList(),
    val userProfile: SyncedUserProfile? = null,
)

class CloudApiClient {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun Request.Builder.attachLlmHeaders(settings: UserSettings): Request.Builder {
        if (settings.llmApiKey.isNotBlank()) {
            header("X-LLM-Api-Key", settings.llmApiKey)
            header("X-LLM-Base-Url", settings.llmBaseUrl)
            header("X-LLM-Model", settings.llmModel)
            header("X-LLM-Vision-Model", settings.llmVisionModel)
        }
        return this
    }

    suspend fun register(
        cloudBaseUrl: String,
        username: String,
        email: String,
        password: String,
        targetExam: String,
    ): AuthResponse = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("username", username)
            put("email", email)
            put("password", password)
            put("display_name", username)
            put("target_exam", targetExam)
        }.toString().toRequestBody(jsonMedia)

        val req = Request.Builder()
            .url("${cloudBaseUrl.trimEnd('/')}/api/v1/auth/register")
            .post(body)
            .build()
        val respText = executeJson(req)
        parseAuthResponse(respText)
    }

    suspend fun login(cloudBaseUrl: String, account: String, password: String): AuthResponse =
        withContext(Dispatchers.IO) {
            val body = buildJsonObject {
                put("account", account)
                put("password", password)
            }.toString().toRequestBody(jsonMedia)

            val req = Request.Builder()
                .url("${cloudBaseUrl.trimEnd('/')}/api/v1/auth/login")
                .post(body)
                .build()
            val respText = executeJson(req)
            parseAuthResponse(respText)
        }

    suspend fun changePassword(
        settings: UserSettings,
        oldPassword: String,
        newPassword: String,
        newUsername: String? = null,
        displayName: String? = null,
    ): Triple<String, String, String> = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("old_password", oldPassword)
            put("new_password", newPassword)
            if (!newUsername.isNullOrBlank()) put("new_username", newUsername.trim())
            if (!displayName.isNullOrBlank()) put("display_name", displayName.trim())
        }.toString().toRequestBody(jsonMedia)
        val req = Request.Builder()
            .url("${settings.cloudBaseUrl.trimEnd('/')}/api/v1/auth/password")
            .header("Authorization", "Bearer ${settings.authToken}")
            .put(body)
            .build()
        val obj = json.parseToJsonElement(executeJson(req)).jsonObject
        val updatedToken = obj["access_token"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: settings.authToken
        val updatedUsername = obj["username"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: newUsername?.trim()?.takeIf { it.isNotBlank() }
            ?: settings.username
        val updatedDisplayName = obj["display_name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: displayName?.trim()?.takeIf { it.isNotBlank() }
            ?: settings.displayName
        Triple(updatedToken, updatedUsername, updatedDisplayName)
    }

    private fun parseAuthResponse(raw: String): AuthResponse {
        val obj = json.parseToJsonElement(raw).jsonObject
        val user = obj["user"]!!.jsonObject
        return AuthResponse(
            accessToken = obj["access_token"]!!.jsonPrimitive.content,
            username = user["username"]!!.jsonPrimitive.content,
            displayName = user["display_name"]?.jsonPrimitive?.contentOrNull ?: user["username"]!!.jsonPrimitive.content,
            targetExam = user["target_exam"]?.jsonPrimitive?.contentOrNull ?: "考研数学二 + 408",
            role = user["role"]?.jsonPrimitive?.contentOrNull ?: "user",
        )
    }

    suspend fun fetchAdminLlmConfig(settings: UserSettings): AdminDualLlmConfig = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("${settings.cloudBaseUrl.trimEnd('/')}/api/v1/admin/llm-config")
            .header("Authorization", "Bearer ${settings.authToken}")
            .get()
            .build()
        val obj = json.parseToJsonElement(executeJson(req)).jsonObject
        val chatModelList = (obj["chat_models"]?.jsonArray ?: JsonArray(emptyList())).mapNotNull { el ->
            val mObj = el.jsonObject
            val mName = mObj["model"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (mName.isBlank()) return@mapNotNull null
            AdminChatModelEntry(
                model = mName,
                label = mObj["label"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: mName,
                description = mObj["description"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                thinkingLevel = mObj["thinking_level"]?.jsonPrimitive?.contentOrNull ?: "default",
            )
        }
        AdminDualLlmConfig(
            ocrBaseUrl = obj["ocr_base_url"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            ocrApiKeyMasked = obj["ocr_api_key_masked"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            ocrHasKey = obj["ocr_has_key"]?.jsonPrimitive?.booleanOrNull ?: false,
            ocrModel = obj["ocr_model"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            ocrThinkingLevel = obj["ocr_thinking_level"]?.jsonPrimitive?.contentOrNull ?: "low",
            ocrIncludeInChat = obj["ocr_include_in_chat"]?.jsonPrimitive?.booleanOrNull ?: true,
            ocrModelDescription = obj["ocr_model_description"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            analysisBaseUrl = obj["analysis_base_url"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            analysisApiKeyMasked = obj["analysis_api_key_masked"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            analysisHasKey = obj["analysis_has_key"]?.jsonPrimitive?.booleanOrNull ?: false,
            analysisModel = obj["analysis_model"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            analysisThinkingLevel = obj["analysis_thinking_level"]?.jsonPrimitive?.contentOrNull ?: "medium",
            chatBaseUrl = obj["chat_base_url"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            chatApiKeyMasked = obj["chat_api_key_masked"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            chatHasKey = obj["chat_has_key"]?.jsonPrimitive?.booleanOrNull ?: false,
            chatModels = chatModelList,
            tavilyApiKeyMasked = obj["tavily_api_key_masked"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            tavilyHasKey = obj["tavily_has_key"]?.jsonPrimitive?.booleanOrNull ?: false,
        )
    }

    suspend fun fetchAdminModels(
        settings: UserSettings,
        channel: String,
        baseUrl: String,
        apiKey: String,
    ): List<String> = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("channel", channel)
            put("base_url", baseUrl)
            put("api_key", apiKey)
        }.toString().toRequestBody(jsonMedia)
        val req = Request.Builder()
            .url("${settings.cloudBaseUrl.trimEnd('/')}/api/v1/admin/llm-models")
            .header("Authorization", "Bearer ${settings.authToken}")
            .post(body)
            .build()
        val obj = json.parseToJsonElement(executeJson(req)).jsonObject
        obj["models"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
    }

    suspend fun updateAdminLlmConfig(
        settings: UserSettings,
        ocrBaseUrl: String,
        ocrApiKey: String,
        ocrModel: String,
        ocrThinkingLevel: String,
        ocrIncludeInChat: Boolean,
        ocrModelDescription: String,
        analysisBaseUrl: String,
        analysisApiKey: String,
        analysisModel: String,
        analysisThinkingLevel: String,
        chatBaseUrl: String,
        chatApiKey: String,
        chatModels: List<AdminChatModelEntry>,
        tavilyApiKey: String,
    ): AdminDualLlmConfig = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("ocr_base_url", ocrBaseUrl)
            put("ocr_api_key", ocrApiKey)
            put("ocr_model", ocrModel)
            put("ocr_thinking_level", ocrThinkingLevel)
            put("ocr_include_in_chat", ocrIncludeInChat)
            put("ocr_model_description", ocrModelDescription)
            put("analysis_base_url", analysisBaseUrl)
            put("analysis_api_key", analysisApiKey)
            put("analysis_model", analysisModel)
            put("analysis_thinking_level", analysisThinkingLevel)
            put("chat_base_url", chatBaseUrl)
            put("chat_api_key", chatApiKey)
            put("tavily_api_key", tavilyApiKey)
            put(
                "chat_models",
                buildJsonArray {
                    chatModels.forEach { entry ->
                        add(
                            buildJsonObject {
                                put("model", entry.model)
                                put("label", entry.label.ifBlank { entry.model })
                                put("description", entry.description)
                                put("thinking_level", entry.thinkingLevel)
                            }
                        )
                    }
                },
            )
        }.toString().toRequestBody(jsonMedia)
        val req = Request.Builder()
            .url("${settings.cloudBaseUrl.trimEnd('/')}/api/v1/admin/llm-config")
            .header("Authorization", "Bearer ${settings.authToken}")
            .put(body)
            .build()
        executeJson(req)
        fetchAdminLlmConfig(settings)
    }

    suspend fun fetchExams(cloudBaseUrl: String): Pair<List<ExamPaperEntity>, List<ExamQuestionEntity>> =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("${cloudBaseUrl.trimEnd('/')}/api/v1/exams")
                .get()
                .build()
            val obj = json.parseToJsonElement(executeJson(req)).jsonObject
            val papers = mutableListOf<ExamPaperEntity>()
            val questions = mutableListOf<ExamQuestionEntity>()
            for (el in obj["exams"]?.jsonArray ?: JsonArray(emptyList())) {
                val e = el.jsonObject
                val examId = e["id"]!!.jsonPrimitive.content
                papers += ExamPaperEntity(
                    id = examId,
                    title = e["title"]!!.jsonPrimitive.content,
                    subject = e["subject"]!!.jsonPrimitive.content,
                    year = e["year"]?.jsonPrimitive?.intOrNull ?: 2025,
                    examType = e["exam_type"]?.jsonPrimitive?.contentOrNull ?: "考研真题",
                    description = e["description"]?.jsonPrimitive?.contentOrNull ?: "",
                    version = e["version"]?.jsonPrimitive?.intOrNull ?: 1,
                )
                for (qEl in e["questions"]?.jsonArray ?: JsonArray(emptyList())) {
                    val q = qEl.jsonObject
                    questions += ExamQuestionEntity(
                        id = q["id"]!!.jsonPrimitive.content,
                        examId = examId,
                        orderNum = q["order_num"]?.jsonPrimitive?.intOrNull ?: 1,
                        questionType = q["question_type"]?.jsonPrimitive?.contentOrNull ?: "解答题",
                        stemLatex = q["stem_latex"]!!.jsonPrimitive.content,
                        optionsJson = q["options"]?.toString() ?: "[]",
                        answerLatex = q["answer_latex"]?.jsonPrimitive?.contentOrNull ?: "",
                        analysisLatex = q["analysis_latex"]?.jsonPrimitive?.contentOrNull ?: "",
                        hintChapter = q["hint_chapter"]?.jsonPrimitive?.contentOrNull ?: "",
                        hintCoreTopic = q["hint_core_topic"]?.jsonPrimitive?.contentOrNull ?: "",
                        hintPattern = q["hint_pattern"]?.jsonPrimitive?.contentOrNull ?: "",
                        imageUrl = q["image_url"]?.jsonPrimitive?.contentOrNull ?: "",
                    )
                }
            }
            papers to questions
        }

    suspend fun importMarkdownExamToCloud(
        cloudBaseUrl: String,
        authToken: String,
        title: String,
        subject: String,
        year: Int,
        markdown: String,
    ): Int = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("title", title)
            put("subject", subject)
            put("year", year)
            put("markdown", markdown)
        }.toString().toRequestBody(jsonMedia)
        val req = Request.Builder()
            .url("${cloudBaseUrl.trimEnd('/')}/api/v1/exams/import/markdown")
            .header("Authorization", "Bearer $authToken")
            .post(body)
            .build()
        val obj = json.parseToJsonElement(executeJson(req)).jsonObject
        obj["question_count"]?.jsonPrimitive?.intOrNull ?: 0
    }

    suspend fun deleteExamFromCloud(
        cloudBaseUrl: String,
        authToken: String,
        examId: String,
    ) = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("${cloudBaseUrl.trimEnd('/')}/api/v1/exams/$examId")
            .header("Authorization", "Bearer $authToken")
            .delete()
            .build()
        executeJson(req)
    }

    /**
     * Multimodal OCR: calls either direct OpenAI-compatible Vision API (if user selected a direct preset + key)
     * or YanCuoCe Cloud Backend `/api/v1/ai/ocr`.
     */
    suspend fun ocrExtractQuestion(
        settings: UserSettings,
        imageBase64: String,
        subjectHint: String,
    ): OcrExtractionResult = withContext(Dispatchers.IO) {
        if (settings.llmPreset != LlmProviderPreset.CLOUD_MANAGED && settings.llmApiKey.isNotBlank()) {
            val sysPrompt = "你是考研数理与408视觉识题引擎。请将图片中的错题精准还原为 Markdown + KaTeX LaTeX（行内\$...\$，块级\$\$...\$\$），严格返回JSON：{\"subject\":\"...\",\"stem_latex\":\"...\",\"options\":[],\"diagram_note\":\"\"}"
            val raw = callDirectOpenAiChat(
                baseUrl = settings.llmBaseUrl,
                apiKey = settings.llmApiKey,
                model = settings.llmVisionModel.ifBlank { settings.llmModel },
                systemPrompt = sysPrompt,
                userText = "学科提示：$subjectHint，请精准识别题干公式。",
                imageBase64 = imageBase64,
            )
            val parsed = extractJsonObject(raw)
            return@withContext OcrExtractionResult(
                subject = parsed["subject"]?.jsonPrimitive?.contentOrNull ?: subjectHint,
                stemLatex = parsed["stem_latex"]?.jsonPrimitive?.contentOrNull ?: "",
                options = parsed["options"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList(),
                diagramNote = parsed["diagram_note"]?.jsonPrimitive?.contentOrNull ?: "",
                usedLiveCloudAi = true,
            )
        }

        if (settings.isLoggedIn) {
            val body = buildJsonObject {
                put("image_base64", imageBase64)
                put("subject_hint", subjectHint)
            }.toString().toRequestBody(jsonMedia)
            val req = Request.Builder()
                .url("${settings.cloudBaseUrl.trimEnd('/')}/api/v1/ai/ocr-extract")
                .header("Authorization", "Bearer ${settings.authToken}")
                .post(body)
                .build()
            val parsed = json.parseToJsonElement(executeJson(req)).jsonObject
            val bbox = runCatching {
                parsed["diagram_bbox"]?.jsonArray?.mapNotNull { it.jsonPrimitive.intOrNull }
            }.getOrNull()
            return@withContext OcrExtractionResult(
                subject = parsed["subject"]?.jsonPrimitive?.contentOrNull ?: subjectHint,
                stemLatex = parsed["stem_latex"]?.jsonPrimitive?.contentOrNull ?: "",
                options = parsed["options"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList(),
                diagramNote = parsed["diagram_note"]?.jsonPrimitive?.contentOrNull ?: "",
                hasDiagram = parsed["has_diagram"]?.jsonPrimitive?.booleanOrNull ?: false,
                diagramBbox = bbox,
                usedLiveCloudAi = parsed["used_live_llm"]?.jsonPrimitive?.booleanOrNull ?: false,
            )
        }

        OcrExtractionResult(
            subject = subjectHint.ifBlank { "考研数学" },
            stemLatex = "设区域 \$D = \\{(x,y) \\mid x^2 + y^2 \\le 2x,\\; y \\ge 0\\}\$，计算二重积分 \$I = \\iint_D (x + y)\\,dx\\,dy\$。",
            options = emptyList(),
            diagramNote = "离线演示模式已生成示例题干；在「我的 → 云端与模型」登录或填入 Qwen-VL / Gemini API Key 即可实时高精度识图。",
            usedLiveCloudAi = false,
        )
    }

    /**
     * Calibrated 3-Level Taxonomy Classification via:
     *  1) Direct OpenAI-compatible LLM (when user chose direct preset + API key), OR
     *  2) YanCuoCe Cloud Backend `/api/v1/ai/classify-and-collect` (when signed in), OR
     *  3) Local Calibrated Fallback Engine (always succeeds even offline!).
     */
    suspend fun deleteMistakeRemote(settings: UserSettings, mistakeId: String) = withContext(Dispatchers.IO) {
        if (!settings.isLoggedIn) return@withContext
        val req = Request.Builder()
            .url("${settings.cloudBaseUrl.trimEnd('/')}/api/v1/mistakes/$mistakeId")
            .header("Authorization", "Bearer ${settings.authToken}")
            .delete()
            .build()
        executeJson(req)
    }

    suspend fun classifyMistakeRemote(
        settings: UserSettings,
        subject: String,
        stemLatex: String,
        userWrongNote: String,
        existingNodes: List<TaxonomyNodeEntity>,
        imageBase64: String? = null,
    ): ClassificationDraft? = withContext(Dispatchers.IO) {
        // Direct user API key route
        if (settings.llmPreset != LlmProviderPreset.CLOUD_MANAGED && settings.llmApiKey.isNotBlank()) {
            val catalog = buildJsonArray {
                existingNodes.take(50).forEach { n ->
                    add(
                        buildJsonObject {
                            put("id", n.id)
                            put("chapter", n.chapter)
                            put("core_topic", n.coreTopic)
                            put("specific_pattern", n.specificPattern)
                            put("trap_summary", n.trapSummary)
                        }
                    )
                }
            }.toString()

            val sysPrompt = """
                你是考研命题与错题归类专家。请为用户的【好错题】做粒度精准校准的三级归类，并在已有分类库中做语义查重：
                - chapter：一级章节（如 高等数学 · 二重积分）
                - core_topic：二级核心考点（如 极坐标变换与积分区域定限）
                - specific_pattern：三级精准题型与陷阱（10-24字，绝不泛泛写“二重积分”，也绝不带入具体数字，如 偏心圆极坐标定限与对称区域奇偶性化简）
                若与已有分类库本质同解法同陷阱，必须复用其 id 填入 matched_existing_pattern_id！
                严格输出 JSON：
                {"subject":"","chapter":"","core_topic":"","specific_pattern":"","canonical_signature":"","trap_summary":"","matched_existing_pattern_id":null,"match_confidence":0.9,"error_cause_diagnosis":"","ai_solution_latex":""}
            """.trimIndent()

            val userPrompt = "学科：$subject\n题干：$stemLatex\n用户错因：$userWrongNote\n已有分类库：$catalog"
            val raw = callDirectOpenAiChat(
                baseUrl = settings.llmBaseUrl,
                apiKey = settings.llmApiKey,
                model = if (imageBase64 != null) settings.llmVisionModel.ifBlank { settings.llmModel } else settings.llmModel,
                systemPrompt = sysPrompt,
                userText = userPrompt,
                imageBase64 = imageBase64,
            )
            val parsed = extractJsonObject(raw)
            val chapter = parsed["chapter"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val coreTopic = parsed["core_topic"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val specificPattern = parsed["specific_pattern"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val sig = parsed["canonical_signature"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val rawMatchedId = parsed["matched_existing_pattern_id"]?.jsonPrimitive?.contentOrNull
                ?.takeIf { it.isNotBlank() && it != "null" }

            // Safety-net semantic deduplication
            val finalMatch = if (rawMatchedId != null && existingNodes.any { it.id == rawMatchedId }) {
                existingNodes.first { it.id == rawMatchedId } to (parsed["match_confidence"]?.jsonPrimitive?.doubleOrNull ?: 0.9)
            } else {
                TaxonomyEngine.findBestExistingMatch(chapter, coreTopic, specificPattern, sig, existingNodes)
            }

            return@withContext ClassificationDraft(
                subject = parsed["subject"]?.jsonPrimitive?.contentOrNull ?: subject,
                chapter = finalMatch.first?.chapter ?: chapter.ifBlank { "$subject · 核心专题" },
                coreTopic = finalMatch.first?.coreTopic ?: coreTopic.ifBlank { "核心考点" },
                specificPattern = finalMatch.first?.specificPattern ?: specificPattern.ifBlank { "综合解题陷阱" },
                canonicalSignature = sig,
                trapSummary = parsed["trap_summary"]?.jsonPrimitive?.contentOrNull ?: "",
                matchedExistingNodeId = finalMatch.first?.id,
                matchConfidence = finalMatch.second.coerceAtLeast(0.8),
                errorCauseDiagnosis = parsed["error_cause_diagnosis"]?.jsonPrimitive?.contentOrNull ?: "",
                aiSolutionLatex = parsed["ai_solution_latex"]?.jsonPrimitive?.contentOrNull ?: "",
                usedLiveCloudAi = true,
            )
        }

        // Cloud Backend Managed route
        if (settings.isLoggedIn) {
            val body = buildJsonObject {
                put("subject", subject)
                put("stem_latex", stemLatex)
                put("user_wrong_note", userWrongNote)
                if (imageBase64 != null) put("image_base64", imageBase64)
            }.toString().toRequestBody(jsonMedia)
            val req = Request.Builder()
                .url("${settings.cloudBaseUrl.trimEnd('/')}/api/v1/ai/classify-and-collect")
                .header("Authorization", "Bearer ${settings.authToken}")
                .attachLlmHeaders(settings)
                .post(body)
                .build()
            val obj = json.parseToJsonElement(executeJson(req)).jsonObject
            val node = obj["taxonomy_node"]!!.jsonObject
            val mis = obj["mistake"]!!.jsonObject
            val alert = obj["recurrence_alert"]!!.jsonObject
            val chapter = node["chapter"]!!.jsonPrimitive.content
            val coreTopic = node["core_topic"]!!.jsonPrimitive.content
            val specificPattern = node["specific_pattern"]!!.jsonPrimitive.content
            val (localMatch, score) = TaxonomyEngine.findBestExistingMatch(
                chapter,
                coreTopic,
                specificPattern,
                node["canonical_signature"]?.jsonPrimitive?.contentOrNull ?: "",
                existingNodes,
            )
            return@withContext ClassificationDraft(
                subject = node["subject"]?.jsonPrimitive?.contentOrNull ?: subject,
                chapter = localMatch?.chapter ?: chapter,
                coreTopic = localMatch?.coreTopic ?: coreTopic,
                specificPattern = localMatch?.specificPattern ?: specificPattern,
                canonicalSignature = node["canonical_signature"]?.jsonPrimitive?.contentOrNull ?: "",
                trapSummary = node["trap_summary"]?.jsonPrimitive?.contentOrNull ?: "",
                matchedExistingNodeId = localMatch?.id,
                matchConfidence = alert["match_confidence"]?.jsonPrimitive?.doubleOrNull ?: score,
                errorCauseDiagnosis = mis["error_cause_diagnosis"]?.jsonPrimitive?.contentOrNull ?: "",
                aiSolutionLatex = mis["ai_solution_latex"]?.jsonPrimitive?.contentOrNull ?: "",
                usedLiveCloudAi = obj["used_live_llm"]?.jsonPrimitive?.booleanOrNull ?: true,
            )
        }

        null
    }

    suspend fun diagnoseRemote(
        settings: UserSettings,
        subject: String,
        stemLatex: String,
        specificPattern: String,
        userWrongNote: String,
    ): DiagnosisDraft? = withContext(Dispatchers.IO) {
        if (settings.llmPreset != LlmProviderPreset.CLOUD_MANAGED && settings.llmApiKey.isNotBlank()) {
            val raw = callDirectOpenAiChat(
                baseUrl = settings.llmBaseUrl,
                apiKey = settings.llmApiKey,
                model = settings.llmModel,
                systemPrompt = "你是考研名师。严格输出JSON：{\"error_cause\":\"\",\"key_trap\":\"\",\"step_by_step_latex\":\"\",\"checklist\":[\"\",\"\",\"\"]}",
                userText = "学科：$subject\n考点：$specificPattern\n题干：$stemLatex\n用户错因：$userWrongNote",
            )
            val parsed = extractJsonObject(raw)
            return@withContext DiagnosisDraft(
                errorCause = parsed["error_cause"]?.jsonPrimitive?.contentOrNull ?: "",
                keyTrap = parsed["key_trap"]?.jsonPrimitive?.contentOrNull ?: "",
                stepByStepLatex = parsed["step_by_step_latex"]?.jsonPrimitive?.contentOrNull ?: "",
                checklist = parsed["checklist"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList(),
                usedLiveCloudAi = true,
            )
        }

        if (settings.isLoggedIn) {
            val body = buildJsonObject {
                put("subject", subject)
                put("stem_latex", stemLatex)
                put("specific_pattern", specificPattern)
                put("user_wrong_note", userWrongNote)
            }.toString().toRequestBody(jsonMedia)
            val req = Request.Builder()
                .url("${settings.cloudBaseUrl.trimEnd('/')}/api/v1/ai/diagnose")
                .header("Authorization", "Bearer ${settings.authToken}")
                .attachLlmHeaders(settings)
                .post(body)
                .build()
            val parsed = json.parseToJsonElement(executeJson(req)).jsonObject
            return@withContext DiagnosisDraft(
                errorCause = parsed["error_cause"]?.jsonPrimitive?.contentOrNull ?: "",
                keyTrap = parsed["key_trap"]?.jsonPrimitive?.contentOrNull ?: "",
                stepByStepLatex = parsed["step_by_step_latex"]?.jsonPrimitive?.contentOrNull ?: "",
                checklist = parsed["checklist"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList(),
                usedLiveCloudAi = parsed["used_live_llm"]?.jsonPrimitive?.booleanOrNull ?: true,
            )
        }
        null
    }

    suspend fun generateVariantRemote(
        settings: UserSettings,
        subject: String,
        stemLatex: String,
        chapter: String,
        coreTopic: String,
        specificPattern: String,
    ): VariantProblemDraft? = withContext(Dispatchers.IO) {
        if (settings.llmPreset != LlmProviderPreset.CLOUD_MANAGED && settings.llmApiKey.isNotBlank()) {
            val raw = callDirectOpenAiChat(
                baseUrl = settings.llmBaseUrl,
                apiKey = settings.llmApiKey,
                model = settings.llmModel,
                systemPrompt = "你是考研命题组专家。基于三级考点命制一道全新同构变式巩固题，严格输出JSON：{\"stem_latex\":\"\",\"answer_latex\":\"\",\"analysis_latex\":\"\",\"target_pattern\":\"\"}",
                userText = "学科：$subject\n三级考点：$chapter -> $coreTopic -> $specificPattern\n原题：$stemLatex",
            )
            val parsed = extractJsonObject(raw)
            return@withContext VariantProblemDraft(
                stemLatex = parsed["stem_latex"]?.jsonPrimitive?.contentOrNull ?: "",
                answerLatex = parsed["answer_latex"]?.jsonPrimitive?.contentOrNull ?: "",
                analysisLatex = parsed["analysis_latex"]?.jsonPrimitive?.contentOrNull ?: "",
                targetPattern = parsed["target_pattern"]?.jsonPrimitive?.contentOrNull ?: specificPattern,
                usedLiveCloudAi = true,
            )
        }

        if (settings.isLoggedIn) {
            val body = buildJsonObject {
                put("subject", subject)
                put("stem_latex", stemLatex)
                put("chapter", chapter)
                put("core_topic", coreTopic)
                put("specific_pattern", specificPattern)
            }.toString().toRequestBody(jsonMedia)
            val req = Request.Builder()
                .url("${settings.cloudBaseUrl.trimEnd('/')}/api/v1/ai/variant")
                .header("Authorization", "Bearer ${settings.authToken}")
                .attachLlmHeaders(settings)
                .post(body)
                .build()
            val parsed = json.parseToJsonElement(executeJson(req)).jsonObject
            return@withContext VariantProblemDraft(
                stemLatex = parsed["stem_latex"]?.jsonPrimitive?.contentOrNull ?: "",
                answerLatex = parsed["answer_latex"]?.jsonPrimitive?.contentOrNull ?: "",
                analysisLatex = parsed["analysis_latex"]?.jsonPrimitive?.contentOrNull ?: "",
                targetPattern = parsed["target_pattern"]?.jsonPrimitive?.contentOrNull ?: specificPattern,
                usedLiveCloudAi = parsed["used_live_llm"]?.jsonPrimitive?.booleanOrNull ?: true,
            )
        }
        null
    }

    suspend fun pushSync(
        settings: UserSettings,
        nodes: List<TaxonomyNodeEntity>,
        mistakes: List<MistakeEntity>,
        studyStats: List<StudyDailyStatEntity> = emptyList(),
        reviewLogs: List<ReviewLogEntity> = emptyList(),
    ): Pair<Int, Int> = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put(
                "taxonomy_nodes",
                buildJsonArray {
                    nodes.forEach { n ->
                        add(
                            buildJsonObject {
                                put("id", n.id)
                                put("subject", n.subject)
                                put("chapter", n.chapter)
                                put("core_topic", n.coreTopic)
                                put("specific_pattern", n.specificPattern)
                                put("canonical_signature", n.canonicalSignature)
                                put("trap_summary", n.trapSummary)
                                put("mistake_count", n.mistakeCount)
                                if (n.mergedIntoId != null) put("merged_into_id", n.mergedIntoId)
                                put("deleted", n.deleted)
                            }
                        )
                    }
                }
            )
            put(
                "mistakes",
                buildJsonArray {
                    mistakes.forEach { m ->
                        add(
                            buildJsonObject {
                                put("id", m.id)
                                put("source_type", m.sourceType)
                                if (m.sourceExamId != null) put("source_exam_id", m.sourceExamId)
                                if (m.sourceQuestionId != null) put("source_question_id", m.sourceQuestionId)
                                put("subject", m.subject)
                                put("stem_latex", m.stemLatex)
                                put("user_wrong_note", m.userWrongNote)
                                put("correct_answer_latex", m.correctAnswerLatex)
                                put("ai_solution_latex", m.aiSolutionLatex)
                                put("error_cause_diagnosis", m.errorCauseDiagnosis)
                                put("taxonomy_node_id", m.taxonomyNodeId)
                                put("chapter", m.chapter)
                                put("core_topic", m.coreTopic)
                                put("specific_pattern", m.specificPattern)
                                put("is_recurring_flag", m.isRecurringFlag)
                                put("recurrence_count_snapshot", m.recurrenceCountSnapshot)
                                put("fsrs_stability", m.fsrsStability)
                                put("fsrs_difficulty", m.fsrsDifficulty)
                                put("fsrs_reps", m.fsrsReps)
                                put("fsrs_lapses", m.fsrsLapses)
                                put("mastery_level", m.masteryLevel)
                                put("wrong_count", m.wrongCount)
                                put("deleted", m.deleted)
                            }
                        )
                    }
                }
            )
            put(
                "study_daily_stats",
                buildJsonArray {
                    studyStats.forEach { st ->
                        add(
                            buildJsonObject {
                                put("date_iso", st.dateIso)
                                put("total_seconds", st.totalSeconds)
                                put("hourly_seconds_json", st.hourlySecondsJson)
                                put("session_count", st.sessionCount)
                            }
                        )
                    }
                }
            )
            put(
                "review_logs",
                buildJsonArray {
                    reviewLogs.forEach { r ->
                        add(
                            buildJsonObject {
                                put("id", r.id)
                                put("mistake_id", r.mistakeId)
                                put("rating", r.rating)
                                put("time_spent_sec", r.timeSpentSec)
                                put("reviewed_at", java.time.Instant.ofEpochMilli(r.reviewedAtEpochMs).toString())
                            }
                        )
                    }
                }
            )
            put(
                "user_profile",
                buildJsonObject {
                    put("exam_category", settings.examCategory)
                    put("target_school", settings.targetSchool)
                    put("exam_target_date", settings.examTargetDate)
                    put("diorama_weather_mode", settings.dioramaWeatherMode)
                }
            )
        }.toString().toRequestBody(jsonMedia)

        val req = Request.Builder()
            .url("${settings.cloudBaseUrl.trimEnd('/')}/api/v1/sync/push")
            .header("Authorization", "Bearer ${settings.authToken}")
            .post(body)
            .build()
        val obj = json.parseToJsonElement(executeJson(req)).jsonObject
        (obj["upserted_nodes"]?.jsonPrimitive?.intOrNull ?: 0) to
            (obj["upserted_mistakes"]?.jsonPrimitive?.intOrNull ?: 0)
    }

    suspend fun pullSync(settings: UserSettings): PullSyncPayload =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("${settings.cloudBaseUrl.trimEnd('/')}/api/v1/sync/pull")
                .header("Authorization", "Bearer ${settings.authToken}")
                .get()
                .build()
            val obj = json.parseToJsonElement(executeJson(req)).jsonObject
            val nodes = (obj["taxonomy_nodes"]?.jsonArray ?: JsonArray(emptyList())).map { el ->
                val n = el.jsonObject
                TaxonomyNodeEntity(
                    id = n["id"]!!.jsonPrimitive.content,
                    subject = n["subject"]?.jsonPrimitive?.contentOrNull ?: "考研数学",
                    chapter = n["chapter"]?.jsonPrimitive?.contentOrNull ?: "",
                    coreTopic = n["core_topic"]?.jsonPrimitive?.contentOrNull ?: "",
                    specificPattern = n["specific_pattern"]?.jsonPrimitive?.contentOrNull ?: "",
                    canonicalSignature = n["canonical_signature"]?.jsonPrimitive?.contentOrNull ?: "",
                    trapSummary = n["trap_summary"]?.jsonPrimitive?.contentOrNull ?: "",
                    mistakeCount = n["mistake_count"]?.jsonPrimitive?.intOrNull ?: 1,
                    mergedIntoId = n["merged_into_id"]?.jsonPrimitive?.contentOrNull?.takeIf { it != "null" },
                    deleted = n["deleted"]?.jsonPrimitive?.booleanOrNull ?: false,
                )
            }
            val mistakes = (obj["mistakes"]?.jsonArray ?: JsonArray(emptyList())).map { el ->
                val m = el.jsonObject
                MistakeEntity(
                    id = m["id"]!!.jsonPrimitive.content,
                    sourceType = m["source_type"]?.jsonPrimitive?.contentOrNull ?: "exam",
                    sourceExamId = m["source_exam_id"]?.jsonPrimitive?.contentOrNull?.takeIf { it != "null" },
                    sourceQuestionId = m["source_question_id"]?.jsonPrimitive?.contentOrNull?.takeIf { it != "null" },
                    subject = m["subject"]?.jsonPrimitive?.contentOrNull ?: "考研数学",
                    stemLatex = m["stem_latex"]?.jsonPrimitive?.contentOrNull ?: "",
                    optionsJson = m["options"]?.toString() ?: "[]",
                    userWrongNote = m["user_wrong_note"]?.jsonPrimitive?.contentOrNull ?: "",
                    correctAnswerLatex = m["correct_answer_latex"]?.jsonPrimitive?.contentOrNull ?: "",
                    aiSolutionLatex = m["ai_solution_latex"]?.jsonPrimitive?.contentOrNull ?: "",
                    errorCauseDiagnosis = m["error_cause_diagnosis"]?.jsonPrimitive?.contentOrNull ?: "",
                    taxonomyNodeId = m["taxonomy_node_id"]?.jsonPrimitive?.contentOrNull ?: "",
                    chapter = m["chapter"]?.jsonPrimitive?.contentOrNull ?: "",
                    coreTopic = m["core_topic"]?.jsonPrimitive?.contentOrNull ?: "",
                    specificPattern = m["specific_pattern"]?.jsonPrimitive?.contentOrNull ?: "",
                    isRecurringFlag = m["is_recurring_flag"]?.jsonPrimitive?.booleanOrNull ?: false,
                    recurrenceCountSnapshot = m["recurrence_count_snapshot"]?.jsonPrimitive?.intOrNull ?: 1,
                    fsrsStability = m["fsrs_stability"]?.jsonPrimitive?.doubleOrNull ?: 1.0,
                    fsrsDifficulty = m["fsrs_difficulty"]?.jsonPrimitive?.doubleOrNull ?: 5.0,
                    fsrsReps = m["fsrs_reps"]?.jsonPrimitive?.intOrNull ?: 0,
                    fsrsLapses = m["fsrs_lapses"]?.jsonPrimitive?.intOrNull ?: 0,
                    masteryLevel = m["mastery_level"]?.jsonPrimitive?.doubleOrNull ?: 0.15,
                    wrongCount = m["wrong_count"]?.jsonPrimitive?.intOrNull ?: 1,
                    deleted = m["deleted"]?.jsonPrimitive?.booleanOrNull ?: false,
                )
            }
            val stats = (obj["study_daily_stats"]?.jsonArray ?: JsonArray(emptyList())).mapNotNull { el ->
                val st = el.jsonObject
                val dateIso = st["date_iso"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                StudyDailyStatEntity(
                    dateIso = dateIso,
                    totalSeconds = st["total_seconds"]?.jsonPrimitive?.intOrNull ?: 0,
                    hourlySecondsJson = st["hourly_seconds_json"]?.jsonPrimitive?.contentOrNull ?: "{}",
                    sessionCount = st["session_count"]?.jsonPrimitive?.intOrNull ?: 0,
                )
            }
            val reviewLogs = (obj["review_logs"]?.jsonArray ?: JsonArray(emptyList())).mapNotNull { el ->
                val r = el.jsonObject
                val id = r["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val mid = r["mistake_id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val revMs = runCatching {
                    java.time.Instant.parse(r["reviewed_at"]?.jsonPrimitive?.contentOrNull ?: "").toEpochMilli()
                }.getOrElse { System.currentTimeMillis() }
                ReviewLogEntity(
                    id = id,
                    mistakeId = mid,
                    rating = r["rating"]?.jsonPrimitive?.intOrNull ?: 3,
                    timeSpentSec = r["time_spent_sec"]?.jsonPrimitive?.intOrNull ?: 60,
                    reviewedAtEpochMs = revMs,
                )
            }
            val profileObj = obj["user_profile"]?.jsonObject
            val syncedProfile = profileObj?.let { p ->
                SyncedUserProfile(
                    examCategory = p["exam_category"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    targetSchool = p["target_school"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    examTargetDate = p["exam_target_date"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    dioramaWeatherMode = p["diorama_weather_mode"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                )
            }
            PullSyncPayload(
                nodes = nodes,
                mistakes = mistakes,
                studyStats = stats,
                reviewLogs = reviewLogs,
                userProfile = syncedProfile,
            )
        }

    suspend fun fetchPublishedAnnualReports(settings: UserSettings): List<AnnualReportResult> =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("${settings.cloudBaseUrl.trimEnd('/')}/api/v1/annual-reports")
                .header("Authorization", "Bearer ${settings.authToken}")
                .get()
                .build()
            val root = json.parseToJsonElement(executeJson(req)).jsonObject
            (root["reports"]?.jsonArray ?: JsonArray(emptyList())).mapNotNull { el ->
                val obj = el.jsonObject
                val highlights = (obj["highlights"]?.jsonArray ?: JsonArray(emptyList())).mapNotNull { hEl ->
                    val h = hEl.jsonObject
                    AnnualReportHighlight(
                        title = h["title"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null,
                        metric = h["metric"]?.jsonPrimitive?.contentOrNull ?: "",
                        note = h["note"]?.jsonPrimitive?.contentOrNull ?: "",
                    )
                }
                val y = obj["year"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                val m = obj["month"]?.jsonPrimitive?.intOrNull ?: 0
                val rt = obj["report_type"]?.jsonPrimitive?.contentOrNull ?: if (m > 0) "monthly" else "annual"
                val pl = obj["period_label"]?.jsonPrimitive?.contentOrNull
                    ?: if (m > 0) "${y}年${m}月 月报" else "${y} 年度报告"
                AnnualReportResult(
                    year = y,
                    month = m,
                    reportType = rt,
                    periodLabel = pl,
                    yearKeyword = obj["year_keyword"]?.jsonPrimitive?.contentOrNull ?: "静水深流",
                    personaTitle = obj["persona_title"]?.jsonPrimitive?.contentOrNull ?: "深夜加油站守灯人",
                    personaBadge = obj["persona_badge"]?.jsonPrimitive?.contentOrNull ?: "",
                    headlineSummary = obj["headline_summary"]?.jsonPrimitive?.contentOrNull ?: "",
                    timeStory = obj["time_story"]?.jsonPrimitive?.contentOrNull ?: "",
                    mistakeBattleStory = obj["mistake_battle_story"]?.jsonPrimitive?.contentOrNull ?: "",
                    highlights = highlights,
                    letterToFuture = obj["letter_to_future"]?.jsonPrimitive?.contentOrNull ?: "",
                    usedLiveLlm = obj["used_live_llm"]?.jsonPrimitive?.booleanOrNull ?: false,
                )
            }
        }

    suspend fun adminPublishAnnualReports(
        settings: UserSettings,
        year: Int,
        targetUsername: String? = null,
        month: Int? = null,
    ): String = withContext(Dispatchers.IO) {
        val isMonthly = month != null && month in 1..12
        val body = buildJsonObject {
            put("year", year)
            if (isMonthly) put("month", month!!)
            if (!targetUsername.isNullOrBlank()) put("target_username", targetUsername.trim())
        }.toString().toRequestBody(jsonMedia)
        val path = if (isMonthly) "/api/v1/admin/monthly-reports/publish" else "/api/v1/admin/annual-reports/publish"
        val req = Request.Builder()
            .url("${settings.cloudBaseUrl.trimEnd('/')}$path")
            .header("Authorization", "Bearer ${settings.authToken}")
            .post(body)
            .build()
        val obj = json.parseToJsonElement(executeJson(req)).jsonObject
        obj["message"]?.jsonPrimitive?.contentOrNull
            ?: if (isMonthly) "已签发 ${year}年${month}月 月度学习报告" else "已签发 ${year} 年度学习报告"
    }

    private fun callDirectOpenAiChat(
        baseUrl: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        userText: String,
        imageBase64: String? = null,
    ): String {
        val payload = buildJsonObject {
            put("model", model)
            put("temperature", 0.2)
            put(
                "messages",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("role", "system")
                            put("content", systemPrompt)
                        }
                    )
                    if (imageBase64 != null) {
                        add(
                            buildJsonObject {
                                put("role", "user")
                                put(
                                    "content",
                                    buildJsonArray {
                                        add(buildJsonObject { put("type", "text"); put("text", userText) })
                                        add(
                                            buildJsonObject {
                                                put("type", "image_url")
                                                put(
                                                    "image_url",
                                                    buildJsonObject {
                                                        put("url", "data:image/jpeg;base64,$imageBase64")
                                                    }
                                                )
                                            }
                                        )
                                    }
                                )
                            }
                        )
                    } else {
                        add(
                            buildJsonObject {
                                put("role", "user")
                                put("content", userText)
                            }
                        )
                    }
                }
            )
        }.toString().toRequestBody(jsonMedia)

        val req = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .post(payload)
            .build()
        val rawResp = executeJson(req)
        val root = json.parseToJsonElement(rawResp).jsonObject
        return root["choices"]!!.jsonArray[0].jsonObject["message"]!!.jsonObject["content"]!!.jsonPrimitive.content
    }

    suspend fun fetchChatModels(settings: UserSettings): CloudChatModelsResponse =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("${settings.cloudBaseUrl.trimEnd('/')}/api/v1/chat/models")
                .header("Authorization", "Bearer ${settings.authToken}")
                .get()
                .build()
            val root = json.parseToJsonElement(executeJson(req)).jsonObject
            val list = (root["models"]?.jsonArray ?: JsonArray(emptyList())).mapNotNull { el ->
                val o = el.jsonObject
                val m = o["model"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (m.isBlank()) return@mapNotNull null
                CloudChatModelOption(
                    model = m,
                    label = o["label"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: m,
                    description = o["description"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    thinkingLevel = o["thinking_level"]?.jsonPrimitive?.contentOrNull ?: "default",
                    sourceChannel = o["source_channel"]?.jsonPrimitive?.contentOrNull ?: "chat",
                )
            }
            CloudChatModelsResponse(
                models = list,
                webSearchEnabled = root["web_search_enabled"]?.jsonPrimitive?.booleanOrNull ?: false,
            )
        }

    suspend fun fetchChatPersonas(settings: UserSettings): List<CloudAiPersona> =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("${settings.cloudBaseUrl.trimEnd('/')}/api/v1/chat/personas")
                .header("Authorization", "Bearer ${settings.authToken}")
                .get()
                .build()
            val root = json.parseToJsonElement(executeJson(req)).jsonObject
            (root["personas"]?.jsonArray ?: JsonArray(emptyList())).mapNotNull { el ->
                val o = el.jsonObject
                CloudAiPersona(
                    id = o["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null,
                    name = o["name"]?.jsonPrimitive?.contentOrNull ?: "AI 助教",
                    description = o["description"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    iconKey = o["icon_key"]?.jsonPrimitive?.contentOrNull ?: "sparkles",
                    systemPrompt = o["system_prompt"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    renderMode = o["render_mode"]?.jsonPrimitive?.contentOrNull ?: "auto",
                    preferredChannel = o["preferred_channel"]?.jsonPrimitive?.contentOrNull ?: "analysis",
                    temperature = o["temperature"]?.jsonPrimitive?.doubleOrNull ?: 0.45,
                    starterPrompts = (o["starter_prompts"]?.jsonArray ?: JsonArray(emptyList()))
                        .mapNotNull { it.jsonPrimitive.contentOrNull },
                )
            }
        }

    suspend fun fetchChatSessions(settings: UserSettings): List<CloudChatSession> =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("${settings.cloudBaseUrl.trimEnd('/')}/api/v1/chat/sessions")
                .header("Authorization", "Bearer ${settings.authToken}")
                .get()
                .build()
            val root = json.parseToJsonElement(executeJson(req)).jsonObject
            (root["sessions"]?.jsonArray ?: JsonArray(emptyList())).mapNotNull { el ->
                val o = el.jsonObject
                CloudChatSession(
                    id = o["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null,
                    personaId = o["persona_id"]?.jsonPrimitive?.contentOrNull?.takeIf { it != "null" },
                    title = o["title"]?.jsonPrimitive?.contentOrNull ?: "新对话",
                    pinned = o["pinned"]?.jsonPrimitive?.booleanOrNull ?: false,
                    updatedAt = o["updated_at"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                )
            }
        }

    suspend fun createChatSession(
        settings: UserSettings,
        title: String = "新对话",
        personaId: String? = null,
    ): CloudChatSession = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("title", title)
            if (!personaId.isNullOrBlank()) put("persona_id", personaId)
        }.toString().toRequestBody(jsonMedia)
        val req = Request.Builder()
            .url("${settings.cloudBaseUrl.trimEnd('/')}/api/v1/chat/sessions")
            .header("Authorization", "Bearer ${settings.authToken}")
            .post(body)
            .build()
        val o = json.parseToJsonElement(executeJson(req)).jsonObject["session"]!!.jsonObject
        CloudChatSession(
            id = o["id"]!!.jsonPrimitive.content,
            personaId = o["persona_id"]?.jsonPrimitive?.contentOrNull?.takeIf { it != "null" },
            title = o["title"]?.jsonPrimitive?.contentOrNull ?: "新对话",
            pinned = o["pinned"]?.jsonPrimitive?.booleanOrNull ?: false,
            updatedAt = o["updated_at"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        )
    }

    suspend fun deleteChatSession(settings: UserSettings, sessionId: String) =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("${settings.cloudBaseUrl.trimEnd('/')}/api/v1/chat/sessions/$sessionId")
                .header("Authorization", "Bearer ${settings.authToken}")
                .delete()
                .build()
            executeJson(req)
        }

    suspend fun fetchChatMessages(settings: UserSettings, sessionId: String): List<CloudChatMessage> =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("${settings.cloudBaseUrl.trimEnd('/')}/api/v1/chat/sessions/$sessionId/messages")
                .header("Authorization", "Bearer ${settings.authToken}")
                .get()
                .build()
            val root = json.parseToJsonElement(executeJson(req)).jsonObject
            (root["messages"]?.jsonArray ?: JsonArray(emptyList())).mapNotNull { el ->
                val o = el.jsonObject
                CloudChatMessage(
                    id = o["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null,
                    sessionId = o["session_id"]?.jsonPrimitive?.contentOrNull ?: sessionId,
                    role = o["role"]?.jsonPrimitive?.contentOrNull ?: "assistant",
                    content = o["content"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    imageBase64 = o["image_base64"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() && it != "null" },
                    htmlArtifact = o["html_artifact"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() && it != "null" },
                    personaName = o["persona_name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    modelUsed = o["model_used"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    sources = (o["sources"]?.jsonArray ?: JsonArray(emptyList())).mapNotNull { sEl ->
                        val so = sEl.jsonObject
                        val url = so["url"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        if (url.isBlank()) null
                        else CloudChatSource(
                            title = so["title"]?.jsonPrimitive?.contentOrNull?.ifBlank { url } ?: url,
                            url = url,
                        )
                    },
                    searchQueries = (o["search_queries"]?.jsonArray ?: JsonArray(emptyList()))
                        .mapNotNull { it.jsonPrimitive.contentOrNull?.takeIf { q -> q.isNotBlank() } },
                    sandboxSummary = parseSandboxSummary(o),
                )
            }
        }

    suspend fun sendChatMessage(
        settings: UserSettings,
        sessionId: String,
        content: String,
        imageBase64: String? = null,
        personaId: String? = null,
        modelName: String? = null,
        sourceChannel: String? = null,
        enableWebSearch: Boolean = false,
    ): Pair<CloudChatSession, Pair<CloudChatMessage, CloudChatMessage>> = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("content", content)
            if (!imageBase64.isNullOrBlank()) put("image_base64", imageBase64)
            if (!personaId.isNullOrBlank()) put("persona_id", personaId)
            if (!modelName.isNullOrBlank()) put("model_name", modelName)
            if (!sourceChannel.isNullOrBlank()) put("source_channel", sourceChannel)
            put("enable_web_search", enableWebSearch)
        }.toString().toRequestBody(jsonMedia)
        val req = Request.Builder()
            .url("${settings.cloudBaseUrl.trimEnd('/')}/api/v1/chat/sessions/$sessionId/send")
            .header("Authorization", "Bearer ${settings.authToken}")
            .post(body)
            .build()
        val root = json.parseToJsonElement(executeJson(req)).jsonObject
        val sObj = root["session"]!!.jsonObject
        val uObj = root["user_message"]!!.jsonObject
        val aObj = root["assistant_message"]!!.jsonObject
        val sess = CloudChatSession(
            id = sObj["id"]!!.jsonPrimitive.content,
            personaId = sObj["persona_id"]?.jsonPrimitive?.contentOrNull?.takeIf { it != "null" },
            title = sObj["title"]?.jsonPrimitive?.contentOrNull ?: "新对话",
            pinned = sObj["pinned"]?.jsonPrimitive?.booleanOrNull ?: false,
            updatedAt = sObj["updated_at"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        )
        fun parseMsg(o: JsonObject) = CloudChatMessage(
            id = o["id"]!!.jsonPrimitive.content,
            sessionId = o["session_id"]?.jsonPrimitive?.contentOrNull ?: sessionId,
            role = o["role"]?.jsonPrimitive?.contentOrNull ?: "assistant",
            content = o["content"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            imageBase64 = o["image_base64"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() && it != "null" },
            htmlArtifact = o["html_artifact"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() && it != "null" },
            personaName = o["persona_name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            modelUsed = o["model_used"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            sources = (o["sources"]?.jsonArray ?: JsonArray(emptyList())).mapNotNull { sEl ->
                val so = sEl.jsonObject
                val url = so["url"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (url.isBlank()) null
                else CloudChatSource(
                    title = so["title"]?.jsonPrimitive?.contentOrNull?.ifBlank { url } ?: url,
                    url = url,
                )
            },
            searchQueries = (o["search_queries"]?.jsonArray ?: JsonArray(emptyList()))
                .mapNotNull { it.jsonPrimitive.contentOrNull?.takeIf { q -> q.isNotBlank() } },
            sandboxSummary = parseSandboxSummary(o),
        )
        sess to (parseMsg(uObj) to parseMsg(aObj))
    }

    private fun parseSandboxSummary(o: JsonObject): String {
        val tr = runCatching { o["sandbox_trace"]?.jsonObject }.getOrNull() ?: return ""
        val runtime = tr["runtime"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val stepsCount = runCatching { tr["steps"]?.jsonArray?.size }.getOrNull() ?: 0
        val imgCount = tr["image_count"]?.jsonPrimitive?.intOrNull ?: 0
        val elapsed = tr["total_elapsed_ms"]?.jsonPrimitive?.intOrNull ?: 0
        val usedKatex = tr["used_linux_katex"]?.jsonPrimitive?.booleanOrNull == true
        val parts = mutableListOf(if (runtime == "docker_linux") "Linux 容器沙箱已执行" else "Python 沙箱已执行")
        if (stepsCount > 0) parts.add("$stepsCount 步代码")
        if (imgCount > 0) parts.add("生成 $imgCount 张图表")
        if (usedKatex) parts.add("服务端 KaTeX")
        if (elapsed > 0) parts.add("${elapsed}ms")
        return parts.joinToString(" · ")
    }

    private fun extractJsonObject(raw: String): JsonObject {
        val trimmed = raw.trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        val slice = if (start >= 0 && end > start) trimmed.substring(start, end + 1) else trimmed
        return json.parseToJsonElement(slice).jsonObject
    }

    private fun executeJson(request: Request): String {
        val originalUrl = request.url.toString()
        val prodBase = BuildConfig.DEFAULT_CLOUD_URL.trimEnd('/')
        val reqToRun = if (originalUrl.startsWith("http://")) {
            val hostPortEnd = originalUrl.indexOf('/', startIndex = 7).takeIf { it > 0 } ?: originalUrl.length
            val restPath = originalUrl.substring(hostPortEnd)
            val hostPart = originalUrl.substring(7, hostPortEnd)
            if (hostPart.matches(Regex("^\\d+\\.\\d+\\.\\d+\\.\\d+(:\\d+)?$"))) {
                request.newBuilder().url("$prodBase$restPath").build()
            } else {
                request
            }
        } else {
            request
        }
        httpClient.newCall(reqToRun).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("请求失败 (${resp.code}): ${text.take(180)}")
            }
            return text
        }
    }
}
