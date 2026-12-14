package dev.aicon.studio.ui.studio

import android.provider.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * The AiCoN AI Studio surface and motion language.
 *
 * One accent token tints the whole studio, including the buddy, so the app can
 * be re-tinted in a single place. The default is the AiCoN AI Studio iris the
 * app has shipped with; [Orange] is the AiCoN family colour, one line away.
 */
object Studio {

    /** AiCoN AI Studio iris, the shipped accent. */
    val Iris = Color(0xFF7C5CFF)

    /** AiCoN brand orange. */
    val Orange = Color(0xFFFF682F)

    /**
     * Accent used by every studio surface. Change this one value to re-tint
     * the app and the buddy together.
     */
    val Accent: Color = Iris

    /** Motion lengths in milliseconds. Reduced motion collapses these. */
    const val BreatheMs = 4200
    const val TurnMs = 5200
    const val PulseMs = 260
    const val SettleMs = 640
    const val FadeMs = 220
    const val RingMs = 1900
    const val ShimmerMs = 1400

    val CornerTight = 14.dp
    val CornerCard = 22.dp
    val CornerSheet = 28.dp

    /** Space scale. Screens pick from these so the rhythm stays one rhythm. */
    val Space = listOf(2.dp, 4.dp, 8.dp, 12.dp, 16.dp, 20.dp, 24.dp, 32.dp, 40.dp)
    val Gap = 12.dp
    val Edge = 20.dp
}

/**
 * True when the system asks apps to keep motion calm. Reads the platform
 * animator duration scale, which is what the Android accessibility setting
 * "Remove animations" changes; any failure means motion is on.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
}

/** True when the current surface is dark. */
@Composable
fun studioIsDark(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** The card colour that sits above the page background. */
@Composable
fun studioRaised(): Color {
    val scheme = MaterialTheme.colorScheme
    return if (studioIsDark()) {
        scheme.surfaceVariant.copy(alpha = 0.55f)
    } else {
        scheme.surfaceVariant.copy(alpha = 0.45f)
    }
}

/** A one-pixel-ish hairline that reads on both schemes. */
@Composable
fun studioLine(): Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
