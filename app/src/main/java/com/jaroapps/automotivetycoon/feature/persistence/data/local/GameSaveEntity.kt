package com.jaroapps.automotivetycoon.feature.persistence.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "game_saves",
    indices = [Index(value = ["updatedAtEpochMillis"])]
)
data class GameSaveEntity(
    @PrimaryKey val saveId: String,
    val companyName: String,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
    val currentYear: Int,
    val currentQuarter: Int,
    val gameStatePayload: String,
    val planningSessionPayload: String?,
    val quarterReportsPayload: String
)

@Entity(tableName = "active_save")
data class ActiveSaveEntity(
    @PrimaryKey val singletonId: Int = SINGLETON_ID,
    val saveId: String?
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}
