package com.yancuoce.app.data.repository

import com.yancuoce.app.data.local.AppDatabase
import com.yancuoce.app.data.local.ExamPaperEntity
import com.yancuoce.app.data.local.ExamQuestionEntity
import com.yancuoce.app.data.local.MistakeEntity
import com.yancuoce.app.data.local.ReviewLogEntity
import com.yancuoce.app.data.local.StudyDailyStatEntity
import com.yancuoce.app.data.local.TaxonomyNodeEntity
import com.yancuoce.app.data.prefs.PreferencesStore
import com.yancuoce.app.data.prefs.UserSettings
import com.yancuoce.app.domain.DiagnosisDraft
import com.yancuoce.app.domain.FsrsEngine
import com.yancuoce.app.domain.TaxonomyEngine
import com.yancuoce.app.domain.VariantProblemDraft
import com.yancuoce.app.network.CloudApiClient
import com.yancuoce.app.network.OcrExtractionResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.UUID

data class RecurrenceAlert(
    val isRecurring: Boolean,
    val recurrenceCount: Int,
    val matchConfidence: Double,
    val warningMessage: String,
    val trapSummary: String,
    val previousMistakes: List<MistakeEntity>,
)

data class CollectMistakeOutcome(
    val mistake: MistakeEntity,
    val taxonomyNode: TaxonomyNodeEntity,
    val recurrenceAlert: RecurrenceAlert,
    val usedLiveCloudAi: Boolean,
)

