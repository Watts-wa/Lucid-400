package com.example.lucid400.camera

import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.util.Size
import java.util.Locale
import kotlin.math.roundToInt

enum class RawFormat(val label: String, val imageFormat: Int, val containerBits: Int) {
    RAW_SENSOR("RAW_SENSOR", android.graphics.ImageFormat.RAW_SENSOR, 16),
    RAW10("RAW10", android.graphics.ImageFormat.RAW10, 10),
    RAW12("RAW12", android.graphics.ImageFormat.RAW12, 12),
}

enum class CameraPipeline(val label: String, val technicalLabel: String) {
    RAW_DNG("RAW 高规格管线", "Camera2 RAW -> DNG + 16-bit float film render"),
    JPG_FALLBACK("JPG 兼容模式", "JPG fallback (explicitly degraded approximation)"),
}

/** Result of device capability probing. It is attached to every saved photo's metadata. */
data class DeviceCapabilities(
    val manufacturer: String,
    val model: String,
    val cameraId: String,
    val pipeline: CameraPipeline,
    val lensLabel: String,
    val focalLengthMm: Float?,
    /** 35mm-equivalent focal length derived from the sensor's physical diagonal. */
    val equivalentFocalLengthMm: Float?,
    val aperture: Float?,
    val rawSupported: Boolean,
    val rawFormat: RawFormat?,
    val rawWidth: Int,
    val rawHeight: Int,
    val jpegWidth: Int,
    val jpegHeight: Int,
    val previewWidth: Int,
    val previewHeight: Int,
    val sensorOrientation: Int,
    val cfaArrangement: Int,
    val sensorBits: Int,
    val hardwareLevel: String,
    val isoRange: String,
    val isoMin: Int = 0,
    val isoMax: Int = 0,
    /** Camera2 SENSOR_INFO_EXPOSURE_TIME_RANGE. Zero means the device did not report a usable range. */
    val exposureTimeMinNs: Long = 0L,
    val exposureTimeMaxNs: Long = 0L,
    /** Camera2 CONTROL_AE_COMPENSATION_RANGE / STEP, kept in hardware steps. */
    val aeCompensationMinSteps: Int = 0,
    val aeCompensationMaxSteps: Int = 0,
    val aeCompensationStep: Float = 0f,
    val manualSensorSupported: Boolean = false,
    /** Hardware LED flash reported for this camera. */
    val flashAvailable: Boolean = false,
    /** True when Camera2 accepts AF regions and at least one autofocus mode besides OFF. */
    val afRegionsSupported: Boolean = false,
    val isFrontFacing: Boolean = false,
    val rawFormatsAvailable: List<String>,
    val rawCapabilityFlag: Boolean,
    val dngCreatorAvailable: Boolean,
    val detectedAt: Long,
    val notes: List<String> = emptyList(),
) {
    val rawLongLabel: String
        get() = if (rawSupported) "${rawFormat?.label ?: "RAW"} ${rawWidth}×${rawHeight}" else "不支持"
}

/** One built-in (Camera2-reported) lens offered by the lens switcher. */
data class LensOption(
    val cameraId: String,
    val displayName: String,
    val lensLabel: String,
    val focalLengthMm: Float?,
    val equivalentFocalLengthMm: Float?,
    val aperture: Float?,
    val rawSupported: Boolean,
    val rawLabel: String,
    val isoRange: String,
    val manualSensorSupported: Boolean,
    val isFrontFacing: Boolean,
    /** True when this lens satisfies the RAW + minimum-resolution requirement for switching. */
    val eligible: Boolean,
    val unsupportedReason: String?,
    val capabilities: DeviceCapabilities?,
    /** Stable id: native options use cameraId; software crops add a focal suffix. */
    val id: String = cameraId,
    /** True for a software crop of [capabilities]' camera rather than a physical lens. */
    val isCrop: Boolean = false,
    /** The native lens's equivalent focal length before the crop (same as equivalent for native). */
    val baseEquivalentFocalLengthMm: Float? = equivalentFocalLengthMm,
    /** Magnification relative to the source camera's full frame. 1.0 for a native lens. */
    val cropFactor: Float = 1f,
)

data class CameraSelection(
    val cameraId: String,
    val capabilities: DeviceCapabilities,
    val captureSize: Size,
    val previewSize: Size,
    val rawFormat: RawFormat?,
    val jpegFormat: Boolean,
)

/** Short focal-length label used by the bottom-right focal button and the focal picker. */
fun LensOption.focalLabel(): String {
    val equivalent = equivalentFocalLengthMm?.takeIf { it.isFinite() && it > 0f }
    if (equivalent != null) return "${equivalent.roundToInt()}mm"
    val physical = focalLengthMm?.takeIf { it.isFinite() && it > 0f } ?: return "—"
    return String.format(Locale.US, "%.1fmm", physical)
}

