package com.yancuoce.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TaxonomyDao {
    @Query("SELECT * FROM taxonomy_nodes WHERE deleted = 0 AND mergedIntoId IS NULL ORDER BY mistakeCount DESC, chapter ASC")
    fun observeActiveNodes(): Flow<List<TaxonomyNodeEntity>>

    @Query("SELECT * FROM taxonomy_nodes WHERE deleted = 0 AND mergedIntoId IS NULL")
    suspend fun getActiveNodesOnce(): List<TaxonomyNodeEntity>

    @Query("SELECT * FROM taxonomy_nodes")
    suspend fun getAllNodesOnce(): List<TaxonomyNodeEntity>

    @Query("SELECT * FROM taxonomy_nodes WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TaxonomyNodeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(node: TaxonomyNodeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(nodes: List<TaxonomyNodeEntity>)

    @Query("DELETE FROM taxonomy_nodes")
    suspend fun clearAll()
}

@Dao
interface MistakeDao {
    @Query("SELECT * FROM mistakes WHERE deleted = 0 ORDER BY createdAtEpochMs DESC")
    fun observeAllMistakes(): Flow<List<MistakeEntity>>

    @Query("SELECT * FROM mistakes WHERE deleted = 0 AND taxonomyNodeId = :nodeId ORDER BY createdAtEpochMs DESC")
    fun observeByTaxonomyNode(nodeId: String): Flow<List<MistakeEntity>>

    @Query("SELECT * FROM mistakes WHERE deleted = 0 AND taxonomyNodeId = :nodeId ORDER BY createdAtEpochMs DESC")
    suspend fun getByTaxonomyNodeOnce(nodeId: String): List<MistakeEntity>

    @Query("SELECT * FROM mistakes WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<MistakeEntity?>

    @Query("SELECT * FROM mistakes WHERE id = :id LIMIT 1")
    suspend fun getByIdOnce(id: String): MistakeEntity?

    @Query("SELECT * FROM mistakes WHERE deleted = 0")
    suspend fun getAllActiveOnce(): List<MistakeEntity>

    @Query("SELECT * FROM mistakes")
    suspend fun getAllOnce(): List<MistakeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(mistake: MistakeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(mistakes: List<MistakeEntity>)

    @Query("DELETE FROM mistakes")
    suspend fun clearAll()
}

@Dao
interface ExamDao {
    @Query("SELECT * FROM exam_papers ORDER BY year DESC, title ASC")
    fun observeExams(): Flow<List<ExamPaperEntity>>

    @Query("SELECT * FROM exam_questions WHERE examId = :examId ORDER BY orderNum ASC")
    fun observeQuestionsForExam(examId: String): Flow<List<ExamQuestionEntity>>

    @Query("SELECT * FROM exam_questions ORDER BY examId ASC, orderNum ASC")
    fun observeAllQuestions(): Flow<List<ExamQuestionEntity>>

    @Query("SELECT COUNT(*) FROM exam_papers")
    suspend fun countExams(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExams(exams: List<ExamPaperEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQuestions(questions: List<ExamQuestionEntity>)

    @Query("DELETE FROM exam_papers WHERE id IN (:ids)")
    suspend fun deleteExamsByIds(ids: List<String>)

    @Query("DELETE FROM exam_questions WHERE examId IN (:ids)")
    suspend fun deleteQuestionsByExamIds(ids: List<String>)

    @Query("DELETE FROM exam_papers WHERE id = :examId")
    suspend fun deleteExamById(examId: String)

    @Query("DELETE FROM exam_questions WHERE examId = :examId")
    suspend fun deleteQuestionsByExamId(examId: String)

    @Query("DELETE FROM exam_papers")
    suspend fun clearAllExams()

    @Query("DELETE FROM exam_questions")
    suspend fun clearAllQuestions()
}

@Dao
interface ReviewLogDao {
    @Query("SELECT * FROM review_logs ORDER BY reviewedAtEpochMs DESC LIMIT 100")
    fun observeRecentLogs(): Flow<List<ReviewLogEntity>>

    @Query("SELECT * FROM review_logs")
    suspend fun getAllOnce(): List<ReviewLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ReviewLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(logs: List<ReviewLogEntity>)

    @Query("DELETE FROM review_logs")
    suspend fun clearAll()
}

@Dao
interface StudyDailyStatDao {
    @Query("SELECT * FROM study_daily_stats ORDER BY dateIso ASC")
    fun observeAllStats(): Flow<List<StudyDailyStatEntity>>

    @Query("SELECT * FROM study_daily_stats ORDER BY dateIso ASC")
    suspend fun getAllOnce(): List<StudyDailyStatEntity>

    @Query("SELECT * FROM study_daily_stats WHERE dateIso = :dateIso LIMIT 1")
    suspend fun getByDateOnce(dateIso: String): StudyDailyStatEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(stat: StudyDailyStatEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(stats: List<StudyDailyStatEntity>)
}
