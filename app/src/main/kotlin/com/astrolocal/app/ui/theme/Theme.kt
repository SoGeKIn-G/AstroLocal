package com.astrolocal.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Nakshatra's visual identity.
 *
 * Two earlier passes missed in opposite directions: saturated gradient cards everywhere read
 * as a toy, and then flat grey surfaces read as a spreadsheet. This settles between them —
 * a deep indigo-black ground, cards that carry a *tinted* wash of their topic colour rather
 * than a full gradient, and saturated accents reserved for the things that mean something
 * (grahas, benefic/malefic, score thresholds).
 *
 * Dark only, on purpose: colour is load-bearing in the chart wheel and dasha timeline, and
 * Material You would repaint it with whatever wallpaper the user has.
 */
object AstroColors {
    // --- Ground: indigo-tinted rather than neutral grey, so the app reads as night sky ---
    val Base = Color(0xFF0A0A18)
    val Surface = Color(0xFF13142A)
    val SurfaceElevated = Color(0xFF1B1D38)
    val SurfaceGlass = Color(0xFF262A4D)
    val Hairline = Color(0x1FFFFFFF)

    // --- Accents ---
    val Gold = Color(0xFFFFC65C)
    val GoldSoft = Color(0xFFFFDE9B)
    val GoldDeep = Color(0xFFD99A27)

    val Accent = Color(0xFF8B7BFF)
    val AccentSoft = Color(0xFFB4A8FF)
    val Violet = Color(0xFFC77DFF)
    val Teal = Color(0xFF3DDCC0)
    val Sky = Color(0xFF5CC0FF)
    val Amber = Color(0xFFFF9F45)
    val Rose = Color(0xFFFF6B95)
    val Coral = Color(0xFFFF7A5C)

    // --- Semantics ---
    val Benefic = Color(0xFF3DDC97)
    val Malefic = Color(0xFFFF6B95)
    val Muted = Color(0xFF7E85A8)
    val TextPrimary = Color(0xFFF2F3FA)
    val TextSecondary = Color(0xFFB6BBD6)

    /** Hero backdrop — a rich violet-to-night fade with real chroma at the top. */
    val HeroGradient = Brush.verticalGradient(
        listOf(Color(0xFF3A2A7A), Color(0xFF241D52), Color(0xFF0F1030), Color(0xFF0A0A18)),
    )

    val GoldGradient = Brush.linearGradient(listOf(Color(0xFFFFD98A), Color(0xFFE0A93B)))
    val AccentGradient = Brush.linearGradient(listOf(Color(0xFF9C8FFF), Color(0xFF6C5CE0)))
    val CosmicGradient = Brush.linearGradient(
        listOf(Color(0xFF8B7BFF), Color(0xFFC77DFF), Color(0xFFFF6B95)),
    )

    val GlassSheen = Brush.verticalGradient(listOf(Color(0x1AFFFFFF), Color(0x05FFFFFF)))

    /** Topic colours, cycled through card stacks and section markers. */
    val SectionAccents = listOf(Gold, Accent, Teal, Sky, Violet, Coral)

    /**
     * Card fill tinted by its topic colour.
     *
     * A flat surface plus a coloured hairline was too timid; a full gradient was too loud.
     * A low-alpha wash of the accent over the elevated surface gives each card an identity
     * while keeping text contrast well inside accessible range.
     */
    fun cardWash(accent: Color): Brush = Brush.linearGradient(
        listOf(
            accent.copy(alpha = 0.16f).compositeOverSurface(),
            SurfaceElevated,
        ),
    )

    private fun Color.compositeOverSurface(): Color {
        val a = alpha
        return Color(
            red = red * a + SurfaceElevated.red * (1 - a),
            green = green * a + SurfaceElevated.green * (1 - a),
            blue = blue * a + SurfaceElevated.blue * (1 - a),
            alpha = 1f,
        )
    }
}

private val NakshatraColors = darkColorScheme(
    primary = AstroColors.Accent,
    onPrimary = Color(0xFF0A0A18),
    primaryContainer = Color(0xFF322A6E),
    onPrimaryContainer = Color(0xFFE6E1FF),
    secondary = AstroColors.Gold,
    onSecondary = Color(0xFF241A00),
    secondaryContainer = Color(0xFF4E3D12),
    onSecondaryContainer = AstroColors.GoldSoft,
    tertiary = AstroColors.Teal,
    onTertiary = Color(0xFF00201B),
    background = AstroColors.Base,
    onBackground = AstroColors.TextPrimary,
    surface = AstroColors.Surface,
    onSurface = AstroColors.TextPrimary,
    surfaceVariant = AstroColors.SurfaceElevated,
    onSurfaceVariant = AstroColors.TextSecondary,
    outline = Color(0xFF4A5178),
    outlineVariant = Color(0xFF2C3152),
    error = AstroColors.Rose,
    onError = Color(0xFF2E0710),
)

@Composable
fun AstroLocalTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = NakshatraColors, content = content)
}
