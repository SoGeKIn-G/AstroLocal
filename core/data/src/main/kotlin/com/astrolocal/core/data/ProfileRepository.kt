package com.astrolocal.core.data

import com.astrolocal.core.data.db.ProfileDao
import com.astrolocal.core.data.db.ProfileEntity
import com.astrolocal.core.model.BirthData
import com.astrolocal.core.model.GeoCoordinates
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** A saved person plus their parsed birth data. */
data class Profile(
    val id: Long,
    val name: String,
    val birthData: BirthData,
    val isPrimary: Boolean,
)

@Singleton
class ProfileRepository @Inject constructor(
    private val profileDao: ProfileDao,
) {

    fun observeAll(): Flow<List<Profile>> =
        profileDao.observeAll().map { entities -> entities.map(::toProfile) }

    fun observePrimary(): Flow<Profile?> =
        profileDao.observePrimary().map { it?.let(::toProfile) }

    suspend fun byId(id: Long): Profile? = profileDao.byId(id)?.let(::toProfile)

    /**
     * Inserts or updates. Passing an existing [id] edits that profile in place, which is what
     * makes correcting a birth time possible — Room's upsert would otherwise create a
     * duplicate every time.
     */
    suspend fun save(
        name: String,
        birthData: BirthData,
        isPrimary: Boolean = false,
        id: Long = 0,
    ): Long {
        val newId = profileDao.upsert(toEntity(id, name, birthData, isPrimary))
        // upsert returns -1 when it updated rather than inserted.
        return if (newId > 0) newId else id
    }

    suspend fun setPrimary(id: Long) = profileDao.setPrimary(id)

    suspend fun delete(id: Long) = profileDao.delete(id)

    private fun toProfile(entity: ProfileEntity) = Profile(
        id = entity.id,
        name = entity.name,
        birthData = BirthData(
            localDateTime = LocalDateTime.parse(entity.localDateTime),
            zoneId = ZoneId.of(entity.zoneId),
            coordinates = GeoCoordinates(entity.latitude, entity.longitude),
            placeName = entity.placeName,
            timeIsApproximate = entity.timeIsApproximate,
        ),
        isPrimary = entity.isPrimary,
    )

    private fun toEntity(id: Long, name: String, birthData: BirthData, isPrimary: Boolean) =
        ProfileEntity(
            id = id,
            name = name,
            localDateTime = birthData.localDateTime.toString(),
            zoneId = birthData.zoneId.id,
            latitude = birthData.coordinates.latitude,
            longitude = birthData.coordinates.longitude,
            placeName = birthData.placeName,
            timeIsApproximate = birthData.timeIsApproximate,
            isPrimary = isPrimary,
        )
}
