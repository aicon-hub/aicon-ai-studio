package dev.aicon.studio.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * User-visible settings, kept in SharedPreferences. Theme and accent apply
 * app-wide through Compose state. The default accent is the AiCoN AI Studio
 * iris; the other swatches are alternates the user can pick.
 */
object AppSettings {

    enum class ThemeMode { SYSTEM, LIGHT, DARK }

    var themeMode by mutableStateOf(ThemeMode.SYSTEM)
        private set

    var accentArgb by mutableLongStateOf(BRAND_IRIS)
        private set

    /** Selected colour palette id; empty means the default AiCoN iris look. */
    var paletteId by mutableStateOf("")
        private set

    /** Per-slot colour overrides on top of a palette; 0 means use the palette. */
    var customAccent by mutableLongStateOf(0L)
        private set
    var customBackground by mutableLongStateOf(0L)
        private set
    var customSurface by mutableLongStateOf(0L)
        private set
    var customText by mutableLongStateOf(0L)
        private set

    /** Decode threads; 0 means auto (scales with the core count). */
    var perfThreads by mutableStateOf(0)
        private set

    /** Context size in tokens; one of 1024, 2048, 4096. */
    var perfContextSize by mutableStateOf(2048)
        private set

    /** Longest reply per turn, in tokens. */
    var perfMaxTokens by mutableStateOf(512)
        private set

    /** Quantize the KV cache to q8_0 (faster long chats, small quality cost). */
    var perfKvQ8 by mutableStateOf(false)
        private set

    /** Layout density scale: 0.88 compact, 1.0 comfortable, 1.12 spacious. */
    var densityScale by mutableFloatStateOf(1.0f)
        private set

    /** Text size scale: 0.9 small, 1.0 default, 1.15 large. */
    var textScale by mutableFloatStateOf(1.0f)
        private set

    private const val PREFS = "aicon_settings"
    private const val KEY_THEME = "theme_mode"
    private const val KEY_ACCENT = "accent_argb"
    private const val KEY_PALETTE = "palette_id"
    private const val KEY_C_ACCENT = "custom_accent"
    private const val KEY_C_BG = "custom_background"
    private const val KEY_C_SURFACE = "custom_surface"
    private const val KEY_C_TEXT = "custom_text"
    private const val KEY_PERF_THREADS = "perf_threads"
    private const val KEY_PERF_CTX = "perf_context_size"
    private const val KEY_PERF_KV_Q8 = "perf_kv_q8"
    private const val KEY_PERF_MAX_TOKENS = "perf_max_tokens"
    private const val KEY_DENSITY = "density_scale"
    private const val KEY_TEXT = "text_scale"
    val contextSizeChoices: List<Int> = listOf(1024, 2048, 4096)
    val maxTokenChoices: List<Int> = listOf(256, 512, 1024, 2048)
    val densityChoices: List<Pair<Float, String>> =
        listOf(0.88f to "Compact", 1.0f to "Comfortable", 1.12f to "Spacious")
    val textScaleChoices: List<Pair<Float, String>> =
        listOf(0.9f to "Small", 1.0f to "Default", 1.15f to "Large")
    private const val BRAND_IRIS = 0xFF7C5CFFL

    /** Brand iris first, then a few readable alternates. */
    val accentChoices: List<Long> = listOf(
        BRAND_IRIS, // AiCoN iris (brand)
        0xFFFF682F,   // AiCoN orange
        0xFF3B82F6,   // Blue
        0xFF14B8A6,   // Teal
        0xFFF43F5E,   // Rose
    )

