package com.example.lucid400.camera

import kotlin.math.roundToInt

/** A point in a 0..1 coordinate space. */
data class NormalizedPoint(val x: Float, val y: Float)

/**
 * Maps a tap from the upright, portrait-sized preview bitmap back into the sensor's own coordinate
 * system. Camera2 AF regions use SENSOR_INFO_ACTIVE_ARRAY_SIZE coordinates, which are not rotated
 * with the phone, so the preview rotation has to be undone before creating the metering rectangle.
 */
object FocusMapping {

    fun previewToSensor(nx: Float, ny: Float, sensorOrientation: Int): NormalizedPoint {
        val x = nx.coerceIn(0f, 1f)
        val y = ny.coerceIn(0f, 1f)
        val rotation = ((sensorOrientation % 360) + 360) % 360
        return when (rotation) {
            90 -> NormalizedPoint(y, 1f - x)
            180 -> NormalizedPoint(1f - x, 1f - y)
            270 -> NormalizedPoint(1f - y, x)
            else -> NormalizedPoint(x, y)
        }
    }

    /**
     * Builds a square focus region inside an active array, returned as [left, top, right, bottom].
     * The result is always clamped so even a tap at the edge produces a valid rectangle.
     */
    fun focusRegion(
        nx: Float,
        ny: Float,
        sensorOrientation: Int,
        activeLeft: Int,
        activeTop: Int,
        activeWidth: Int,
        activeHeight: Int,
        fraction: Float = 0.18f,
    ): IntArray {
        val point = previewToSensor(nx, ny, sensorOrientation)
        val width = activeWidth.coerceAtLeast(1)
        val height = activeHeight.coerceAtLeast(1)
        val side = (minOf(width, height) * fraction).roundToInt().coerceIn(1, minOf(width, height))
        val cx = activeLeft + (point.x * width).roundToInt()
        val cy = activeTop + (point.y * height).roundToInt()
        val left = (cx - side / 2).coerceIn(activeLeft, activeLeft + width - side)
        val top = (cy - side / 2).coerceIn(activeTop, activeTop + height - side)
        return intArrayOf(left, top, left + side, top + side)
    }
}
