package com.astrolocal.app.ui.common

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.astrolocal.app.ui.theme.AstroColors
import com.astrolocal.core.model.Chart
import com.astrolocal.core.model.ZodiacSign
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * The round natal wheel.
 *
 * Custom Canvas because no charting library draws a twelve-sector zodiac with glyphs at
 * arbitrary ecliptic angles. Three things make it readable rather than merely correct:
 * the ascendant is pinned left (how every printed chart is oriented), each sign sector is
 * filled with its element colour so the wheel is legible at a glance, and planets that would
 * collide are nudged apart with a tick left at their true degree.
 */
@Composable
fun ChartWheel(
    chart: Chart,
    modifier: Modifier = Modifier,
    showAspects: Boolean = true,
) {
    val density = LocalDensity.current

    // A slow rotation on the outer glow keeps the wheel feeling alive without moving any
    // data — the chart itself never turns.
    val transition = rememberInfiniteTransition(label = "wheel")
    val shimmer by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmer",
    )

    Canvas(modifier = modifier) {
        val centre = Offset(size.width / 2f, size.height / 2f)
        val outer = size.minDimension / 2f * 0.97f
        val signInner = outer * 0.80f
        val houseInner = outer * 0.55f
        val planetRadius = outer * 0.675f
        val aspectRadius = houseInner * 0.97f

        val ascendant = chart.houses?.ascendantDegrees ?: 0.0
        fun angle(longitude: Double) = Math.toRadians(180.0 - (longitude - ascendant))
        fun point(longitude: Double, radius: Float): Offset {
            val a = angle(longitude)
            return Offset(
                centre.x + (radius * cos(a)).toFloat(),
                centre.y - (radius * sin(a)).toFloat(),
            )
        }

        // --- Outer glow ring ---
        drawCircle(
            brush = Brush.sweepGradient(
                listOf(
                    AstroColors.Accent.copy(alpha = 0.55f),
                    AstroColors.Violet.copy(alpha = 0.35f),
                    AstroColors.Gold.copy(alpha = 0.5f),
                    AstroColors.Teal.copy(alpha = 0.35f),
                    AstroColors.Accent.copy(alpha = 0.55f),
                ),
                center = centre,
            ),
            radius = outer,
            center = centre,
            style = Stroke(width = with(density) { 2.5.dp.toPx() }),
        )

        // --- Sign ring: filled arcs tinted by element ---
        ZodiacSign.entries.forEach { sign ->
            val startAngle = 180f - (sign.startDegrees.toFloat() + 30f - ascendant.toFloat())
            val element = Glyphs.elementColor(sign)

            drawArc(
                color = element.copy(alpha = 0.20f),
                startAngle = -startAngle - 30f,
                sweepAngle = 30f,
                useCenter = false,
                topLeft = Offset(centre.x - outer, centre.y - outer),
                size = Size(outer * 2, outer * 2),
                style = Stroke(width = outer - signInner),
            )

            // Divider between signs
            drawLine(
                color = Color.White.copy(alpha = 0.14f),
                start = point(sign.startDegrees, signInner),
                end = point(sign.startDegrees, outer),
                strokeWidth = 1.2f,
            )

            drawGlyph(
                text = Glyphs.of(sign),
                centre = point(sign.startDegrees + 15.0, (signInner + outer) / 2f),
                color = element,
                sizePx = with(density) { 16.dp.toPx() },
            )
        }

        drawCircle(Color.White.copy(alpha = 0.16f), signInner, centre, style = Stroke(1.5f))
        drawCircle(Color.White.copy(alpha = 0.16f), houseInner, centre, style = Stroke(1.5f))

        // --- House cusps ---
        chart.houses?.let { houses ->
            houses.cuspLongitudes.forEachIndexed { index, cusp ->
                val isAngle = index % 3 == 0
                drawLine(
                    color = if (isAngle) {
                        AstroColors.Gold.copy(alpha = 0.75f)
                    } else {
                        Color.White.copy(alpha = 0.13f)
                    },
                    start = point(cusp, houseInner),
                    end = point(cusp, signInner),
                    strokeWidth = if (isAngle) 2.4f else 1f,
                )

                val next = houses.cuspLongitudes[(index + 1) % 12]
                val span = ((next - cusp) % 360.0 + 360.0) % 360.0
                drawGlyph(
                    text = "${index + 1}",
                    centre = point(cusp + span / 2.0, houseInner * 1.14f),
                    color = AstroColors.Muted,
                    sizePx = with(density) { 10.dp.toPx() },
                )
            }
        }

        // --- Aspect lines ---
        if (showAspects) {
            val aspects = listOf(
                0.0 to AstroColors.Gold,
                60.0 to AstroColors.Teal,
                90.0 to AstroColors.Rose,
                120.0 to AstroColors.Teal,
                180.0 to AstroColors.Rose,
            )
            for (i in chart.positions.indices) {
                for (j in i + 1 until chart.positions.size) {
                    val a = chart.positions[i].position.longitudeDegrees
                    val b = chart.positions[j].position.longitudeDegrees
                    val raw = abs(((a - b) % 360.0 + 360.0) % 360.0)
                    val separation = if (raw > 180.0) 360.0 - raw else raw

                    val hit = aspects.firstOrNull { abs(separation - it.first) <= 6.0 } ?: continue
                    val exactness = 1.0 - abs(separation - hit.first) / 6.0

                    drawLine(
                        color = hit.second.copy(alpha = (0.15 + 0.5 * exactness).toFloat()),
                        start = point(a, aspectRadius),
                        end = point(b, aspectRadius),
                        strokeWidth = (0.8 + 1.6 * exactness).toFloat(),
                    )
                }
            }
        }

        // --- Planets ---
        val spread = spreadPlanets(
            chart.positions.map { it.position.longitudeDegrees },
            minimumSeparation = 8.0,
        )

        chart.positions.forEachIndexed { index, position ->
            val colour = Glyphs.color(position.body)
            val at = point(spread[index], planetRadius)

            // Tick at the planet's true degree, so the spread never misleads.
            drawLine(
                color = colour,
                start = point(position.position.longitudeDegrees, signInner),
                end = point(position.position.longitudeDegrees, signInner * 0.93f),
                strokeWidth = 2.4f,
            )

            // Glow, then disc, then glyph.
            drawCircle(colour.copy(alpha = 0.22f), with(density) { 17.dp.toPx() }, at)
            drawCircle(AstroColors.Surface, with(density) { 13.dp.toPx() }, at)
            drawCircle(
                colour.copy(alpha = 0.75f),
                with(density) { 13.dp.toPx() },
                at,
                style = Stroke(1.4f),
            )
            drawGlyph(
                text = Glyphs.of(position.body),
                centre = at,
                color = colour,
                sizePx = with(density) { 15.dp.toPx() },
            )

            if (position.position.isRetrograde) {
                drawGlyph(
                    text = "℞",
                    centre = Offset(
                        at.x + with(density) { 12.dp.toPx() },
                        at.y + with(density) { 10.dp.toPx() },
                    ),
                    color = AstroColors.Rose,
                    sizePx = with(density) { 9.dp.toPx() },
                )
            }
        }

        // --- Centre mark ---
        drawCircle(
            brush = Brush.radialGradient(
                listOf(AstroColors.Accent.copy(alpha = 0.30f), Color.Transparent),
                center = centre,
                radius = houseInner * 0.55f,
            ),
            radius = houseInner * 0.55f,
            center = centre,
        )
        drawGlyph(
            text = "✦",
            centre = centre,
            color = AstroColors.GoldSoft.copy(alpha = 0.55f + 0.25f * sin(Math.toRadians(shimmer.toDouble())).toFloat()),
            sizePx = with(density) { 20.dp.toPx() },
        )
    }
}

