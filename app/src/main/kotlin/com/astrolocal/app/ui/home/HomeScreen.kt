package com.astrolocal.app.ui.home

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.astrolocal.app.domain.ProfileAnalysis
import com.astrolocal.app.ui.common.Glyphs
import com.astrolocal.app.ui.common.SectionCard
import com.astrolocal.app.ui.common.StatusPill
import com.astrolocal.app.ui.common.StarField
import com.astrolocal.app.ui.common.shimmerBrush
import com.astrolocal.app.ui.theme.AstroColors
import com.astrolocal.core.model.Body
import com.astrolocal.core.model.LifeDomain
import com.astrolocal.core.vedic.Panchang
import com.astrolocal.core.vedic.PanchangCalculator

@Composable
fun HomeScreen(
    onCreateProfile: () -> Unit,
    onOpenKundli: () -> Unit,
    onOpenChat: () -> Unit,
    onEditProfile: (Long) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    when {
        state.loading -> LoadingState()
        !state.hasProfile -> EmptyState(onCreateProfile)
        else -> Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            state.analysis?.let { Hero(it, onOpenChat, onEditProfile) }
            Spacer(Modifier.height(16.dp))
            state.panchang?.let { PanchangStrip(it) }
            Spacer(Modifier.height(18.dp))

            DomainChips(state.selectedDomain, viewModel::selectDomain)
            Spacer(Modifier.height(14.dp))

            ReadingCard(state.readingText, state.signals.size, Modifier.padding(horizontal = 16.dp))

            state.analysis?.let { analysis ->
                Spacer(Modifier.height(14.dp))
                DashaCard(analysis, Modifier.padding(horizontal = 16.dp))
                Spacer(Modifier.height(14.dp))
                SadeSatiCard(analysis, Modifier.padding(horizontal = 16.dp))
                Spacer(Modifier.height(14.dp))
                YogaCarousel(analysis)
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onOpenKundli,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AstroColors.SurfaceGlass,
                        contentColor = AstroColors.GoldSoft,
                    ),
                ) {
                    Text("Open full kundli  →", fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun LoadingState() {
    Column(
        Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        repeat(4) { index ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(if (index == 0) 180.dp else 96.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(shimmerBrush()),
            )
        }
    }
}

@Composable
private fun EmptyState(onCreateProfile: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(AstroColors.HeroGradient),
    ) {
        StarField(Modifier.fillMaxSize(), starCount = 70)
        Column(
            Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val transition = rememberInfiniteTransition(label = "empty")
            val spin by transition.animateFloat(
                0f, 360f,
                infiniteRepeatable(tween(28000, easing = LinearEasing)),
                label = "spin",
            )
            Text(
                "✦",
                fontSize = 76.sp,
                color = AstroColors.GoldSoft,
                modifier = Modifier.rotate(spin),
            )
            Spacer(Modifier.height(22.dp))
            Text(
                "Cast your chart",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Add your birth date, time and place. Every calculation runs on this phone — " +
                    "no account required, nothing uploaded.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(28.dp))
            Button(
                onClick = onCreateProfile,
                modifier = Modifier.height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AstroColors.Gold,
                    contentColor = Color(0xFF1A1200),
                ),
            ) {
                Text("  Get started  ", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Hero: lagna, rashi and nakshatra — the three things a Vedic reader checks first. */
@Composable
private fun Hero(
    analysis: ProfileAnalysis,
    onOpenChat: () -> Unit,
    onEditProfile: (Long) -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(AstroColors.HeroGradient),
    ) {
        StarField(Modifier.fillMaxSize(), starCount = 55)

        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(
                    Modifier
                        .weight(1f)
                        .clickable { onEditProfile(analysis.profile.id) },
                ) {
                    Text(
                        analysis.profile.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        buildString {
                            analysis.profile.birthData.placeName?.let { append(it); append("  ·  ") }
                            append("Edit")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = AstroColors.GoldSoft.copy(alpha = 0.8f),
                    )
                }
                // Prominent entry to the chat: it is the app's headline feature, so it gets
                // a persistent affordance rather than living only in the tab bar.
                Box(
                    Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(AstroColors.GoldGradient)
                        .clickable(onClick = onOpenChat),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("✧", fontSize = 22.sp, color = Color(0xFF1A1200))
                }
            }

            Spacer(Modifier.height(18.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                analysis.analysis.ascendantSign?.let {
                    StatTile("Lagna", Glyphs.of(it), it.displayName, Modifier.weight(1f))
                }
                analysis.analysis.moonSign?.let {
                    StatTile("Rashi", Glyphs.of(it), it.displayName, Modifier.weight(1f))
                }
                analysis.analysis.sunSign?.let {
                    StatTile("Surya", Glyphs.of(it), it.displayName, Modifier.weight(1f))
                }
            }

            analysis.analysis.birthNakshatra?.let { nakshatra ->
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "NAKSHATRA",
                                style = MaterialTheme.typography.labelSmall,
                                color = AstroColors.Muted,
                            )
                            Text(
                                "${nakshatra.nakshatra.displayName} · pada ${nakshatra.pada}",
                                style = MaterialTheme.typography.titleMedium,
                                color = AstroColors.GoldSoft,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text(
                            Glyphs.of(nakshatra.nakshatra.vimshottariLord),
                            fontSize = 26.sp,
                            color = Glyphs.color(nakshatra.nakshatra.vimshottariLord),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, glyph: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(vertical = 14.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(glyph, fontSize = 24.sp, color = AstroColors.GoldSoft)
        Spacer(Modifier.height(6.dp))
        Text(
            label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = AstroColors.Muted,
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun PanchangStrip(panchang: Panchang) {
    val illumination = PanchangCalculator.moonIllumination(panchang.moonPhaseAngle)

    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MoonPhaseChip(illumination)
        PanchangChip("Tithi", panchang.tithi.displayName, AstroColors.Accent)
        PanchangChip("Paksha", panchang.paksha.displayName.substringBefore(' '), AstroColors.Accent)
        PanchangChip("Nakshatra", panchang.nakshatra.displayName, AstroColors.Teal)
        PanchangChip("Yoga", panchang.yoga.displayName, AstroColors.Sky)
        PanchangChip("Karana", panchang.karana.displayName.substringBefore(' '), AstroColors.Amber)
    }
}

/** Live moon phase, drawn from the actual Sun-Moon elongation rather than an icon set. */
@Composable
private fun MoonPhaseChip(illumination: Double) {
    Column(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(AstroColors.SurfaceElevated)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.size(26.dp)) {
            val radius = size.minDimension / 2f
            drawCircle(Color(0xFF2A2E45), radius)
            drawCircle(
                color = Color(0xFFE8E4D0),
                radius = radius,
                style = Stroke(width = 1.5f),
            )
            // Lit fraction as a simple horizontal sweep — enough to read at chip size.
            drawArc(
                color = Color(0xFFE8E4D0),
                startAngle = -90f,
                sweepAngle = (illumination * 360f).toFloat(),
                useCenter = true,
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            "%.0f%%".format(illumination * 100),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PanchangChip(label: String, value: String, accent: Color) {
    Column(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(AstroColors.SurfaceElevated)
            .padding(horizontal = 14.dp, vertical = 11.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun DomainChips(selected: LifeDomain, onSelect: (LifeDomain) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LifeDomain.entries.forEach { domain ->
            val isSelected = domain == selected
            val scale by animateFloatAsState(if (isSelected) 1.04f else 1f, label = "chip")

            Box(
                Modifier
                    .scale(scale)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (isSelected) AstroColors.AccentGradient else SolidColor(AstroColors.SurfaceElevated),
                    )
                    .clickable { onSelect(domain) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(
                    domain.displayName,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) Color.White else AstroColors.Muted,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun ReadingCard(text: String, signalCount: Int, modifier: Modifier = Modifier) {
    SectionCard(modifier.fillMaxWidth(), title = "Today's reading", accent = AstroColors.Gold) {
        Column {
            if (text.isEmpty()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(shimmerBrush()),
                )
            } else {
                Text(
                    text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = AstroColors.TextPrimary,
                )
                Spacer(Modifier.height(10.dp))
                // Stating the count keeps the reading honest — it comes from a specific
                // number of computed factors, not from nowhere.
                Text(
                    "Derived from $signalCount computed chart factors",
                    style = MaterialTheme.typography.labelSmall,
                    color = AstroColors.Muted,
                )
            }
        }
    }
}

@Composable
private fun DashaCard(analysis: ProfileAnalysis, modifier: Modifier = Modifier) {
    val chain = analysis.analysis.currentDasha
    if (chain.isEmpty()) return

    SectionCard(modifier.fillMaxWidth(), title = "Running dasha", accent = AstroColors.Accent) {
        Column {
            chain.take(3).forEach { period ->
                Row(
                    Modifier.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Glyphs.color(period.lord).copy(alpha = 0.45f),
                                        Glyphs.color(period.lord).copy(alpha = 0.12f),
                                    ),
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            Glyphs.of(period.lord),
                            color = Glyphs.color(period.lord),
                            fontSize = 17.sp,
                        )
                    }
                    Spacer(Modifier.width(13.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${period.lord.displayName} ${period.level.displayName}",
                            color = Color.White,
                            fontWeight = FontWeight.Medium,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "until ${
                                period.end.atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                            }",
                            style = MaterialTheme.typography.labelSmall,
                            color = AstroColors.Muted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SadeSatiCard(analysis: ProfileAnalysis, modifier: Modifier = Modifier) {
    val status = analysis.sadeSati
    SectionCard(
        modifier.fillMaxWidth(),
        title = "Sade Sati",
        accent = if (status.active) AstroColors.Amber else AstroColors.Teal,
        trailing = {
            if (status.active) {
                StatusPill("ACTIVE", AstroColors.Amber)
            } else {
                Text(
                    Glyphs.of(Body.SATURN),
                    fontSize = 18.sp,
                    color = Glyphs.color(Body.SATURN),
                )
            }
        },
    ) {
        Text(
            status.description,
            style = MaterialTheme.typography.bodyMedium,
            color = AstroColors.TextSecondary,
        )
    }
}

@Composable
private fun YogaCarousel(analysis: ProfileAnalysis) {
    val yogas = analysis.analysis.yogas.take(5)
    if (yogas.isEmpty()) return

    Column {
        Text(
            "Yogas in your chart",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            yogas.forEachIndexed { index, yoga ->
                SectionCard(
                    Modifier.width(240.dp),
                    accent = AstroColors.SectionAccents[index % AstroColors.SectionAccents.size],
                ) {
                    Column {
                        Row {
                            yoga.involvedBodies.take(3).forEach {
                                Text(
                                    Glyphs.of(it),
                                    color = Glyphs.color(it),
                                    fontSize = 16.sp,
                                )
                                Spacer(Modifier.width(4.dp))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            yoga.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (yoga.isBenefic) AstroColors.Benefic else AstroColors.Malefic,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            yoga.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = AstroColors.TextSecondary,
                            maxLines = 4,
                        )
                    }
                }
            }
        }
    }
}
