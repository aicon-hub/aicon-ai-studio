package dev.aicon.studio.ui.theme

import androidx.compose.ui.graphics.Color

/** AiCoN AI Studio iris, from the picked logo (#7C5CFF, gradient to #6A4DFF). */
val BrandIris = Color(0xFF7C5CFF)
val BrandIrisDeep = Color(0xFF6A4DFF)

/**
 * Paper and ink.
 *
 * The app is a studio, and the buddy is drawn in crayon and watercolour on
 * cream paper. The surface is that same paper, the text is ink, and the only
 * saturated colour anywhere is the buddy's ember. Iris stays the accent so the
 * picked logo still leads, but it appears in one place per screen rather than
 * tinting the whole interface, which is what made it read as a stock Material
 * app.
 */
val InkLight = Color(0xFF14110F)
val InkDark = Color(0xFFF4EDE3)
val SurfaceLight = Color(0xFFF7F3E8)
val SurfaceDark = Color(0xFF12100E)

// Warm neutrals, paper in light and lamp-lit ink in dark.
val SurfaceVariantLight = Color(0xFFEFE8D9)
val SurfaceVariantDark = Color(0xFF241E19)
val OnSurfaceVariantLight = Color(0xFF6E655A)
val OnSurfaceVariantDark = Color(0xFFA99C8B)
val OutlineLight = Color(0xFFD8CFBE)
val OutlineDark = Color(0xFF3A312A)
val SecondaryLight = Color(0xFF8C8378)
val SecondaryDark = Color(0xFFA99C8B)
val SecondaryContainerLight = Color(0xFFF6E7D7)
val SecondaryContainerDark = Color(0xFF2A211A)
val OnSecondaryContainerLight = Color(0xFF3A2A18)
val OnSecondaryContainerDark = Color(0xFFFBE6D6)

// Ember, for "needs attention" surfaces (needs-runtime, live chip).
val TertiaryContainerLight = Color(0xFFFBE3D2)
val TertiaryContainerDark = Color(0xFF3A2113)
val OnTertiaryContainerLight = Color(0xFF5A2A0C)
val OnTertiaryContainerDark = Color(0xFFFFC9A3)

/** The buddy's ember, the one warm colour the interface shares with him. */
val Ember = Color(0xFFFB7C39)


/**
 * Night glass.
 *
 * Dark has its own identity: a cool midnight room where the buddy is the only
 * warm light. Deep navy ink, surfaces that lift as glass with a cool hairline,
 * and cool white for the controls, so the ember never becomes paint again.
 */
val NightTop = Color(0xFF0D1421)
val NightBase = Color(0xFF0A101B)
val NightDeep = Color(0xFF070B12)
val NightSurface = Color(0xFF121A28)
val NightSurfaceHigh = Color(0xFF182338)
val NightGlass = Color(0xFF1E2A3E)
val NightHairline = Color(0xFF2B3A52)
val NightRim = Color(0xFFD6E6FF)
val NightInk = Color(0xFFE9EEF7)
val NightInkDim = Color(0xFFB3C0D4)
val NightControl = Color(0xFFF2F6FC)
val NightOnControl = Color(0xFF0B1220)

/** Blend two colors; t = 1 returns other. */
fun Color.mix(other: Color, t: Float): Color = Color(
    red = red + (other.red - red) * t,
    green = green + (other.green - green) * t,
    blue = blue + (other.blue - blue) * t,
    alpha = alpha + (other.alpha - alpha) * t,
)
