package com.fliq.app

import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * Checks that a file Fliq just wrote is not empty and carries the right format signature.
 * Pure JVM (no Android classes) so it can be unit-tested; the on-device re-open check is in Verify.
 */
object OutputCheck {
    /** [head] = first bytes (up to 16), [tail] = last bytes (up to 1024). Returns an error text, or null when fine. */
    fun check(ext: String, head: ByteArray, tail: ByteArray, size: Long): String? {
        if (size <= 0L) return "the result is empty"
        return when (ext.lowercase()) {
            "jpg", "jpeg" -> if (startsWith(head, 0xFF, 0xD8, 0xFF)) null else "not a valid JPEG"
            "png" ->
                if (!startsWith(head, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)) "not a valid PNG"
                else if (!endsWithIend(tail)) "the PNG is cut off" else null
            "webp" ->
                if (head.size >= 12 && ascii(head, 0, "RIFF") && ascii(head, 8, "WEBP")) null else "not a valid WebP"
            "bmp" -> if (startsWith(head, 'B'.code, 'M'.code)) null else "not a valid BMP"
            "pdf" ->
                if (!ascii(head, 0, "%PDF-")) "not a valid PDF"
                else if (!String(tail, Charsets.ISO_8859_1).contains("%%EOF")) "the PDF is cut off" else null
            "docx" -> if (startsWith(head, 0x50, 0x4B, 0x03, 0x04)) null else "not a valid Word file"
            else -> null
        }
    }

    /** True when the zip stream contains an entry called [name] (used to re-open the .docx Fliq wrote). */
    fun zipHasEntry(input: InputStream, name: String): Boolean {
        ZipInputStream(input).use { z ->
            while (true) {
                val e = z.nextEntry ?: return false
                if (e.name == name) return true
            }
        }
    }

    private fun startsWith(b: ByteArray, vararg sig: Int): Boolean {
        if (b.size < sig.size) return false
        for (i in sig.indices) if ((b[i].toInt() and 0xFF) != sig[i]) return false
        return true
    }

    private fun ascii(b: ByteArray, off: Int, s: String): Boolean {
        if (b.size < off + s.length) return false
        for (i in s.indices) if (b[off + i].toInt() != s[i].code) return false
        return true
    }

    /** A PNG ends with the 12-byte IEND chunk: length 0, "IEND", CRC. */
    private fun endsWithIend(tail: ByteArray): Boolean =
        tail.size >= 12 && ascii(tail, tail.size - 8, "IEND")
}
