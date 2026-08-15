package com.astrolocal.app.ui.profile

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.astrolocal.app.domain.AstroRepository
import com.astrolocal.core.data.ProfileRepository
import com.astrolocal.core.data.place.Place
import com.astrolocal.core.data.place.PlaceResolver
import com.astrolocal.core.model.BirthData
import com.astrolocal.core.model.GeoCoordinates
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject

data class ProfileEditState(
    val name: String = "",
    val date: LocalDate = LocalDate.of(1995, 1, 1),
    val time: LocalTime = LocalTime.of(12, 0),
    val timeUnknown: Boolean = false,
    val placeQuery: String = "",
    val suggestions: List<Place> = emptyList(),
    val selectedPlace: Place? = null,
    val isSaving: Boolean = false,
    val savedProfileId: Long? = null,
    val editingId: Long = 0,
    val isEditing: Boolean = false,
    val error: String? = null,
) {
    val canSave: Boolean get() = name.isNotBlank() && selectedPlace != null && !isSaving
}

@OptIn(FlowPreview::class)
@HiltViewModel
class ProfileEditViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val placeResolver: PlaceResolver,
    private val astroRepository: AstroRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val editingId: Long = savedStateHandle.get<String>("profileId")?.toLongOrNull() ?: 0L

    private val _state = MutableStateFlow(ProfileEditState())
    val state: StateFlow<ProfileEditState> = _state.asStateFlow()

    private val queries = MutableStateFlow("")

    init {
        // Debounced so typing a city name does not run a search per keystroke.
        viewModelScope.launch {
            queries.debounce(180).collect { query ->
                val results = placeResolver.search(query, limit = 8)
                _state.update { it.copy(suggestions = results) }
            }
        }
        // Seed the list so the field is useful before the user types anything.
        viewModelScope.launch {
            _state.update { it.copy(suggestions = placeResolver.search("", limit = 8)) }
        }

        // Editing an existing profile: pre-fill every field from what was saved, including
        // the place, so a user correcting only their birth time does not have to re-enter it.
        if (editingId != 0L) {
            viewModelScope.launch {
                val profile = profileRepository.byId(editingId) ?: return@launch
                val place = profile.birthData.placeName
                    ?.let { name -> placeResolver.search(name.substringBefore(','), 1).firstOrNull() }

                _state.update {
                    it.copy(
                        isEditing = true,
                        editingId = editingId,
                        name = profile.name,
                        date = profile.birthData.localDateTime.toLocalDate(),
                        time = profile.birthData.localDateTime.toLocalTime(),
                        timeUnknown = profile.birthData.timeIsApproximate,
                        placeQuery = profile.birthData.placeName.orEmpty(),
                        selectedPlace = place,
                        suggestions = emptyList(),
                    )
                }
            }
        }
    }

    fun onNameChange(value: String) = _state.update { it.copy(name = value) }

    fun onDateChange(value: LocalDate) = _state.update { it.copy(date = value) }

    fun onTimeChange(value: LocalTime) = _state.update { it.copy(time = value) }

    fun onTimeUnknownChange(unknown: Boolean) = _state.update { it.copy(timeUnknown = unknown) }

    fun onPlaceQueryChange(value: String) {
        _state.update { it.copy(placeQuery = value, selectedPlace = null) }
        queries.value = value
    }

    fun onPlaceSelected(place: Place) {
        _state.update {
            it.copy(selectedPlace = place, placeQuery = place.displayName, suggestions = emptyList())
        }
    }

    fun save() {
        val current = _state.value
        val place = current.selectedPlace ?: return

        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null) }
            runCatching {
                val birthData = BirthData(
                    localDateTime = LocalDateTime.of(
                        current.date,
                        if (current.timeUnknown) LocalTime.NOON else current.time,
                    ),
                    // The IANA zone comes from the place, so java.time resolves the offset
                    // that actually applied on the birth date rather than today's.
                    zoneId = place.zoneId,
                    coordinates = GeoCoordinates(
                        place.coordinates.latitude,
                        place.coordinates.longitude,
                    ),
                    placeName = place.displayName,
                    timeIsApproximate = current.timeUnknown,
                )
                val id = profileRepository.save(
                    name = current.name.trim(),
                    birthData = birthData,
                    isPrimary = true,
                    id = current.editingId,
                )
                profileRepository.setPrimary(id)
                // The cached analysis is keyed by profile id, so an edited chart must be
                // dropped or the app would keep showing the old positions.
                astroRepository.invalidate(id)
                id
            }.onSuccess { id ->
                _state.update { it.copy(isSaving = false, savedProfileId = id) }
            }.onFailure { error ->
                _state.update {
                    it.copy(isSaving = false, error = error.message ?: "Could not save profile")
                }
            }
        }
    }
}
