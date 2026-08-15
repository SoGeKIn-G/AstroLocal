package com.astrolocal.app.ui.dasha

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.astrolocal.app.ui.common.Glyphs
import com.astrolocal.app.ui.kundli.KundliViewModel
import com.astrolocal.app.ui.theme.AstroColors
import com.astrolocal.core.model.DashaPeriod
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * The Vimshottari dasha timeline — the Vedic answer to "when".
 *
 * Mahadashas are listed with their antardashas collapsed underneath, and the period running
 * today is highlighted and expanded, because that is what a user opens this screen to find.
 */
@Composable
fun DashaScreen(viewModel: KundliViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val analysis = state.analysis

    if (analysis == null) {
        Box(Modifier.fillMaxSize(), Alignment.Center) {
            if (state.loading) CircularProgressIndicator() else Text("Add birth details first.")
        }
        return
    }

    val now = Instant.now()
    val timeline = analysis.analysis.dashaTimeline

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column {
                Text("Vimshottari Dasha", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "A 120-year cycle divided among nine lords. Your starting point is fixed " +
                        "by the Moon's nakshatra at birth.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
            }
        }

        items(timeline) { maha ->
            MahadashaCard(maha, now)
        }
    }
}

@Composable
private fun MahadashaCard(period: DashaPeriod, now: Instant) {
    val isCurrent = period.contains(now)
    var expanded by remember(period.start) { mutableStateOf(isCurrent) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrent) {
                Glyphs.color(period.lord).copy(alpha = 0.14f)
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Glyphs.color(period.lord).copy(alpha = 0.20f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        Glyphs.of(period.lord),
                        color = Glyphs.color(period.lord),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "${period.lord.displayName} Mahadasha",
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "${format(period.start)} — ${format(period.end)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (isCurrent) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(AstroColors.Gold.copy(alpha = 0.22f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            "NOW",
                            style = MaterialTheme.typography.labelSmall,
                            color = AstroColors.GoldSoft,
                        )
                    }
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(Modifier.padding(top = 12.dp)) {
                    period.subPeriods.forEach { antar ->
                        val antarCurrent = antar.contains(now)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (antarCurrent) {
                                            AstroColors.Gold
                                        } else {
                                            Glyphs.color(antar.lord).copy(alpha = 0.5f)
                                        },
                                    ),
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                antar.lord.displayName,
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (antarCurrent) FontWeight.SemiBold else FontWeight.Normal,
                            )
                            Text(
                                "${format(antar.start)} — ${format(antar.end)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

private val formatter = DateTimeFormatter.ofPattern("MMM yyyy")

private fun format(instant: Instant): String =
    formatter.format(instant.atZone(ZoneId.systemDefault()))
