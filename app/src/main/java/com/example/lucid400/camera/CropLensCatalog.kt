package com.example.lucid400.camera

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Adds software focal lengths on top of the native Camera2 lenses.
 *
 * 35 / 50 mm are central crops of the main lens. A 100 mm crop is only offered when there is a
 * telephoto between 70 and 90 mm-equivalent, because cropping a 50 mm lens by 2x would look too
 * soft and the user explicitly asked not to show 100 mm without a suitable telephoto. A native lens
 * at the target focal length always wins and suppresses that crop.
 */
object CropLensCatalog {

    private val NATIVE_DUPLICATE_TOLERANCE = 0.05f
    private val MAIN_CROP_TARGETS = listOf(35, 50)
    private const val TELE_CROP_TARGET = 100
    private val TELE_SOURCE_RANGE = 70f..90f
    private const val MAIN_EQUIVALENT_MM = 24f

    fun expand(native: List<LensOption>, allowCrop: Boolean): List<LensOption> {
        if (!allowCrop) return native
        val back = native.filter {
            !it.isFrontFacing && it.eligible && it.capabilities != null &&
                it.equivalentFocalLengthMm?.let { f -> f.isFinite() && f > 0f } == true
        }
        if (back.isEmpty()) return native
        val main = back.firstOrNull { it.displayName == "主摄" }
            ?: back.minByOrNull { abs((it.equivalentFocalLengthMm ?: Float.MAX_VALUE) - MAIN_EQUIVALENT_MM) }
        val crops = ArrayList<LensOption>(3)

        if (main != null) {
            val baseFocal = main.equivalentFocalLengthMm
            for (target in MAIN_CROP_TARGETS) {
                if (baseFocal != null && baseFocal < target && !hasNativeAt(native, target.toFloat())) {
                    crops += cropOption(main, target.toFloat())
                }
            }
        }

        if (!hasNativeAt(native, TELE_CROP_TARGET.toFloat())) {
            val tele = back.asSequence()
                .filter { it.displayName == "长焦" }
                .filter { lens ->
                    val f = lens.equivalentFocalLengthMm ?: return@filter false
                    f in TELE_SOURCE_RANGE
                }
                .maxByOrNull { it.equivalentFocalLengthMm ?: Float.MIN_VALUE }
            if (tele != null) crops += cropOption(tele, TELE_CROP_TARGET.toFloat())
        }

        if (crops.isEmpty()) return native
        val fronts = native.filter { it.isFrontFacing }
        val combined = (back + crops).sortedWith(
            compareBy<LensOption> { it.equivalentFocalLengthMm ?: Float.MAX_VALUE }
                .thenBy { it.isCrop }
                .thenBy { it.id },
        )
        return combined + fronts
    }

    fun cropOption(source: LensOption, targetEquivalentMm: Float): LensOption {
        val base = source.equivalentFocalLengthMm?.takeIf { it.isFinite() && it > 0f }
            ?: targetEquivalentMm
        val factor = (targetEquivalentMm / base).coerceAtLeast(1f)
        val targetLabel = targetEquivalentMm.roundToInt()
        return source.copy(
            displayName = "裁切",
            lensLabel = "${source.lensLabel} · 裁切 ${targetLabel}mm",
            equivalentFocalLengthMm = targetEquivalentMm,
            id = "${source.id}#crop-$targetLabel",
            isCrop = true,
            baseEquivalentFocalLengthMm = source.equivalentFocalLengthMm,
            cropFactor = factor,
            eligible = true,
            unsupportedReason = null,
        )
    }

    /** True when a physical, rear-facing lens already covers the requested equivalent focal length. */
    fun hasNativeAt(native: List<LensOption>, targetEquivalentMm: Float): Boolean =
        native.any { lens ->
            if (lens.isFrontFacing || lens.isCrop) return@any false
            val equivalent = lens.equivalentFocalLengthMm ?: return@any false
            equivalent.isFinite() && equivalent > 0f &&
                abs(equivalent - targetEquivalentMm) <= targetEquivalentMm * NATIVE_DUPLICATE_TOLERANCE
        }
}
