package dev.aicon.studio.ui.chat

/**
 * Rough token counts for a prompt, without loading the model's tokenizer.
 *
 * English averages about four characters per token. Malayalam and the other
 * scripts these vocabularies carry no merges for cost about 1.3 tokens per
 * character, measured on the Qwen3 tokenizer, so treating every character as
 * a quarter of a token under-reports them and the "message is trimmed"
 * warning stays silent exactly when a long Malayalam message gets cut.
 */
object PromptEstimate {

    /** Estimated tokens for [text]. */
    fun tokens(text: String): Int {
        var ascii = 0
        var other = 0
        for (ch in text) {
            if (ch.code < 128) ascii++ else other++
        }
        return (ascii + 3) / 4 + (other * 13 + 9) / 10
    }
}
