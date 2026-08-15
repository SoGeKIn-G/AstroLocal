package com.astrolocal.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {

    @Query("SELECT * FROM profiles ORDER BY isPrimary DESC, createdAt DESC")
    fun observeAll(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles WHERE id = :id")
    suspend fun byId(id: Long): ProfileEntity?

    @Query("SELECT * FROM profiles WHERE isPrimary = 1 LIMIT 1")
    fun observePrimary(): Flow<ProfileEntity?>

    @Upsert
    suspend fun upsert(profile: ProfileEntity): Long

    @Query("UPDATE profiles SET isPrimary = (id = :id)")
    suspend fun setPrimary(id: Long)

    @Query("DELETE FROM profiles WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface ReadingDao {

    @Query(
        """
        SELECT * FROM readings
        WHERE profileId = :profileId AND kind = :kind AND windowStart = :windowStart
        LIMIT 1
        """,
    )
    suspend fun find(profileId: Long, kind: String, windowStart: Long): ReadingEntity?

    @Query("SELECT * FROM readings WHERE profileId = :profileId ORDER BY generatedAt DESC")
    fun observeForProfile(profileId: Long): Flow<List<ReadingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reading: ReadingEntity): Long

    /** Deleting a profile's readings keeps stale narratives from resurfacing after an edit. */
    @Query("DELETE FROM readings WHERE profileId = :profileId")
    suspend fun deleteForProfile(profileId: Long)
}
