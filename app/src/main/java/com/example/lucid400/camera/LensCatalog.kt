package com.example.lucid400.camera

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure optical metadata for one Camera2 camera, separated from Android's CameraCharacteristics so
 * the deduplication and naming rules can be covered by plain JVM tests.
 */
data class LensProfile(
    val cameraId: String,
    val focalLengthMm: Float?,
    val equivalentFocalLengthMm: Float?,
    val aperture: Float?,
    val isFrontFacing: Boolean,
    val rawSupported: Boolean,
    val rawPixels: Long,
    val jpegPixels: Long,
    val manualSensorSupported: Boolean,
    val eligible: Boolean,
)

data class LensCatalogResult(
    val orderedIds: List<String>,
    val backIds: List<String>,
    val frontIds: List<String>,
    /** The lens closest to the classic 24 mm main-camera field of view. */
    val mainId: String?,
    val displayNames: Map<String, String>,
)

/**
 * Collapses OEM logical/physical duplicates and names the rear cameras by their field of view rather
 * than by their position in a list.
 *
 * Some ColorOS builds report the main camera three times (logical camera + two physical aliases)
 * with the same 6.1 mm focal length but different capability details. The previous implementation
 * put those aliases in order [ultrawide, main, tele, tele] and named by index, which labelled the
 * extra main aliases as telephoto. Focal signature is the stable identity here: equal focal lengths
 * on the same side are one optical lens, and the best-capability entry survives. Field-of-view labels
 * are then derived from each sensor's physical diagonal and compared with the 24 mm main camera.
 */
object LensCatalog {

    private val bestFirst = compareByDescending<LensProfile> { it.eligible }
        .thenByDescending { it.rawSupported }
        .thenByDescending { it.manualSensorSupported }
        .thenByDescending { it.rawPixels }
        .thenByDescending { it.jpegPixels }

    private data class OpticalKey(
        val isFrontFacing: Boolean,
        val focalTenthOfMillimetre: Int?,
        /** Only used when focal length is unknown, so unknown lenses are never collapsed together. */
        val fallbackCameraId: String?,
    )

    private fun opticalKey(profile: LensProfile): OpticalKey {
        val focal = profile.focalLengthMm?.takeIf { it.isFinite() && it > 0f }
        return OpticalKey(
            isFrontFacing = profile.isFrontFacing,
            focalTenthOfMillimetre = focal?.let { (it * 10f).roundToInt() },
            fallbackCameraId = if (focal == null) profile.cameraId else null,
        )
    }

    fun deduplicate(profiles: List<LensProfile>): List<LensProfile> {
        val seen = HashSet<OpticalKey>()
        val kept = ArrayList<LensProfile>(profiles.size)
        // Stable sort: when two aliases have identical capabilities, the one Camera2 listed first is
        // kept, which is normally the primary logical camera.
        for (profile in profiles.sortedWith(bestFirst)) {
            if (seen.add(opticalKey(profile))) kept.add(profile)
        }
        return kept
    }

    fun classify(deduped: List<LensProfile>): LensCatalogResult {
        fun effectiveFocal(profile: LensProfile): Float =
            profile.equivalentFocalLengthMm
                ?: profile.focalLengthMm?.times(FALLBACK_CROP_FACTOR)
                ?: Float.MAX_VALUE

        val back = deduped.filter { !it.isFrontFacing }
            .sortedWith(compareBy<LensProfile> { effectiveFocal(it) }.thenByDescending { it.eligible })
        val front = deduped.filter { it.isFrontFacing }
            .sortedWith(compareBy<LensProfile> { effectiveFocal(it) }.thenByDescending { it.eligible })

        val main = back.minWithOrNull(
            compareBy<LensProfile> { abs(effectiveFocal(it) - MAIN_EQUIVALENT_MM) }
                .thenByDescending { it.eligible }
        )
        val mainFocal = main?.let { effectiveFocal(it) } ?: MAIN_EQUIVALENT_MM
        val names = LinkedHashMap<String, String>()
        for (profile in back) {
            val focal = effectiveFocal(profile)
            names[profile.cameraId] = when {
                profile.cameraId == main?.cameraId -> "主摄"
                focal < mainFocal * ULTRAWIDE_RATIO -> "超广角"
                focal > mainFocal * TELEPHOTO_RATIO -> "长焦"
                // Only reachable on unusual OEM layouts with a second near-main lens after focal
                // deduplication. Keep the public vocabulary to the three requested names.
                focal >= mainFocal -> "长焦"
                else -> "超广角"
            }
        }
        front.forEachIndexed { index, profile ->
            names[profile.cameraId] = if (front.size == 1) "前置" else "前置 ${index + 1}"
        }
        return LensCatalogResult(
            orderedIds = back.map { it.cameraId } + front.map { it.cameraId },
            backIds = back.map { it.cameraId },
            frontIds = front.map { it.cameraId },
            mainId = main?.cameraId,
            displayNames = names,
        )
    }

    private const val MAIN_EQUIVALENT_MM = 24f
    private const val FALLBACK_CROP_FACTOR = 3.9f
    private const val ULTRAWIDE_RATIO = 0.80f
    private const val TELEPHOTO_RATIO = 1.25f
}
