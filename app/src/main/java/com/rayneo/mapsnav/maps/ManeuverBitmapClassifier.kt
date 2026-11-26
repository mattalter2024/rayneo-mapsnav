package com.rayneo.mapsnav.maps

import android.graphics.Bitmap
import android.graphics.Color
import com.rayneo.mapsnav.data.ManeuverType
import kotlin.math.abs

/**
 * Lightweight heuristic classifier for Google Maps maneuver bitmaps.
 *
 * Google Maps frequently renders only the street name and distance in text while conveying
 * the turn direction exclusively via the notification's maneuver icon bitmap. This inspects
 * foreground pixel distribution in the upper half vs lower half of the maneuver glyph to
 * infer LEFT, RIGHT, STRAIGHT, or U-TURN as a fallback when text has no direction keyword.
 */
object ManeuverBitmapClassifier {

    fun classify(bitmap: Bitmap?): ManeuverType {
        if (bitmap == null || bitmap.width < 8 || bitmap.height < 8) {
            return ManeuverType.UNKNOWN
        }

        val scaled = if (bitmap.width > 48 || bitmap.height > 48) {
            Bitmap.createScaledBitmap(bitmap, 48, 48, true)
        } else {
            bitmap
        }

        val w = scaled.width
        val h = scaled.height
        val pixels = IntArray(w * h)
        scaled.getPixels(pixels, 0, w, 0, 0, w, h)

        // Determine whether foreground is bright pixels over transparent/dark background
        // or dark pixels over bright solid background.
        val cornerAlpha = Color.alpha(pixels[0])
        val cornerLum = luminance(pixels[0])
        val invertToDarkFg = cornerAlpha > 200 && cornerLum > 180

        var minX = w
        var maxX = -1
        var minY = h
        var maxY = -1
        var totalCount = 0

        val isFg = BooleanArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val p = pixels[y * w + x]
                val alpha = Color.alpha(p)
                val lum = luminance(p)
                val fg = if (invertToDarkFg) {
                    alpha > 100 && lum < 140
                } else {
                    alpha > 110 && lum > 130
                }
                if (fg) {
                    isFg[y * w + x] = true
                    totalCount++
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        if (scaled !== bitmap) {
            scaled.recycle()
        }

        val boxW = maxX - minX + 1
        val boxH = maxY - minY + 1
        if (totalCount < 16 || boxW < 4 || boxH < 4) {
            return ManeuverType.UNKNOWN
        }

        val midY = minY + boxH * 0.50f
        var upperSumX = 0.0
        var upperCount = 0
        var lowerSumX = 0.0
        var lowerCount = 0

        var lowerLeftCount = 0
        var lowerRightCount = 0
        val boxCenterX = minX + boxW / 2.0

        for (y in minY..maxY) {
            for (x in minX..maxX) {
                if (!isFg[y * w + x]) continue
                val normX = (x - minX).toDouble() / boxW.toDouble()
                if (y <= midY) {
                    upperSumX += normX
                    upperCount++
                } else {
                    lowerSumX += normX
                    lowerCount++
                    if (x < boxCenterX - boxW * 0.12) lowerLeftCount++
                    if (x > boxCenterX + boxW * 0.12) lowerRightCount++
                }
            }
        }

        if (upperCount == 0 || lowerCount == 0) return ManeuverType.UNKNOWN

        val upperMeanX = upperSumX / upperCount
        val lowerMeanX = lowerSumX / lowerCount
        val horizontalShift = upperMeanX - lowerMeanX

        // Two distinct vertical legs in lower half typically indicates a U-turn icon
        val lowerLeftRatio = lowerLeftCount.toDouble() / lowerCount.toDouble()
        val lowerRightRatio = lowerRightCount.toDouble() / lowerCount.toDouble()
        if (lowerLeftRatio > 0.28 && lowerRightRatio > 0.28 && abs(horizontalShift) < 0.14) {
            return ManeuverType.U_TURN_LEFT
        }

        // Significant shift of upper arrow head relative to lower stem
        return when {
            horizontalShift <= -0.11 -> ManeuverType.TURN_LEFT
            horizontalShift >= 0.11 -> ManeuverType.TURN_RIGHT
            abs(horizontalShift) < 0.07 && boxH >= boxW * 1.15 -> ManeuverType.STRAIGHT
            else -> ManeuverType.UNKNOWN
        }
    }

    private fun luminance(pixel: Int): Int {
        val r = Color.red(pixel)
        val g = Color.green(pixel)
        val b = Color.blue(pixel)
        return (0.299 * r + 0.587 * g + 0.114 * b).toInt()
    }
}
