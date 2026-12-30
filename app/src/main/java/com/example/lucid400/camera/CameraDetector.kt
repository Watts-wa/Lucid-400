package com.example.lucid400.camera

import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.ImageFormat
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.StreamConfigurationMap
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.util.Size
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class DetectionResult(
    val selection: CameraSelection?,
    val lenses: List<LensOption> = emptyList(),
    val error: String? = null,
)

/**
 * Pure capability probing for the phone's built-in Camera2 cameras.
 *
 * A lens is offered by the switcher only if Camera2 reports it as a built-in (back/front) camera.
 * Switching is allowed only when the lens exposes RAW and at least ~8 MP of RAW data; other lenses
 * remain visible with the reason they cannot be used, so the UI can explain the refusal.
 */
object CameraDetector {

    private const val TAG = "LucidCameraDetector"
    const val MAX_PROCESS_PIXELS = 13_000_000L
    const val MIN_SWITCH_RAW_PIXELS = 8_000_000L
    // A high-resolution 4:3 preview (1280×960 data, or the closest available size) is required to
    // judge focus in the viewfinder. The 640×480 target used in 1.2.0 was visibly too soft.
    private const val PREVIEW_TARGET_PIXELS = 1_280.0 * 960.0

    fun detect(context: Context, preferredCameraId: String? = null): DetectionResult {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return DetectionResult(null, error = "无法获取 CameraManager")
        val allowRaw = !forceJpegCompat(context)
        // Debug-only QA switch: relaxes the 8 MP lens-switch threshold so low-resolution emulator
        // cameras can exercise successful lens switching and fixed-ISO paths. Ignored in release.
        val minSwitchPixels = if (relaxLensEligibility(context)) 1_000_000L else MIN_SWITCH_RAW_PIXELS
        val forceManual = forceManualSensor(context)
        return try {
            val ids = manager.cameraIdList
            val all = ids.mapNotNull { id ->
                runCatching { inspect(manager, id, allowRaw, forceManual) }
                    .onFailure { Log.w(TAG, "inspect $id failed", it) }
                    .getOrNull()
            }
            if (all.isEmpty()) return DetectionResult(null, error = "未检测到可用的手机原生摄像头")

            val byId = all.associateBy { it.cameraId }
            val profiles = all.map { sel ->
                val c = sel.capabilities
                LensProfile(
                    cameraId = sel.cameraId,
                    focalLengthMm = c.focalLengthMm,
                    equivalentFocalLengthMm = c.equivalentFocalLengthMm,
                    aperture = c.aperture,
                    isFrontFacing = c.isFrontFacing,
                    rawSupported = c.rawSupported,
                    rawPixels = c.rawWidth.toLong() * c.rawHeight.toLong(),
                    jpegPixels = c.jpegWidth.toLong() * c.jpegHeight.toLong(),
                    manualSensorSupported = c.manualSensorSupported,
                    eligible = eligibilityReason(c, allowRaw, minSwitchPixels) == null,
                )
            }
            // Some ColorOS builds expose the main camera three times (logical + two aliases). Collapse
            // equal-focal aliases first, then name by 35mm-equivalent field of view. The old code
            // sorted by raw focal and named by list index, which turned main-camera aliases into fake
            // telephoto lenses.
            val dedupedProfiles = LensCatalog.deduplicate(profiles)
            val catalog = LensCatalog.classify(dedupedProfiles)
            val lensOptions = catalog.orderedIds.mapNotNull { id ->
                val sel = byId[id] ?: return@mapNotNull null
                val c = sel.capabilities
                if (eligibilityReason(c, allowRaw, minSwitchPixels) != null) return@mapNotNull null
                LensOption(
                    cameraId = sel.cameraId,
                    displayName = catalog.displayNames[id] ?: fallbackLensName(c),
                    lensLabel = c.lensLabel,
                    focalLengthMm = c.focalLengthMm,
                    equivalentFocalLengthMm = c.equivalentFocalLengthMm,
                    aperture = c.aperture,
                    rawSupported = c.rawSupported,
                    rawLabel = c.rawLongLabel,
                    isoRange = c.isoRange,
                    manualSensorSupported = c.manualSensorSupported,
                    isFrontFacing = c.isFrontFacing,
                    eligible = true,
                    unsupportedReason = null,
                    capabilities = c,
                )
            }

            fun isEligible(sel: CameraSelection): Boolean =
                eligibilityReason(sel.capabilities, allowRaw, minSwitchPixels) == null

            // Each cold start defaults to the main lens (closest to 24 mm equivalent). preferred id is
            // only an in-process hint set when the user explicitly switches lenses.
            val preferred = preferredCameraId
                ?.takeIf { id -> catalog.orderedIds.contains(id) }
                ?.let { id -> byId[id] }
                ?.takeIf { isEligible(it) }
            val main = catalog.mainId?.let { byId[it] }
            val eligibleAny = catalog.orderedIds.mapNotNull { id -> byId[id]?.takeIf(::isEligible) }
            val bestRaw = eligibleAny.filter { it.capabilities.rawSupported }
                .maxByOrNull { pixelArea(it.captureSize) }
            val fallback = eligibleAny.filter { !it.capabilities.rawSupported }
                .maxByOrNull { pixelArea(it.captureSize) }
            val chosen = preferred
                ?: main?.takeIf(::isEligible)
                ?: bestRaw
                ?: main
                ?: fallback
                ?: all.firstOrNull { isEligible(it) }
                ?: all.firstOrNull()
            DetectionResult(chosen, lensOptions, null)
        } catch (e: CameraAccessException) {
            DetectionResult(null, error = "相机服务不可用：${e.reason}")
        } catch (e: SecurityException) {
            DetectionResult(null, error = "没有相机权限，无法检测 RAW 能力")
        } catch (e: Exception) {
            Log.e(TAG, "detect failed", e)
            DetectionResult(null, error = "能力检测失败：${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun fallbackLensName(caps: DeviceCapabilities): String =
        if (caps.isFrontFacing) "前置" else "主摄"

    private fun eligibilityReason(
        caps: DeviceCapabilities,
        allowRaw: Boolean,
        minSwitchPixels: Long,
    ): String? {
        val rawPixels = caps.rawWidth.toLong() * caps.rawHeight.toLong()
        return when {
            !caps.rawSupported && caps.rawCapabilityFlag && !allowRaw ->
                "当前被调试开关强制为 JPG 兼容模式"
            !caps.rawSupported -> "不支持 Camera2 RAW 输出，无法满足 RAW 高规格管线"
            rawPixels < minSwitchPixels ->
                "RAW 分辨率 ${caps.rawWidth}×${caps.rawHeight} 低于 ${minSwitchPixels / 1_000_000}00 万像素要求"
            else -> null
        }
    }

    fun selectById(context: Context, cameraId: String): CameraSelection? {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return null
        return try {
            inspect(
                manager, cameraId,
                allowRaw = !forceJpegCompat(context),
                forceManualSensor = forceManualSensor(context),
            )
        } catch (e: Exception) {
            Log.e(TAG, "select $cameraId failed", e)
            null
        }
    }

    /** Re-reads static characteristics for the capture worker (used by DngCreator). */
    fun characteristicsFor(context: Context, cameraId: String): CameraCharacteristics {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        return manager.getCameraCharacteristics(cameraId)
    }

    /**
     * QA hook for debug builds only: `adb shell settings put global lucid_force_jpeg 1` forces the
     * JPG compatibility path even on a RAW-capable device. Release builds ignore this setting.
     */
    fun forceJpegCompat(context: Context): Boolean {
        if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return false
        return runCatching {
            Settings.Global.getInt(context.contentResolver, "lucid_force_jpeg", 0) == 1
        }.getOrDefault(false)
    }

    private fun relaxLensEligibility(context: Context): Boolean {
        if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return false
        return runCatching {
            Settings.Global.getInt(context.contentResolver, "lucid_relax_lens", 0) == 1
        }.getOrDefault(false)
    }

    /**
     * Debug-only QA switch: `adb shell settings put global lucid_force_manual 1` makes a LIMITED
     * emulator camera advertise manual sensor support, so the pro shutter/ISO dials can be exercised
     * in UI tests. Release builds ignore it.
     */
    private fun forceManualSensor(context: Context): Boolean {
        if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return false
        return runCatching {
            Settings.Global.getInt(context.contentResolver, "lucid_force_manual", 0) == 1
        }.getOrDefault(false)
    }

    private fun inspect(
        manager: CameraManager,
        cameraId: String,
        allowRaw: Boolean = true,
        forceManualSensor: Boolean = false,
    ): CameraSelection? {
        val chars = manager.getCameraCharacteristics(cameraId)
        val facing = chars.get(CameraCharacteristics.LENS_FACING)
        if (facing == CameraCharacteristics.LENS_FACING_EXTERNAL) return null
        val streamMap = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            ?: return null
        val caps = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: IntArray(0)
        val rawCapability = caps.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW)
        val manualSensor = caps.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR) ||
            forceManualSensor
        val backward = caps.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_BACKWARD_COMPATIBLE)
        val hardwareLevelInt = chars.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL) ?: -1
        val hardware = hardwareLevelName(hardwareLevelInt)
        val whiteLevel = chars.get(CameraCharacteristics.SENSOR_INFO_WHITE_LEVEL)?.takeIf { it > 0 } ?: 1023
        val sensorBits = ceil(log2((whiteLevel + 1).toDouble())).toInt().coerceIn(8, 16)
        val cfa = chars.get(CameraCharacteristics.SENSOR_INFO_COLOR_FILTER_ARRANGEMENT) ?: 0
        val orientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0

