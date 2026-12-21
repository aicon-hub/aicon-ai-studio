package dev.aicon.studio.engine.llamacpp

import android.app.ActivityManager
import android.content.Context
import dev.aicon.studio.engine.ChatTurn
import dev.aicon.studio.engine.DeviceBenchmark
import dev.aicon.studio.engine.EngineException
import dev.aicon.studio.engine.EngineStats
import dev.aicon.studio.engine.InferenceEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import java.util.Locale

/**
 * On-device GGUF inference through llama.cpp (v1.1.0, built from source in
 * CI). Runs fully offline; the only files it touches are the model and the
 * mmproj vision adapter the user picked. Images are handled through
 * llama.cpp's mtmd library.
 */
class LlamaCppEngine(private val appContext: Context) : InferenceEngine {

    override val name: String = "llama.cpp v1.1.0"

    @Volatile
    private var loaded = false

    /** Jinja template applied at load time for models without an embedded one. */
    @Volatile
    private var pendingTemplate: String? = null

    /** Vision adapter applied at load time for multimodal models. */
    @Volatile
    private var pendingMmproj: String? = null

    /** Speed settings applied at load time; threads <= 0 means auto. */
    @Volatile
    private var pendingThreads = 0

    @Volatile
    private var pendingContextSize = 0

    @Volatile
    private var pendingKvQ8 = false

    /** Longest reply per turn, in tokens. 0 or less falls back to the default. */
    @Volatile
    private var pendingMaxTokens = DEFAULT_MAX_PREDICT_TOKENS

    private external fun nativeInit(nativeLibDir: String)
    private external fun nativeLoadModel(modelPath: String): Int
    private external fun nativeLoadMmproj(mmprojPath: String): Int
    private external fun nativeHasVision(): Boolean
    private external fun nativeSetChatTemplate(template: String)
    private external fun nativeSetPerformance(threads: Int, contextSize: Int, kvQ8: Boolean)
    private external fun nativePrepare(): Int
    private external fun nativeProcessSystemPrompt(prompt: String): Int
    private external fun nativeProcessUserPrompt(prompt: String, nPredict: Int): Int
    private external fun nativeProcessUserPromptWithImage(
        prompt: String,
        imagePath: String,
        nPredict: Int,
    ): Int
    private external fun nativeProcessUserPromptWithVideo(
        prompt: String,
        videoPath: String,
        nPredict: Int,
    ): Int
    private external fun nativeGenerateTokens(maxPieces: Int): Array<String>
    private external fun nativeGetPerfStats(): DoubleArray
    private external fun nativeRunBenchmark(): DoubleArray
    private external fun nativeUnload()
    private external fun nativeResetConversation(systemPrompt: String): Int
    private external fun nativeShutdown()

    override fun setChatTemplate(template: String?) {
        pendingTemplate = template
    }

    override fun setMmproj(mmprojPath: String?) {
        pendingMmproj = mmprojPath
    }

    override fun setPerformance(threads: Int, contextSize: Int, kvCacheQ8: Boolean) {
        pendingThreads = threads
        pendingContextSize = contextSize
        pendingKvQ8 = kvCacheQ8
    }

    /**
     * Longest reply the engine will write in one turn. A thinking model spends
     * part of this budget before it starts answering, so a short cap turns it
     * into silence; the setting is the user's to raise.
     */
    fun setMaxTokens(tokens: Int) {
        pendingMaxTokens = if (tokens > 0) tokens else DEFAULT_MAX_PREDICT_TOKENS
    }

    override fun hasVision(): Boolean = loaded && nativeHasVision()

    /**
     * Start a fresh conversation on the loaded model. The running
     * conversation lives in the engine's own context, so a new chat has to
     * clear it; otherwise the model keeps answering from the previous one.
     */
    fun resetConversation() {
        if (!loaded) return
        nativeResetConversation(DEFAULT_SYSTEM_PROMPT)
    }

