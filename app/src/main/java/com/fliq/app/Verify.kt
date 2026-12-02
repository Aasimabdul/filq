package com.fliq.app

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.IOException
import kotlin.math.max
import kotlin.math.min

/**
 * Saves a result and then checks the saved file: it must be non-empty, carry the right format signature
 * (see [OutputCheck]) and be re-opened by Android's own parser (BitmapFactory, PdfRenderer or the zip reader).
 * A result that fails any check is deleted again and reported as an error instead of a fake success.
 */
object Verify {
    fun save(ctx: Context, dir: String?, name: String, mime: String, write: (java.io.OutputStream) -> Unit): Saved {
        val saved = Saver.save(ctx, dir, name, mime, write)
        try {
            check(ctx, saved)
        } catch (e: Exception) {
            try {
                ctx.contentResolver.delete(saved.uri, null, null)
            } catch (x: Exception) {
                // the broken file stays; the error below still tells the user the conversion failed
            }
            throw IOException("${name}: the saved file failed the check (${e.message ?: "unreadable"})")
        }
        return saved
    }

    private fun check(ctx: Context, s: Saved) {
        val r = ctx.contentResolver
        var head = ByteArray(0)
        var tail = ByteArray(0)
        var total = 0L
        (r.openInputStream(s.uri) ?: throw IOException("cannot re-open")).use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                if (head.size < 16) head += buf.copyOfRange(0, min(n, 16 - head.size))
                val comb = tail + buf.copyOfRange(max(0, n - 1024), n)
                tail = if (comb.size > 1024) comb.copyOfRange(comb.size - 1024, comb.size) else comb
                total += n
            }
        }
        val ext = extOf(s.name).lowercase()
        OutputCheck.check(ext, head, tail, total)?.let { throw IOException(it) }

        when (ext) {
            "jpg", "jpeg", "png", "webp", "bmp" -> {
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                (r.openInputStream(s.uri) ?: throw IOException("cannot re-open")).use { BitmapFactory.decodeStream(it, null, o) }
                if (o.outWidth <= 0 || o.outHeight <= 0) throw IOException("the picture can't be decoded")
            }
            "pdf" -> {
                val pfd: ParcelFileDescriptor = r.openFileDescriptor(s.uri, "r") ?: throw IOException("cannot re-open")
                try {
                    val renderer = PdfRenderer(pfd)
                    try {
                        if (renderer.pageCount <= 0) throw IOException("the PDF has no pages")
                    } finally {
                        renderer.close()
                    }
                } finally {
                    pfd.close()
                }
            }
            "docx" -> {
                val ok = (r.openInputStream(s.uri) ?: throw IOException("cannot re-open")).use {
                    OutputCheck.zipHasEntry(it, "word/document.xml")
                }
                if (!ok) throw IOException("the Word file has no document part")
            }
        }
    }
}