        val rawFormatsAvailable = mutableListOf<String>()
        var rawFormat: RawFormat? = null
        var rawSize: Size? = null
        if (rawCapability) {
            for (format in RawFormat.entries) {
                val sizes = safeOutputSizes(streamMap, format.imageFormat)
                if (sizes.isNotEmpty()) {
                    rawFormatsAvailable.add(format.label)
                    if (rawFormat == null && allowRaw) {
                        rawFormat = format
                        rawSize = chooseSize(sizes, MAX_PROCESS_PIXELS, preferLandscape4by3 = true)
                    }
                }
            }
        }

        val jpegSizes = safeOutputSizes(streamMap, ImageFormat.JPEG)
        val jpegSize = chooseSize(jpegSizes, MAX_PROCESS_PIXELS, preferLandscape4by3 = true)
        val yuvSizes = safeOutputSizes(streamMap, ImageFormat.YUV_420_888)
        val previewSize = choosePreviewSize(yuvSizes)
        if (backward && jpegSize == null) return null

        val isRaw = rawCapability && allowRaw && rawFormat != null && rawSize != null
        val captureSize = if (isRaw) rawSize!! else jpegSize ?: return null
        val preview = previewSize ?: chooseSize(jpegSizes, 2_000_000, true) ?: return null

        val focalArray = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
        val apertureArray = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)
        val focal = focalArray?.firstOrNull()
        val aperture = apertureArray?.firstOrNull()
        val sensorSize = chars.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
        val sensorDiagonalMm = sensorSize?.let {
            sqrt(it.width * it.width + it.height * it.height)
        }?.takeIf { it > 0f }
        // 35mm-equivalent focal length: classic 35mm frame diagonal / sensor diagonal. When a HAL
        // omits the physical size, use a conservative common phone crop factor so labels still work.
        val equivalentFocal = focal?.let { f ->
            if (sensorDiagonalMm != null) f * 43.2666f / sensorDiagonalMm else f * 3.9f
        }
        val lensPrefix = when (facing) {
            CameraCharacteristics.LENS_FACING_BACK -> "后置"
            CameraCharacteristics.LENS_FACING_FRONT -> "前置"
            else -> "未知"
        }
        val lensLabel = buildString {
            append(lensPrefix)
            if (focal != null) append(" · ${"%.1f".format(focal)} mm")
            if (aperture != null) append(" · f/${"%.1f".format(aperture)}")
        }
        val isoRangeObj = chars.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
        val isoRange = isoRangeObj?.let { "${it.lower}–${it.upper}" } ?: "未知"
        val exposureRangeObj = chars.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
        val aeCompRangeObj = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE)
        val aeCompStepObj = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP)
        val aeCompStep = aeCompStepObj?.toFloat()?.takeIf { it.isFinite() && it > 0f } ?: 0f
        val afModes = chars.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES)
        val afRegionsSupported = (chars.get(CameraCharacteristics.CONTROL_MAX_REGIONS_AF) ?: 0) > 0 &&
            afModes?.any { it != CaptureRequest.CONTROL_AF_MODE_OFF } == true
        val flashAvailable = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        val pipeline = if (isRaw) CameraPipeline.RAW_DNG else CameraPipeline.JPG_FALLBACK
        val notes = if (isRaw) {
            listOf("Camera2 报告 RAW 输出能力", "DngCreator 可保存原始 DNG", "内部使用 16-bit float 线性光处理")
        } else {
            buildList {
                if (rawCapability && !allowRaw) {
                    add("调试开关 lucid_force_jpeg=1：即使设备报告 RAW，也强制走 JPG 兼容路径用于验收")
                } else {
                    add("当前设备/镜头未暴露可用 Camera2 RAW 输出")
                }
                add("将以 JPG 兼容模式运行：这是明确标注的降级近似，不是 RAW 管线")
                add("不会用 JPG 结果冒充 RAW / DNG 成片")
            }
        }
        val capabilities = DeviceCapabilities(
            manufacturer = Build.MANUFACTURER ?: "unknown",
            model = Build.MODEL ?: "unknown",
            cameraId = cameraId,
            pipeline = pipeline,
            lensLabel = lensLabel,
            focalLengthMm = focal,
            equivalentFocalLengthMm = equivalentFocal,
            aperture = aperture,
            rawSupported = isRaw,
            rawFormat = rawFormat,
            rawWidth = if (isRaw) rawSize!!.width else 0,
            rawHeight = if (isRaw) rawSize!!.height else 0,
            jpegWidth = jpegSize?.width ?: 0,
            jpegHeight = jpegSize?.height ?: 0,
            previewWidth = preview.width,
            previewHeight = preview.height,
            sensorOrientation = orientation,
            cfaArrangement = cfa,
            sensorBits = sensorBits,
            hardwareLevel = hardware,
            isoRange = isoRange,
            isoMin = isoRangeObj?.lower ?: 100,
            isoMax = isoRangeObj?.upper ?: 3200,
            exposureTimeMinNs = exposureRangeObj?.lower?.takeIf { it > 0L }
                ?: if (forceManualSensor) 100_000L else 0L,
            exposureTimeMaxNs = exposureRangeObj?.upper?.takeIf { it > 0L }
                ?: if (forceManualSensor) 1_000_000_000L else 0L,
            aeCompensationMinSteps = aeCompRangeObj?.lower ?: 0,
            aeCompensationMaxSteps = aeCompRangeObj?.upper ?: 0,
            aeCompensationStep = aeCompStep,
            manualSensorSupported = manualSensor,
            flashAvailable = flashAvailable,
            afRegionsSupported = afRegionsSupported,
            isFrontFacing = facing == CameraCharacteristics.LENS_FACING_FRONT,
            rawFormatsAvailable = rawFormatsAvailable,
            rawCapabilityFlag = rawCapability,
            dngCreatorAvailable = true,
            detectedAt = System.currentTimeMillis(),
            notes = notes,
        )
        return CameraSelection(
            cameraId = cameraId,
            capabilities = capabilities,
            captureSize = captureSize,
            previewSize = preview,
            rawFormat = if (isRaw) rawFormat else null,
            jpegFormat = !isRaw,
        )
    }

    private fun safeOutputSizes(map: StreamConfigurationMap, format: Int): Array<Size> {
        return try {
            map.getOutputSizes(format)?.filter { it.width > 0 && it.height > 0 }?.toTypedArray() ?: emptyArray()
        } catch (e: Throwable) {
            emptyArray()
        }
    }

    private fun chooseSize(sizes: Array<Size>, maxPixels: Long, preferLandscape4by3: Boolean): Size? {
        if (sizes.isEmpty()) return null
        val sorted = sizes.distinctBy { it.width to it.height }
            .sortedWith(compareByDescending<Size> { pixelArea(it) }.thenBy { abs(aspect(it) - 4f / 3f) })
        val within = sorted.filter { pixelArea(it) in 1..maxPixels }
        if (within.isNotEmpty()) {
            return if (preferLandscape4by3) {
                within.maxWithOrNull(compareBy<Size> { abs(aspect(it) - 4f / 3f) < 0.03f }.thenBy { pixelArea(it) })
            } else {
                within.first()
            }
        }
        return sorted.minByOrNull { pixelArea(it) }
    }

    private fun choosePreviewSize(sizes: Array<Size>): Size? {
        if (sizes.isEmpty()) return null
        val unique = sizes.distinctBy { it.width to it.height }
        val fourByThree = unique.filter { abs(it.width.toFloat() / it.height - 4f / 3f) < 0.04f }
        val pool = if (fourByThree.isNotEmpty()) fourByThree else unique
        return pool.minByOrNull { abs(ln(max(1L, pixelArea(it)).toDouble()) - ln(PREVIEW_TARGET_PIXELS)) }
    }

    fun pixelArea(size: Size): Long = size.width.toLong() * size.height.toLong()

    fun aspect(size: Size): Float = size.width.toFloat() / max(1, size.height).toFloat()
}
