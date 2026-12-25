package dev.aicon.studio.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.aicon.studio.settings.AppSettings

private val AiCoNShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
)

@Composable
fun AiCoNStudioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accent: Color = BrandIris,
    content: @Composable () -> Unit,
) {
    val palette = Palettes.byId(AppSettings.paletteId)
    val scheme = if (palette != null) {
        paletteScheme(palette, darkTheme)
    } else if (darkTheme) {
        // Dark is its own theme, not the paper page with the lights off: a warm
        // near-black, surfaces a shade above it, and ember as the one confident
        // accent. Light keeps the iris that was approved.
        darkColorScheme(
            primary = Ember,
            onPrimary = Color(0xFF1A1206),
            primaryContainer = accent.mix(SurfaceDark, 0.7f),
            onPrimaryContainer = InkDark,
            secondary = SecondaryDark,
            onSecondary = InkLight,
            secondaryContainer = SecondaryContainerDark,
            onSecondaryContainer = OnSecondaryContainerDark,
            tertiaryContainer = TertiaryContainerDark,
            onTertiaryContainer = OnTertiaryContainerDark,
            background = SurfaceDark,
            onBackground = InkDark,
            surface = Color(0xFF1B1714),
            onSurface = InkDark,
            surfaceVariant = SurfaceVariantDark,
            onSurfaceVariant = OnSurfaceVariantDark,
            outline = OutlineDark,
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = accent.mix(Color.White, 0.86f),
            onPrimaryContainer = accent.mix(Color.Black, 0.45f),
            secondary = SecondaryLight,
            onSecondary = Color.White,
            secondaryContainer = SecondaryContainerLight,
            onSecondaryContainer = OnSecondaryContainerLight,
            tertiaryContainer = TertiaryContainerLight,
            onTertiaryContainer = OnTertiaryContainerLight,
            background = SurfaceLight,
            onBackground = InkLight,
            // One step above the page: a card or the composer with no lift
            // against the same colour reads as a seam, not a surface.
            surface = Color(0xFFFFFDF7),
            onSurface = InkLight,
            surfaceVariant = SurfaceVariantLight,
            onSurfaceVariant = OnSurfaceVariantLight,
            outline = OutlineLight,
        )
    }
    // Display settings: layout density scales dp, text size scales sp.
    val base = LocalDensity.current
    val scaled = Density(
        density = base.density * AppSettings.densityScale,
        fontScale = base.fontScale * AppSettings.textScale,
    )
    CompositionLocalProvider(LocalDensity provides scaled) {
        MaterialTheme(
            colorScheme = scheme,
            typography = AiCoNTypography,
            shapes = AiCoNShapes,
            content = content,
        )
    }
}


private fun custom(argb: Long): Color? = if (argb == 0L) null else Color(argb)

/** Build a scheme from a palette's six shades, with optional per-slot tweaks. */
private fun paletteScheme(p: Palette, darkTheme: Boolean): ColorScheme {
    val s = p.shades.map { Color(it) }
    val accent = custom(AppSettings.customAccent) ?: if (darkTheme) s[3] else s[2]
    val bg = custom(AppSettings.customBackground) ?: if (darkTheme) s[0] else s[5]
    val surf = custom(AppSettings.customSurface)
        ?: if (darkTheme) s[0].mix(s[1], 0.35f) else s[5].mix(Color.White, 0.5f)
    val dark = bg.luminance() < 0.5f
    val ink = custom(AppSettings.customText) ?: if (dark) s[5] else s[0]
    val onAccent = if (accent.luminance() > 0.5f) s[0] else Color.White
    val variant = surf.mix(accent, 0.15f)
    val onVariant = ink.mix(surf, 0.3f)
    val outline = ink.mix(surf, 0.7f)
    val primaryContainer = if (dark) accent.mix(surf, 0.7f) else accent.mix(Color.White, 0.8f)
    return if (dark) {
        darkColorScheme(
            primary = accent, onPrimary = onAccent,
            primaryContainer = primaryContainer, onPrimaryContainer = ink,
            secondary = accent.mix(ink, 0.3f), onSecondary = s[0],
            secondaryContainer = variant, onSecondaryContainer = ink,
            tertiaryContainer = TertiaryContainerDark, onTertiaryContainer = OnTertiaryContainerDark,
            background = bg, onBackground = ink, surface = surf, onSurface = ink,
            surfaceVariant = variant, onSurfaceVariant = onVariant, outline = outline,
        )
    } else {
        lightColorScheme(
            primary = accent, onPrimary = onAccent,
            primaryContainer = primaryContainer, onPrimaryContainer = ink,
            secondary = accent.mix(ink, 0.3f), onSecondary = Color.White,
            secondaryContainer = variant, onSecondaryContainer = ink,
            tertiaryContainer = TertiaryContainerLight, onTertiaryContainer = OnTertiaryContainerLight,
            background = bg, onBackground = ink, surface = surf, onSurface = ink,
            surfaceVariant = variant, onSurfaceVariant = onVariant, outline = outline,
        )
    }
}
