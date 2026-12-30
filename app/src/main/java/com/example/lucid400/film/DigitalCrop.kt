package com.example.lucid400.film

import kotlin.math.roundToInt

/** Integer pixel regions used by the software focal crop and the final aspect crop. */
object DigitalCrop {

    data class Region(val x: Int, val y: Int, val width: Int, val height: Int)

    /** Central region after applying a magnification >= 1.0. */
    fun region(width: Int, height: Int, cropFactor: Float): Region {
        val safeW = width.coerceAtLeast(1)
        val safeH = height.coerceAtLeast(1)
        val factor = if (cropFactor.isFinite()) cropFactor.coerceAtLeast(1f) else 1f
        val w = (safeW / factor).roundToInt().coerceIn(1, safeW)
        val h = (safeH / factor).roundToInt().coerceIn(1, safeH)
        return Region((safeW - w) / 2, (safeH - h) / 2, w, h)
    }

    /** Central crop for a target aspect (width / height) inside an already-cropped region. */
    fun aspectRegion(width: Int, height: Int, targetAspect: Float): Region {
        val safeW = width.coerceAtLeast(1)
        val safeH = height.coerceAtLeast(1)
        val aspect = if (targetAspect.isFinite() && targetAspect > 0f) targetAspect else 4f / 3f
        val cropW: Int
        val cropH: Int
        if (safeW.toFloat() / safeH >= aspect) {
            cropH = safeH
            cropW = (safeH * aspect).roundToInt().coerceIn(1, safeW)
        } else {
            cropW = safeW
            cropH = (safeW / aspect).roundToInt().coerceIn(1, safeH)
        }
        return Region((safeW - cropW) / 2, (safeH - cropH) / 2, cropW, cropH)
    }
}
