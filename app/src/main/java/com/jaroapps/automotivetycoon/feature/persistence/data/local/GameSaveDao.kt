package com.jaroapps.automotivetycoon.feature.persistence.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GameSaveDao {
    @Query("SELECT * FROM game_saves ORDER BY updatedAtEpochMillis DESC, createdAtEpochMillis DESC")
    fun observeAll(): Flow<List<GameSaveEntity>>

    @Query("SELECT * FROM game_saves ORDER BY updatedAtEpochMillis DESC, createdAtEpochMillis DESC")
    suspend fun getAll(): List<GameSaveEntity>

    @Query("SELECT * FROM game_saves WHERE saveId = :saveId LIMIT 1")
    suspend fun getById(saveId: String): GameSaveEntity?

    @Query(
        """
        SELECT game_saves.* FROM game_saves
        INNER JOIN active_save ON active_save.saveId = game_saves.saveId
        WHERE active_save.singletonId = 1
        LIMIT 1
        """
    )
    fun observeActiveSave(): Flow<GameSaveEntity?>

    @Query("SELECT saveId FROM active_save WHERE singletonId = 1 LIMIT 1")
    fun observeActiveSaveId(): Flow<String?>

    @Query("SELECT saveId FROM active_save WHERE singletonId = 1 LIMIT 1")
    suspend fun getActiveSaveId(): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(save: GameSaveEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setActiveSave(activeSave: ActiveSaveEntity)

    @Query("DELETE FROM game_saves WHERE saveId = :saveId")
    suspend fun deleteById(saveId: String)

    @Query("DELETE FROM game_saves")
    suspend fun deleteAll()
}
