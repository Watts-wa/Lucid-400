package com.example.lucid400.camera

import android.graphics.Bitmap
import android.media.Image
import kotlin.math.max

data class PreviewResult(
    val bitmap: Bitmap,
    /** Average full-range Y sample (0..255) used by the fixed-ISO auto-exposure controller. */
    val meanLuma: Float,
)

/**
 * Fast YUV_420_888 -> upright ARGB_8888 conversion for the live viewfinder.
 *
 * Supports the higher-resolution 4:3 viewfinder (typically 1280×960) with integer BT.601 maths, one
 * destination IntArray and a single Bitmap.setPixels call per frame. It also returns an average luma
 * sample so the camera thread can meter fixed-ISO exposures without a second pass over the image.
 */
object PreviewDecoder {

    // Decode always runs on the single Lucid-Preview executor thread; reusing this scratch buffer
    // removes a per-frame ~5 MB allocation at 1280×960 (important for low-jank preview).
    private var scratchPixels = IntArray(0)

    fun decode(image: Image, rotationClockwise: Int): PreviewResult? {
        val srcW = image.width
        val srcH = image.height
        if (srcW <= 0 || srcH <= 0) return null
        val planes = image.planes
        if (planes.size < 3) return null
        val yPlane = planes[0]
        val uPlane = planes[1]
        val vPlane = planes[2]
        val yBuf = yPlane.buffer
        val uBuf = uPlane.buffer
        val vBuf = vPlane.buffer
        val yRowStride = yPlane.rowStride
        val yPixelStride = max(1, yPlane.pixelStride)
        val uvRowStride = uPlane.rowStride
        val uvPixelStride = max(1, uPlane.pixelStride)
        val vRowStride = vPlane.rowStride
        val vPixelStride = max(1, vPlane.pixelStride)

        val rotation = ((rotationClockwise % 360) + 360) % 360
        val swap = rotation == 90 || rotation == 270
        val dstW = if (swap) srcH else srcW
        val dstH = if (swap) srcW else srcH
        val pixelCount = dstW * dstH
        if (scratchPixels.size < pixelCount) scratchPixels = IntArray(pixelCount)
        val pixels = scratchPixels
        var lumaSum = 0L
        var lumaCount = 0

        if (rotation == 90) {
            // dest(x=srcH-1-sy, y=sx)
            for (sy in 0 until srcH) {
                val yRow = sy * yRowStride
                val uvRow = (sy shr 1)
                val uRowBase = uvRow * uvRowStride
                val vRowBase = uvRow * vRowStride
                val dx = srcH - 1 - sy
                for (sx in 0 until srcW) {
                    val yy = yBuf.get(yRow + sx * yPixelStride).toInt() and 0xFF
                    val ux = (sx shr 1) * uvPixelStride
                    val uu = (uBuf.get(uRowBase + ux).toInt() and 0xFF) - 128
                    val vv = (vBuf.get(vRowBase + (sx shr 1) * vPixelStride).toInt() and 0xFF) - 128
                    pixels[sx * dstW + dx] = yuvToArgb(yy, uu, vv)
                    if ((sx and 3) == 0 && (sy and 3) == 0) {
                        lumaSum += yy; lumaCount++
                    }
                }
            }
        } else if (rotation == 270) {
            // dest(x=sy, y=srcW-1-sx)
            for (sy in 0 until srcH) {
                val yRow = sy * yRowStride
                val uvRow = (sy shr 1)
                val uRowBase = uvRow * uvRowStride
                val vRowBase = uvRow * vRowStride
                for (sx in 0 until srcW) {
                    val yy = yBuf.get(yRow + sx * yPixelStride).toInt() and 0xFF
                    val ux = (sx shr 1) * uvPixelStride
                    val uu = (uBuf.get(uRowBase + ux).toInt() and 0xFF) - 128
                    val vx = (sx shr 1) * vPixelStride
                    val vv = (vBuf.get(vRowBase + vx).toInt() and 0xFF) - 128
                    pixels[(srcW - 1 - sx) * dstW + sy] = yuvToArgb(yy, uu, vv)
                    if ((sx and 3) == 0 && (sy and 3) == 0) {
                        lumaSum += yy; lumaCount++
                    }
                }
            }
        } else if (rotation == 180) {
            for (sy in 0 until srcH) {
                val yRow = sy * yRowStride
                val uvRow = (sy shr 1)
                val uRowBase = uvRow * uvRowStride
                val vRowBase = uvRow * vRowStride
                val dy = srcH - 1 - sy
                val destRow = dy * dstW
                for (sx in 0 until srcW) {
                    val yy = yBuf.get(yRow + sx * yPixelStride).toInt() and 0xFF
                    val ux = (sx shr 1) * uvPixelStride
                    val uu = (uBuf.get(uRowBase + ux).toInt() and 0xFF) - 128
                    val vv = (vBuf.get(vRowBase + (sx shr 1) * vPixelStride).toInt() and 0xFF) - 128
                    pixels[destRow + (srcW - 1 - sx)] = yuvToArgb(yy, uu, vv)
                    if ((sx and 3) == 0 && (sy and 3) == 0) {
                        lumaSum += yy; lumaCount++
                    }
                }
            }
        } else {
            for (sy in 0 until srcH) {
                val yRow = sy * yRowStride
                val uvRow = (sy shr 1)
                val uRowBase = uvRow * uvRowStride
                val vRowBase = uvRow * vRowStride
                val destRow = sy * dstW
                for (sx in 0 until srcW) {
                    val yy = yBuf.get(yRow + sx * yPixelStride).toInt() and 0xFF
                    val ux = (sx shr 1) * uvPixelStride
                    val uu = (uBuf.get(uRowBase + ux).toInt() and 0xFF) - 128
                    val vv = (vBuf.get(vRowBase + (sx shr 1) * vPixelStride).toInt() and 0xFF) - 128
                    pixels[destRow + sx] = yuvToArgb(yy, uu, vv)
                    if ((sx and 3) == 0 && (sy and 3) == 0) {
                        lumaSum += yy; lumaCount++
                    }
                }
            }
        }

        val bitmap = Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, dstW, 0, 0, dstW, dstH)
        val meanLuma = if (lumaCount > 0) lumaSum.toFloat() / lumaCount else 0f
        return PreviewResult(bitmap, meanLuma)
    }

    private fun yuvToArgb(y: Int, u: Int, v: Int): Int {
        // Full-range YCbCr, fixed-point BT.601.
        var r = y + ((1436 * v) shr 10)
        var g = y - ((352 * u + 731 * v) shr 10)
        var b = y + ((1815 * u) shr 10)
        if (r < 0) r = 0 else if (r > 255) r = 255
        if (g < 0) g = 0 else if (g > 255) g = 255
        if (b < 0) b = 0 else if (b > 255) b = 255
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}
