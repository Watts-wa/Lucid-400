package com.example.lucid400.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageFormat
import android.graphics.Rect
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureFailure
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.hardware.camera2.params.OutputConfiguration
import android.hardware.camera2.params.MeteringRectangle
import android.hardware.camera2.params.SessionConfiguration
import android.media.Image
import android.media.ImageReader
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Log
import android.view.Surface
import com.example.lucid400.model.FlashMode
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Camera2 owner: probes a RAW/DNG capable back camera, keeps a low-latency YUV preview alive and
 * captures either RAW_SENSOR/RAW10/RAW12 or an explicitly degraded JPG compatibility frame.
 *
 * All Camera2 work happens on one HandlerThread. UI callbacks are marshalled to the main thread.
 */
class CameraController(
    context: Context,
    private val listener: Listener,
) {
    interface Listener {
        fun onCameraOpening(cameraId: String)
        fun onCameraOpened(capabilities: DeviceCapabilities)
        fun onCameraClosed()
        fun onCameraError(message: String)
        fun onPreviewFrame(bitmap: Bitmap)
        fun onCaptureComplete(payload: CapturePayload)
        fun onCaptureFailed(message: String)
        fun onTapFocusUnavailable(message: String) {}
        fun onFlashFallback(message: String) {}
        fun onExposureReadoutChanged(readout: ExposureReadout) {}
    }

    private sealed interface PendingFrame {
        data class Raw(val decoded: DecodedRawFrame, val format: RawFormat) : PendingFrame
        data class Jpeg(val bytes: ByteArray, val width: Int, val height: Int) : PendingFrame
    }

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val cameraThread = HandlerThread("Lucid-Camera2").apply { start() }
    private val cameraHandler = Handler(cameraThread.looper)
    private val previewExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "Lucid-Preview").apply { isDaemon = true }
    }
    private val previewBusy = AtomicBoolean(false)

    @Volatile private var released = false
    @Volatile private var openGeneration = 0
    private var lastPreviewAt = 0L

    private var selection: CameraSelection? = null
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var previewReader: ImageReader? = null
    private var captureReader: ImageReader? = null
    private var previewRequest: CaptureRequest? = null
    private var previewSurface: Surface? = null
    private var captureSurface: Surface? = null
    private var selectedAfMode: Int = CaptureRequest.CONTROL_AF_MODE_OFF
    private var tapFocusEnabled = false
    private var tapAfMode: Int? = null
    private var tapAfRegion: MeteringRectangle? = null
    private var tapFocusResumeRunnable: Runnable? = null
    private var activeArray: Rect? = null
    private var maxAfRegions = 0
    private var availableAfModes: IntArray = IntArray(0)

    private var capturing = false
    private var pendingFrame: PendingFrame? = null
    private var pendingResult: TotalCaptureResult? = null

    // Exposure ownership. Camera2 AE is used only while both ISO and shutter are automatic. Every
    // manual combination switches AE off and either locks both values or runs a small luminance
    // metering loop for whichever value is still automatic. desiredFixedIso/proConfig are retained
    // while the camera is closed so a session can restore the exact controls.
    private var desiredFixedIso: Int? = null
    private var proConfig = ProExposureConfig()
    private var activeManualIso: Int? = null
    private var activeManualShutterNs: Long? = null
    private var autoShutterExposureNs = 0L
    private var autoIso = 0
    private var lastAeExposureNs = 0L
    private var lastAeIso = 0
    private var lastAeState: Int? = null
    private var isoMin = 100
    private var isoMax = 3200
    private var exposureMinNs = 100_000L
    private var exposureMaxNs = MAX_FIXED_ISO_EXPOSURE_NS
    private var aeCompMinSteps = 0
    private var aeCompMaxSteps = 0
    private var aeCompStep = 0f
    private var publishedExposureNs = 0L
    private var publishedIso = 0

    // Flash: only AE-controlled modes are used, and every non-off shot runs the Camera2 AE
    // precapture sequence first. Flash is never combined with manual (fixed-ISO) exposure.
    private var flashMode: FlashMode = FlashMode.OFF
    private var flashAvailable = false
    private var flashAutoSupported = false
    private var flashOnSupported = false
    private var pendingFlashMode: FlashMode = FlashMode.OFF
    private var flashSuppressedForCapture = false
    private var awaitingPrecapture = false
    private var sawPrecaptureState = false
    private var precaptureTimeout: Runnable? = null
    private var usedPrecaptureForShot = false

    // ---------------------------------------------------------------------------------------------
    // Public, thread-safe API
    // ---------------------------------------------------------------------------------------------

    fun open(cameraId: String) {
        if (released) return
        cameraHandler.post { openInternal(cameraId) }
    }

    fun close() {
        if (released) return
        cameraHandler.post { closeInternal(notifyClosed = true) }
    }

    fun release() {
        if (released) return
        released = true
        cameraHandler.post {
            closeInternal(notifyClosed = false)
            cameraThread.quitSafely()
        }
        previewExecutor.shutdownNow()
    }

    fun takePicture() {
        if (released) return
        cameraHandler.post { takePictureInternal() }
    }

    /**
     * Enable/disable fixed-ISO shooting. Pass the film's nominal ISO to lock sensitivity and let the
     * controller auto-select shutter time, or null to return to normal automatic exposure.
     */
    fun setFixedIso(iso: Int?) {
        if (released) return
        cameraHandler.post { setFixedIsoInternal(iso) }
    }

    /**
     * Apply the in-memory pro exposure choices. [ProExposureConfig.iso] is ignored while a fixed
     * film ISO is active; [ProExposureConfig.shutterNs] is ignored while pro mode is disabled.
     */
    fun setProExposure(config: ProExposureConfig) {
        if (released) return
        cameraHandler.post { setProExposureInternal(config) }
    }

    /** Update the user's flash preference. OFF is the default and leaves the capture path unchanged. */
    fun setFlashMode(mode: FlashMode) {
        if (released) return
        cameraHandler.post { setFlashModeInternal(mode) }
    }

    /** Enables or disables tap-to-focus. Disabling restores the camera's normal AF mode. */
    fun setTapFocusEnabled(enabled: Boolean) {
        if (released) return
        cameraHandler.post { setTapFocusEnabledInternal(enabled) }
    }

    /**
     * Focus at a point given in 0..1 coordinates of the upright preview bitmap. Camera2 AF regions
     * are expressed in sensor coordinates, so [FocusMapping] undoes the preview rotation first.
     */
    fun tapToFocus(normalizedX: Float, normalizedY: Float) {
        if (released) return
        cameraHandler.post { tapToFocusInternal(normalizedX, normalizedY) }
    }

    // ---------------------------------------------------------------------------------------------
    // Opening / session configuration
    // ---------------------------------------------------------------------------------------------

    private fun openInternal(cameraId: String) {
        if (released) return
        closeInternal(notifyClosed = false)
        val generation = ++openGeneration
        val manager = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        if (manager == null) {
            postError("无法获取 CameraManager")
            return
        }
        val selected = CameraDetector.selectById(appContext, cameraId)
        if (selected == null) {
            postError("无法读取相机 $cameraId 的能力")
            return
        }
        selection = selected
        isoMin = selected.capabilities.isoMin.takeIf { it > 0 } ?: 100
        isoMax = selected.capabilities.isoMax.takeIf { it >= isoMin } ?: 3200
        exposureMinNs = selected.capabilities.exposureTimeMinNs.takeIf { it > 0L } ?: 100_000L
        exposureMaxNs = selected.capabilities.exposureTimeMaxNs
            .takeIf { it >= exposureMinNs } ?: MAX_FIXED_ISO_EXPOSURE_NS
        aeCompMinSteps = selected.capabilities.aeCompensationMinSteps
        aeCompMaxSteps = selected.capabilities.aeCompensationMaxSteps
        aeCompStep = selected.capabilities.aeCompensationStep
        runCatching {
            val chars = manager.getCameraCharacteristics(cameraId)
            val range = chars.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
            if (range != null && range.lower > 0 && range.upper > range.lower) {
                exposureMinNs = range.lower
                exposureMaxNs = range.upper.coerceAtLeast(exposureMinNs)
            }
            val aeRange = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE)
            if (aeRange != null) {
                aeCompMinSteps = aeRange.lower
                aeCompMaxSteps = aeRange.upper
            }
            aeCompStep = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP)
                ?.toFloat()?.takeIf { it.isFinite() && it > 0f } ?: aeCompStep
        }
        activeManualIso = null
        activeManualShutterNs = null
        autoShutterExposureNs = 0L
        autoIso = 0
        lastAeExposureNs = 0L
        lastAeIso = 0
        lastAeState = null
        publishedExposureNs = 0L
        publishedIso = 0
        val chars = runCatching { manager.getCameraCharacteristics(cameraId) }.getOrNull()
        selectedAfMode = chooseAfMode(chars)
        availableAfModes = chars?.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES) ?: IntArray(0)
        tapAfMode = chooseTapAfMode(availableAfModes)
        tapAfRegion = null
        activeArray = chars?.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
        maxAfRegions = chars?.get(CameraCharacteristics.CONTROL_MAX_REGIONS_AF) ?: 0
        flashAvailable = chars?.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        val aeModes = chars?.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_MODES) ?: IntArray(0)
        flashAutoSupported = aeModes.contains(CaptureRequest.CONTROL_AE_MODE_ON_AUTO_FLASH)
        flashOnSupported = aeModes.contains(CaptureRequest.CONTROL_AE_MODE_ON_ALWAYS_FLASH)
        post { listener.onCameraOpening(cameraId) }
        try {
            manager.openCamera(cameraId, deviceCallback(generation), cameraHandler)
        } catch (e: CameraAccessException) {
            val message = "无法打开相机：${cameraErrorMessage(e.reason)}"
            selection = null
            postError(message)
        } catch (e: SecurityException) {
            selection = null
            postError("没有相机权限")
        } catch (e: Exception) {
            selection = null
            postError("无法打开相机：${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun deviceCallback(generation: Int) = object : CameraDevice.StateCallback() {
        override fun onOpened(camera: CameraDevice) {
            if (released || generation != openGeneration) {
                camera.close()
                return
            }
            cameraDevice = camera
            createSession(camera, generation)
        }

        override fun onDisconnected(camera: CameraDevice) {
            if (camera !== cameraDevice) {
                camera.close()
                return
            }
            closeInternal(notifyClosed = false)
            post { listener.onCameraError("相机已断开连接") }
        }

        override fun onError(camera: CameraDevice, error: Int) {
            if (camera === cameraDevice) {
                closeInternal(notifyClosed = false)
                post { listener.onCameraError("相机错误：${cameraErrorMessage(error)}") }
            } else {
                camera.close()
            }
        }

        override fun onClosed(camera: CameraDevice) {
            if (camera === cameraDevice) {
                cameraDevice = null
            }
        }
    }

    private fun createSession(camera: CameraDevice, generation: Int) {
        val sel = selection ?: return
        try {
            val preview = ImageReader.newInstance(
                sel.previewSize.width, sel.previewSize.height, ImageFormat.YUV_420_888, 3
            )
            previewReader = preview
            preview.setOnImageAvailableListener(previewListener(preview, generation), cameraHandler)
            previewSurface = preview.surface

            val captureFormat = if (sel.jpegFormat) ImageFormat.JPEG else sel.rawFormat!!.imageFormat
            val capture = ImageReader.newInstance(
                sel.captureSize.width, sel.captureSize.height, captureFormat, 2
            )
            captureReader = capture
            capture.setOnImageAvailableListener(captureListener(capture, generation), cameraHandler)
            captureSurface = capture.surface

            val surfaces = arrayListOf<Surface>(preview.surface, capture.surface)
            val sessionCallback = object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(session: CameraCaptureSession) {
                    if (released || generation != openGeneration || camera !== cameraDevice) {
                        runCatching { session.close() }
                        return
                    }
                    captureSession = session
                    try {
                        prepareExposureForSession()
                        val request = buildPreviewRequest(camera, preview.surface, sel)
                        previewRequest = request
                        session.setRepeatingRequest(request, previewCaptureCallback, cameraHandler)
                        post { listener.onCameraOpened(sel.capabilities) }
                    } catch (e: Exception) {
                        Log.e(TAG, "start preview failed", e)
                        closeInternal(notifyClosed = false)
                        post { listener.onCameraError("无法启动实时取景：${e.message ?: e.javaClass.simpleName}") }
                    }
                }

                override fun onConfigureFailed(session: CameraCaptureSession) {
                    if (released || generation != openGeneration) return
                    closeInternal(notifyClosed = false)
                    post { listener.onCameraError("相机会话配置失败") }
                }

                override fun onClosed(session: CameraCaptureSession) {
                    if (session === captureSession) captureSession = null
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val configs = surfaces.map { OutputConfiguration(it) }
                val config = SessionConfiguration(
                    SessionConfiguration.SESSION_REGULAR,
                    configs,
                    { command -> cameraHandler.post(command) },
                    sessionCallback,
                )
                camera.createCaptureSession(config)
            } else {
                @Suppress("DEPRECATION")
                camera.createCaptureSession(surfaces, sessionCallback, cameraHandler)
            }
        } catch (e: Exception) {
            Log.e(TAG, "createSession failed", e)
            closeInternal(notifyClosed = false)
            post { listener.onCameraError("无法建立相机会话：${e.message ?: e.javaClass.simpleName}") }
        }
    }

    private fun buildPreviewRequest(
        camera: CameraDevice,
        surface: Surface,
        sel: CameraSelection,
        afTriggerStart: Boolean = false,
        aePrecaptureTrigger: Int? = null,
    ): CaptureRequest {
        val builder = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
        builder.addTarget(surface)
        builder.set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
        val tappedMode = tapAfMode
        val tappedRegion = tapAfRegion
        val tapAfActive = tapFocusEnabled && tappedMode != null && tappedRegion != null
        if (tapAfActive) {
            builder.trySet(CaptureRequest.CONTROL_AF_MODE, tappedMode!!)
            builder.trySet(CaptureRequest.CONTROL_AF_REGIONS, arrayOf(tappedRegion!!))
            builder.trySet(
                CaptureRequest.CONTROL_AF_TRIGGER,
                if (afTriggerStart) CaptureRequest.CONTROL_AF_TRIGGER_START
                else CaptureRequest.CONTROL_AF_TRIGGER_IDLE,
            )
        } else {
            builder.trySet(CaptureRequest.CONTROL_AF_MODE, selectedAfMode)
        }
        applyExposureRequest(builder, effectiveFlashMode())
        if (aePrecaptureTrigger != null) {
            builder.trySet(CaptureRequest.CONTROL_AE_PRECAPTURE_TRIGGER, aePrecaptureTrigger)
        }
        builder.trySet(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE, CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_OFF)
        if (sel.capabilities.cfaArrangement >= 0 && sel.rawFormat != null) {
            builder.trySet(CaptureRequest.NOISE_REDUCTION_MODE, CaptureRequest.NOISE_REDUCTION_MODE_OFF)
            builder.trySet(CaptureRequest.EDGE_MODE, CaptureRequest.EDGE_MODE_OFF)
        }
        return builder.build()
    }

    private fun buildStillRequest(
        camera: CameraDevice,
        sel: CameraSelection,
        flashForShot: FlashMode,
    ): CaptureRequest {
        val builder = camera.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE)
        builder.addTarget(captureSurface ?: error("缺少拍照输出 Surface"))
        builder.set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
        val tappedMode = tapAfMode
        val tappedRegion = tapAfRegion
        if (tapFocusEnabled && tappedMode != null && tappedRegion != null) {
            builder.trySet(CaptureRequest.CONTROL_AF_MODE, tappedMode)
            builder.trySet(CaptureRequest.CONTROL_AF_REGIONS, arrayOf(tappedRegion))
            builder.trySet(CaptureRequest.CONTROL_AF_TRIGGER, CaptureRequest.CONTROL_AF_TRIGGER_IDLE)
        } else {
            builder.trySet(CaptureRequest.CONTROL_AF_MODE, selectedAfMode)
        }
        applyExposureRequest(builder, flashForShot)
        builder.trySet(CaptureRequest.CONTROL_CAPTURE_INTENT, CaptureRequest.CONTROL_CAPTURE_INTENT_STILL_CAPTURE)
        // These two make the metadata needed by our RAW pipeline available in TotalCaptureResult.
        builder.trySet(CaptureRequest.STATISTICS_LENS_SHADING_MAP_MODE, CaptureRequest.STATISTICS_LENS_SHADING_MAP_MODE_ON)
        builder.trySet(CaptureRequest.STATISTICS_HOT_PIXEL_MAP_MODE, true)
        // DngCreator derives the DNG BaselineExposure tag from this result field. Some HALs only
        // include it when explicitly requested; 100 means 1.0x (no post-RAW boost).
        builder.trySet(CaptureRequest.CONTROL_POST_RAW_SENSITIVITY_BOOST, 100)
        if (sel.jpegFormat) {
            builder.set(CaptureRequest.JPEG_QUALITY, 96.toByte())
        }
        return builder.build()
    }

    // ---------------------------------------------------------------------------------------------
    // Preview
    // ---------------------------------------------------------------------------------------------

    private fun previewListener(reader: ImageReader, generation: Int) = ImageReader.OnImageAvailableListener { _ ->
        if (previewReader !== reader || released) {
            runCatching { reader.acquireLatestImage()?.close() }
            return@OnImageAvailableListener
        }
        val now = System.nanoTime()
        if (previewBusy.get() || now - lastPreviewAt < PREVIEW_MIN_INTERVAL_NS) {
            runCatching { reader.acquireLatestImage()?.close() }
            return@OnImageAvailableListener
        }
        val image = runCatching { reader.acquireLatestImage() }.getOrNull() ?: return@OnImageAvailableListener
        lastPreviewAt = now
        if (!previewBusy.compareAndSet(false, true)) {
            image.close()
            return@OnImageAvailableListener
        }
        val rotation = selection?.capabilities?.sensorOrientation ?: 90
        previewExecutor.execute {
            try {
                if (!released && generation == openGeneration) {
                    val result = PreviewDecoder.decode(image, rotation)
                    if (result != null && !released && generation == openGeneration) {
                        post { listener.onPreviewFrame(result.bitmap) }
                        cameraHandler.post { onPreviewMetering(generation, result.meanLuma) }
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "preview decode failed", t)
            } finally {
                runCatching { image.close() }
                previewBusy.set(false)
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Exposure policy: AE, fixed/manual ISO + auto shutter, manual shutter + auto ISO, or fully manual
    // ---------------------------------------------------------------------------------------------

    private fun setFixedIsoInternal(iso: Int?) {
        if (desiredFixedIso == iso) return
        desiredFixedIso = iso
        updateExposureControls(restart = true)
    }

    private fun setProExposureInternal(config: ProExposureConfig) {
        if (proConfig == config) return
        proConfig = config
        updateExposureControls(restart = true)
    }

    private fun desiredManualIso(): Int? {
        val caps = selection?.capabilities ?: return null
        if (!caps.manualSensorSupported) return null
        desiredFixedIso?.let { return it.coerceIn(isoMin, isoMax) }
        if (!proConfig.enabled) return null
        val requested = proConfig.iso ?: return null
        val values = ProExposurePolicy.isoValues(caps)
        if (values.isEmpty()) return requested.coerceIn(isoMin, isoMax)
        return values.getOrNull(ProExposurePolicy.nearestIsoIndex(values, requested))
    }

    private fun desiredManualShutter(): Long? {
        val caps = selection?.capabilities ?: return null
        if (!caps.manualSensorSupported || !proConfig.enabled) return null
        val requested = proConfig.shutterNs ?: return null
        val values = ProExposurePolicy.shutterValuesNs(caps)
        if (values.isEmpty()) return requested.coerceIn(exposureMinNs, exposureMaxNs)
        return values.getOrNull(ProExposurePolicy.nearestShutterIndex(values, requested))
    }

    private fun hasManualExposure(): Boolean =
        activeManualIso != null || activeManualShutterNs != null

    private fun clampAutoShutterExposure(ns: Long): Long {
        val max = if (proConfig.enabled) exposureMaxNs else minOf(exposureMaxNs, MAX_FIXED_ISO_EXPOSURE_NS)
        return ns.coerceIn(exposureMinNs, max.coerceAtLeast(exposureMinNs))
    }

    private fun initialAutoShutterFor(iso: Int): Long {
        val requested = if (lastAeExposureNs > 0L && lastAeIso > 0) {
            (lastAeExposureNs.toDouble() * lastAeIso / iso).toLong()
        } else {
            START_FIXED_ISO_EXPOSURE_NS * 100L / iso.coerceAtLeast(1)
        }
        return clampAutoShutterExposure(requested)
    }

    private fun initialAutoIso(seed: Int?): Int {
        val caps = selection?.capabilities
        val values = ProExposurePolicy.isoValues(caps)
        val wanted = (seed ?: lastAeIso.takeIf { it > 0 } ?: isoMin).coerceIn(isoMin, isoMax)
        if (values.isEmpty()) return wanted
        return values.getOrNull(ProExposurePolicy.nearestIsoIndex(values, wanted)) ?: wanted
    }

    /**
     * Recompute the two manual values from fixed ISO + pro settings. When one side remains
     * automatic, seed its metering loop from the last AE result or the previous manual value.
     */
    private fun updateExposureControls(restart: Boolean) {
        val previousIso = activeManualIso
        val previousShutter = activeManualShutterNs
        val previousAutoShutter = autoShutterExposureNs
        val previousAutoIso = autoIso
        val newIso = desiredManualIso()
        val newShutter = desiredManualShutter()
        activeManualIso = newIso
        activeManualShutterNs = newShutter

        if (newIso != null && newShutter == null) {
            autoShutterExposureNs = when {
                previousIso != null && previousShutter == null &&
                    previousIso != newIso && previousAutoShutter > 0L ->
                    clampAutoShutterExposure((previousAutoShutter.toDouble() * previousIso / newIso).toLong())
                previousIso == newIso && previousShutter == null && previousAutoShutter > 0L ->
                    clampAutoShutterExposure(previousAutoShutter)
                else -> initialAutoShutterFor(newIso)
            }
        }
        if (newIso == null && newShutter != null) {
            autoIso = when {
                previousIso != null -> initialAutoIso(previousIso)
                previousShutter != null && previousAutoIso > 0 -> initialAutoIso(previousAutoIso)
                else -> initialAutoIso(null)
            }
        }
        publishExposureReadout()
        if (restart) restartPreviewIfActive()
    }

    private fun setFlashModeInternal(mode: FlashMode) {
        if (flashMode == mode) return
        flashMode = mode
        if (!capturing) restartPreviewIfActive()
    }

    /**
     * Flash is only used when the camera has an LED and AE is available. Every manual exposure path
     * owns CONTROL_AE_MODE (OFF), so flash modes are intentionally disabled there.
     */
    private fun effectiveFlashMode(): FlashMode {
        return FlashPolicy.effective(
            requested = flashMode,
            flashAvailable = flashAvailable,
            autoSupported = flashAutoSupported,
            onSupported = flashOnSupported,
            manualExposureActive = hasManualExposure(),
            suppressed = flashSuppressedForCapture,
        )
    }

    private fun flashAeMode(mode: FlashMode): Int = when (mode) {
        FlashMode.AUTO -> CaptureRequest.CONTROL_AE_MODE_ON_AUTO_FLASH
        FlashMode.ON -> CaptureRequest.CONTROL_AE_MODE_ON_ALWAYS_FLASH
        FlashMode.OFF -> CaptureRequest.CONTROL_AE_MODE_ON
    }

    /**
     * Applies the currently chosen exposure to a preview or still request. A request never mixes
     * Camera2 AE with SENSOR_* manual keys: as soon as either value is manual, AE is switched off and
     * the other (automatic) value is supplied by our luminance metering loop.
     */
    private fun applyExposureRequest(builder: CaptureRequest.Builder, flash: FlashMode) {
        val manualIso = activeManualIso
        val manualShutter = activeManualShutterNs
        if (manualIso != null || manualShutter != null) {
            val iso = manualIso
                ?: autoIso.takeIf { it > 0 }
                ?: isoMin.coerceAtLeast(1)
            val exposure = manualShutter
                ?: autoShutterExposureNs.takeIf { it > 0L }
                ?: clampAutoShutterExposure(START_FIXED_ISO_EXPOSURE_NS)
            builder.trySet(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
            builder.trySet(CaptureRequest.SENSOR_SENSITIVITY, iso)
            builder.trySet(CaptureRequest.SENSOR_EXPOSURE_TIME, exposure)
            builder.trySet(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
        } else {
            if (flash != FlashMode.OFF) {
                builder.trySet(CaptureRequest.CONTROL_AE_MODE, flashAeMode(flash))
                builder.trySet(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
            } else {
                builder.trySet(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
            }
            applyAeCompensation(builder)
        }
    }

    private fun applyAeCompensation(builder: CaptureRequest.Builder) {
        if (aeCompStep <= 0f) return
        val ev = if (proConfig.enabled && !proConfig.evAuto) proConfig.ev else 0f
        val raw = (ev / aeCompStep).roundToInt()
        val low = minOf(aeCompMinSteps, aeCompMaxSteps)
        val high = maxOf(aeCompMinSteps, aeCompMaxSteps)
        builder.trySet(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION, raw.coerceIn(low, high))
    }

    private fun setTapFocusEnabledInternal(enabled: Boolean) {
        if (tapFocusEnabled == enabled) return
        tapFocusEnabled = enabled
        if (!enabled) {
            cancelTapFocusResume()
            tapAfRegion = null
            restartPreviewIfActive()
        }
    }

    private fun tapToFocusInternal(normalizedX: Float, normalizedY: Float) {
        if (!tapFocusEnabled || capturing) return
        val camera = cameraDevice ?: return
        val session = captureSession ?: return
        val surface = previewSurface ?: return
        val sel = selection ?: return
        val active = activeArray
        val mode = tapAfMode ?: chooseTapAfMode(availableAfModes)
        if (mode == null || active == null || maxAfRegions <= 0) {
            post { listener.onTapFocusUnavailable("当前镜头不支持点按对焦") }
            return
        }
        tapAfMode = mode
        val region = FocusMapping.focusRegion(
            nx = normalizedX,
            ny = normalizedY,
            sensorOrientation = sel.capabilities.sensorOrientation,
            activeLeft = active.left,
            activeTop = active.top,
            activeWidth = active.width(),
            activeHeight = active.height(),
        )
        tapAfRegion = MeteringRectangle(region[0], region[1], region[2] - region[0], region[3] - region[1], 1000)
        try {
            // Trigger one AF scan, then continue the preview with the tapped mode/region and the
            // trigger back at IDLE. The lens holds the chosen point for a few seconds, then the
            // delayed resume call below returns the session to continuous autofocus.
            val triggerRequest = buildPreviewRequest(camera, surface, sel, afTriggerStart = true)
            session.capture(triggerRequest, previewCaptureCallback, cameraHandler)
            restartPreviewIfActive()
            // Keep the tapped focus distance long enough for composing a shot, then blend back into
            // continuous autofocus, matching the tap-to-focus behaviour of a regular phone camera.
            scheduleTapFocusResume()
        } catch (t: Throwable) {
            Log.w(TAG, "tap-to-focus failed", t)
            tapAfRegion = null
            restartPreviewIfActive()
            post { listener.onTapFocusUnavailable("这个镜头暂时无法在该位置对焦") }
        }
    }

    private fun scheduleTapFocusResume() {
        cancelTapFocusResume()
        val runnable = Runnable {
            tapFocusResumeRunnable = null
            resumeContinuousFocusInternal()
        }
        tapFocusResumeRunnable = runnable
        cameraHandler.postDelayed(runnable, TAP_FOCUS_RESUME_MS)
    }

    private fun cancelTapFocusResume() {
        tapFocusResumeRunnable?.let { cameraHandler.removeCallbacks(it) }
        tapFocusResumeRunnable = null
    }

    private fun resumeContinuousFocusInternal() {
        if (!tapFocusEnabled) return
        if (capturing) {
            scheduleTapFocusResume()
            return
        }
        Log.d(TAG, "tap-to-focus: returning to continuous autofocus")
        tapAfRegion = null
        restartPreviewIfActive()
    }

    private fun prepareExposureForSession() {
        activeManualIso = null
        activeManualShutterNs = null
        autoShutterExposureNs = 0L
        autoIso = 0
        updateExposureControls(restart = false)
    }

    private fun onPreviewMetering(generation: Int, meanLuma: Float) {
        if (generation != openGeneration || capturing) return
        if (meanLuma < 2f) return
        val manualIso = activeManualIso
        val manualShutter = activeManualShutterNs
        when {
            // Manual ISO + automatic shutter (this also covers the legacy fixed-ISO mode).
            manualIso != null && manualShutter == null -> {
                val target = currentTargetLuma()
                val ratio = (target / meanLuma).coerceIn(0.5f, 2.0f)
                val factor = ratio.toDouble().pow(METERING_GAIN).toFloat()
                if (factor in 0.965f..1.035f) return
                val newExposure = clampAutoShutterExposure((autoShutterExposureNs * factor).toLong())
                if (newExposure != autoShutterExposureNs) {
                    autoShutterExposureNs = newExposure
                    publishExposureReadout()
                    restartPreviewIfActive()
                }
            }
            // Automatic ISO + manual shutter: move along the same hardware ISO ticks used by the UI.
            manualIso == null && manualShutter != null -> {
                val caps = selection?.capabilities ?: return
                val values = ProExposurePolicy.isoValues(caps)
                if (values.isEmpty()) return
                val target = currentTargetLuma()
                val ratio = (target / meanLuma).coerceIn(0.5f, 2.0f)
                val factor = ratio.toDouble().pow(METERING_GAIN).toFloat()
                if (factor in 0.965f..1.035f) return
                val raw = (autoIso.coerceAtLeast(isoMin) * factor)
                    .roundToInt().coerceIn(isoMin, isoMax)
                val newIso = values.getOrNull(ProExposurePolicy.nearestIsoIndex(values, raw)) ?: raw
                if (newIso != autoIso) {
                    autoIso = newIso
                    publishExposureReadout()
                    restartPreviewIfActive()
                }
            }
            // Both automatic (Camera2 AE) or both manual: nothing to meter.
            else -> Unit
        }
    }

    private fun currentTargetLuma(): Float =
        ProExposurePolicy.targetPreviewLuma(if (proConfig.enabled && !proConfig.evAuto) proConfig.ev else 0f)

    /** Rounds and posts the exposure actually requested for the next frame. */
    private fun publishExposureReadout() {
        val iso = activeManualIso
            ?: if (activeManualShutterNs != null) autoIso.takeIf { it > 0 } else lastAeIso.takeIf { it > 0 }
        val exposure = activeManualShutterNs
            ?: if (activeManualIso != null) autoShutterExposureNs.takeIf { it > 0L }
            else lastAeExposureNs.takeIf { it > 0L }
        if (iso == publishedIso && exposure == publishedExposureNs) return
        publishedIso = iso ?: 0
        publishedExposureNs = exposure ?: 0L
        val readout = ExposureReadout(iso = iso, exposureTimeNs = exposure)
        post { listener.onExposureReadoutChanged(readout) }
    }

    private fun restartPreviewIfActive() {
        val camera = cameraDevice ?: return
        val session = captureSession ?: return
        val surface = previewSurface ?: return
        val sel = selection ?: return
        try {
            val request = buildPreviewRequest(camera, surface, sel)
            previewRequest = request
            session.setRepeatingRequest(request, previewCaptureCallback, cameraHandler)
        } catch (t: Throwable) {
            Log.w(TAG, "restart preview failed", t)
        }
    }

    private val previewCaptureCallback = object : CameraCaptureSession.CaptureCallback() {
        override fun onCaptureCompleted(
            session: CameraCaptureSession,
            request: CaptureRequest,
            result: TotalCaptureResult,
        ) {
            // Remember the last automatic exposure so switching to fixed ISO starts close to correct.
            lastAeState = result.get(CaptureResult.CONTROL_AE_STATE)
            if (!hasManualExposure()) {
                val exposure = result.get(CaptureResult.SENSOR_EXPOSURE_TIME)
                val iso = result.get(CaptureResult.SENSOR_SENSITIVITY)
                if (exposure != null && exposure > 0L && iso != null && iso > 0) {
                    lastAeExposureNs = exposure
                    lastAeIso = iso
                }
            }
            publishExposureReadout()
            if (awaitingPrecapture) {
                when (val aeState = result.get(CaptureResult.CONTROL_AE_STATE)) {
                    null -> completePrecaptureAndCapture()
                    CaptureResult.CONTROL_AE_STATE_PRECAPTURE -> sawPrecaptureState = true
                    CaptureResult.CONTROL_AE_STATE_CONVERGED,
                    CaptureResult.CONTROL_AE_STATE_LOCKED,
                    CaptureResult.CONTROL_AE_STATE_FLASH_REQUIRED -> {
                        if (sawPrecaptureState ||
                            aeState == CaptureResult.CONTROL_AE_STATE_FLASH_REQUIRED
                        ) {
                            completePrecaptureAndCapture()
                        }
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Still capture
    // ---------------------------------------------------------------------------------------------

    private fun takePictureInternal() {
        if (released) return
        if (capturing) return
        capturing = true
        pendingFrame = null
        pendingResult = null
        usedPrecaptureForShot = false

        val flashForShot = effectiveFlashMode()
        // AUTO only needs the pre-flash metering sequence when AE reports that the scene is too
        // dark without flash. ON always runs it. This mirrors the standard Camera2 flash flow.
        val needsPrecapture = FlashPolicy.needsPrecapture(
            mode = flashForShot,
            flashRequired = lastAeState == CaptureResult.CONTROL_AE_STATE_FLASH_REQUIRED,
        )
        if (flashForShot == FlashMode.OFF || !needsPrecapture) {
            submitStillCapture(flashForShot)
            return
        }
        val camera = cameraDevice
        val session = captureSession
        val surface = previewSurface
        val sel = selection
        if (camera == null || session == null || surface == null || sel == null) {
            failCapture("相机尚未就绪")
            return
        }
        pendingFlashMode = flashForShot
        startFlashPrecapture(camera, session, surface, sel)
    }

    /** Runs Camera2's AE precapture sequence on the preview session before a flash still. */
    private fun startFlashPrecapture(
        camera: CameraDevice,
        session: CameraCaptureSession,
        surface: Surface,
        sel: CameraSelection,
    ) {
        awaitingPrecapture = true
        sawPrecaptureState = false
        cancelPrecaptureTimeout()
        val timeout = Runnable {
            if (!awaitingPrecapture) return@Runnable
            awaitingPrecapture = false
            precaptureTimeout = null
            Log.w(TAG, "flash precapture timed out; this shot will use normal exposure")
            fallbackToNonFlashCapture()
        }
        precaptureTimeout = timeout
        cameraHandler.postDelayed(timeout, AE_PRECAPTURE_TIMEOUT_MS)
        try {
            val trigger = buildPreviewRequest(
                camera = camera,
                surface = surface,
                sel = sel,
                aePrecaptureTrigger = CaptureRequest.CONTROL_AE_PRECAPTURE_TRIGGER_START,
            )
            session.capture(trigger, previewCaptureCallback, cameraHandler)
        } catch (t: Throwable) {
            Log.w(TAG, "flash precapture trigger failed", t)
            awaitingPrecapture = false
            cancelPrecaptureTimeout()
            fallbackToNonFlashCapture()
        }
    }

    private fun completePrecaptureAndCapture() {
        if (!awaitingPrecapture) return
        awaitingPrecapture = false
        cancelPrecaptureTimeout()
        usedPrecaptureForShot = true
        submitStillCapture(pendingFlashMode)
    }

    private fun fallbackToNonFlashCapture() {
        flashSuppressedForCapture = true
        pendingFlashMode = FlashMode.OFF
        usedPrecaptureForShot = false
        restartPreviewIfActive()
        post { listener.onFlashFallback("闪光灯未就绪，这张照片将不使用闪光灯。") }
        submitStillCapture(FlashMode.OFF)
    }

    private fun submitStillCapture(flashForShot: FlashMode) {
        val camera = cameraDevice
        val session = captureSession
        val sel = selection
        if (camera == null || session == null || sel == null) {
            failCapture("相机尚未就绪")
            return
        }
        try {
            val request = buildStillRequest(camera, sel, flashForShot)
            session.capture(request, captureCallback, cameraHandler)
        } catch (e: Exception) {
            Log.e(TAG, "capture failed", e)
            failCapture("无法触发快门：${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun finishFlashCaptureState() {
        awaitingPrecapture = false
        cancelPrecaptureTimeout()
        val needsReset = usedPrecaptureForShot
        usedPrecaptureForShot = false
        pendingFlashMode = FlashMode.OFF
        if (needsReset) {
            resetAePrecapture()
        }
        if (flashSuppressedForCapture) {
            flashSuppressedForCapture = false
            restartPreviewIfActive()
        }
    }

    private fun resetAePrecapture() {
        val camera = cameraDevice ?: return
        val session = captureSession ?: return
        val surface = previewSurface ?: return
        val sel = selection ?: return
        try {
            val cancel = buildPreviewRequest(
                camera = camera,
                surface = surface,
                sel = sel,
                aePrecaptureTrigger = CaptureRequest.CONTROL_AE_PRECAPTURE_TRIGGER_CANCEL,
            )
            session.capture(cancel, null, cameraHandler)
            restartPreviewIfActive()
        } catch (t: Throwable) {
            Log.w(TAG, "flash precapture reset failed", t)
            restartPreviewIfActive()
        }
    }

    private fun cancelPrecaptureTimeout() {
        precaptureTimeout?.let { cameraHandler.removeCallbacks(it) }
        precaptureTimeout = null
    }

    private val captureCallback = object : CameraCaptureSession.CaptureCallback() {
        override fun onCaptureCompleted(
            session: CameraCaptureSession,
            request: CaptureRequest,
            result: TotalCaptureResult,
        ) {
            if (!capturing) return
            pendingResult = result
            tryCompleteCapture()
        }

        override fun onCaptureFailed(
            session: CameraCaptureSession,
            request: CaptureRequest,
            failure: CaptureFailure,
        ) {
            if (!capturing) return
            failCapture("相机拒绝拍照请求（reason=${failure.reason}${if (failure.wasImageCaptured()) "，已产生图像" else ""}）")
        }
    }

    private fun captureListener(reader: ImageReader, generation: Int) = ImageReader.OnImageAvailableListener { _ ->
        if (captureReader !== reader || released) {
            runCatching { reader.acquireNextImage()?.close() }
            return@OnImageAvailableListener
        }
        if (!capturing) {
            runCatching { reader.acquireNextImage()?.close() }
            return@OnImageAvailableListener
        }
        if (generation != openGeneration) {
            runCatching { reader.acquireNextImage()?.close() }
            return@OnImageAvailableListener
        }
        val sel = selection ?: return@OnImageAvailableListener
        val image = runCatching { reader.acquireNextImage() }.getOrNull() ?: return@OnImageAvailableListener
        try {
            if (sel.jpegFormat) {
                val plane = image.planes.firstOrNull() ?: error("JPG 图像没有像素平面")
                val dup = plane.buffer.duplicate()
                val bytes = ByteArray(dup.remaining())
                dup.get(bytes)
                if (bytes.isEmpty()) error("JPG 捕获结果为空")
                pendingFrame = PendingFrame.Jpeg(bytes, sel.captureSize.width, sel.captureSize.height)
            } else {
                val format = sel.rawFormat ?: error("RAW 格式缺失")
                val decoded = RawFrameDecoder.decode(image, format)
                pendingFrame = PendingFrame.Raw(decoded, format)
            }
            tryCompleteCapture()
        } catch (t: Throwable) {
            Log.e(TAG, "decode capture image failed", t)
            failCapture("读取捕获数据失败：${t.message ?: t.javaClass.simpleName}")
        } finally {
            runCatching { image.close() }
        }
    }

    private fun tryCompleteCapture() {
        val frame = pendingFrame ?: return
        val result = pendingResult ?: return
        val sel = selection ?: return
        capturing = false
        pendingFrame = null
        pendingResult = null
        finishFlashCaptureState()
        val payload: CapturePayload = when (frame) {
            is PendingFrame.Raw -> RawCapturePayload(
                width = frame.decoded.width,
                height = frame.decoded.height,
                sensorOrientation = sel.capabilities.sensorOrientation,
                cfaArrangement = sel.capabilities.cfaArrangement,
                characteristics = CameraDetector.characteristicsFor(appContext, sel.cameraId),
                result = result,
                cameraId = sel.cameraId,
                deviceModel = Build.MODEL ?: "Android",
                hardwareLevel = sel.capabilities.hardwareLevel,
                pipeline = CameraPipeline.RAW_DNG,
                samples = frame.decoded.samples,
                rawFormat = frame.format,
                encodingNote = frame.decoded.encodingNote,
            )
            is PendingFrame.Jpeg -> JpegCapturePayload(
                width = frame.width,
                height = frame.height,
                sensorOrientation = sel.capabilities.sensorOrientation,
                cfaArrangement = sel.capabilities.cfaArrangement,
                characteristics = CameraDetector.characteristicsFor(appContext, sel.cameraId),
                result = result,
                cameraId = sel.cameraId,
                deviceModel = Build.MODEL ?: "Android",
                hardwareLevel = sel.capabilities.hardwareLevel,
                pipeline = CameraPipeline.JPG_FALLBACK,
                jpegBytes = frame.bytes,
            )
        }
        post { listener.onCaptureComplete(payload) }
    }

    private fun failCapture(message: String) {
        capturing = false
        pendingFrame = null
        pendingResult = null
        finishFlashCaptureState()
        post { listener.onCaptureFailed(message) }
    }

    // ---------------------------------------------------------------------------------------------
    // Teardown / helpers
    // ---------------------------------------------------------------------------------------------

    private fun closeInternal(notifyClosed: Boolean) {
        openGeneration++
        capturing = false
        pendingFrame = null
        pendingResult = null
        previewRequest = null
        activeManualIso = null
        activeManualShutterNs = null
        autoShutterExposureNs = 0L
        autoIso = 0
        lastAeExposureNs = 0L
        lastAeIso = 0
        lastAeState = null
        publishedExposureNs = 0L
        publishedIso = 0
        tapAfMode = null
        tapAfRegion = null
        cancelTapFocusResume()
        awaitingPrecapture = false
        usedPrecaptureForShot = false
        pendingFlashMode = FlashMode.OFF
        flashSuppressedForCapture = false
        sawPrecaptureState = false
        cancelPrecaptureTimeout()
        flashAvailable = false
        flashAutoSupported = false
        flashOnSupported = false
        activeArray = null
        maxAfRegions = 0
        availableAfModes = IntArray(0)
        val hadSession = captureSession != null || cameraDevice != null
        captureSession?.let { session -> runCatching { session.stopRepeating() }; runCatching { session.close() } }
        captureSession = null
        cameraDevice?.let { runCatching { it.close() } }
        cameraDevice = null
        previewReader?.let { runCatching { it.close() } }
        previewReader = null
        captureReader?.let { runCatching { it.close() } }
        captureReader = null
        previewSurface = null
        captureSurface = null
        selection = null
        if (notifyClosed && hadSession) {
            post { listener.onCameraClosed() }
        }
    }

    private fun chooseAfMode(chars: CameraCharacteristics?): Int {
        if (chars == null) return CaptureRequest.CONTROL_AF_MODE_OFF
        val modes = chars.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES) ?: return CaptureRequest.CONTROL_AF_MODE_OFF
        return when {
            modes.contains(CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE) -> CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
            modes.contains(CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO) -> CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO
            else -> CaptureRequest.CONTROL_AF_MODE_OFF
        }
    }

    private fun chooseTapAfMode(modes: IntArray): Int? = when {
        modes.contains(CaptureRequest.CONTROL_AF_MODE_AUTO) -> CaptureRequest.CONTROL_AF_MODE_AUTO
        modes.contains(CaptureRequest.CONTROL_AF_MODE_MACRO) -> CaptureRequest.CONTROL_AF_MODE_MACRO
        modes.contains(CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE) ->
            CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
        modes.contains(CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO) ->
            CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO
        else -> null
    }

    private fun cameraErrorMessage(error: Int): String = when (error) {
        CameraDevice.StateCallback.ERROR_CAMERA_IN_USE -> "相机正被其他应用占用"
        CameraDevice.StateCallback.ERROR_MAX_CAMERAS_IN_USE -> "已打开过多相机"
        CameraDevice.StateCallback.ERROR_CAMERA_DISABLED -> "系统已禁用相机"
        CameraDevice.StateCallback.ERROR_CAMERA_DEVICE -> "相机设备发生错误"
        CameraDevice.StateCallback.ERROR_CAMERA_SERVICE -> "相机服务发生错误"
        else -> "未知错误($error)"
    }

    private fun postError(message: String) {
        post { listener.onCameraError(message) }
    }

    private fun post(block: () -> Unit) {
        mainHandler.post {
            if (released) return@post
            block()
        }
    }

    private inline fun <T> CaptureRequest.Builder.trySet(key: CaptureRequest.Key<T>, value: T) {
        try {
            set(key, value)
        } catch (_: IllegalArgumentException) {
            // Not every key is accepted by every HAL; capability notes explain missing metadata.
        } catch (_: SecurityException) {
        }
    }

    companion object {
        private const val TAG = "LucidCamera"
        private const val PREVIEW_MIN_INTERVAL_NS = 33_000_000L
        private const val MAX_FIXED_ISO_EXPOSURE_NS = 100_000_000L
        private const val START_FIXED_ISO_EXPOSURE_NS = 10_000_000L
        private const val METERING_GAIN = 0.42
        private const val TAP_FOCUS_RESUME_MS = 3_000L
        private const val AE_PRECAPTURE_TIMEOUT_MS = 2_000L
    }
}
