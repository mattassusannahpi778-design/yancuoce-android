package com.yancuoce.app.domain

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

data class FsrsScheduleResult(
    val stability: Double,
    val difficulty: Double,
    val reps: Int,
    val lapses: Int,
    val masteryLevel: Double,
    val intervalDays: Double,
    val nextReviewAtEpochMs: Long,
)

/**
 * FSRS-4.5 spaced repetition scheduler tuned for high-density exam mistakes (考研高数/线代/408).
 * Ratings: 1=不会(Again), 2=模糊(Hard), 3=掌握(Good), 4=秒杀(Easy).
 */
object FsrsEngine {
    private const val TARGET_RETENTION = 0.90
    private const val DAY_MS = 86_400_000L

    fun schedule(
        stability: Double,
        difficulty: Double,
        reps: Int,
        lapses: Int,
        rating: Int,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): FsrsScheduleResult {
        val r = rating.coerceIn(1, 4)
        val initStability = when (r) {
            1 -> 0.4
            2 -> 1.2
            3 -> 3.0
            else -> 7.0
        }

        val newStability: Double
        val newDifficulty: Double
        val newReps: Int
        val newLapses: Int

        if (reps == 0) {
            newStability = initStability
            newDifficulty = (5.5 - (r - 3) * 1.1).coerceIn(1.0, 10.0)
            newReps = if (r == 1) 0 else 1
            newLapses = lapses + if (r == 1) 1 else 0
        } else {
            val deltaD = -(r - 3) * 0.72
            newDifficulty = (0.85 * (difficulty + deltaD) + 0.15 * 5.0).coerceIn(1.0, 10.0)

            if (r == 1) {
                newStability = max(0.35, stability * 0.28)
                newLapses = lapses + 1
                newReps = max(0, reps - 1)
            } else {
                val diffFactor = (11.0 - newDifficulty) / 6.0
                val ratingBonus = when (r) {
                    2 -> 1.25
                    3 -> 2.15
                    else -> 3.10
                }
                val growth = 1.0 + exp(-0.18 * ln(1.0 + stability)) * diffFactor * (ratingBonus - 1.0)
                newStability = (stability * growth).coerceIn(0.5, 180.0)
                newReps = reps + 1
                newLapses = lapses
            }
        }

        val intervalDays = if (r == 1) {
            0.25 // 6 hours
        } else {
            max(1.0, round(newStability * (9.0 * (1.0 / TARGET_RETENTION - 1.0)) * 10.0) / 10.0)
        }

        var mastery = 1.0 - exp(-newStability / 14.0)
        if (r == 1) mastery = min(mastery, 0.20)
        mastery = (round(mastery.coerceIn(0.05, 0.99) * 1000.0) / 1000.0)

        return FsrsScheduleResult(
            stability = round(newStability * 1000.0) / 1000.0,
            difficulty = round(newDifficulty * 1000.0) / 1000.0,
            reps = newReps,
            lapses = newLapses,
            masteryLevel = mastery,
            intervalDays = intervalDays,
            nextReviewAtEpochMs = nowEpochMs + (intervalDays * DAY_MS).toLong(),
        )
    }

    fun formatIntervalLabel(intervalDays: Double): String {
        return when {
            intervalDays < 1.0 -> "${(intervalDays * 24).toInt()} 小时后"
            intervalDays < 30.0 -> "${intervalDays.toInt()} 天后"
            else -> "${(intervalDays / 30.0).toInt()} 个月后"
        }
    }
}
