package dev.aicon.studio.ui.studio

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.aicon.studio.R
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin

/**
 * Where a wait actually is. Each stage is reported by the engine or the
 * downloader, never guessed by the UI: a download, a model load, a prompt
 * read and a token stream are four different waits and they look different
 * on purpose.
 */
enum class WaitStage {
    /** Bytes are arriving from the network. A real total exists. */
    Downloading,

    /** A downloaded model file is being loaded into memory. */
    LoadingModel,

    /** The prompt is being read in. Prefill, no tokens yet. */
    ReadingPrompt,

    /** Tokens are arriving. */
    WritingReply,

    /** The reply finished. */
    Done,

    /** The user stopped it. */
    Stopped,

    /** It failed. */
    Failed,
}

/**
 * What the wait is showing. Every number here comes from the engine or the
 * downloader. [progress] is only set when a real total is known, such as a
 * model download with a byte count; when it is null the UI must not invent a
 * percentage.
 */
data class WaitSnapshot(
    val stage: WaitStage,
    val tokens: Int = 0,
    val tokPerSec: Double = 0.0,
    val prefillPerSec: Double = 0.0,
    val progress: Float? = null,
    val detail: String? = null,
)

private fun WaitStage.buddy(): BuddyState = when (this) {
    WaitStage.Downloading -> BuddyState.Thinking
    WaitStage.LoadingModel -> BuddyState.Thinking
    WaitStage.ReadingPrompt -> BuddyState.Thinking
    WaitStage.WritingReply -> BuddyState.Writing
    WaitStage.Done -> BuddyState.Done
    WaitStage.Stopped -> BuddyState.Idle
    WaitStage.Failed -> BuddyState.Error
}

@Composable
private fun WaitStage.label(): String = stringResource(
    when (this) {
        WaitStage.Downloading -> R.string.wait_downloading
        WaitStage.LoadingModel -> R.string.wait_loading_model
        WaitStage.ReadingPrompt -> R.string.wait_reading_prompt
        WaitStage.WritingReply -> R.string.wait_writing_reply
        WaitStage.Done -> R.string.wait_done
        WaitStage.Stopped -> R.string.wait_stopped
        WaitStage.Failed -> R.string.wait_failed
    },
)

/**
 * The geometry of the activity line, kept as plain functions so it can be
 * tested without a device. Every value it returns is inside the width it was
 * given: a bar that draws past the card is a defect, not a drawing style.
 */
internal object WaitGeometry {

    /** One bar of the writing rhythm. */
    data class Bar(val left: Float, val right: Float, val height: Float)

    /** Bar width as a share of the step between bars. */
    private const val BAR_SHARE = 0.55f

    /**
     * The writing bars. [speed] is the measured decode speed, [pulse] the
     * count of tokens that have arrived, so the rhythm follows real output.
     */
    fun bars(
        width: Float,
        height: Float,
        speed: Double,
        pulse: Int,
        reduced: Boolean,
        count: Int = 24,
    ): List<Bar> {
        if (width <= 0f || height <= 0f || count <= 0) return emptyList()
        val step = width / count
        val barWidth = (step * BAR_SHARE).coerceAtLeast(1.5f).coerceAtMost(width)
        val half = barWidth / 2f
        val amp = (speed / 24.0).coerceIn(0.25, 1.0).toFloat()
        return (0 until count).map { i ->
            val phase = pulse * 0.6f + i * 0.55f
            val v = if (reduced) {
                0.5f
            } else {
                0.25f + 0.75f * abs(sin(phase.toDouble())).toFloat() * amp
            }
            val center = step * i + step / 2f
            Bar(
                left = (center - half).coerceIn(0f, width),
                right = (center + half).coerceIn(0f, width),
                height = (height * v).coerceAtLeast(1.5f).coerceAtMost(height),
            )
        }
    }

    /**
     * The travelling segment for a wait with no measurable total. It moves
     * across the line and never leaves it.
     */
    fun sweep(width: Float, segment: Float, phase: Float): Pair<Float, Float> {
        if (width <= 0f) return 0f to 0f
        val seg = segment.coerceIn(0f, width)
        val x = phase.coerceIn(0f, 1f) * (width - seg)
        return x to (x + seg)
    }

    /** The measured share of a download, clamped to the line. */
    fun filled(width: Float, progress: Float): Float {
        if (width <= 0f) return 0f
        return (width * progress.coerceIn(0f, 1f)).coerceIn(0f, width)
    }
}

/**
 * The app's one waiting surface.
 *
 * It shows the buddy in the matching state, the honest stage name, the real
 * numbers when there are any, and a stop control whenever stopping is
 * possible. The line is a sweep for the stages where no percentage exists,
 * bars for the token stream, and a real bar only when [WaitSnapshot.progress]
 * carries a measured total.
 */
