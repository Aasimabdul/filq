package com.fliq.app

import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Optional image settings picked on the share page. 0 means "automatic".
 * [quality] is the JPEG/WebP quality (1..100, PNG and BMP are lossless);
 * [maxSide] shrinks the longest side to that many pixels (pictures are never enlarged).
 */
data class ConvertOptions(val quality: Int = 0, val maxSide: Int = 0) {
    val isDefault: Boolean get() = quality !in 1..100 && maxSide <= 0

    fun jpegQuality(default: Int = 92): Int = if (quality in 1..100) quality else default
    fun webpQuality(default: Int = 90): Int = if (quality in 1..100) quality else default

    /**
     * True when these options would change a result in a format that is [lossy] (JPG, WebP).
     * PNG and BMP are lossless, so only a size limit changes them.
     */
    fun changes(lossy: Boolean): Boolean = maxSide > 0 || (lossy && quality in 1..100)

    /** Suffix for a same-format result, so the original is never overwritten or confused with the copy. */
    fun suffix(lossy: Boolean): String = buildString {
        if (maxSide > 0) append('_').append(maxSide).append("px")
        if (lossy && quality in 1..100) append("_q").append(quality)
    }

    companion object {
        val QUALITY_PRESETS = listOf(0, 90, 75, 50)
        val SIZE_PRESETS = listOf(0, 2048, 1280, 800)
    }
}

/** Pure size arithmetic, kept free of Android classes so it can be unit-tested on the JVM. */
object ImageMath {
    /**
     * The size to decode/scale a [w] x [h] picture to, or null to keep it as it is.
     * The longest side is limited to [maxSide] (when > 0) and the area to [maxPixels]. Never enlarges.
     */
    fun targetSize(w: Int, h: Int, maxSide: Int, maxPixels: Double): Pair<Int, Int>? {
        if (w <= 0 || h <= 0) return null
        val longSide = max(w, h)
        var k = 1.0
        if (maxSide in 1 until longSide) k = maxSide.toDouble() / longSide
        val px = w.toDouble() * h * k * k
        if (px > maxPixels) k *= sqrt(maxPixels / px)
        if (k >= 1.0) return null
        return Pair(max(1, (w * k).roundToInt()), max(1, (h * k).roundToInt()))
    }
}