class MistakeRepository(
    val db: AppDatabase,
    val prefs: PreferencesStore,
    val api: CloudApiClient,
) {
    val taxonomyFlow: Flow<List<TaxonomyNodeEntity>> = db.taxonomyDao().observeActiveNodes()
    val mistakesFlow: Flow<List<MistakeEntity>> = db.mistakeDao().observeAllMistakes()
    val examsFlow: Flow<List<ExamPaperEntity>> = db.examDao().observeExams()
    val allExamQuestionsFlow: Flow<List<ExamQuestionEntity>> = db.examDao().observeAllQuestions()
    val reviewLogsFlow: Flow<List<ReviewLogEntity>> = db.reviewLogDao().observeRecentLogs()
    val studyDailyStatsFlow: Flow<List<StudyDailyStatEntity>> = db.studyDailyStatDao().observeAllStats()
    val settingsFlow: Flow<UserSettings> = prefs.settingsFlow

    fun observeQuestionsForExam(examId: String): Flow<List<ExamQuestionEntity>> =
        db.examDao().observeQuestionsForExam(examId)

    fun observeMistake(id: String): Flow<MistakeEntity?> = db.mistakeDao().observeById(id)

    fun observeMistakesByPattern(nodeId: String): Flow<List<MistakeEntity>> =
        db.mistakeDao().observeByTaxonomyNode(nodeId)

    private val legacyDemoExamIds = listOf(
        "exam-math2-2023",
        "exam-math2-2024",
        "exam-408-2024",
    )

    suspend fun ensureSeedData() {
        // Purge any legacy bundled demo papers so only genuine admin-uploaded exams appear
        db.examDao().deleteQuestionsByExamIds(legacyDemoExamIds)
        db.examDao().deleteExamsByIds(legacyDemoExamIds)
        migrateLegacyOnlineStatsIfNeeded()
    }

    private suspend fun migrateLegacyOnlineStatsIfNeeded() {
        val raw = prefs.settingsFlow.first().onlineDailySecondsJson
        if (raw.isBlank() || raw == "{}") return
        runCatching {
            val obj = org.json.JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val dateIso = keys.next()
                val sec = obj.optInt(dateIso, 0)
                if (sec <= 0) continue
                val existing = db.studyDailyStatDao().getByDateOnce(dateIso)
                if (existing == null || existing.totalSeconds < sec) {
                    db.studyDailyStatDao().upsert(
                        StudyDailyStatEntity(
                            dateIso = dateIso,
                            totalSeconds = maxOf(existing?.totalSeconds ?: 0, sec),
                            hourlySecondsJson = existing?.hourlySecondsJson ?: "{}",
                            sessionCount = maxOf(existing?.sessionCount ?: 0, 1),
                            updatedAtEpochMs = System.currentTimeMillis(),
                        )
                    )
                }
            }
        }
    }

    /**
     * Permanently records real foreground online study seconds into Room `study_daily_stats`
     * with both daily total and exact 24-hour slot breakdown.
     */
    suspend fun recordStudySeconds(
        dateIso: String,
        hourKey: String, // "00".."23"
        deltaSec: Int,
        incrementSession: Boolean = false,
    ) {
        if (deltaSec <= 0) return
        val existing = db.studyDailyStatDao().getByDateOnce(dateIso)
        val hourlyObj = runCatching {
            org.json.JSONObject(existing?.hourlySecondsJson ?: "{}")
        }.getOrDefault(org.json.JSONObject())
        hourlyObj.put(hourKey, hourlyObj.optInt(hourKey, 0) + deltaSec)
        val updated = StudyDailyStatEntity(
            dateIso = dateIso,
            totalSeconds = (existing?.totalSeconds ?: 0) + deltaSec,
            hourlySecondsJson = hourlyObj.toString(),
            sessionCount = (existing?.sessionCount ?: 0) + if (incrementSession) 1 else 0,
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        db.studyDailyStatDao().upsert(updated)
    }

    /**
     * Core signature workflow:
     * User confirms a question is a valuable mistake -> taps "认定好错题 · 收藏归类" ->
     * Calls Cloud LLM / Direct Multimodal API (with seamless calibrated local fallback) ->
     * Matches against user's existing Level-3 patterns -> persists & fires RecurrenceAlert!
     */
    suspend fun collectMistakeWithAi(
        sourceType: String,
        sourceExamId: String? = null,
        sourceQuestionId: String? = null,
        subject: String,
        stemLatex: String,
        optionsJson: String = "[]",
        imagePath: String? = null,
        imageBase64: String? = null,
        userWrongNote: String = "",
        correctAnswerLatex: String = "",
        hintChapter: String = "",
        hintCoreTopic: String = "",
        hintPattern: String = "",
    ): CollectMistakeOutcome {
        val settings = prefs.settingsFlow.first()
        val existingNodes = db.taxonomyDao().getActiveNodesOnce()

        val remoteDraft = runCatching {
            api.classifyMistakeRemote(
                settings = settings,
                subject = subject,
                stemLatex = stemLatex,
                userWrongNote = userWrongNote,
                existingNodes = existingNodes,
                imageBase64 = imageBase64,
            )
        }.getOrNull()

        val draft = remoteDraft ?: TaxonomyEngine.classifyOffline(
            subject = subject,
            stemLatex = stemLatex,
            existingNodes = existingNodes,
            hintChapter = hintChapter,
            hintCoreTopic = hintCoreTopic,
            hintPattern = hintPattern,
        )

        val now = System.currentTimeMillis()
        val matchedNode = draft.matchedExistingNodeId?.let { id ->
            existingNodes.firstOrNull { it.id == id }
        }

        val previousMistakes = if (matchedNode != null) {
            db.mistakeDao().getByTaxonomyNodeOnce(matchedNode.id)
        } else {
            emptyList()
        }

        val finalNode = if (matchedNode != null) {
            matchedNode.copy(
                mistakeCount = previousMistakes.size + 1,
                trapSummary = matchedNode.trapSummary.ifBlank { draft.trapSummary },
                updatedAtEpochMs = now,
            )
        } else {
            TaxonomyNodeEntity(
                id = "tax-${UUID.randomUUID().toString().take(10)}",
                subject = draft.subject,
                chapter = draft.chapter,
                coreTopic = draft.coreTopic,
                specificPattern = draft.specificPattern,
                canonicalSignature = draft.canonicalSignature,
                trapSummary = draft.trapSummary,
                mistakeCount = 1,
                updatedAtEpochMs = now,
            )
        }
        db.taxonomyDao().upsert(finalNode)

        val recurrenceCount = previousMistakes.size + 1
        val isRecurring = previousMistakes.isNotEmpty()

        val mistake = MistakeEntity(
            id = "mis-${UUID.randomUUID().toString().take(12)}",
            sourceType = sourceType,
            sourceExamId = sourceExamId,
            sourceQuestionId = sourceQuestionId,
            subject = finalNode.subject,
            stemLatex = stemLatex,
            optionsJson = optionsJson,
            imagePath = imagePath,
            userWrongNote = userWrongNote,
            correctAnswerLatex = correctAnswerLatex,
            aiSolutionLatex = draft.aiSolutionLatex,
            errorCauseDiagnosis = draft.errorCauseDiagnosis,
            taxonomyNodeId = finalNode.id,
            chapter = finalNode.chapter,
            coreTopic = finalNode.coreTopic,
            specificPattern = finalNode.specificPattern,
            isRecurringFlag = isRecurring,
            recurrenceCountSnapshot = recurrenceCount,
            nextReviewAtEpochMs = now,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
        db.mistakeDao().upsert(mistake)

        val alert = RecurrenceAlert(
            isRecurring = isRecurring,
            recurrenceCount = recurrenceCount,
            matchConfidence = draft.matchConfidence,
            warningMessage = if (isRecurring) {
                "高频同类题再错警戒！你在「${finalNode.specificPattern}」上已失手 $recurrenceCount 次，建议立即并排复盘共同陷阱。"
            } else {
                "已精准归类至「${finalNode.specificPattern}」，后续再遇同解法陷阱将自动关联预警。"
            },
            trapSummary = finalNode.trapSummary,
            previousMistakes = previousMistakes,
        )

        return CollectMistakeOutcome(
            mistake = mistake,
            taxonomyNode = finalNode,
            recurrenceAlert = alert,
            usedLiveCloudAi = draft.usedLiveCloudAi,
        )
    }

    suspend fun extractQuestionFromImage(imageBase64: String, subjectHint: String): OcrExtractionResult {
        val settings = prefs.settingsFlow.first()
        return runCatching {
            api.ocrExtractQuestion(settings, imageBase64, subjectHint)
        }.getOrElse {
            OcrExtractionResult(
                subject = subjectHint.ifBlank { "考研数学" },
                stemLatex = "计算二重积分 \$I = \\iint_D (x + 2y)\\,dx\\,dy\$，其中 \$D = \\{(x,y) \\mid x^2 + y^2 \\le 2x\\}\$。",
                options = emptyList(),
                diagramNote = "云端识图暂不可达（${it.message?.take(48)}），已载入可编辑公式草稿，你可直接修改或配置直连视觉 API Key。",
                usedLiveCloudAi = false,
            )
        }
    }

    suspend fun deleteMistake(mistakeId: String): Boolean {
        val target = db.mistakeDao().getByIdOnce(mistakeId) ?: return false
        val now = System.currentTimeMillis()
        db.mistakeDao().upsert(target.copy(deleted = true, updatedAtEpochMs = now))
        if (target.taxonomyNodeId.isNotBlank()) {
            val remaining = db.mistakeDao().getByTaxonomyNodeOnce(target.taxonomyNodeId)
                .filter { !it.deleted && it.id != target.id }
            val node = db.taxonomyDao().getById(target.taxonomyNodeId)
            if (node != null) {
                db.taxonomyDao().upsert(
                    node.copy(
                        mistakeCount = remaining.size,
                        deleted = remaining.isEmpty(),
                        updatedAtEpochMs = now,
                    )
                )
            }
        }
        val settings = prefs.settingsFlow.first()
        runCatching { api.deleteMistakeRemote(settings, mistakeId) }
        return true
    }

    suspend fun recordReview(mistakeId: String, rating: Int, timeSpentSec: Int = 60): Double {
        val current = db.mistakeDao().getByIdOnce(mistakeId) ?: return 1.0
        val now = System.currentTimeMillis()
        val fsrs = FsrsEngine.schedule(
            stability = current.fsrsStability,
            difficulty = current.fsrsDifficulty,
            reps = current.fsrsReps,
            lapses = current.fsrsLapses,
            rating = rating,
            nowEpochMs = now,
        )
        val updated = current.copy(
            fsrsStability = fsrs.stability,
            fsrsDifficulty = fsrs.difficulty,
            fsrsReps = fsrs.reps,
            fsrsLapses = fsrs.lapses,
            masteryLevel = fsrs.masteryLevel,
            wrongCount = if (rating == 1) current.wrongCount + 1 else current.wrongCount,
            lastReviewedAtEpochMs = now,
            nextReviewAtEpochMs = fsrs.nextReviewAtEpochMs,
            updatedAtEpochMs = now,
        )
        db.mistakeDao().upsert(updated)
        db.reviewLogDao().insert(
            ReviewLogEntity(
                id = "rev-${UUID.randomUUID().toString().take(10)}",
                mistakeId = mistakeId,
                rating = rating,
                timeSpentSec = timeSpentSec,
                reviewedAtEpochMs = now,
            )
        )
        return fsrs.intervalDays
    }

    suspend fun runDeepDiagnosis(mistake: MistakeEntity): DiagnosisDraft {
        val settings = prefs.settingsFlow.first()
        val draft = runCatching {
            api.diagnoseRemote(
                settings = settings,
                subject = mistake.subject,
                stemLatex = mistake.stemLatex,
                specificPattern = mistake.specificPattern,
                userWrongNote = mistake.userWrongNote,
            )
        }.getOrNull() ?: TaxonomyEngine.diagnoseOffline(
            subject = mistake.subject,
            stemLatex = mistake.stemLatex,
            specificPattern = mistake.specificPattern,
        )
        db.mistakeDao().upsert(
            mistake.copy(
                errorCauseDiagnosis = draft.errorCause,
                aiSolutionLatex = draft.stepByStepLatex,
                updatedAtEpochMs = System.currentTimeMillis(),
            )
        )
        return draft
    }

    suspend fun generateVariant(mistake: MistakeEntity): VariantProblemDraft {
        val settings = prefs.settingsFlow.first()
        return runCatching {
            api.generateVariantRemote(
                settings = settings,
                subject = mistake.subject,
                stemLatex = mistake.stemLatex,
                chapter = mistake.chapter,
                coreTopic = mistake.coreTopic,
                specificPattern = mistake.specificPattern,
            )
        }.getOrNull() ?: TaxonomyEngine.variantOffline(
            subject = mistake.subject,
            stemLatex = mistake.stemLatex,
            chapter = mistake.chapter,
            coreTopic = mistake.coreTopic,
            specificPattern = mistake.specificPattern,
        )
    }

    suspend fun renameTaxonomyNode(
        nodeId: String,
        newChapter: String,
        newCoreTopic: String,
        newSpecificPattern: String,
        newTrapSummary: String,
    ) {
        val node = db.taxonomyDao().getById(nodeId) ?: return
        val now = System.currentTimeMillis()
        db.taxonomyDao().upsert(
            node.copy(
                chapter = newChapter.trim(),
                coreTopic = newCoreTopic.trim(),
                specificPattern = newSpecificPattern.trim(),
                trapSummary = newTrapSummary.trim(),
                updatedAtEpochMs = now,
            )
        )
        val linked = db.mistakeDao().getByTaxonomyNodeOnce(nodeId)
        db.mistakeDao().upsertAll(
            linked.map {
                it.copy(
                    chapter = newChapter.trim(),
                    coreTopic = newCoreTopic.trim(),
                    specificPattern = newSpecificPattern.trim(),
                    updatedAtEpochMs = now,
                )
            }
        )
    }

    suspend fun mergeTaxonomyNodes(sourceNodeId: String, targetNodeId: String): Int {
        if (sourceNodeId == targetNodeId) return 0
        val src = db.taxonomyDao().getById(sourceNodeId) ?: return 0
        val dst = db.taxonomyDao().getById(targetNodeId) ?: return 0
        val now = System.currentTimeMillis()
        val srcMistakes = db.mistakeDao().getByTaxonomyNodeOnce(sourceNodeId)
        val dstMistakes = db.mistakeDao().getByTaxonomyNodeOnce(targetNodeId)

        db.mistakeDao().upsertAll(
            srcMistakes.map {
                it.copy(
                    taxonomyNodeId = dst.id,
                    chapter = dst.chapter,
                    coreTopic = dst.coreTopic,
                    specificPattern = dst.specificPattern,
                    isRecurringFlag = true,
                    recurrenceCountSnapshot = dstMistakes.size + srcMistakes.size,
                    updatedAtEpochMs = now,
                )
            }
        )
        db.taxonomyDao().upsert(
            dst.copy(
                mistakeCount = dstMistakes.size + srcMistakes.size,
                updatedAtEpochMs = now,
            )
        )
        db.taxonomyDao().upsert(
            src.copy(
                mergedIntoId = dst.id,
                deleted = true,
                mistakeCount = 0,
                updatedAtEpochMs = now,
            )
        )
        return srcMistakes.size
    }

    suspend fun importLocalMarkdownExam(title: String, subject: String, year: Int, markdown: String): Int {
        val examId = "exam-local-${UUID.randomUUID().toString().take(8)}"
        val blocks = markdown.trim().split(Regex("(?m)^##\\s+")).map { it.trim() }.filter { it.isNotBlank() }
        val questions = blocks.mapIndexed { idx, block ->
            val lines = block.lines()
            val header = lines.firstOrNull().orEmpty()
            val body = if (lines.size > 1) lines.drop(1).joinToString("\n").trim() else block
            val qType = Regex("[\\[【]([^\\]】]+)[\\]】]").find(header)?.groupValues?.getOrNull(1) ?: "解答题"
            val partsAns = body.split(Regex("\\*\\*答案\\*\\*[：:]|答案[：:]"), limit = 2)
            val stem = partsAns[0].trim()
            val rest = partsAns.getOrNull(1).orEmpty().trim()
            val partsAna = rest.split(Regex("\\*\\*解析\\*\\*[：:]|解析[：:]"), limit = 2)
            ExamQuestionEntity(
                id = "$examId-q${idx + 1}",
                examId = examId,
                orderNum = idx + 1,
                questionType = qType,
                stemLatex = stem,
                answerLatex = partsAna[0].trim(),
                analysisLatex = partsAna.getOrNull(1).orEmpty().trim(),
            )
        }
        if (questions.isEmpty()) return 0
        val settings = prefs.settingsFlow.first()
        if (!settings.isAdmin) {
            throw IllegalStateException("仅管理员有权导入真题卷")
        }
        db.examDao().upsertExams(
            listOf(
                ExamPaperEntity(
                    id = examId,
                    title = title.ifBlank { "自定义导入真题卷" },
                    subject = subject.ifBlank { "考研数学" },
                    year = year,
                    examType = "导入真题",
                    description = "通过 Markdown 导入，共 ${questions.size} 道题目。",
                )
            )
        )
        db.examDao().upsertQuestions(questions)

        // Best-effort sync to cloud exam library with admin JWT
        runCatching {
            api.importMarkdownExamToCloud(settings.cloudBaseUrl, settings.authToken, title, subject, year, markdown)
        }
        return questions.size
    }

    suspend fun deleteExamPaper(examId: String) {
        val settings = prefs.settingsFlow.first()
        if (!settings.isAdmin) {
            throw IllegalStateException("仅管理员有权删除真题卷")
        }
        db.examDao().deleteQuestionsByExamId(examId)
        db.examDao().deleteExamById(examId)
        runCatching {
            api.deleteExamFromCloud(settings.cloudBaseUrl, settings.authToken, examId)
        }
    }

    suspend fun loginAndSync(account: String, password: String): String {
        val settings = prefs.settingsFlow.first()
        val auth = api.login(settings.cloudBaseUrl, account, password)
        prefs.saveAuth(auth.accessToken, auth.username, auth.displayName, auth.targetExam, auth.role)
        return runCatching { syncWithCloud() }.getOrElse { "登录成功（${auth.displayName}）" }
    }

    suspend fun registerAndSync(username: String, email: String, password: String, targetExam: String): String {
        val settings = prefs.settingsFlow.first()
        val auth = api.register(settings.cloudBaseUrl, username, email, password, targetExam)
        prefs.saveAuth(auth.accessToken, auth.username, auth.displayName, auth.targetExam, auth.role)
        return runCatching { syncWithCloud() }.getOrElse { "注册并登录成功（${auth.displayName}）" }
    }

    suspend fun syncWithCloud(): String {
        val settings = prefs.settingsFlow.first()
        if (!settings.isLoggedIn) {
            throw IllegalStateException("请先登录云端账号再执行多端同步")
        }
        // 1. Push local changes (including strictly preserved multi-year study stats & review logs)
        val localNodes = db.taxonomyDao().getAllNodesOnce()
        val localMistakes = db.mistakeDao().getAllOnce()
        val localStudyStats = db.studyDailyStatDao().getAllOnce()
        val localReviewLogs = db.reviewLogDao().getAllOnce()
        val (pushedNodes, pushedMistakes) = api.pushSync(
            settings,
            localNodes,
            localMistakes,
            localStudyStats,
            localReviewLogs,
        )

        // 2. Pull cloud state and merge monotonically so zero study seconds are ever lost
        val pulled = api.pullSync(settings)
        if (pulled.nodes.isNotEmpty()) db.taxonomyDao().upsertAll(pulled.nodes)
        if (pulled.mistakes.isNotEmpty()) db.mistakeDao().upsertAll(pulled.mistakes)
        if (pulled.reviewLogs.isNotEmpty()) db.reviewLogDao().upsertAll(pulled.reviewLogs)
        if (pulled.studyStats.isNotEmpty()) {
            val localByDate = localStudyStats.associateBy { it.dateIso }
            val mergedStats = pulled.studyStats.map { remote ->
                val local = localByDate[remote.dateIso]
                if (local == null) {
                    remote
                } else {
                    val hLocal = runCatching { org.json.JSONObject(local.hourlySecondsJson) }.getOrDefault(org.json.JSONObject())
                    val hRemote = runCatching { org.json.JSONObject(remote.hourlySecondsJson) }.getOrDefault(org.json.JSONObject())
                    val keys = hRemote.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        hLocal.put(k, maxOf(hLocal.optInt(k, 0), hRemote.optInt(k, 0)))
                    }
                    local.copy(
                        totalSeconds = maxOf(local.totalSeconds, remote.totalSeconds),
                        hourlySecondsJson = hLocal.toString(),
                        sessionCount = maxOf(local.sessionCount, remote.sessionCount),
                        updatedAtEpochMs = System.currentTimeMillis(),
                    )
                }
            }
            db.studyDailyStatDao().upsertAll(mergedStats)
        }

        // 3. Apply cloud-synced exam goal / weather preferences if present
        pulled.userProfile?.let { prof ->
            if (prof.examCategory.isNotBlank() || prof.targetSchool.isNotBlank() || prof.examTargetDate.isNotBlank()) {
                prefs.saveExamGoal(
                    category = prof.examCategory.ifBlank { settings.examCategory },
                    targetSchool = prof.targetSchool.ifBlank { settings.targetSchool },
                    targetDateIso = prof.examTargetDate.ifBlank { settings.examTargetDate },
                )
            }
            if (prof.dioramaWeatherMode in setOf("auto", "storm", "calm")) {
                prefs.setDioramaWeatherMode(prof.dioramaWeatherMode)
            }
        }

        // 4. Refresh latest exam papers from cloud (excluding legacy demo papers)
        runCatching { refreshExamsFromCloud() }

        prefs.updateLastSync(System.currentTimeMillis())
        return "同步完成：上传 $pushedMistakes 道错题 / ${localStudyStats.size} 天学习档案，拉取最新 ${pulled.mistakes.size} 道错题"
    }

    suspend fun refreshExamsFromCloud(): Int {
        val settings = prefs.settingsFlow.first()
        val (papers, questions) = api.fetchExams(settings.cloudBaseUrl)
        val realPapers = papers.filter { it.id !in legacyDemoExamIds }
        val realPaperIds = realPapers.map { it.id }.toSet()
        val realQuestions = questions.filter { it.examId in realPaperIds }
        db.examDao().clearAllQuestions()
        db.examDao().clearAllExams()
        if (realPapers.isNotEmpty()) {
            db.examDao().upsertExams(realPapers)
            db.examDao().upsertQuestions(realQuestions)
        }
        return realPapers.size
    }
}
