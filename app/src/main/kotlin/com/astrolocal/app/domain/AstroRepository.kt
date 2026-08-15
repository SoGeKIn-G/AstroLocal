package com.astrolocal.app.domain

import com.astrolocal.core.data.Profile
import com.astrolocal.core.data.ProfileRepository
import com.astrolocal.core.ephemeris.ChartCalculator
import com.astrolocal.core.model.BirthData
import com.astrolocal.core.model.Body
import com.astrolocal.core.model.Chart
import com.astrolocal.core.model.ChartSettings
import com.astrolocal.core.model.GeoCoordinates
import com.astrolocal.core.model.Zodiac
import com.astrolocal.core.vedic.KundliAnalysis
import com.astrolocal.core.vedic.KundliAnalyzer
import com.astrolocal.core.vedic.Panchang
import com.astrolocal.core.vedic.PanchangCalculator
import com.astrolocal.core.vedic.SadeSatiStatus
import com.astrolocal.core.vedic.Doshas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** A profile together with everything derived from its chart. */
data class ProfileAnalysis(
    val profile: Profile,
    val vedicChart: Chart,
    val westernChart: Chart,
    val analysis: KundliAnalysis,
    val sadeSati: SadeSatiStatus,
)

/**
 * The single place charts are cast and analysed.
 *
 * Results are memoised per profile because several screens need the same analysis, and two
 * screens computing it independently could disagree if settings ever diverge. Casting is
 * only a few milliseconds, but it happens off the main thread regardless.
 */
@Singleton
class AstroRepository @Inject constructor(
    private val calculator: ChartCalculator,
    private val profileRepository: ProfileRepository,
) {

    private val cache = mutableMapOf<Long, ProfileAnalysis>()

    suspend fun analyze(profile: Profile): ProfileAnalysis = withContext(Dispatchers.Default) {
        cache[profile.id]?.let { return@withContext it }

        val vedic = calculator.calculate(profile.birthData, ChartSettings.VEDIC)
        val western = calculator.calculate(profile.birthData, ChartSettings.WESTERN)
        val analysis = KundliAnalyzer.analyze(vedic)

        val saturnSign = transitChart(Instant.now(), profile.birthData.coordinates)
            .let { transit -> transit.longitudeOf(Body.SATURN) }
            ?.let { com.astrolocal.core.model.ZodiacSign.fromLongitude(it) }

        val moonSign = analysis.moonSign
        val sadeSati = if (moonSign != null && saturnSign != null) {
            Doshas.sadeSati(moonSign, saturnSign)
        } else {
            SadeSatiStatus(false, null, null, null, "Not enough chart data.")
        }

        ProfileAnalysis(profile, vedic, western, analysis, sadeSati)
            .also { cache[profile.id] = it }
    }

    suspend fun analyzePrimary(): ProfileAnalysis? =
        profileRepository.observePrimary().firstOrNull()?.let { analyze(it) }

    /** Chart of the sky right now, used for transits and the Panchang. */
    suspend fun transitChart(
        at: Instant = Instant.now(),
        coordinates: GeoCoordinates = GeoCoordinates(0.0, 0.0),
    ): Chart = withContext(Dispatchers.Default) {
        calculator.calculate(
            BirthData(
                localDateTime = LocalDateTime.ofInstant(at, ZoneId.of("UTC")),
                zoneId = ZoneId.of("UTC"),
                coordinates = coordinates,
                timeIsApproximate = true,
            ),
            ChartSettings.VEDIC,
        )
    }

    suspend fun panchang(
        at: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault(),
        coordinates: GeoCoordinates = GeoCoordinates(0.0, 0.0),
    ): Panchang = withContext(Dispatchers.Default) {
        val sky = transitChart(at, coordinates)
        PanchangCalculator.compute(
            sunSiderealLongitude = sky.longitudeOf(Body.SUN) ?: 0.0,
            moonSiderealLongitude = sky.longitudeOf(Body.MOON) ?: 0.0,
            dayOfWeek = at.atZone(zone).dayOfWeek,
        )
    }

    /** Chart cast on demand without saving a profile — used by Kundli Matching. */
    suspend fun castChart(birthData: BirthData, zodiac: Zodiac = Zodiac.SIDEREAL): Chart =
        withContext(Dispatchers.Default) {
            calculator.calculate(
                birthData,
                if (zodiac == Zodiac.SIDEREAL) ChartSettings.VEDIC else ChartSettings.WESTERN,
            )
        }

    fun invalidate(profileId: Long) {
        cache.remove(profileId)
    }
}
