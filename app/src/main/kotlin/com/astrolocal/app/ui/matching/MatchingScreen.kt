package com.astrolocal.app.ui.matching

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.astrolocal.app.ui.common.DateWheel
import com.astrolocal.app.ui.common.Meter
import com.astrolocal.app.ui.common.SectionCard
import com.astrolocal.app.ui.common.StatusPill
import com.astrolocal.app.ui.common.TimeWheel
import com.astrolocal.app.ui.common.WheelLabels
import com.astrolocal.app.ui.theme.AstroColors
import com.astrolocal.core.data.place.Place
import com.astrolocal.core.vedic.KootScore
import com.astrolocal.core.vedic.MatchResult
import java.time.LocalDate
import java.time.LocalTime

@Composable
fun MatchingScreen(viewModel: MatchingViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()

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
            "Kundli Matching",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Text(
            "Ashtakoot Guna Milan scores eight factors out of 36 from each person's Moon " +
                "nakshatra and Moon sign. 18 is the conventional threshold.",
            style = MaterialTheme.typography.bodySmall,
            color = AstroColors.TextSecondary,
        )

        PartnerCard("Partner 1", state.groom, isGroom = true, accent = AstroColors.Sky, viewModel = viewModel)
        PartnerCard("Partner 2", state.bride, isGroom = false, accent = AstroColors.Rose, viewModel = viewModel)

        Button(
            onClick = viewModel::compute,
            enabled = state.canCompute,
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
                if (state.computing) "Calculating…" else "Match kundlis",
                fontWeight = FontWeight.SemiBold,
            )
        }

        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        state.result?.let { ResultSection(it) }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun PartnerCard(
    title: String,
    input: PartnerInput,
    isGroom: Boolean,
    accent: Color,
    viewModel: MatchingViewModel,
) {
    SectionCard(title = title, accent = accent) {
        OutlinedTextField(
            value = input.name,
            onValueChange = { name -> viewModel.update(isGroom) { it.copy(name = name) } },
            placeholder = { Text("Name") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(14.dp))

        WheelLabels(listOf("DAY" to 0.9f, "MONTH" to 1f, "YEAR" to 1.1f))
        DateWheel(
            day = input.date.dayOfMonth,
            month = input.date.monthValue,
            year = input.date.year,
            onChange = { d, m, y ->
                viewModel.update(isGroom) { it.copy(date = LocalDate.of(y, m, d)) }
            },
        )
        Spacer(Modifier.height(10.dp))

        WheelLabels(listOf("HOUR" to 1f, "MIN" to 1f, "" to 0.8f))
        TimeWheel(
            hour = input.time.hour,
            minute = input.time.minute,
            onChange = { h, m ->
                viewModel.update(isGroom) { it.copy(time = LocalTime.of(h, m)) }
            },
        )
        Spacer(Modifier.height(14.dp))

        OutlinedTextField(
            value = input.query,
            onValueChange = { viewModel.onQueryChange(isGroom, it) },
            placeholder = { Text("Birth place") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )

        if (input.place == null && input.suggestions.isNotEmpty()) {
            Column(Modifier.padding(top = 8.dp)) {
                input.suggestions.take(4).forEachIndexed { index, place ->
                    PlaceRow(place) {
                        viewModel.update(isGroom) {
                            it.copy(place = place, query = place.displayName)
                        }
                    }
                    if (index < input.suggestions.take(4).lastIndex) {
                        HorizontalDivider(color = AstroColors.Hairline)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaceRow(place: Place, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(place.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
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
private fun ResultSection(result: MatchResult) {
    val ratioColor = when {
        result.totalEarned >= 25 -> AstroColors.Benefic
        result.totalEarned >= 18 -> AstroColors.Gold
        else -> AstroColors.Malefic
    }

    SectionCard(
        Modifier.fillMaxWidth(),
        title = "Compatibility score",
        accent = ratioColor,
        trailing = { StatusPill("%.0f%%".format(result.percentage), ratioColor) },
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(ratioColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "%.1f".format(result.totalEarned),
                        style = MaterialTheme.typography.headlineMedium,
                        color = ratioColor,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "/ 36",
                        style = MaterialTheme.typography.labelSmall,
                        color = AstroColors.Muted,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Meter(
                fraction = (result.totalEarned / result.maximumPossible).toFloat(),
                color = ratioColor,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                result.verdict,
                style = MaterialTheme.typography.bodyMedium,
                color = AstroColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }

    Spacer(Modifier.height(4.dp))

    result.koots.forEachIndexed { index, koot ->
        KootCard(koot, AstroColors.SectionAccents[index % AstroColors.SectionAccents.size])
    }
}

@Composable
private fun KootCard(koot: KootScore, accent: Color) {
    val fraction = (koot.earned / koot.maximum).toFloat()
    val color = when {
        fraction >= 0.99f -> AstroColors.Benefic
        fraction >= 0.5f -> AstroColors.Gold
        else -> AstroColors.Malefic
    }

    SectionCard(Modifier.fillMaxWidth(), title = koot.name, accent = accent, contentPadding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Meter(fraction = fraction, color = color, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(10.dp))
            Text(
                "%.1f/%.0f".format(koot.earned, koot.maximum),
                style = MaterialTheme.typography.labelLarge,
                color = color,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            koot.explanation,
            style = MaterialTheme.typography.bodySmall,
            color = AstroColors.TextSecondary,
        )
    }
    Spacer(Modifier.height(10.dp))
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
