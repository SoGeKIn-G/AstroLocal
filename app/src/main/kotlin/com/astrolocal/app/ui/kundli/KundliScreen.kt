package com.astrolocal.app.ui.kundli

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.astrolocal.app.domain.ProfileAnalysis
import com.astrolocal.app.ui.common.ChartWheel
import com.astrolocal.app.ui.common.Glyphs
import com.astrolocal.app.ui.common.NorthIndianChart
import com.astrolocal.app.ui.theme.AstroColors
import com.astrolocal.core.vedic.DignityState
import com.astrolocal.core.vedic.Dosha
import com.astrolocal.core.vedic.GrahaAnalysis
import com.astrolocal.core.vedic.Varga

private enum class KundliTab(val label: String) {
    CHART("Chart"),
    PLANETS("Planets"),
    VARGAS("Divisionals"),
    YOGAS("Yogas"),
    DOSHAS("Doshas"),
}

@Composable
fun KundliScreen(viewModel: KundliViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(0) }

    val analysis = state.analysis
    if (analysis == null) {
        Box(Modifier.fillMaxSize(), Alignment.Center) {
            if (state.loading) CircularProgressIndicator() else Text("Add birth details first.")
        }
        return
    }

    Column(Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = tab, edgePadding = 12.dp) {
            KundliTab.entries.forEachIndexed { index, entry ->
                Tab(
                    selected = tab == index,
                    onClick = { tab = index },
                    text = { Text(entry.label) },
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (KundliTab.entries[tab]) {
                KundliTab.CHART -> ChartTab(analysis)
                KundliTab.PLANETS -> PlanetsTab(analysis)
                KundliTab.VARGAS -> VargasTab(analysis)
                KundliTab.YOGAS -> YogasTab(analysis)
                KundliTab.DOSHAS -> DoshasTab(analysis)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ChartTab(analysis: ProfileAnalysis) {
    // Both chart styles are shown because Indian users read the square North Indian form
    // while the round wheel is what Western-trained readers expect. Same data, two idioms.
    SectionCard("North Indian kundli") {
        NorthIndianChart(
            chart = analysis.vedicChart,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    SectionCard("Rashi chakra") {
        ChartWheel(
            chart = analysis.vedicChart,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        )
    }

    SectionCard("Chart details") {
        analysis.vedicChart.ayanamsaDegrees?.let {
            DetailRow("Ayanamsa", "Lahiri %.4f°".format(it))
        }
        DetailRow("House system", analysis.vedicChart.settings.houseSystem.displayName)
        analysis.vedicChart.houses?.let {
            DetailRow("Ascendant", Glyphs.formatPosition(it.ascendantDegrees))
            DetailRow("Midheaven", Glyphs.formatPosition(it.midheavenDegrees))
        }
        analysis.profile.birthData.placeName?.let { DetailRow("Place", it) }
        DetailRow("Timezone", analysis.profile.birthData.zoneId.id)
    }
}

@Composable
private fun PlanetsTab(analysis: ProfileAnalysis) {
    SectionCard("Graha positions") {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            HeaderCell("Graha", 2.2f)
            HeaderCell("Position", 2.2f)
            HeaderCell("Nakshatra", 2.4f)
            HeaderCell("Ho.", 0.8f)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        analysis.analysis.grahas.forEach { graha ->
            PlanetRow(graha)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        }
    }

    SectionCard("Dignity") {
        analysis.analysis.grahas.forEach { graha ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    Glyphs.of(graha.body),
                    color = Glyphs.color(graha.body),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.width(12.dp))
                Text(graha.body.displayName, Modifier.weight(1f))
                DignityBadge(graha.dignity)
            }
        }
    }
}

@Composable
private fun PlanetRow(graha: GrahaAnalysis) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(2.2f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                Glyphs.of(graha.body),
                color = Glyphs.color(graha.body),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.width(6.dp))
            Column {
                Text(
                    Glyphs.shortName(graha.body),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                if (graha.isRetrograde || graha.isCombust) {
                    Text(
                        listOfNotNull(
                            "℞".takeIf { graha.isRetrograde },
                            "combust".takeIf { graha.isCombust },
                        ).joinToString(" "),
                        style = MaterialTheme.typography.labelSmall,
                        color = AstroColors.Malefic,
                    )
                }
            }
        }
        Text(
            Glyphs.formatPosition(
                graha.sign.startDegrees + graha.degreeInSign,
            ),
            Modifier.weight(2.2f),
            style = MaterialTheme.typography.bodySmall,
        )
        Column(Modifier.weight(2.4f)) {
            Text(
                graha.nakshatra.nakshatra.displayName,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
            )
            Text(
                "pada ${graha.nakshatra.pada}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            graha.house?.toString() ?: "—",
            Modifier.weight(0.8f),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun DignityBadge(dignity: DignityState) {
    val color = when (dignity) {
        DignityState.EXALTED, DignityState.MOOLATRIKONA -> AstroColors.Benefic
        DignityState.OWN_SIGN, DignityState.FRIEND -> AstroColors.Teal
        DignityState.NEUTRAL -> AstroColors.Muted
        DignityState.ENEMY -> AstroColors.Amber
        DignityState.DEBILITATED -> AstroColors.Malefic
    }
    Box(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(dignity.displayName, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

@Composable
private fun VargasTab(analysis: ProfileAnalysis) {
    Varga.entries.forEach { varga ->
        val divisional = analysis.analysis.divisionals[varga] ?: return@forEach
        SectionCard("${varga.name} · ${varga.displayName}") {
            Text(
                varga.signification,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            divisional.ascendantSign?.let {
                Text(
                    "Lagna: ${Glyphs.of(it)} ${it.displayName}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(6.dp))
            }
            divisional.positions.entries
                .sortedBy { it.key.ordinal }
                .chunked(3)
                .forEach { row ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        row.forEach { (body, sign) ->
                            Text(
                                "${Glyphs.shortName(body)} ${Glyphs.of(sign)}",
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                color = Glyphs.color(body),
                            )
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
        }
    }
}

@Composable
private fun YogasTab(analysis: ProfileAnalysis) {
    if (analysis.analysis.yogas.isEmpty()) {
        SectionCard("Yogas") {
            Text("No major yogas were detected from the combinations this app checks.")
        }
        return
    }

    analysis.analysis.yogas.forEach { yoga ->
        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (yoga.isBenefic) {
                    AstroColors.Benefic.copy(alpha = 0.10f)
                } else {
                    AstroColors.Malefic.copy(alpha = 0.10f)
                },
            ),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    yoga.involvedBodies.forEach {
                        Text(Glyphs.of(it), color = Glyphs.color(it))
                        Spacer(Modifier.width(4.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        yoga.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(yoga.description, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun DoshasTab(analysis: ProfileAnalysis) {
    analysis.analysis.doshas.forEach { dosha ->
        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = when {
                    !dosha.present -> AstroColors.Benefic.copy(alpha = 0.10f)
                    dosha.severity == Dosha.Severity.HIGH -> AstroColors.Malefic.copy(alpha = 0.14f)
                    else -> AstroColors.Amber.copy(alpha = 0.10f)
                },
            ),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        dosha.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        if (dosha.present) dosha.severity.name.lowercase() else "not present",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (dosha.present) AstroColors.Amber else AstroColors.Benefic,
                    )
                }
                Text(dosha.description, style = MaterialTheme.typography.bodyMedium)

                // Cancellations matter: reporting an affliction without them is how apps
                // frighten people over placements the tradition itself treats as resolved.
                if (dosha.cancellations.isNotEmpty()) {
                    Text(
                        "Cancellations",
                        style = MaterialTheme.typography.labelMedium,
                        color = AstroColors.Benefic,
                    )
                    dosha.cancellations.forEach {
                        Text("• $it", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    SectionCard("Sade Sati") {
        Text(analysis.sadeSati.description, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            content()
        }
    }
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(
            label,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.HeaderCell(text: String, weight: Float) {
    Text(
        text,
        Modifier.weight(weight),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 11.sp,
    )
}
