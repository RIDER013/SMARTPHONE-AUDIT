package com.rider.smartphoneaudit.feature.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantPdfTextTest {
    @Test
    fun wrapsLongSentencesWithoutDroppingWords() {
        val source = "Hardware diagnostics must preserve every measured detail and limitation in the generated report."
        val lines = wrapAssistantPdfText(source, maxCharacters = 24)

        assertTrue(lines.all { it.length <= 24 })
        assertEquals(source.split(Regex("\\s+")), lines.flatMap { it.split(Regex("\\s+")) })
    }

    @Test
    fun splitsLongUnbrokenTokensWithoutInsertingCharacters() {
        val token = "https://example.invalid/report-reference-1234567890"
        val lines = wrapAssistantPdfText(token, maxCharacters = 12)

        assertTrue(lines.all { it.length <= 12 })
        assertEquals(token, lines.joinToString(""))
    }

    @Test
    fun keepsParagraphBreaksAndBlankLines() {
        assertEquals(
            listOf("First paragraph", "", "Second paragraph"),
            wrapAssistantPdfText("First paragraph\n\nSecond paragraph", maxCharacters = 40)
        )
    }
    @Test
    fun completedAssistantCheckIsSkippedUnlessRetryWasRequested() {
        assertTrue(shouldSkipAssistantStep("PASS", retryRequested = false))
        assertTrue(shouldSkipAssistantStep("SKIPPED", retryRequested = false))
        assertTrue(shouldSkipAssistantStep("INCONCLUSIVE", retryRequested = false))
        assertTrue(!shouldSkipAssistantStep("FAIL", retryRequested = false))
        assertTrue(!shouldSkipAssistantStep("PASS", retryRequested = true))
        assertTrue(!shouldSkipAssistantStep(null, retryRequested = false))
    }

}
