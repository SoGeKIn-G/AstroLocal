package com.astrolocal.app.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.astrolocal.app.ui.theme.AstroColors
import com.astrolocal.core.model.Chart
import com.astrolocal.core.model.ZodiacSign

/**
 * The North Indian (diamond) kundli.
 *
 * The format most Indian users recognise, and it works opposite to a Western wheel: the
 * twelve compartments are *fixed* — house 1 is always the top centre diamond — while the
 * sign numbers move between them.
 *
 * Houses are derived from each graha's sign relative to the lagna rather than read from the
 * chart's house cusps. That is not a shortcut: the North Indian format is whole-sign by
 * definition, so sign-relative counting *is* the correct rule — and it keeps working when
 * the birth time is unknown and there are no cusps at all.
 */
@Composable
fun NorthIndianChart(
    chart: Chart,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current

    // When the birth time is unknown the chart is cast for noon, so an ascendant exists but
    // is arbitrary — it sweeps all twelve signs across a day. The placements are still real,
    // so the chart is drawn and the caption says which part not to trust.
    val lagna = chart.ascendantSign ?: chart.moonSign ?: ZodiacSign.ARIES
    val timeAssumed = chart.birthData.timeIsApproximate

    val byHouse = chart.positions.groupBy { position ->
        ((position.position.sign.index - lagna.index + 12) % 12) + 1
    }

    Column(modifier) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        ) {
            val w = size.width
            val h = size.height
            val line = AstroColors.Accent.copy(alpha = 0.45f)

            // Faint wash so the diagram is not a bare wireframe.
            drawRect(
                brush = Brush.linearGradient(
                    listOf(
                        AstroColors.Accent.copy(alpha = 0.10f),
                        AstroColors.Violet.copy(alpha = 0.05f),
                    ),
                ),
                size = size,
            )

            drawRect(color = line, size = size, style = Stroke(width = 2.5f))
            drawLine(line, Offset(0f, 0f), Offset(w, h), strokeWidth = 1.6f)
            drawLine(line, Offset(w, 0f), Offset(0f, h), strokeWidth = 1.6f)

            val diamond = Path().apply {
                moveTo(w / 2f, 0f)
                lineTo(w, h / 2f)
                lineTo(w / 2f, h)
                lineTo(0f, h / 2f)
                close()
            }
            drawPath(diamond, line, style = Stroke(width = 1.8f))

            // Centre of each fixed compartment, in house order starting at the top.
            val centres = listOf(
                Offset(w * 0.50f, h * 0.20f), // 1
                Offset(w * 0.25f, h * 0.09f), // 2
                Offset(w * 0.10f, h * 0.25f), // 3
                Offset(w * 0.24f, h * 0.50f), // 4
                Offset(w * 0.10f, h * 0.75f), // 5
                Offset(w * 0.25f, h * 0.91f), // 6
                Offset(w * 0.50f, h * 0.78f), // 7
                Offset(w * 0.75f, h * 0.91f), // 8
                Offset(w * 0.90f, h * 0.75f), // 9
                Offset(w * 0.76f, h * 0.50f), // 10
                Offset(w * 0.90f, h * 0.25f), // 11
                Offset(w * 0.75f, h * 0.09f), // 12
            )

            val signSize = with(density) { 11.dp.toPx() }
            val glyphSize = with(density) { 12.dp.toPx() }

            centres.forEachIndexed { index, centre ->
                val house = index + 1
                val sign = ZodiacSign.entries[(lagna.index + index) % 12]

                drawCanvasText(
                    text = "${sign.index + 1}",
                    at = Offset(centre.x, centre.y - glyphSize * 1.0f),
                    color = Glyphs.elementColor(sign).copy(alpha = 0.85f),
                    sizePx = signSize,
                )

                val occupants = byHouse[house].orEmpty()
                occupants.forEachIndexed { position, body ->
                    val column = position % 2
                    val row = position / 2
                    drawCanvasText(
                        text = Glyphs.shortName(body.body) +
                            if (body.position.isRetrograde) "℞" else "",
                        at = Offset(
                            centre.x + (column - 0.5f) * glyphSize * 2.3f,
                            centre.y + glyphSize * (0.5f + row * 1.1f),
                        ),
                        color = Glyphs.color(body.body),
                        sizePx = glyphSize,
                    )
                }
            }
        }

        if (timeAssumed) {
            Spacer(Modifier.height(10.dp))
            Text(
                "Birth time unknown — cast for 12:00 noon. Planets, signs and nakshatras " +
                    "are accurate, but the lagna and house positions are assumed. Add an " +
                    "exact time for a true ascendant.",
                style = MaterialTheme.typography.labelSmall,
                color = AstroColors.Amber,
            )
        }
    }
}

private fun DrawScope.drawCanvasText(
    text: String,
    at: Offset,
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
        drawText(text, at.x, at.y - (metrics.ascent + metrics.descent) / 2f, paint)
    }
}
