package com.jaroapps.automotivetycoon.feature.persistence.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [GameSaveEntity::class, ActiveSaveEntity::class],
    version = 1,
    exportSchema = true
)
abstract class AutomotiveTycoonDatabase : RoomDatabase() {
    abstract fun gameSaveDao(): GameSaveDao
}
