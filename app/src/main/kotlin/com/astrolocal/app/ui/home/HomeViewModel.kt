package com.astrolocal.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.astrolocal.app.domain.AstroRepository
import com.astrolocal.app.domain.ProfileAnalysis
import com.astrolocal.core.data.ProfileRepository
import com.astrolocal.core.llm.Narrator
import com.astrolocal.core.model.AstroSignal
import com.astrolocal.core.model.LifeDomain
import com.astrolocal.core.model.PredictionKind
import com.astrolocal.core.model.ReadingRequest
import com.astrolocal.core.model.TimeWindow
import com.astrolocal.core.model.Zodiac
import com.astrolocal.core.vedic.Panchang
import com.astrolocal.core.vedic.VedicSignals
import com.astrolocal.core.western.TransitSignals
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

data class HomeState(
    val loading: Boolean = true,
    val hasProfile: Boolean = false,
    val analysis: ProfileAnalysis? = null,
    val panchang: Panchang? = null,
    val readingText: String = "",
    val signals: List<AstroSignal> = emptyList(),
    val selectedDomain: LifeDomain = LifeDomain.GENERAL,
    val error: String? = null,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val astroRepository: AstroRepository,
    private val narrator: Narrator,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = _state.asStateFlow()

    /**
     * The in-flight reading generation.
     *
     * The profile flow can emit more than once (saving sets the primary flag, which re-emits),
     * and each emission kicked off another generation. Two coroutines then wrote to the same
     * readingText field and the visible text stopped mid-sentence. Holding the job means a new
     * generation always replaces the old one cleanly.
     */
    private var readingJob: Job? = null

    init {
        observeProfile()
    }

    private fun observeProfile() {
        viewModelScope.launch {
            profileRepository.observePrimary().collect { profile ->
                if (profile == null) {
                    _state.update { it.copy(loading = false, hasProfile = false) }
                    return@collect
                }

                runCatching {
                    val analysis = astroRepository.analyze(profile)
                    val panchang = astroRepository.panchang(
                        coordinates = profile.birthData.coordinates,
                    )
                    analysis to panchang
                }.onSuccess { (analysis, panchang) ->
                    _state.update {
                        it.copy(
                            loading = false,
                            hasProfile = true,
                            analysis = analysis,
                            panchang = panchang,
                        )
                    }
                    generateReading(analysis, _state.value.selectedDomain)
                }.onFailure { error ->
                    _state.update {
                        it.copy(loading = false, error = error.message ?: "Could not cast chart")
                    }
                }
            }
        }
    }

    fun selectDomain(domain: LifeDomain) {
        _state.update { it.copy(selectedDomain = domain, readingText = "") }
        _state.value.analysis?.let { generateReading(it, domain) }
    }

    /**
     * Builds today's reading from the natal analysis plus live transits.
     *
     * Both signal sources are combined and ranked before reaching the narrator, so the
     * reading leads with whatever is genuinely strongest today rather than always opening
     * with the same natal placement.
     */
    private fun generateReading(analysis: ProfileAnalysis, domain: LifeDomain) {
        readingJob?.cancel()
        readingJob = viewModelScope.launch {
            val now = Instant.now()
            val window = TimeWindow(now, now.plus(Duration.ofDays(1)))

            val transitChart = astroRepository.transitChart(
                now, analysis.profile.birthData.coordinates,
            )

            val transitSignals = TransitSignals.fromTransits(
                transiting = transitChart.positions,
                natal = analysis.vedicChart.positions,
                window = window,
                natalHouseOf = analysis.vedicChart.houses?.let { houses ->
                    { longitude: Double -> houses.houseOf(longitude) }
                },
            )

            val natalSignals = VedicSignals.fromAnalysis(analysis.analysis)

            val combined = (natalSignals + transitSignals)
                .filter { domain == LifeDomain.GENERAL || domain in it.domains }
                .sortedByDescending { it.weight }
                .take(8)

            val request = ReadingRequest(
                kind = PredictionKind.DAILY,
                zodiac = Zodiac.SIDEREAL,
                domain = domain,
                window = window,
                signals = combined,
            )

            _state.update { it.copy(signals = combined) }

            narrator.narrate(request).collect { text ->
                _state.update { it.copy(readingText = text) }
            }
        }
    }
}
