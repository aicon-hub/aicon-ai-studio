package dev.aicon.studio.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptEstimateTest {

    @Test
    fun englishCountsAboutFourCharactersPerToken() {
        assertEquals(2, PromptEstimate.tokens("abcdefgh"))
    }

    @Test
    fun malayalamCountsHigherThanAsciiOfTheSameLength() {
        val malayalam = "കേരളത്തിലെ കാലാവസ്ഥ"
        val ascii = "a".repeat(malayalam.length)
        assertTrue(PromptEstimate.tokens(malayalam) > PromptEstimate.tokens(ascii) * 3)
    }

    @Test
    fun emptyTextIsZero() {
        assertEquals(0, PromptEstimate.tokens(""))
    }
}
