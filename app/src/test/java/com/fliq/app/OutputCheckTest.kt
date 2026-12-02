package com.fliq.app

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OutputCheckTest {
    private fun b(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }
    private val none = ByteArray(0)

    @Test fun emptyFileFails() {
        assertEquals("the result is empty", OutputCheck.check("png", none, none, 0))
    }

    @Test fun jpegSignature() {
        assertNull(OutputCheck.check("jpg", b(0xFF, 0xD8, 0xFF, 0xE0), none, 100))
        assertNotNull(OutputCheck.check("jpeg", b(0x89, 0x50, 0x4E), none, 100))
    }

    @Test fun pngNeedsSignatureAndIend() {
        val head = b(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        val tail = b(0, 0, 0, 0) + "IEND".toByteArray() + b(0xAE, 0x42, 0x60, 0x82)
        assertNull(OutputCheck.check("png", head, tail, 500))
        assertEquals("the PNG is cut off", OutputCheck.check("png", head, b(1, 2, 3), 500))
        assertEquals("not a valid PNG", OutputCheck.check("png", b(1, 2, 3, 4, 5, 6, 7, 8), tail, 500))
    }

    @Test fun webpAndBmp() {
        val webp = "RIFF".toByteArray() + b(1, 2, 3, 4) + "WEBP".toByteArray()
        assertNull(OutputCheck.check("webp", webp, none, 50))
        assertNotNull(OutputCheck.check("webp", "RIFF".toByteArray(), none, 50))
        assertNull(OutputCheck.check("bmp", "BM".toByteArray() + b(0, 0), none, 50))
        assertNotNull(OutputCheck.check("bmp", "PN".toByteArray(), none, 50))
    }

    @Test fun pdfNeedsHeaderAndEofMarker() {
        val head = "%PDF-1.4\n".toByteArray()
        assertNull(OutputCheck.check("PDF", head, "startxref\n12\n%%EOF\n".toByteArray(), 300))
        assertEquals("the PDF is cut off", OutputCheck.check("pdf", head, "stream".toByteArray(), 300))
        assertEquals("not a valid PDF", OutputCheck.check("pdf", "<html>".toByteArray(), "%%EOF".toByteArray(), 300))
    }

    @Test fun docxIsAZip() {
        assertNull(OutputCheck.check("docx", b(0x50, 0x4B, 0x03, 0x04), none, 900))
        assertNotNull(OutputCheck.check("docx", b(0x25, 0x50, 0x44, 0x46), none, 900))
    }

    @Test fun unknownExtensionOnlyNeedsContent() {
        assertNull(OutputCheck.check("xyz", b(1), none, 1))
    }

    private fun zipWith(vararg names: String): ByteArray {
        val bo = ByteArrayOutputStream()
        ZipOutputStream(bo).use { z ->
            for (n in names) {
                z.putNextEntry(ZipEntry(n))
                z.write("<x/>".toByteArray())
                z.closeEntry()
            }
        }
        return bo.toByteArray()
    }

    @Test fun zipEntryLookup() {
        val z = zipWith("[Content_Types].xml", "word/document.xml")
        assertTrue(OutputCheck.zipHasEntry(ByteArrayInputStream(z), "word/document.xml"))
        assertFalse(OutputCheck.zipHasEntry(ByteArrayInputStream(z), "ppt/presentation.xml"))
        assertFalse(OutputCheck.zipHasEntry(ByteArrayInputStream(zipWith()), "word/document.xml"))
    }
}
