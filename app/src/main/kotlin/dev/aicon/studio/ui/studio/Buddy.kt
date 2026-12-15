package dev.aicon.studio.ui.studio

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.aicon.studio.R

/**
 * Everything the AiCoN buddy can be doing.
 *
 * The name is deliberately plain: it is a working name we can change without
 * touching the drawing. One state, one animation, no state that fakes work.
 */
enum class BuddyState {
    /** Loaded, quiet, nothing happening. */
    Idle,

    /** The mic is open and it is waiting for the user to speak. */
    Listening,

    /** The model is loading, or the prompt is being read. */
    Thinking,

    /** Tokens are arriving. Driven by real token counts, not a timer. */
    Writing,

    /** A reply just finished. Settles once, then goes back to idle. */
    Done,

    /** Something failed. */
    Error,

    /** No model is loaded, so it cannot do anything yet. */
    Offline,
}

/** The spoken label for a state, translated with the rest of the app. */
@Composable
fun BuddyState.label(): String = stringResource(
    when (this) {
        BuddyState.Idle -> R.string.buddy_state_idle
        BuddyState.Listening -> R.string.buddy_state_listening
        BuddyState.Thinking -> R.string.buddy_state_thinking
        BuddyState.Writing -> R.string.buddy_state_writing
        BuddyState.Done -> R.string.buddy_state_done
        BuddyState.Error -> R.string.buddy_state_error
        BuddyState.Offline -> R.string.buddy_state_offline
    },
)

/**
 * The AiCoN buddy: the six-blade aperture of the mark, alive.
 *
 * It is drawn, not an image, so it costs one Canvas and no bitmaps, and it
 * tints with [tint]. [pulse] is a counter of real events (tokens, or steps);
 * each change gives one short kick, which is what makes "writing" honest
 * instead of a loop. Under reduced motion every state holds a still pose.
 */
