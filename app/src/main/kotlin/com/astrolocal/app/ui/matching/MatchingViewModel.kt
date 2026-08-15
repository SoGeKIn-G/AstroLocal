package com.astrolocal.app.ui.matching

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.astrolocal.app.domain.AstroRepository
import com.astrolocal.core.data.place.Place
import com.astrolocal.core.data.place.PlaceResolver
import com.astrolocal.core.model.BirthData
import com.astrolocal.core.model.Body
import com.astrolocal.core.vedic.Ashtakoot
import com.astrolocal.core.vedic.Doshas
import com.astrolocal.core.vedic.MatchResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject

/** One side of a match — kept simple because only the Moon is needed to score gunas. */
data class PartnerInput(
    val name: String = "",
    val date: LocalDate = LocalDate.of(1995, 1, 1),
    val time: LocalTime = LocalTime.of(12, 0),
    val place: Place? = null,
    val query: String = "",
    val suggestions: List<Place> = emptyList(),
)

data class MatchingState(
    val groom: PartnerInput = PartnerInput(),
    val bride: PartnerInput = PartnerInput(),
    val result: MatchResult? = null,
    val computing: Boolean = false,
    val error: String? = null,
) {
    val canCompute: Boolean get() = groom.place != null && bride.place != null && !computing
}

@HiltViewModel
class MatchingViewModel @Inject constructor(
    private val astroRepository: AstroRepository,
    private val placeResolver: PlaceResolver,
) : ViewModel() {

    private val _state = MutableStateFlow(MatchingState())
    val state: StateFlow<MatchingState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val defaults = placeResolver.search("", limit = 6)
            _state.update {
                it.copy(
                    groom = it.groom.copy(suggestions = defaults),
                    bride = it.bride.copy(suggestions = defaults),
                )
            }
        }
    }

    fun update(isGroom: Boolean, transform: (PartnerInput) -> PartnerInput) {
        _state.update {
            if (isGroom) it.copy(groom = transform(it.groom), result = null)
            else it.copy(bride = transform(it.bride), result = null)
        }
    }

    fun onQueryChange(isGroom: Boolean, query: String) {
        update(isGroom) { it.copy(query = query, place = null) }
        viewModelScope.launch {
            val results = placeResolver.search(query, limit = 6)
            update(isGroom) { it.copy(suggestions = results) }
        }
    }

    fun compute() {
        val current = _state.value
        val groomPlace = current.groom.place ?: return
        val bridePlace = current.bride.place ?: return

        viewModelScope.launch {
            _state.update { it.copy(computing = true, error = null) }

            runCatching {
                val groomChart = astroRepository.castChart(
                    birthData(current.groom, groomPlace),
                )
                val brideChart = astroRepository.castChart(
                    birthData(current.bride, bridePlace),
                )

                Ashtakoot.match(
                    groomMoonLongitude = groomChart.longitudeOf(Body.MOON) ?: 0.0,
                    brideMoonLongitude = brideChart.longitudeOf(Body.MOON) ?: 0.0,
                    // Mangal Dosha is scored outside the 36 points, so it is computed
                    // from the full charts rather than from the Moon alone.
                    groomMangalDosha = Doshas.mangalDosha(groomChart).present,
                    brideMangalDosha = Doshas.mangalDosha(brideChart).present,
                )
            }.onSuccess { result ->
                _state.update { it.copy(computing = false, result = result) }
            }.onFailure { error ->
                _state.update {
                    it.copy(computing = false, error = error.message ?: "Could not compute match")
                }
            }
        }
    }

    private fun birthData(input: PartnerInput, place: Place) = BirthData(
        localDateTime = LocalDateTime.of(input.date, input.time),
        zoneId = place.zoneId,
        coordinates = place.coordinates,
        placeName = place.displayName,
    )
}
