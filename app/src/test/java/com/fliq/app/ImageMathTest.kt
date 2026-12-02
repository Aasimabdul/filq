package com.fliq.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageMathTest {
    @Test fun smallPictureIsKept() {
        assertNull(ImageMath.targetSize(800, 600, 0, 16_000_000.0))
    }

    @Test fun neverEnlarges() {
        assertNull(ImageMath.targetSize(800, 600, 2048, 16_000_000.0))
    }

    @Test fun longestSideIsLimitedKeepingAspect() {
        assertEquals(Pair(1000, 500), ImageMath.targetSize(4000, 2000, 1000, 16_000_000.0))
        assertEquals(Pair(500, 1000), ImageMath.targetSize(2000, 4000, 1000, 16_000_000.0))
    }

    @Test fun pixelBudgetShrinksHugePictures() {
        val r = ImageMath.targetSize(10_000, 10_000, 0, 1_000_000.0)!!
        assertTrue(r.first.toLong() * r.second <= 1_000_000L + 4000)
        assertEquals(r.first, r.second)
    }

    @Test fun neverReturnsZero() {
        val r = ImageMath.targetSize(10_000, 1, 100, 16_000_000.0)!!
        assertTrue(r.first >= 1 && r.second >= 1)
    }

    @Test fun invalidSizeIsIgnored() {
        assertNull(ImageMath.targetSize(0, 100, 50, 1000.0))
    }

    @Test fun optionsDefaultsAndChanges() {
        val d = ConvertOptions()
        assertTrue(d.isDefault)
        assertFalse(d.changes(true))
        assertEquals(92, d.jpegQuality())
        assertEquals(90, d.jpegQuality(90))
        assertTrue(ConvertOptions(quality = 70).changes(true))
        assertFalse("quality alone never changes a lossless PNG", ConvertOptions(quality = 70).changes(false))
        assertTrue(ConvertOptions(maxSide = 800).changes(false))
        assertEquals(70, ConvertOptions(quality = 70).webpQuality())
    }

    @Test fun suffixNamesTheCopy() {
        assertEquals("_800px_q75", ConvertOptions(75, 800).suffix(true))
        assertEquals("_800px", ConvertOptions(75, 800).suffix(false))
        assertEquals("_q50", ConvertOptions(50, 0).suffix(true))
    }
}