@Composable
fun BuddyAvatar(
    state: BuddyState,
    modifier: Modifier = Modifier,
    diameter: Dp = 72.dp,
    pulse: Int = 0,
    tint: Color = Studio.Accent,
    reduced: Boolean = rememberReducedMotion(),
) {
    val scheme = MaterialTheme.colorScheme
    val base = when (state) {
        BuddyState.Error -> scheme.error
        BuddyState.Offline -> scheme.onSurfaceVariant
        else -> tint
    }

    val motion = rememberInfiniteTransition(label = "buddy")
    val turn by motion.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(Studio.TurnMs * 2, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "turn",
    )
    val breathe by motion.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(Studio.BreatheMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breathe",
    )
    val ring by motion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(Studio.RingMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ring",
    )

    // One kick per real event. Nothing here ticks on its own.
    val kick = remember { Animatable(0f) }
    LaunchedEffect(pulse) {
        if (pulse == 0 || reduced) return@LaunchedEffect
        kick.snapTo(1f)
        kick.animateTo(0f, tween(Studio.PulseMs, easing = FastOutLinearInEasing))
    }

    val rotation = when (state) {
        BuddyState.Thinking -> if (reduced) 0f else turn
        BuddyState.Listening -> if (reduced) 0f else turn * 0.22f
        BuddyState.Writing -> if (reduced) 0f else turn * 0.5f + kick.value * 10f
        else -> 0f
    }
    val scale = when (state) {
        BuddyState.Idle -> if (reduced) 1f else breathe
        BuddyState.Listening -> if (reduced) 1f else 1f + (breathe - 0.94f) * 1.5f
        BuddyState.Writing -> 1f + kick.value * 0.07f
        BuddyState.Offline -> 0.94f
        BuddyState.Done -> 1f + (1f - kick.value) * 0f
        else -> 1f
    }
    val bladeSweep = when (state) {
        BuddyState.Idle -> 18f
        BuddyState.Listening -> 28f
        BuddyState.Thinking -> 20f
        BuddyState.Writing -> 30f
        BuddyState.Done -> 34f
        BuddyState.Error -> 12f
        BuddyState.Offline -> 10f
    }
    val bladeAlpha = when (state) {
        BuddyState.Idle -> 0.85f
        BuddyState.Listening -> 1f
        BuddyState.Thinking -> 0.7f
        BuddyState.Writing -> 1f
        BuddyState.Done -> 1f
        BuddyState.Error -> 0.9f
        BuddyState.Offline -> 0.4f
    }
    val coreRadius = when (state) {
        BuddyState.Idle -> 0.24f
        BuddyState.Listening -> 0.2f
        BuddyState.Thinking -> 0.16f
        BuddyState.Writing -> 0.3f
        BuddyState.Done -> 0.28f
        BuddyState.Error -> 0.18f
        BuddyState.Offline -> 0.12f
    }
    val coreAlpha = when (state) {
        BuddyState.Idle -> 0.55f + if (reduced) 0f else (breathe - 0.94f) * 4f
        BuddyState.Listening -> 0.9f
        BuddyState.Thinking -> 0.35f
        BuddyState.Writing -> 0.75f + kick.value * 0.25f
        BuddyState.Done -> 1f
        BuddyState.Error -> 0.8f
        BuddyState.Offline -> 0.3f
    }
    val label = state.label()

    Canvas(
        modifier = modifier
            .size(diameter)
            .semantics { contentDescription = label },
    ) {
        val r = size.minDimension / 2f * scale
        val c = Offset(size.width / 2f, size.height / 2f)
        val stroke = (r * 0.15f).coerceAtLeast(2f)

        // Light coming off the core, only in the states that are working.
        // A halo circle would be clipped by the drawing bounds and read as a
        // pale square, so this is a gradient that fades out inside the canvas,
        // and it stays faint: the blades carry the shape, not the glow.
        val glowAlpha = when (state) {
            BuddyState.Writing -> 0.10f + kick.value * 0.10f
            BuddyState.Done -> 0.13f
            BuddyState.Listening -> 0.09f
            BuddyState.Error -> 0.05f
            else -> 0f
        }
        if (glowAlpha > 0f) {
            val glow = r * 0.72f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(base.copy(alpha = glowAlpha), Color.Transparent),
                    center = c,
                    radius = glow,
                ),
                radius = glow,
                center = c,
            )
        }

        // Six blades, the aperture of the mark.
        for (i in 0 until 6) {
            rotate(degrees = i * 60f + rotation, pivot = c) {
                drawArc(
                    color = base.copy(alpha = bladeAlpha),
                    startAngle = -bladeSweep / 2f - 90f,
                    sweepAngle = bladeSweep,
                    useCenter = false,
                    topLeft = Offset(c.x - r * 0.84f, c.y - r * 0.84f),
                    size = Size(r * 1.68f, r * 1.68f),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }

        // The core: the part that reads as alive.
        drawCircle(color = base.copy(alpha = coreAlpha), radius = r * coreRadius, center = c)

        // Listening sends out two slow rings.
        if (state == BuddyState.Listening && !reduced) {
            for (k in 0..1) {
                val p = (ring + k * 0.5f) % 1f
                drawCircle(
                    color = base.copy(alpha = 0.18f * (1f - p)),
                    radius = r * (0.9f + p * 0.09f),
                    center = c,
                    style = Stroke(width = 1.5f),
                )
            }
        }

        // Offline is a dashed shell: present, but not able to work.
        if (state == BuddyState.Offline) {
            drawCircle(
                color = base.copy(alpha = 0.3f),
                radius = r * 0.84f,
                center = c,
                style = Stroke(
                    width = 1.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 7f)),
                ),
            )
        }
    }
}

/** A small buddy for the chat header and inline rows. */
@Composable
fun BuddyBadge(
    state: BuddyState,
    modifier: Modifier = Modifier,
    pulse: Int = 0,
    tint: Color = Studio.Accent,
) {
    BuddyAvatar(state = state, modifier = modifier, diameter = 26.dp, pulse = pulse, tint = tint)
}
