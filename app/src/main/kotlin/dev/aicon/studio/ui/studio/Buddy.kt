package dev.aicon.studio.ui.studio

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.aicon.studio.R
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Everything the AiCoN buddy can be doing, in the words of the approved sheet.
 *
 * The first seven follow the engine. The six feelings are momentary: they ride
 * on a real event and then hand the character back to whatever the engine is
 * doing.
 */
enum class BuddyState {
    Idle,
    Listening,
    Thinking,
    Writing,
    Done,
    Error,
    Offline,
    Happy,
    Curious,
    Surprised,
    Wink,
    Love,
    Sleepy;

    /** A feeling, rather than a report of what the engine is doing. */
    val isFeeling: Boolean
        get() = this == Happy || this == Curious || this == Surprised ||
            this == Wink || this == Love || this == Sleepy
}

/** The spoken label for a state. The name always sits beside the character. */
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
        BuddyState.Happy -> R.string.buddy_feeling_happy
        BuddyState.Curious -> R.string.buddy_feeling_curious
        BuddyState.Surprised -> R.string.buddy_feeling_surprised
        BuddyState.Wink -> R.string.buddy_feeling_wink
        BuddyState.Love -> R.string.buddy_feeling_love
        BuddyState.Sleepy -> R.string.buddy_feeling_sleepy
    },
)

/** The colours on the approved sheet. Orange is the body; only two states shift it. */
object BuddyPalette {
    val Head = Color(0xFFFD9A4B)
    val Wash = Color(0xFFFCC88A)
    val Body = Color(0xFFFB7C39)
    val Blush = Color(0xFFEA4B1B)
    val Line = Color(0xFF251C18)
    val Paper = Color(0xFFF7F3E8)
    val Error = Color(0xFFC4471F)
    val NoModel = Color(0xFFAFA79D)

    /** Head and body colours for a state. Error and no-model are the only shifts. */
    fun colours(state: BuddyState): Pair<Color, Color> = when (state) {
        BuddyState.Error -> Error to Error
        BuddyState.Offline, BuddyState.Sleepy -> NoModel to NoModel
        else -> Head to Body
    }
}

/**
 * How much of the drawing survives at a given size. The character is redrawn,
 * not scaled down: at 26 px the wash, the eye highlights and the ground
 * scribble are gone, and the line is proportionally heavier, which is what
 * keeps it readable in a one-line row.
 */
enum class BuddyDetail { Full, Mid, Mini }

fun buddyDetailFor(sizePx: Float): BuddyDetail = when {
    sizePx >= 48f -> BuddyDetail.Full
    sizePx >= 30f -> BuddyDetail.Mid
    else -> BuddyDetail.Mini
}

/**
 * The character's measurements for one size, as plain numbers so they can be
 * tested without a device. Everything is a fraction of the head, except the
 * floors that keep a 26 px drawing from turning into mush.
 */
internal object BuddyGeometry {

    data class Metrics(
        val headD: Float,
        val stroke: Float,
        val eyeD: Float,
        val eyeGap: Float,
        val blushD: Float,
        val mouthW: Float,
        val limbLen: Float,
        val bodyW: Float,
        val bodyH: Float,
    )

    fun metrics(sizePx: Float, detail: BuddyDetail): Metrics {
        // The whole figure is about 1.7 heads tall, so the head is a little
        // over half the box.
        val headD = sizePx * 0.56f
        val stroke = when (detail) {
            BuddyDetail.Full -> (headD * 0.028f).coerceAtLeast(1.6f)
            BuddyDetail.Mid -> (headD * 0.034f).coerceAtLeast(1.7f)
            BuddyDetail.Mini -> (headD * 0.042f).coerceAtLeast(1.8f)
        }
        val eyeD = when (detail) {
            BuddyDetail.Full -> (headD * 0.062f).coerceAtLeast(2.2f)
            BuddyDetail.Mid -> (headD * 0.070f).coerceAtLeast(2.3f)
            BuddyDetail.Mini -> (headD * 0.085f).coerceAtLeast(2.4f)
        }
        return Metrics(
            headD = headD,
            stroke = stroke,
            eyeD = eyeD,
            eyeGap = headD * 0.48f,
            blushD = headD * 0.05f,
            mouthW = headD * 0.07f,
            limbLen = headD * 0.23f,
            bodyW = headD * 0.33f,
            bodyH = headD * 0.33f,
        )
    }
}

