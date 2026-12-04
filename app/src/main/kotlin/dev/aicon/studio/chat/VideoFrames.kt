package dev.aicon.studio.chat

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A video problem the user can read, such as an unreadable file. */
class VideoException(message: String) : Exception(message)

/** A short clip reduced to a few small frames the engine can read. */
data class VideoClip(
    val file: File,
    val frames: Int,
    val seconds: Float,
    val width: Int,
    val height: Int,
    /** Full length of the picked video when only its start was kept. */
    val trimmedFromSeconds: Float?,
) {
    fun note(): String {
        val s = String.format(java.util.Locale.US, "%.0f", seconds)
        val base = "Video: $frames frames, about $s s"
        return if (trimmedFromSeconds != null) {
            base + " (first part of a " + String.format(java.util.Locale.US, "%.0f", trimmedFromSeconds) + " s clip)"
        } else {
            base
        }
    }
}

/**
 * Turns a picked video into a frame bundle on app storage. The pick is the
 * consent step; the video itself is read in place and never copied. The
 * bundle is a small raw file: "AIVF", width, height, frame count, fps (all
 * little endian), then RGB24 frames. The native engine reads it back through
 * llama.cpp's video input, which pairs frames and adds timestamps.
 */
object VideoFrames {

    const val EXTENSION = ".aivf"
    const val FPS = 2f
    private const val MAX_SECONDS = 20
    private const val LONG_SIDE = 384
    private const val PROMPT_RESERVE_TOKENS = 700

    fun isVideoBundle(path: String?): Boolean = path != null && path.endsWith(EXTENSION)

    fun extract(
        context: Context,
        uri: Uri,
        dir: File,
        contextTokens: Int,
        onProgress: (done: Int, total: Int) -> Unit,
    ): VideoClip {
        val mmr = MediaMetadataRetriever()
        var dest: File? = null
        try {
            try {
                mmr.setDataSource(context, uri)
            } catch (e: Exception) {
                throw VideoException("This video could not be opened.")
            }
            val durationMs = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: throw VideoException("The length of this video could not be read.")
            if (durationMs <= 0L) throw VideoException("This video looks empty.")
            val durationSec = durationMs / 1000f

            val first = mmr.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST)
                ?: throw VideoException("No picture could be read from this video.")
            val scale = min(1f, LONG_SIDE.toFloat() / max(first.width, first.height))
            val w = roundTo32(first.width * scale)
            val h = roundTo32(first.height * scale)

            // One visual token covers a 32 x 32 block, and frames are paired.
            val tokensPerPair = (w / 32) * (h / 32)
            val budget = max(0, contextTokens - PROMPT_RESERVE_TOKENS)
            val capFrames = min((budget / tokensPerPair) * 2, MAX_SECONDS * FPS.toInt())
            if (capFrames < 4) {
                throw VideoException(
                    "The chat context is too small for video. Raise Context size in Settings, under Speed.",
                )
            }
            val wanted = max(4, (durationSec * FPS).toInt())
            var n = min(wanted, capFrames)
            n -= n % 2
            val trimmed = if (wanted > n) durationSec else null

            val file = File(dir, "clip-" + System.currentTimeMillis() + EXTENSION)
            dest = file
            BufferedOutputStream(FileOutputStream(file)).use { out ->
                val header = ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN)
                header.put('A'.code.toByte()).put('I'.code.toByte())
                    .put('V'.code.toByte()).put('F'.code.toByte())
                header.putInt(w).putInt(h).putInt(n).putFloat(FPS)
                out.write(header.array())
                val pixels = IntArray(w * h)
                val rgb = ByteArray(w * h * 3)
                var last: Bitmap? = first
                for (i in 0 until n) {
                    onProgress(i, n)
                    val tUs = (i / FPS * 1_000_000f).toLong()
                    val frame = if (i == 0) first else mmr.getFrameAtTime(tUs, MediaMetadataRetriever.OPTION_CLOSEST)
                    val src = frame ?: last ?: throw VideoException("A picture could not be read from this video.")
                    val scaled = if (src.width == w && src.height == h) src else Bitmap.createScaledBitmap(src, w, h, true)
                    scaled.getPixels(pixels, 0, w, 0, 0, w, h)
                    var o = 0
                    for (p in pixels) {
                        rgb[o++] = ((p shr 16) and 0xFF).toByte()
                        rgb[o++] = ((p shr 8) and 0xFF).toByte()
                        rgb[o++] = (p and 0xFF).toByte()
                    }
                    out.write(rgb)
                    if (scaled !== src) scaled.recycle()
                    if (frame != null) last = frame
                }
                onProgress(n, n)
            }
            return VideoClip(file, n, n / FPS, w, h, trimmed)
        } catch (e: Throwable) {
            dest?.delete()
            throw e
        } finally {
            mmr.release()
        }
    }

    private fun roundTo32(v: Float): Int = max(64, (v / 32f).roundToInt() * 32)
}