    fun load(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        themeMode = runCatching {
            ThemeMode.valueOf(prefs.getString(KEY_THEME, null) ?: ThemeMode.SYSTEM.name)
        }.getOrDefault(ThemeMode.SYSTEM)
        accentArgb = prefs.getLong(KEY_ACCENT, BRAND_IRIS)
        paletteId = prefs.getString(KEY_PALETTE, "") ?: ""
        customAccent = prefs.getLong(KEY_C_ACCENT, 0L)
        customBackground = prefs.getLong(KEY_C_BG, 0L)
        customSurface = prefs.getLong(KEY_C_SURFACE, 0L)
        customText = prefs.getLong(KEY_C_TEXT, 0L)
        perfThreads = prefs.getInt(KEY_PERF_THREADS, 0)
        perfContextSize = prefs.getInt(KEY_PERF_CTX, 2048)
        perfMaxTokens = prefs.getInt(KEY_PERF_MAX_TOKENS, 512)
        perfKvQ8 = prefs.getBoolean(KEY_PERF_KV_Q8, false)
        densityScale = prefs.getFloat(KEY_DENSITY, 1.0f)
        textScale = prefs.getFloat(KEY_TEXT, 1.0f)
    }

    fun setThemeMode(context: Context, mode: ThemeMode) {
        themeMode = mode
        prefs(context).edit().putString(KEY_THEME, mode.name).apply()
    }

    fun setAccent(context: Context, argb: Long) {
        accentArgb = argb
        prefs(context).edit().putLong(KEY_ACCENT, argb).apply()
    }

    /** Pick a palette (empty id = default look). Clears per-slot tweaks. */
    fun setPalette(context: Context, id: String) {
        paletteId = id
        customAccent = 0L
        customBackground = 0L
        customSurface = 0L
        customText = 0L
        prefs(context).edit().putString(KEY_PALETTE, id)
            .putLong(KEY_C_ACCENT, 0L).putLong(KEY_C_BG, 0L).putLong(KEY_C_SURFACE, 0L).putLong(KEY_C_TEXT, 0L).apply()
    }

    fun setCustomAccent(context: Context, argb: Long) {
        customAccent = argb
        prefs(context).edit().putLong(KEY_C_ACCENT, argb).apply()
    }

    fun setCustomBackground(context: Context, argb: Long) {
        customBackground = argb
        prefs(context).edit().putLong(KEY_C_BG, argb).apply()
    }

    fun setCustomSurface(context: Context, argb: Long) {
        customSurface = argb
        prefs(context).edit().putLong(KEY_C_SURFACE, argb).apply()
    }

    fun setCustomText(context: Context, argb: Long) {
        customText = argb
        prefs(context).edit().putLong(KEY_C_TEXT, argb).apply()
    }

    /** Drop per-slot tweaks and go back to the palette as shipped. */
    fun resetPalette(context: Context) {
        customAccent = 0L
        customBackground = 0L
        customSurface = 0L
        customText = 0L
        prefs(context).edit()
            .putLong(KEY_C_ACCENT, 0L).putLong(KEY_C_BG, 0L).putLong(KEY_C_SURFACE, 0L).putLong(KEY_C_TEXT, 0L).apply()
    }

    fun setPerfThreads(context: Context, threads: Int) {
        perfThreads = threads
        prefs(context).edit().putInt(KEY_PERF_THREADS, threads).apply()
    }

    fun setPerfContextSize(context: Context, size: Int) {
        perfContextSize = size
        prefs(context).edit().putInt(KEY_PERF_CTX, size).apply()
    }

    fun setPerfMaxTokens(context: Context, tokens: Int) {
        perfMaxTokens = tokens
        prefs(context).edit().putInt(KEY_PERF_MAX_TOKENS, tokens).apply()
    }

    fun setPerfKvQ8(context: Context, enabled: Boolean) {
        perfKvQ8 = enabled
        prefs(context).edit().putBoolean(KEY_PERF_KV_Q8, enabled).apply()
    }

    fun setDensityScale(context: Context, scale: Float) {
        densityScale = scale
        prefs(context).edit().putFloat(KEY_DENSITY, scale).apply()
    }

    fun setTextScale(context: Context, scale: Float) {
        textScale = scale
        prefs(context).edit().putFloat(KEY_TEXT, scale).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
