package com.rider.smartphoneaudit.feature.screens

import android.graphics.Paint
import android.graphics.Bitmap
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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

    @Test
    fun generatedPassportPdfContainsDecodableQrCode() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val payload = "RIDER-PASSPORT|reference=RIDER-QR-TEST|checks=4"
        val qr = makePassportQr(payload)
        assertNotNull(qr)
        val bitmap = requireNotNull(qr)
        val file = File(context.cacheDir, "passport-qr-${System.nanoTime()}.pdf")
        val document = PdfDocument()
        try {
            renderPassportPdf(
                context = context,
                pdf = document,
                file = file,
                session = com.rider.smartphoneaudit.core.data.InspectionSessionEntity(
                    id = 1L,
                    deviceId = 1L,
                    title = "QR verification",
                    isCompleted = true
                ),
                device = null,
                records = emptyList(),
                reference = "RIDER-QR-TEST",
                qrPayload = payload,
                appVersion = "1.0.0",
                includeIds = false,
                includeNotes = false,
                includeMeasurements = true,
                qr = bitmap
            )
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    assertEquals(1, renderer.pageCount)
                    renderer.openPage(0).use { page ->
                        val rendered = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                        try {
                            page.render(rendered, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val pixels = IntArray(rendered.width * rendered.height)
                            rendered.getPixels(pixels, 0, rendered.width, 0, 0, rendered.width, rendered.height)
                            val source = RGBLuminanceSource(rendered.width, rendered.height, pixels)
                            val decoded = MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source)))
                            assertEquals(payload, decoded.text)
                        } finally {
                            rendered.recycle()
                        }
                    }
                }
            }
        } finally {
            document.close()
            bitmap.recycle()
            file.delete()
        }
    }

}
