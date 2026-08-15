package com.astrolocal.core.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A saved person whose chart the user reads.
 *
 * Birth *local* time and zone id are stored separately rather than as a single UTC instant.
 * If the timezone database is later corrected for a historical date, the instant can be
 * recomputed; if only the instant were stored, the original wall-clock time would be lost
 * and the error would be permanent.
 */
@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** ISO-8601 local date-time, e.g. `1990-05-15T10:30`. */
    val localDateTime: String,
    /** IANA zone id, e.g. `Asia/Kolkata`. */
    val zoneId: String,
    val latitude: Double,
    val longitude: Double,
    val placeName: String?,
    val timeIsApproximate: Boolean = false,
    val isPrimary: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * A cached generated reading.
 *
 * Generation on-device takes seconds, so re-running it on every screen visit would be a
 * poor experience. [signalsJson] is stored alongside the text so the UI can show what the
 * reading was based on, and so output can be audited for claims the signals never supported.
 */
@Entity(
    tableName = "readings",
    indices = [Index(value = ["profileId", "kind", "windowStart"], unique = true)],
)
data class ReadingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val kind: String,
    val zodiac: String,
    val domain: String,
    val windowStart: Long,
    val windowEnd: Long,
    val text: String,
    val signalsJson: String,
    val modelId: String,
    val generatedAt: Long,
)
