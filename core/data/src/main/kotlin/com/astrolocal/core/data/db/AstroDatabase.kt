package com.astrolocal.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [ProfileEntity::class, ReadingEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AstroDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun readingDao(): ReadingDao

    companion object {
        const val NAME = "astrolocal.db"
    }
}
