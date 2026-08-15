package com.astrolocal.app.ui.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.astrolocal.app.ui.common.DateWheel
import com.astrolocal.app.ui.common.SectionCard
import com.astrolocal.app.ui.common.TimeWheel
import com.astrolocal.app.ui.common.WheelLabels
import com.astrolocal.app.ui.theme.AstroColors
import com.astrolocal.core.data.place.Place
import java.time.LocalDate
import java.time.LocalTime

@Composable
fun ProfileEditScreen(
    onSaved: () -> Unit,
    viewModel: ProfileEditViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.savedProfileId) {
        if (state.savedProfileId != null) onSaved()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AstroColors.Base)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(4.dp))
        Text(
            "Birth details",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Text(
            "The ascendant moves one degree every four minutes, so an exact time changes the " +
                "chart considerably. Everything is computed on this device.",
            style = MaterialTheme.typography.bodySmall,
            color = AstroColors.TextSecondary,
        )

        SectionCard(title = "Name", accent = AstroColors.Accent) {
            OutlinedTextField(
                value = state.name,
                onValueChange = viewModel::onNameChange,
                placeholder = { Text("Full name") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        SectionCard(title = "Date of birth", accent = AstroColors.Gold) {
            WheelLabels(listOf("DAY" to 0.9f, "MONTH" to 1f, "YEAR" to 1.1f))
            DateWheel(
                day = state.date.dayOfMonth,
                month = state.date.monthValue,
                year = state.date.year,
                onChange = { d, m, y -> viewModel.onDateChange(LocalDate.of(y, m, d)) },
            )
        }

        SectionCard(
            title = "Time of birth",
            accent = AstroColors.Teal,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Unknown",
                        style = MaterialTheme.typography.labelSmall,
                        color = AstroColors.TextSecondary,
                    )
                    Spacer(Modifier.width(6.dp))
                    Switch(
                        checked = state.timeUnknown,
                        onCheckedChange = viewModel::onTimeUnknownChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = AstroColors.Gold,
                            checkedTrackColor = AstroColors.GoldDeep.copy(alpha = 0.4f),
                        ),
                    )
                }
            },
        ) {
            if (state.timeUnknown) {
                Text(
                    "Houses and the ascendant will be left out of the chart. Planetary " +
                        "positions and your Moon sign remain accurate.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AstroColors.Amber,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                WheelLabels(listOf("HOUR" to 1f, "MIN" to 1f, "" to 0.8f))
                TimeWheel(
                    hour = state.time.hour,
                    minute = state.time.minute,
                    onChange = { h, m -> viewModel.onTimeChange(LocalTime.of(h, m)) },
                )
            }
        }

        SectionCard(title = "Place of birth", accent = AstroColors.Sky) {
            OutlinedTextField(
                value = state.placeQuery,
                onValueChange = viewModel::onPlaceQueryChange,
                placeholder = { Text("Search city or town") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors(),
                supportingText = {
                    Text(
                        state.selectedPlace?.let { "Timezone ${it.zoneId.id}" }
                            ?: "Searched offline — nothing leaves your phone",
                        style = MaterialTheme.typography.labelSmall,
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            )

            AnimatedVisibility(
                visible = state.suggestions.isNotEmpty() && state.selectedPlace == null,
            ) {
                Column(Modifier.padding(top = 8.dp)) {
                    state.suggestions.forEachIndexed { index, place ->
                        PlaceRow(place) { viewModel.onPlaceSelected(place) }
                        if (index < state.suggestions.lastIndex) {
                            HorizontalDivider(color = AstroColors.Hairline)
                        }
                    }
                }
            }
        }

        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Button(
            onClick = viewModel::save,
            enabled = state.canSave,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AstroColors.Gold,
                contentColor = Color(0xFF1A1200),
                disabledContainerColor = AstroColors.SurfaceGlass,
                disabledContentColor = AstroColors.Muted,
            ),
        ) {
            Text(
                if (state.isSaving) "Casting chart…" else "Save and cast chart",
                fontWeight = FontWeight.SemiBold,
            )
        }

        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun PlaceRow(place: Place, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                place.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            Text(
                listOfNotNull(place.adminRegion, place.countryCode).joinToString(", "),
                style = MaterialTheme.typography.labelSmall,
                color = AstroColors.TextSecondary,
            )
        }
        Text(
            place.zoneId.id.substringAfterLast('/').replace('_', ' '),
            style = MaterialTheme.typography.labelSmall,
            color = AstroColors.Muted,
        )
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = AstroColors.SurfaceGlass,
    unfocusedContainerColor = AstroColors.Surface,
    focusedBorderColor = AstroColors.Accent,
    unfocusedBorderColor = AstroColors.Hairline,
    focusedTextColor = AstroColors.TextPrimary,
    unfocusedTextColor = AstroColors.TextPrimary,
)
