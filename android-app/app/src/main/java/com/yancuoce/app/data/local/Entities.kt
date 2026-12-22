package com.yancuoce.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "taxonomy_nodes",
    indices = [Index("subject"), Index("chapter")]
)
data class TaxonomyNodeEntity(
    @PrimaryKey val id: String,
    val subject: String,
    val chapter: String,
    val coreTopic: String,
    val specificPattern: String,
    val canonicalSignature: String = "",
    val trapSummary: String = "",
    val mistakeCount: Int = 0,
    val mergedIntoId: String? = null,
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val deleted: Boolean = false,
)

@Serializable
@Entity(
    tableName = "mistakes",
    indices = [Index("taxonomyNodeId"), Index("nextReviewAtEpochMs"), Index("subject")]
)
data class MistakeEntity(
    @PrimaryKey val id: String,
    val sourceType: String = "exam", // exam | camera | manual
    val sourceExamId: String? = null,
    val sourceQuestionId: String? = null,
    val subject: String = "考研数学",
    val stemLatex: String,
    val optionsJson: String = "[]",
    val imagePath: String? = null,
    val userWrongNote: String = "",
    val correctAnswerLatex: String = "",
    val aiSolutionLatex: String = "",
    val errorCauseDiagnosis: String = "",
    val taxonomyNodeId: String,
    val chapter: String,
    val coreTopic: String,
    val specificPattern: String,
    val isRecurringFlag: Boolean = false,
    val recurrenceCountSnapshot: Int = 1,
    val fsrsStability: Double = 1.0,
    val fsrsDifficulty: Double = 5.0,
    val fsrsReps: Int = 0,
    val fsrsLapses: Int = 0,
    val masteryLevel: Double = 0.15,
    val wrongCount: Int = 1,
    val nextReviewAtEpochMs: Long = System.currentTimeMillis(),
    val lastReviewedAtEpochMs: Long? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val deleted: Boolean = false,
)

@Serializable
@Entity(tableName = "exam_papers")
data class ExamPaperEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subject: String,
    val year: Int,
    val examType: String,
    val description: String,
    val version: Int = 1,
)

@Serializable
@Entity(
    tableName = "exam_questions",
    indices = [Index("examId")]
)
data class ExamQuestionEntity(
    @PrimaryKey val id: String,
    val examId: String,
    val orderNum: Int,
    val questionType: String,
    val stemLatex: String,
    val optionsJson: String = "[]",
    val answerLatex: String = "",
    val analysisLatex: String = "",
    val hintChapter: String = "",
    val hintCoreTopic: String = "",
    val hintPattern: String = "",
    val imageUrl: String = "",
)

@Serializable
@Entity(
    tableName = "review_logs",
    indices = [Index("mistakeId")]
)
data class ReviewLogEntity(
    @PrimaryKey val id: String,
    val mistakeId: String,
    val rating: Int, // 1=Again, 2=Hard, 3=Good, 4=Easy
    val timeSpentSec: Int = 60,
    val reviewedAtEpochMs: Long = System.currentTimeMillis(),
)

/**
 * Strictly preserved multi-year daily & hourly study telemetry.
 * Never auto-pruned; powers annual totals, monthly curves/heatmaps, hourly distributions,
 * cloud multi-device sync, encrypted backup, and Channel-2 AI Annual Study Wrapped Reports.
 */
@Serializable
@Entity(tableName = "study_daily_stats")
data class StudyDailyStatEntity(
    @PrimaryKey val dateIso: String, // YYYY-MM-DD
    val totalSeconds: Int = 0,
    val hourlySecondsJson: String = "{}", // {"00": 0, ..., "23": 1200}
    val sessionCount: Int = 0,
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
)
