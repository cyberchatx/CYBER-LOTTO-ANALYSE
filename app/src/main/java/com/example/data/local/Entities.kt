package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "draws")
data class DrawEntity(
    @PrimaryKey val id: String,
    val lotteryType: String,
    val drawDate: String, // YYYY-MM-DD
    val mainNumbersCsv: String,
    val bonusNumbersCsv: String,
    val sourceName: String,
    val sourceUrl: String,
    val fetchedAtMillis: Long,
    val verified: Boolean = true,
)

@Entity(tableName = "suggestion_batches")
data class SuggestionBatchEntity(
    @PrimaryKey val id: String,
    val lotteryType: String,
    val modelVersion: String,
    val basedOnDrawCount: Int,
    val createdAtMillis: Long,
    val targetNote: String,
    val status: String, // PENDING / EVALUATED
    val ticketsJson: String,
    val evaluatedDrawDate: String? = null,
    val evaluatedMainCsv: String? = null,
    val evaluatedBonusCsv: String? = null,
    val bestMainHits: Int? = null,
    val bestBonusHits: Int? = null,
    val avgMainHits: Double? = null,
    val avgBonusHits: Double? = null,
    val calibrationNote: String? = null,
)

@Entity(tableName = "model_runs")
data class ModelRunEntity(
    @PrimaryKey val id: String,
    val lotteryType: String,
    val modelVersion: String,
    val drawCount: Int,
    val evaluatedDraws: Int,
    val bestModelName: String,
    val bestAvgMainHits: Double,
    val randomAvgMainHits: Double,
    val deltaVsRandom: Double,
    val pValue: Double,
    val hasProvenAdvantage: Boolean,
    val createdAtMillis: Long,
    val notes: String,
)

@Entity(tableName = "learning_logs")
data class LearningLogEntity(
    @PrimaryKey val id: String,
    val lotteryType: String,
    val category: String,
    val title: String,
    val detail: String,
    val createdAtMillis: Long,
)