    override suspend fun load(modelPath: String) {
        val f = File(modelPath)
        if (!f.exists() || !f.isFile) {
            throw EngineException("Model file not found: $modelPath")
        }
        if (f.length() == 0L) {
            throw EngineException("Model file is empty: $modelPath")
        }
        guardAvailableMemory(f.length())
        // One model at a time: the previous model, its context and the
        // sampler hold most of the app's memory, so loading a second model on
        // top of them is what runs a phone out of RAM.
        val hadModel = loaded
        if (hadModel) {
            nativeUnload()
            loaded = false
        }
        if (!hadModel) {
            nativeInit(appContext.applicationInfo.nativeLibraryDir)
        }
        if (nativeLoadModel(modelPath) != 0) {
            throw EngineException("llama.cpp could not load this file. Is it a GGUF model?")
        }
        pendingTemplate?.let { nativeSetChatTemplate(it) }
        nativeSetPerformance(pendingThreads, pendingContextSize, pendingKvQ8)
        if (nativePrepare() != 0) {
            throw EngineException("The model loaded but the context could not start. It may be too big for this phone.")
        }
        pendingMmproj?.let { mmproj ->
            when (nativeLoadMmproj(mmproj)) {
                0 -> Unit
                2 -> throw EngineException("The vision adapter file could not be loaded.")
                else -> throw EngineException("This model does not work with its vision adapter.")
            }
        }
        if (nativeProcessSystemPrompt(DEFAULT_SYSTEM_PROMPT) != 0) {
            throw EngineException("Could not seed the chat template.")
        }
        loaded = true
    }

    /**
     * Refuse to start a model that clearly cannot fit in free memory: paging
     * a mmap'd model in and out is far slower than any tuning can fix.
     */
    private fun guardAvailableMemory(modelBytes: Long) {
        val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        // llama.cpp maps the model file instead of reading all of it into
        // memory, so free RAM below the file size is not a reason to refuse:
        // pages come in as they are used and can be dropped again. Only a
        // model that cannot fit the phone's whole memory is hopeless.
        val budget = (info.totalMem * 3) / 4
        if (modelBytes > budget) {
            throw EngineException(
                "This model needs " + gb(modelBytes) + " GB and this phone has " + gb(info.totalMem) +
                    " GB in total. Pick a smaller model.",
            )
        }
    }

    private fun gb(bytes: Long): String =
        String.format(Locale.US, "%.1f", bytes / 1_000_000_000.0)

    override fun isLoaded(): Boolean = loaded

    override fun stats(): EngineStats {
        if (!loaded) return EngineStats()
        val s = nativeGetPerfStats()
        return EngineStats(
            prefillTokPerSec = s[0],
            decodeTokPerSec = s[1],
            generatedTokens = s[2].toInt(),
        )
    }

    override fun runBenchmark(): DeviceBenchmark {
        val b = nativeRunBenchmark()
        return DeviceBenchmark(
            memoryCopyGBs = b[0],
            fpGFLOPS = b[1],
            cores = b[2].toInt(),
        )
    }

    override fun generate(prompt: String, history: List<ChatTurn>): Flow<String> =
        generate(prompt, history, null)

    override fun generate(prompt: String, history: List<ChatTurn>, imagePath: String?): Flow<String> = flow {
        if (!loaded) throw EngineException("No model loaded")
        if (imagePath == null) {
            if (nativeProcessUserPrompt(prompt, pendingMaxTokens) != 0) {
                throw EngineException("Prompt processing failed.")
            }
        } else if (imagePath.endsWith(VIDEO_EXTENSION)) {
            when (val code = nativeProcessUserPromptWithVideo(prompt, imagePath, pendingMaxTokens)) {
                0 -> Unit
                1 -> throw EngineException("This model cannot see video. Load a vision model from the Models screen.")
                2 -> throw EngineException("The video frames could not be read. Pick the clip again.")
                3 -> throw EngineException("This model could not take the video as input. Try a photo instead.")
                4 -> throw EngineException("The video does not fit the remaining chat context. Start a new chat or pick a shorter clip.")
                else -> throw EngineException("The video could not be processed (code $code).")
            }
        } else {
            when (nativeProcessUserPromptWithImage(prompt, imagePath, pendingMaxTokens)) {
                0 -> Unit
                1 -> throw EngineException("This model cannot see images. Load a vision model from the Models screen.")
                2 -> throw EngineException("The image could not be read.")
                4 -> throw EngineException("The image does not fit the remaining chat context. Start a new chat.")
                else -> throw EngineException("The image could not be processed.")
            }
        }
        while (true) {
            val pieces = nativeGenerateTokens(GENERATE_BATCH_PIECES)
            if (pieces.isEmpty()) break
            for (piece in pieces) {
                if (piece.isNotEmpty()) emit(piece)
            }
        }
    }.flowOn(Dispatchers.Default)

    override suspend fun unload() {
        if (loaded) {
            nativeUnload()
            loaded = false
        }
        pendingMmproj = null
    }

    companion object {
        private const val VIDEO_EXTENSION = ".aivf"
        private const val DEFAULT_MAX_PREDICT_TOKENS = 512
        private const val GENERATE_BATCH_PIECES = 8
        private const val DEFAULT_SYSTEM_PROMPT =
            "You are a helpful assistant running fully on the user's phone. Answer plainly."

        init {
            System.loadLibrary("aicon-llama")
        }
    }
}