@Composable
fun WaitStrip(
    snapshot: WaitSnapshot,
    modifier: Modifier = Modifier,
    tint: Color = Studio.Accent,
    onStop: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val reduced = rememberReducedMotion()

    val secondary = when (snapshot.stage) {
        WaitStage.WritingReply -> {
            val bits = mutableListOf<String>()
            if (snapshot.tokens > 0) {
                bits.add(stringResource(R.string.wait_tokens, snapshot.tokens))
            }
            if (snapshot.tokPerSec > 0.0) {
                bits.add(String.format(Locale.US, "%.1f tok/s", snapshot.tokPerSec))
            }
            bits.joinToString(" · ").ifBlank { snapshot.detail.orEmpty() }
        }
        WaitStage.ReadingPrompt ->
            if (snapshot.prefillPerSec > 0.0) {
                String.format(Locale.US, "%.0f tok/s", snapshot.prefillPerSec)
            } else {
                snapshot.detail.orEmpty()
            }
        else -> snapshot.detail.orEmpty()
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BuddyAvatar(
                state = snapshot.stage.buddy(),
                diameter = 32.dp,
                pulse = snapshot.tokens,
                tint = tint,
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = snapshot.stage.label(),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurface,
                )
                if (secondary.isNotBlank()) {
                    Text(
                        text = secondary,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            if (onStop != null) {
                TextButton(onClick = onStop) { Text(stringResource(R.string.wait_stop)) }
            }
        }
        Spacer(Modifier.height(8.dp))
        ActivityLine(
            stage = snapshot.stage,
            progress = snapshot.progress,
            speed = snapshot.tokPerSec,
            pulse = snapshot.tokens,
            reduced = reduced,
            tint = tint,
        )
        // The line needs the same breathing room under it as above it,
        // otherwise a finished bar sits on the card edge and reads as a border.
        Spacer(Modifier.height(8.dp))
    }
}

/** The honest activity line. Determinate only when a real total exists. */
@Composable
private fun ActivityLine(
    stage: WaitStage,
    progress: Float?,
    speed: Double,
    pulse: Int,
    reduced: Boolean,
    tint: Color,
) {
    val track = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    val ink = when (stage) {
        WaitStage.Failed -> MaterialTheme.colorScheme.error
        WaitStage.Stopped -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> tint
    }
    val motion = rememberInfiniteTransition(label = "wait")
    val phase by motion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(Studio.ShimmerMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sweep",
    )

    Canvas(modifier = Modifier.fillMaxWidth().height(4.dp)) {
        val h = size.height
        val w = size.width
        drawRoundRect(color = track, cornerRadius = CornerRadius(h / 2f))

        val measured = progress
        when {
            measured != null -> drawRoundRect(
                color = ink,
                size = Size(WaitGeometry.filled(w, measured), h),
                cornerRadius = CornerRadius(h / 2f),
            )

            stage == WaitStage.WritingReply -> {
                for (bar in WaitGeometry.bars(w, h, speed, pulse, reduced)) {
                    drawLine(
                        color = ink.copy(alpha = 0.45f + 0.55f * (bar.height / h).coerceIn(0f, 1f)),
                        start = Offset(bar.left, h - bar.height),
                        end = Offset(bar.right, h - bar.height),
                        strokeWidth = (bar.right - bar.left).coerceAtLeast(1.5f),
                        cap = StrokeCap.Round,
                    )
                }
            }

            stage == WaitStage.Downloading ||
                stage == WaitStage.LoadingModel ||
                stage == WaitStage.ReadingPrompt -> {
                val (from, to) = WaitGeometry.sweep(w, w * 0.3f, if (reduced) 0f else phase)
                drawRoundRect(
                    color = ink,
                    topLeft = Offset(from, 0f),
                    size = Size((to - from).coerceAtLeast(0f), h),
                    cornerRadius = CornerRadius(h / 2f),
                )
            }

            stage == WaitStage.Done -> drawRoundRect(
                color = ink,
                size = Size(w, h),
                cornerRadius = CornerRadius(h / 2f),
            )

            else -> drawRoundRect(
                color = ink.copy(alpha = 0.5f),
                size = Size(w * 0.25f, h),
                cornerRadius = CornerRadius(h / 2f),
            )
        }
    }
}

/** A compact one-line wait, for places that cannot afford the full strip. */
@Composable
fun WaitLine(
    snapshot: WaitSnapshot,
    modifier: Modifier = Modifier,
    tint: Color = Studio.Accent,
) {
    Row(
        modifier = modifier.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BuddyBadge(state = snapshot.stage.buddy(), pulse = snapshot.tokens, tint = tint)
        Text(
            text = snapshot.stage.label(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