/**
 * The buddy.
 *
 * It moves for as long as it is on screen, in every state, because he asked
 * for that: the calm-motion switch slows the character down but never freezes
 * it. What each state does differently is the pose, the face and the props,
 * and the accents that answer a real event, such as a token arriving or the
 * stream finishing.
 */
@Composable
fun BuddyAvatar(
    state: BuddyState,
    modifier: Modifier = Modifier,
    diameter: Dp = 72.dp,
    pulse: Int = 0,
    @Suppress("UNUSED_PARAMETER") tint: Color = Studio.Accent,
    /**
     * The in-app calm switch. Slower and shallower, never stopped: he asked
     * for a character that is always in motion.
     */
    calm: Boolean = false,
    /**
     * The phone's own Remove animations setting. This one does freeze the
     * character, because a person who turned that on asked for stillness, and
     * that outranks the app's default.
     */
    reduced: Boolean = rememberReducedMotion(),
) {
    val speed = if (calm) 2.6f else 1f
    val depth = if (reduced) 0f else if (calm) 0.4f else 1f
    val face = BuddyFaces.forState(state, small = diameter < 56.dp)
    val night = studioIsDark()

    val motion = rememberInfiniteTransition(label = "buddy")
    val breath by motion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween((Studio.BreatheMs * speed).toInt(), easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breath",
    )
    val sway by motion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween((Studio.TurnMs * speed).toInt(), easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "sway",
    )

    // A kick per real event: one token, one small hop. Nothing ticks alone.
    val kick = remember { Animatable(0f) }
    LaunchedEffect(pulse) {
        if (pulse == 0 || reduced) return@LaunchedEffect
        kick.snapTo(1f)
        kick.animateTo(0f, tween(Studio.PulseMs))
    }

    // A blink is the whole sticker squashing for a moment. On a still drawing
    // that is what reads as a blink, and it keeps the character moving without
    // a second sprite per pose.
    val blink = remember { Animatable(1f) }
    LaunchedEffect(state, reduced) {
        if (reduced) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(Random.nextLong(3200, 6200))
            blink.snapTo(0.88f)
            blink.animateTo(1f, tween(140))
        }
    }

    val backing = MaterialTheme.colorScheme.surface
    val ring = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)

    Box(
        modifier = modifier.size(diameter),
        contentAlignment = Alignment.Center,
    ) {
        // Small instances in light mode only. The art was drawn on black, so a
        // white-bodied face has no edge against cream paper at 34 dp, and the
        // disc is what gives it one. The disc is centred on the drawing's own
        // bounds rather than on the canvas, because the art sits on a baseline
        // and is not centred in its square; at large sizes the disc would read
        // as a frame with the character floating off-centre inside it, so
        // there is none above 48 dp.
        if (!night && diameter <= 48.dp) {
            val b = BuddyFaces.boundsOf(face)
            Canvas(Modifier.fillMaxSize()) {
                val cx = (b[0] + b[2]) * 0.5f * size.width
                val cy = (b[1] + b[3]) * 0.5f * size.height
                val r = maxOf(b[2] - b[0], b[3] - b[1]) * 0.5f * size.minDimension * 1.04f
                drawCircle(color = backing, radius = r, center = Offset(cx, cy))
                drawCircle(
                    color = ring,
                    radius = r - 0.5.dp.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
        }
        Image(
            painter = painterResource(BuddyFaces.id(face)),
            contentDescription = state.label(),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize(0.96f)
                .graphicsLayer {
                    val b = if (reduced) 0.5f else breath
                    scaleX = 1f + 0.02f * depth * (b - 0.5f)
                    scaleY = (1f + 0.05f * depth * (b - 0.5f)) *
                        (if (reduced) 1f else blink.value)
                    rotationZ = (sway - 0.5f) * 4f * depth
                    translationY = -2.5.dp.toPx() * depth * (b - 0.5f) -
                        kick.value * 3.dp.toPx()
                },
        )
    }
}

/** A small buddy for the waiting strip and compact rows. */
@Composable
fun BuddyBadge(
    state: BuddyState,
    modifier: Modifier = Modifier,
    pulse: Int = 0,
    @Suppress("UNUSED_PARAMETER") tint: Color = Studio.Accent,
    calm: Boolean = false,
    reduced: Boolean = rememberReducedMotion(),
) {
    BuddyAvatar(
        state = state,
        modifier = modifier,
        diameter = 26.dp,
        pulse = pulse,
        calm = calm,
        reduced = reduced,
    )
}

// ---------------------------------------------------------------- drawing

/** The pose a state asks for, before the motion is applied. */
private data class Pose(
    val tilt: Float = 0f,
    val lean: Float = 0f,
    val headDrop: Float = 0f,
    val armsUp: Float = 0f,
    val armOut: Float = 0f,
    val handToChin: Boolean = false,
    val handToEar: Boolean = false,
    val pencil: Boolean = false,
    val sag: Float = 0f,
    val eyes: Eyes = Eyes.Dots,
    val mouth: Mouth = Mouth.Smile,
    val blush: Float = 1f,
)

private enum class Eyes { Dots, Wide, Up, Down, Happy, Closed, Half, Hearts, Wink }
private enum class Mouth { Smile, Open, Flat, Frown, Wavy, Pressed, Round, Crooked, Yawn }

private fun poseFor(state: BuddyState): Pose = when (state) {
    BuddyState.Idle -> Pose()
    BuddyState.Listening -> Pose(tilt = -6f, lean = 0.06f, handToEar = true, eyes = Eyes.Wide, mouth = Mouth.Open)
    BuddyState.Thinking -> Pose(tilt = 7f, headDrop = 0.02f, handToChin = true, eyes = Eyes.Up, mouth = Mouth.Wavy)
    BuddyState.Writing -> Pose(tilt = 4f, headDrop = 0.05f, pencil = true, eyes = Eyes.Down, mouth = Mouth.Pressed)
    BuddyState.Done -> Pose(armsUp = 1f, eyes = Eyes.Happy, mouth = Mouth.Open, blush = 1.4f)
    BuddyState.Error -> Pose(headDrop = 0.05f, sag = 1f, eyes = Eyes.Down, mouth = Mouth.Wavy, blush = 0.5f)
    BuddyState.Offline -> Pose(sag = 0.7f, eyes = Eyes.Closed, mouth = Mouth.Flat, blush = 0f)
    BuddyState.Happy -> Pose(armsUp = 0.6f, armOut = 1f, eyes = Eyes.Happy, mouth = Mouth.Open, blush = 1.5f)
    BuddyState.Curious -> Pose(tilt = 14f, lean = 0.08f, handToChin = true, eyes = Eyes.Wide, mouth = Mouth.Round)
    BuddyState.Surprised -> Pose(lean = -0.08f, armOut = 1f, eyes = Eyes.Wide, mouth = Mouth.Round)
    BuddyState.Wink -> Pose(tilt = -3f, armOut = 0.5f, eyes = Eyes.Wink, mouth = Mouth.Crooked)
    BuddyState.Love -> Pose(tilt = -5f, handToChin = true, eyes = Eyes.Hearts, mouth = Mouth.Smile, blush = 1.5f)
    BuddyState.Sleepy -> Pose(tilt = 9f, sag = 0.6f, eyes = Eyes.Half, mouth = Mouth.Yawn, blush = 0.6f)
}

private fun DrawScope.drawBuddy(
    state: BuddyState,
    detail: BuddyDetail,
    breath: Float,
    sway: Float,
    spin: Float,
    kick: Float,
    blink: Float,
    depth: Float,
) {
    val pose = poseFor(state)
    val m = BuddyGeometry.metrics(size.minDimension, detail)
    val (headColour, bodyColour) = BuddyPalette.colours(state)

    // Continuous base motion: a breath in every state, so nothing is ever a
    // still frame while it is on screen.
    val breathe = 1f + (breath - 0.5f) * 0.03f * depth
    val float = (sway - 0.5f) * m.headD * 0.02f * depth
    val drift = when (state) {
        BuddyState.Sleepy -> (sway - 0.5f) * m.headD * 0.05f * depth
        BuddyState.Love -> (sway - 0.5f) * m.headD * 0.04f * depth
        else -> 0f
    }

    val figureTop = size.height * 0.06f
    val cx = size.width / 2f + pose.lean * size.width * 0.12f + drift
    val headCy = figureTop + m.headD / 2f + pose.headDrop * m.headD + float
    val bodyTop = headCy + m.headD * 0.42f
    val bodyCy = bodyTop + m.bodyH / 2f
    val groundY = figureTop + m.headD * 1.62f

    val ink = BuddyPalette.Line

    // Ground shadow: a scribble, so it reads as crayon rather than a shadow map.
    if (detail != BuddyDetail.Mini) {
        val shadowW = m.headD * 0.34f
        drawOval(
            color = ink.copy(alpha = 0.18f),
            topLeft = Offset(cx - shadowW / 2f, groundY - m.headD * 0.02f),
            size = Size(shadowW, m.headD * 0.045f),
        )
    }

    // Legs and arms: single charcoal strokes.
    val legLen = m.limbLen
    val feetY = groundY
    val legTopY = bodyCy + m.bodyH * 0.35f
    drawLine(ink, Offset(cx - m.bodyW * 0.18f, legTopY), Offset(cx - m.bodyW * 0.22f, feetY), m.stroke, StrokeCap.Round)
    drawLine(ink, Offset(cx + m.bodyW * 0.18f, legTopY), Offset(cx + m.bodyW * 0.22f, feetY), m.stroke, StrokeCap.Round)

    val shoulderY = bodyCy - m.bodyH * 0.25f
    val armLen = m.limbLen
    val armSwing = sin(sway * 2f * Math.PI.toFloat()) * 0.10f * depth
    val armLift = pose.armsUp * 0.9f + pose.armOut * 0.55f
    val leftHand = Offset(
        cx - m.bodyW * 0.5f - armLen * (0.25f + pose.armOut * 0.35f),
        shoulderY + armLen * (0.75f - armLift) + armSwing * armLen,
    )
    val rightHand = Offset(
        cx + m.bodyW * 0.5f + armLen * (0.25f + pose.armOut * 0.35f),
        shoulderY + armLen * (0.75f - armLift) - armSwing * armLen,
    )

    // Body: the smock, drawn before the arms so the strokes sit on top.
    val sag = pose.sag * m.bodyH * 0.10f
    val bodyPath = Path().apply {
        moveTo(cx - m.bodyW * 0.34f, bodyTop + sag)
        lineTo(cx + m.bodyW * 0.34f, bodyTop + sag)
        lineTo(cx + m.bodyW * 0.5f, bodyCy + m.bodyH * 0.5f + sag)
        lineTo(cx - m.bodyW * 0.5f, bodyCy + m.bodyH * 0.5f + sag)
        close()
    }
    drawPath(bodyPath, bodyColour.copy(alpha = 0.92f))
    drawPath(bodyPath, ink.copy(alpha = 0.55f), style = Stroke(width = m.stroke * 0.7f))

    // Head, tilted the way the pose asks.
    withTransform({
        rotate(degrees = pose.tilt, pivot = Offset(cx, headCy))
    }) {
        val headR = m.headD / 2f * breathe
        // Wash first, then the warmer centre, so it reads as watercolour.
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(BuddyPalette.Wash, headColour),
                center = Offset(cx - headR * 0.2f, headCy - headR * 0.25f),
                radius = headR * 1.35f,
            ),
            radius = headR,
            center = Offset(cx, headCy),
        )
        drawCircle(
            color = ink.copy(alpha = 0.35f),
            radius = headR,
            center = Offset(cx, headCy),
            style = Stroke(width = m.stroke * 0.8f),
        )
        drawFace(state, pose, detail, cx, headCy, m, ink, blink, spin, kick)
        drawProps(state, detail, cx, headCy, m, ink, spin, kick)
    }

    // Arms on top of the body, and the hands that carry the poses.
    drawLine(ink, Offset(cx - m.bodyW * 0.4f, shoulderY), leftHand, m.stroke, StrokeCap.Round)
    drawLine(ink, Offset(cx + m.bodyW * 0.4f, shoulderY), rightHand, m.stroke, StrokeCap.Round)

    if (pose.handToEar) {
        drawLine(ink, rightHand, Offset(cx + m.headD * 0.42f, headCy + m.headD * 0.06f), m.stroke, StrokeCap.Round)
    }
    if (pose.handToChin) {
        drawLine(ink, rightHand, Offset(cx + m.headD * 0.12f, headCy + m.headD * 0.34f), m.stroke, StrokeCap.Round)
    }
    if (pose.pencil) {
        // A pencil that scribbles left to right while tokens arrive.
        val tipX = cx + m.headD * (0.10f + 0.22f * abs(kick))
        val tipY = headCy + m.headD * 0.46f
        drawLine(ink, rightHand, Offset(tipX, tipY), m.stroke * 1.3f, StrokeCap.Round)
        drawLine(
            color = ink.copy(alpha = 0.5f),
            start = Offset(cx - m.headD * 0.18f, tipY + m.headD * 0.02f),
            end = Offset(tipX, tipY + m.headD * 0.02f),
            strokeWidth = m.stroke * 0.7f,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawFace(
    state: BuddyState,
    pose: Pose,
    detail: BuddyDetail,
    cx: Float,
    headCy: Float,
    m: BuddyGeometry.Metrics,
    ink: Color,
    blink: Float,
    spin: Float,
    kick: Float,
) {
    val eyeY = headCy + m.headD * 0.08f
    val eyeDx = m.eyeGap / 2f
    val eyeR = m.eyeD / 2f * (if (pose.eyes == Eyes.Wide) 1.25f else 1f)
    val squash = (1f - blink * 0.9f).coerceAtLeast(0.1f)

    fun dot(x: Float, y: Float, r: Float) {
        drawOval(
            color = ink,
            topLeft = Offset(x - r, y - r * squash),
            size = Size(r * 2f, r * 2f * squash),
        )
        if (detail == BuddyDetail.Full && blink < 0.5f) {
            drawCircle(
                color = BuddyPalette.Paper.copy(alpha = 0.9f),
                radius = r * 0.34f,
                center = Offset(x - r * 0.3f, y - r * 0.35f),
            )
        }
    }

    fun curveEye(x: Float, y: Float, up: Boolean) {
        val w = eyeR * 2.4f
        val h = eyeR * (if (up) 1.5f else 1.2f)
        val p = Path().apply {
            if (up) {
                moveTo(x - w / 2f, y + h / 2f)
                quadraticTo(x, y - h / 2f, x + w / 2f, y + h / 2f)
            } else {
                moveTo(x - w / 2f, y - h / 2f)
                quadraticTo(x, y + h / 2f, x + w / 2f, y - h / 2f)
            }
        }
        drawPath(p, ink, style = Stroke(width = m.stroke, cap = StrokeCap.Round))
    }

    when (pose.eyes) {
        Eyes.Dots, Eyes.Wide -> {
            dot(cx - eyeDx, eyeY, eyeR)
            dot(cx + eyeDx, eyeY, eyeR)
        }
        Eyes.Up -> {
            dot(cx - eyeDx, eyeY - m.headD * 0.02f, eyeR)
            dot(cx + eyeDx + m.headD * 0.03f, eyeY - m.headD * 0.02f, eyeR)
        }
        Eyes.Down -> {
            dot(cx - eyeDx, eyeY + m.headD * 0.03f, eyeR)
            dot(cx + eyeDx, eyeY + m.headD * 0.03f, eyeR)
        }
        Eyes.Happy -> {
            curveEye(cx - eyeDx, eyeY, up = true)
            curveEye(cx + eyeDx, eyeY, up = true)
        }
        Eyes.Closed -> {
            curveEye(cx - eyeDx, eyeY, up = false)
            curveEye(cx + eyeDx, eyeY, up = false)
        }
        Eyes.Half -> {
            curveEye(cx - eyeDx, eyeY, up = false)
            curveEye(cx + eyeDx, eyeY, up = false)
        }
        Eyes.Hearts -> {
            heart(cx - eyeDx, eyeY, eyeR * 1.5f, BuddyPalette.Blush)
            heart(cx + eyeDx, eyeY, eyeR * 1.5f, BuddyPalette.Blush)
        }
        Eyes.Wink -> {
            dot(cx - eyeDx, eyeY, eyeR)
            curveEye(cx + eyeDx, eyeY, up = true)
        }
    }

    // Blush, crayon soft, outside and below the eyes.
    if (pose.blush > 0f && detail != BuddyDetail.Mini) {
        val blushR = m.blushD / 2f * (0.9f + pose.blush * 0.3f)
        for (side in listOf(-1f, 1f)) {
            drawOval(
                color = BuddyPalette.Blush.copy(alpha = 0.30f * pose.blush),
                topLeft = Offset(cx + side * (eyeDx + m.headD * 0.10f) - blushR, eyeY + m.headD * 0.10f - blushR),
                size = Size(blushR * 2.4f, blushR * 1.7f),
            )
        }
    }

    // One tiny mouth, nothing else on the face.
    val mouthY = headCy + m.headD * 0.26f
    val mouthW = m.mouthW
    val mouthPath = Path()
    when (pose.mouth) {
        Mouth.Smile -> {
            mouthPath.moveTo(cx - mouthW / 2f, mouthY)
            mouthPath.quadraticTo(cx, mouthY + mouthW * 0.7f, cx + mouthW / 2f, mouthY)
            drawPath(mouthPath, ink, style = Stroke(width = m.stroke * 0.9f, cap = StrokeCap.Round))
        }
        Mouth.Open -> {
            drawOval(
                color = ink,
                topLeft = Offset(cx - mouthW * 0.45f, mouthY - mouthW * 0.1f),
                size = Size(mouthW * 0.9f, mouthW * 0.8f),
            )
        }
        Mouth.Round -> {
            drawCircle(
                color = ink,
                radius = mouthW * 0.34f,
                center = Offset(cx, mouthY + mouthW * 0.1f),
                style = Stroke(width = m.stroke * 0.8f),
            )
        }
        Mouth.Flat -> {
            drawLine(ink, Offset(cx - mouthW / 2f, mouthY), Offset(cx + mouthW / 2f, mouthY), m.stroke * 0.9f, StrokeCap.Round)
        }
        Mouth.Pressed -> {
            drawLine(ink, Offset(cx - mouthW * 0.35f, mouthY), Offset(cx + mouthW * 0.35f, mouthY), m.stroke * 0.9f, StrokeCap.Round)
        }
        Mouth.Frown, Mouth.Wavy -> {
            mouthPath.moveTo(cx - mouthW / 2f, mouthY + mouthW * 0.25f)
            mouthPath.quadraticTo(cx - mouthW * 0.2f, mouthY - mouthW * 0.2f, cx, mouthY + mouthW * 0.12f)
            mouthPath.quadraticTo(cx + mouthW * 0.2f, mouthY + mouthW * 0.45f, cx + mouthW / 2f, mouthY + mouthW * 0.15f)
            drawPath(mouthPath, ink, style = Stroke(width = m.stroke * 0.9f, cap = StrokeCap.Round))
        }
        Mouth.Crooked -> {
            mouthPath.moveTo(cx - mouthW / 2f, mouthY + mouthW * 0.1f)
            mouthPath.quadraticTo(cx + mouthW * 0.1f, mouthY + mouthW * 0.55f, cx + mouthW / 2f, mouthY - mouthW * 0.1f)
            drawPath(mouthPath, ink, style = Stroke(width = m.stroke * 0.9f, cap = StrokeCap.Round))
        }
        Mouth.Yawn -> {
            drawOval(
                color = ink.copy(alpha = 0.85f),
                topLeft = Offset(cx - mouthW * 0.35f, mouthY - mouthW * 0.05f),
                size = Size(mouthW * 0.7f, mouthW * 1.1f),
            )
        }
    }
}

private fun DrawScope.drawProps(
    state: BuddyState,
    detail: BuddyDetail,
    cx: Float,
    headCy: Float,
    m: BuddyGeometry.Metrics,
    ink: Color,
    spin: Float,
    kick: Float,
) {
    val headR = m.headD / 2f
    when (state) {
        BuddyState.Listening -> {
            // Two sound arcs pulsing beside the head.
            for (i in 0..1) {
                val p = ((spin + i * 0.5f) % 1f)
                drawArc(
                    color = ink.copy(alpha = 0.45f * (1f - p)),
                    startAngle = -55f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(cx + headR * (0.5f + p * 0.5f), headCy - headR * (0.6f + p * 0.4f)),
                    size = Size(headR * (1.2f + p * 0.8f), headR * (1.2f + p * 0.8f)),
                    style = Stroke(width = m.stroke * 0.8f, cap = StrokeCap.Round),
                )
            }
        }
        BuddyState.Thinking -> {
            // Three dots rising, one after another.
            for (i in 0..2) {
                val p = ((spin * 1.6f + i / 3f) % 1f)
                drawCircle(
                    color = ink.copy(alpha = 0.55f * (1f - p * 0.6f)),
                    radius = m.headD * 0.022f,
                    center = Offset(cx + headR * 0.85f, headCy - headR * (0.55f + p * 0.6f)),
                )
            }
        }
        BuddyState.Done, BuddyState.Happy -> {
            if (detail == BuddyDetail.Mini) return
            // Sparkles pop and fade; two near the shoulders.
            val p = (spin * 1.4f) % 1f
            val alpha = (1f - p).coerceIn(0f, 1f)
            for (side in listOf(-1f, 1f)) {
                sparkle(
                    x = cx + side * headR * 1.05f,
                    y = headCy + headR * 0.55f - p * headR * 0.3f,
                    r = m.headD * 0.075f * (0.6f + alpha * 0.6f),
                    colour = BuddyPalette.Blush.copy(alpha = alpha * 0.85f),
                    stroke = m.stroke * 0.8f,
                )
            }
        }
        BuddyState.Error -> {
            // A sweat drop, and a crack at the top of the head.
            val p = (spin * 1.3f) % 1f
            drawCircle(
                color = BuddyPalette.Blush.copy(alpha = 0.75f * (1f - p * 0.4f)),
                radius = m.headD * 0.032f,
                center = Offset(cx + headR * 0.72f, headCy - headR * 0.15f + p * headR * 0.5f),
            )
            val crack = Path().apply {
                moveTo(cx + headR * 0.1f, headCy - headR * 0.95f)
                lineTo(cx + headR * 0.2f, headCy - headR * 0.78f)
                lineTo(cx + headR * 0.08f, headCy - headR * 0.66f)
            }
            drawPath(crack, ink.copy(alpha = 0.7f), style = Stroke(width = m.stroke * 0.8f, cap = StrokeCap.Round))
        }
        BuddyState.Offline, BuddyState.Sleepy -> {
            // A z drifting up.
            if (detail == BuddyDetail.Mini) return
            val p = (spin * 0.8f) % 1f
            drawZ(
                x = cx + headR * 0.85f,
                y = headCy - headR * (0.75f + p * 0.7f),
                r = m.headD * 0.09f,
                colour = ink.copy(alpha = 0.55f * (1f - p * 0.7f)),
                stroke = m.stroke * 0.8f,
            )
        }
        BuddyState.Curious -> {
            if (detail == BuddyDetail.Mini) return
            // A question mark drawn over itself.
            val p = spin.coerceIn(0f, 1f)
            drawQuestion(
                x = cx + headR * 0.55f,
                y = headCy - headR * (0.85f + p * 0.1f),
                r = m.headD * 0.12f,
                colour = ink.copy(alpha = 0.6f),
                stroke = m.stroke * 0.9f,
            )
        }
        BuddyState.Surprised -> {
            if (detail == BuddyDetail.Mini) return
            val alpha = (0.35f + 0.5f * abs(sin(spin * 2f * Math.PI.toFloat())))
            for (i in 0..2) {
                val a = (-60f + i * 60f) * Math.PI.toFloat() / 180f
                val inner = headR * 1.02f
                val outer = headR * 1.35f
                drawLine(
                    color = ink.copy(alpha = alpha),
                    start = Offset(cx + cos(a) * inner, headCy - abs(sin(a)) * inner),
                    end = Offset(cx + cos(a) * outer, headCy - abs(sin(a)) * outer),
                    strokeWidth = m.stroke * 0.9f,
                    cap = StrokeCap.Round,
                )
            }
        }
        BuddyState.Love -> {
            if (detail == BuddyDetail.Mini) return
            val p = (spin * 0.9f) % 1f
            heart(
                cx + headR * 0.55f,
                headCy - headR * (0.5f + p * 0.8f),
                m.headD * 0.05f,
                BuddyPalette.Blush.copy(alpha = 0.8f * (1f - p * 0.6f)),
            )
            heart(
                cx - headR * 0.45f,
                headCy - headR * (0.3f + p * 0.7f),
                m.headD * 0.04f,
                BuddyPalette.Blush.copy(alpha = 0.6f * (1f - p * 0.6f)),
            )
        }
        else -> Unit
    }
}

private fun DrawScope.sparkle(x: Float, y: Float, r: Float, colour: Color, stroke: Float) {
    drawLine(colour, Offset(x - r, y), Offset(x + r, y), stroke, StrokeCap.Round)
    drawLine(colour, Offset(x, y - r), Offset(x, y + r), stroke, StrokeCap.Round)
}

private fun DrawScope.heart(x: Float, y: Float, r: Float, colour: Color) {
    val p = Path().apply {
        moveTo(x, y + r * 0.9f)
        cubicTo(x - r * 1.6f, y - r * 0.3f, x - r * 0.5f, y - r * 1.3f, x, y - r * 0.45f)
        cubicTo(x + r * 0.5f, y - r * 1.3f, x + r * 1.6f, y - r * 0.3f, x, y + r * 0.9f)
        close()
    }
    drawPath(p, colour)
}

private fun DrawScope.drawZ(x: Float, y: Float, r: Float, colour: Color, stroke: Float) {
    val p = Path().apply {
        moveTo(x - r, y - r)
        lineTo(x + r, y - r)
        lineTo(x - r, y + r)
        lineTo(x + r, y + r)
    }
    drawPath(p, colour, style = Stroke(width = stroke, cap = StrokeCap.Round))
}

private fun DrawScope.drawQuestion(x: Float, y: Float, r: Float, colour: Color, stroke: Float) {
    val hook = Path().apply {
        moveTo(x - r * 0.6f, y - r * 0.5f)
        quadraticTo(x, y - r * 1.5f, x + r * 0.6f, y - r * 0.4f)
        quadraticTo(x + r * 0.25f, y + r * 0.2f, x, y + r * 0.5f)
    }
    drawPath(hook, colour, style = Stroke(width = stroke, cap = StrokeCap.Round))
    drawCircle(colour, radius = stroke * 0.7f, center = Offset(x, y + r * 0.95f))
}
