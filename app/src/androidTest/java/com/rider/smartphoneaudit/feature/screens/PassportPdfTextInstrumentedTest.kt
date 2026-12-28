package com.rider.smartphoneaudit.feature.screens

import android.graphics.Paint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PassportPdfTextInstrumentedTest {
    @Test
    fun wrapsLongWordsWithinThePdfPageWidth() {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f }
        val token = "RIDER-REPORT-REFERENCE-1234567890123456789012345678901234567890"

        val lines = wrapPassportPdfLine(token, paint, 120f)

        assertTrue(lines.all { paint.measureText(it) <= 120f })
        assertEquals(token, lines.joinToString(""))
    }

    @Test
    fun wrapsSentencesWithoutDroppingWords() {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f }
        val source = "Customer report contains complete inspection evidence and measured details."

        val lines = wrapPassportPdfLine(source, paint, 140f)

        assertTrue(lines.all { paint.measureText(it) <= 140f })
        assertEquals(source.split(Regex("\\s+")), lines.flatMap { it.split(Regex("\\s+")) })
    }
}
