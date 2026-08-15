package com.astrolocal.app.ui.common

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.astrolocal.app.ui.theme.AstroColors

/**
 * The standard card.
 *
 * One neutral surface with a hairline border, and an optional accent used only as a small
 * marker beside the title. Full-bleed gradient cards were what made the earlier build look
 * cheap; keeping surfaces uniform lets the actual data carry the colour.
 */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    accent: Color = AstroColors.Gold,
    trailing: @Composable (() -> Unit)? = null,
    contentPadding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(AstroColors.cardWash(accent))
            .border(1.dp, accent.copy(alpha = 0.22f), RoundedCornerShape(20.dp)),
    ) {
        Column(Modifier.padding(contentPadding)) {
            if (title != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(26.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(accent.copy(alpha = 0.20f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(accent),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = AstroColors.TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    trailing?.invoke()
                }
                Spacer(Modifier.height(14.dp))
            }
            content()
        }
    }
}

/** A compact label/value pair used across the detail screens. */
@Composable
fun DetailRow(label: String, value: String, valueColor: Color = AstroColors.TextPrimary) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = AstroColors.TextSecondary,
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = valueColor,
        )
    }
}

/** Pill used for statuses such as dignity, severity or "active". */
@Composable
fun StatusPill(text: String, color: Color) {
    Box(
        Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Medium,
        )
    }
}

/**
 * A slowly drifting starfield for hero areas.
 *
 * Star positions come from a fixed seed so the layout never jumps between recompositions;
 * only the twinkle phase animates, which keeps this to a single running animation.
 */
@Composable
fun StarField(
    modifier: Modifier = Modifier,
    starCount: Int = 50,
) {
    val stars = androidx.compose.runtime.remember(starCount) {
        val random = kotlin.random.Random(seed = 42)
        List(starCount) {
            FloatArray(4).apply {
                this[0] = random.nextFloat()
                this[1] = random.nextFloat()
                this[2] = random.nextFloat() * 1.3f + 0.4f
                this[3] = random.nextFloat() * 6.28f
            }
        }
    }

    val transition = rememberInfiniteTransition(label = "starfield")
    val time by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28f,
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Restart),
        label = "twinkle",
    )

    androidx.compose.foundation.Canvas(modifier) {
        stars.forEach { star ->
            val twinkle = (kotlin.math.sin(time + star[3]) + 1f) / 2f
            drawCircle(
                color = Color.White.copy(alpha = 0.08f + twinkle * 0.32f),
                radius = star[2],
                center = androidx.compose.ui.geometry.Offset(
                    star[0] * size.width,
                    star[1] * size.height,
                ),
            )
        }
    }
}

/** Shimmer for loading placeholders. */
@Composable
fun shimmerBrush(): Brush {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val offset by transition.animateFloat(
        initialValue = -500f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmerOffset",
    )
    return Brush.linearGradient(
        colors = listOf(
            AstroColors.SurfaceElevated,
            AstroColors.SurfaceGlass,
            AstroColors.SurfaceElevated,
        ),
        start = androidx.compose.ui.geometry.Offset(offset, 0f),
        end = androidx.compose.ui.geometry.Offset(offset + 300f, 200f),
    )
}

/** Round glyph badge, used for grahas in lists. */
@Composable
fun GlyphBadge(glyph: String, color: Color, size: Dp = 38.dp) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.13f))
            .border(1.dp, color.copy(alpha = 0.22f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(glyph, color = color, fontSize = (size.value * 0.44f).sp)
    }
}

/** Horizontal meter used for guna scores and strength bars. */
@Composable
fun Meter(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(AstroColors.SurfaceGlass),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color),
        )
    }
}

/** Vertical spacing scale, so screens stay rhythmically consistent. */
object Space {
    val xs: Dp = 6.dp
    val sm: Dp = 10.dp
    val md: Dp = 14.dp
    val lg: Dp = 20.dp
    val xl: Dp = 28.dp
}

@Composable
fun VSpace(height: Dp) = Spacer(Modifier.height(height))

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = AstroColors.TextPrimary,
    )
}

/** Layout constant so cards align across every screen. */
val ScreenPadding = 16.dp

@Composable
fun CardStackSpacing() = Arrangement.spacedBy(12.dp)
