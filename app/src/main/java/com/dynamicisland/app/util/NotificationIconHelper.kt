package com.dynamicisland.app.util

import android.graphics.Bitmap
import kotlin.math.abs

object NotificationIconHelper {

    private const val SAMPLE_GRID_SIZE = 16

    /**
     * Returns true when [first] and [second] represent the same app icon / graphic
     * (e.g., apps that attach their own launcher icon as notification largeIcon).
     * Distinct photos (like a contact DP vs the messaging app icon) return false.
     */
    fun areBitmapsVisuallySimilar(first: Bitmap?, second: Bitmap?): Boolean {
        if (first == null || second == null) return false
        if (first.isRecycled || second.isRecycled) return false
        if (first === second) return true
        try {
            if (first.sameAs(second)) return true
            val scaledA = Bitmap.createScaledBitmap(first, SAMPLE_GRID_SIZE, SAMPLE_GRID_SIZE, true)
            val scaledB = Bitmap.createScaledBitmap(second, SAMPLE_GRID_SIZE, SAMPLE_GRID_SIZE, true)
            val pixelsA = IntArray(SAMPLE_GRID_SIZE * SAMPLE_GRID_SIZE)
            val pixelsB = IntArray(SAMPLE_GRID_SIZE * SAMPLE_GRID_SIZE)
            scaledA.getPixels(pixelsA, 0, SAMPLE_GRID_SIZE, 0, 0, SAMPLE_GRID_SIZE, SAMPLE_GRID_SIZE)
            scaledB.getPixels(pixelsB, 0, SAMPLE_GRID_SIZE, 0, 0, SAMPLE_GRID_SIZE, SAMPLE_GRID_SIZE)
            if (scaledA !== first) scaledA.recycle()
            if (scaledB !== second) scaledB.recycle()
            return areScaledGridsSimilar(pixelsA, pixelsB, SAMPLE_GRID_SIZE)
        } catch (_: Exception) {
            return false
        }
    }

    /**
     * Pure pixel-grid comparator usable directly in JVM unit tests without Android Bitmap shadows.
     * Compares both full-grid pixels and the inner 50% core (to ignore launcher squircle/circle mask
     * padding differences between an app's launcher drawable and its notification largeIcon).
     */
    internal fun areScaledGridsSimilar(
        pixelsA: IntArray,
        pixelsB: IntArray,
        gridSize: Int = SAMPLE_GRID_SIZE
    ): Boolean {
        if (pixelsA.isEmpty() || pixelsA.size != pixelsB.size) return false

        val fullMatch = compareRegion(pixelsA, pixelsB, gridSize, margin = 0)
        val coreMatch = compareRegion(pixelsA, pixelsB, gridSize, margin = gridSize / 4)
        return fullMatch || coreMatch
    }

    private fun compareRegion(
        pixelsA: IntArray,
        pixelsB: IntArray,
        gridSize: Int,
        margin: Int
    ): Boolean {
        var compared = 0
        var totalDiff = 0L
        var closePixels = 0

        for (y in margin until (gridSize - margin)) {
            for (x in margin until (gridSize - margin)) {
                val idx = y * gridSize + x
                val pa = pixelsA[idx]
                val pb = pixelsB[idx]
                val aa = (pa ushr 24) and 0xFF
                val ab = (pb ushr 24) and 0xFF

                // If both are transparent padding, skip them instead of artificially inflating similarity
                if (aa < 40 && ab < 40) continue

                compared++
                // If one is transparent corner padding and the other is opaque background, count mismatch
                if (aa < 40 || ab < 40) {
                    totalDiff += 255L
                    continue
                }

                val dr = abs(((pa ushr 16) and 0xFF) - ((pb ushr 16) and 0xFF))
                val dg = abs(((pa ushr 8) and 0xFF) - ((pb ushr 8) and 0xFF))
                val db = abs((pa and 0xFF) - (pb and 0xFF))
                val meanChannelDiff = (dr + dg + db) / 3
                totalDiff += meanChannelDiff
                if (meanChannelDiff <= 28) {
                    closePixels++
                }
            }
        }

        if (compared < 12) return false
        val avgDiff = totalDiff.toFloat() / compared.toFloat()
        val matchRatio = closePixels.toFloat() / compared.toFloat()
        return avgDiff <= 32f && matchRatio >= 0.72f
    }

    /**
     * Returns true when [bitmap] is a transparent-background monochrome glyph (such as Google Maps'
     * 0xff000000-tinted maneuver arrow) that should be tinted white on a dark Dynamic Island surface.
     */
    fun isTransparentMonochromeMask(bitmap: Bitmap?): Boolean {
        if (bitmap == null || bitmap.isRecycled) return false
        return try {
            val scaled = Bitmap.createScaledBitmap(bitmap, SAMPLE_GRID_SIZE, SAMPLE_GRID_SIZE, true)
            val pixels = IntArray(SAMPLE_GRID_SIZE * SAMPLE_GRID_SIZE)
            scaled.getPixels(pixels, 0, SAMPLE_GRID_SIZE, 0, 0, SAMPLE_GRID_SIZE, SAMPLE_GRID_SIZE)
            if (scaled !== bitmap) scaled.recycle()
            isScaledGridTransparentMonochrome(pixels)
        } catch (_: Exception) {
            false
        }
    }

    internal fun isScaledGridTransparentMonochrome(pixels: IntArray): Boolean {
        if (pixels.isEmpty()) return false
        var transparentCount = 0
        var visibleCount = 0
        var monochromeCount = 0
        for (px in pixels) {
            val a = (px ushr 24) and 0xFF
            if (a < 40) {
                transparentCount++
                continue
            }
            visibleCount++
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            val spread = maxOf(r, g, b) - minOf(r, g, b)
            if (spread <= 36) {
                monochromeCount++
            }
        }
        if (visibleCount == 0) return false
        val hasTransparentBg = transparentCount * 100 / pixels.size >= 15
        val mostlyMonochrome = monochromeCount * 100 / visibleCount >= 85
        return hasTransparentBg && mostlyMonochrome
    }
}