data class LensShadingData(
    val width: Int,
    val height: Int,
    /** Per-cell RGGB gains: red, green-even, green-odd, blue. */
    val gains: FloatArray,
)

data class CaptureMeta(
    val exposureTimeNs: Long?,
    val iso: Int?,
    val analogGainEstimate: Float?,
    val blackLevel: FloatArray,
    val whiteLevel: Int,
    val rawNormalisationScale: Float,
    val wbGains: FloatArray?,
    val wbApplied: Boolean,
    val ccm: FloatArray?,
    val ccmApplied: Boolean,
    val lensShading: LensShadingData?,
    val lensShadingApplied: Boolean,
    val hotPixelsRaw: IntArray,
    val hotPixelsCorrected: Int,
    val hotPixelNote: String?,
    val noiseProfile: List<Pair<Float, Float>>,
    val noiseProfileNote: String,
    val cfaArrangement: Int,
    val hardwareLevel: String,
    val sensorBits: Int,
    val activeArray: IntArray?,
    val rawWidth: Int,
    val rawHeight: Int,
    val cfaPatternName: String,
    val highlightsClippedFraction: Float,
    val highlightHeadroomStops: Float,
    val notes: List<String> = emptyList(),
)

/** A still capture on its way from Camera2 to the develop pipeline. */
sealed interface CapturePayload {
    val width: Int
    val height: Int
    val sensorOrientation: Int
    val cfaArrangement: Int
    val characteristics: CameraCharacteristics
    val result: TotalCaptureResult
    val cameraId: String
    val deviceModel: String
    val hardwareLevel: String
    val pipeline: CameraPipeline
}

data class RawCapturePayload(
    override val width: Int,
    override val height: Int,
    override val sensorOrientation: Int,
    override val cfaArrangement: Int,
    override val characteristics: CameraCharacteristics,
    override val result: TotalCaptureResult,
    override val cameraId: String,
    override val deviceModel: String,
    override val hardwareLevel: String,
    override val pipeline: CameraPipeline = CameraPipeline.RAW_DNG,
    /** Raw samples as unsigned 16-bit values, row-major, already unpacked from RAW10/RAW12. */
    var samples: ShortArray,
    val rawFormat: RawFormat,
    val encodingNote: String = rawFormat.label,
) : CapturePayload

data class JpegCapturePayload(
    override val width: Int,
    override val height: Int,
    override val sensorOrientation: Int,
    override val cfaArrangement: Int,
    override val characteristics: CameraCharacteristics,
    override val result: TotalCaptureResult,
    override val cameraId: String,
    override val deviceModel: String,
    override val hardwareLevel: String,
    override val pipeline: CameraPipeline = CameraPipeline.JPG_FALLBACK,
    var jpegBytes: ByteArray,
) : CapturePayload

fun cfaArrangementName(cfa: Int): String = when (cfa) {
    CameraCharacteristics.SENSOR_INFO_COLOR_FILTER_ARRANGEMENT_RGGB -> "RGGB"
    CameraCharacteristics.SENSOR_INFO_COLOR_FILTER_ARRANGEMENT_GRBG -> "GRBG"
    CameraCharacteristics.SENSOR_INFO_COLOR_FILTER_ARRANGEMENT_GBRG -> "GBRG"
    CameraCharacteristics.SENSOR_INFO_COLOR_FILTER_ARRANGEMENT_BGGR -> "BGGR"
    else -> "RGGB"
}

fun captureResultExposureLabel(result: CaptureResult): String {
    val exposure = captureResultExposureTimeNs(result)
    val iso = captureResultIso(result)
    return buildString {
        if (iso != null) append("ISO $iso")
        if (exposure != null && exposure > 0) {
            if (isNotEmpty()) append(" · ")
            append(formatExposureTime(exposure))
        }
    }.ifEmpty { "自动曝光" }
}

fun captureResultIso(result: CaptureResult): Int? =
    result.get(CaptureResult.SENSOR_SENSITIVITY)?.takeIf { it > 0 }

fun captureResultExposureTimeNs(result: CaptureResult): Long? =
    result.get(CaptureResult.SENSOR_EXPOSURE_TIME)?.takeIf { it > 0L }

fun formatExposureTime(ns: Long): String {
    val seconds = ns / 1_000_000_000.0
    return if (seconds >= 0.5) {
        String.format(java.util.Locale.US, "%.1fs", seconds)
    } else {
        val denominator = (1.0 / seconds).toInt().coerceAtLeast(1)
        "1/${denominator}s"
    }
}

fun hardwareLevelName(level: Int): String = when (level) {
    CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY"
    CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
    CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
    CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL_3"
    CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "EXTERNAL"
    else -> "UNKNOWN($level)"
}