/**
 * Nudges overlapping longitudes apart while preserving their order.
 *
 * Conjunctions are common and meaningful, so three planets in the same degree must still
 * render as three glyphs. Each pass pushes crowded neighbours apart slightly; a few passes
 * settle without the glyphs drifting far from the truth.
 */
private fun spreadPlanets(longitudes: List<Double>, minimumSeparation: Double): List<Double> {
    if (longitudes.size < 2) return longitudes

    val adjusted = longitudes.toMutableList()
    val order = longitudes.indices.sortedBy { longitudes[it] }

    repeat(40) {
        var moved = false
        for (k in order.indices) {
            val current = order[k]
            val next = order[(k + 1) % order.size]
            val gap = ((adjusted[next] - adjusted[current]) % 360.0 + 360.0) % 360.0
            if (gap < minimumSeparation) {
                val push = (minimumSeparation - gap) / 2.0
                adjusted[current] -= push
                adjusted[next] += push
                moved = true
            }
        }
        if (!moved) return adjusted
    }
    return adjusted
}

/** Canvas positions text by baseline, so centring needs the font metrics. */
private fun DrawScope.drawGlyph(
    text: String,
    centre: Offset,
    color: Color,
    sizePx: Float,
) {
    drawContext.canvas.nativeCanvas.apply {
        val paint = android.graphics.Paint().apply {
            this.color = android.graphics.Color.argb(
                (color.alpha * 255).toInt().coerceIn(0, 255),
                (color.red * 255).toInt().coerceIn(0, 255),
                (color.green * 255).toInt().coerceIn(0, 255),
                (color.blue * 255).toInt().coerceIn(0, 255),
            )
            textSize = sizePx
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
        }
        val metrics = paint.fontMetrics
        drawText(text, centre.x, centre.y - (metrics.ascent + metrics.descent) / 2f, paint)
    }
}

object ChartWheelSize {
    val Compact: Dp = 260.dp
    val Full: Dp = 350.dp
}
