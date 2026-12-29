package com.example.lucid400.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageFormat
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
import android.hardware.camera2.params.SessionConfiguration
import android.media.Image
import android.media.ImageReader
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Log
import android.view.Surface
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.pow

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

    private var capturing = false
    private var pendingFrame: PendingFrame? = null
    private var pendingResult: TotalCaptureResult? = null

    // Fixed-ISO mode: AE is switched off, sensitivity is locked to the film's ISO, and only the
    // exposure time is metered from preview luminance. desiredFixedIso is kept even while closed.
    private var desiredFixedIso: Int? = null
    private var activeFixedIso: Int? = null
    private var manualExposureNs = 0L
    private var lastAeExposureNs = 0L
    private var lastAeIso = 0
    private var isoMin = 100
    private var isoMax = 3200
    private var exposureMinNs = 100_000L
    private var exposureMaxNs = MAX_FIXED_ISO_EXPOSURE_NS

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
        runCatching {
            val chars = manager.getCameraCharacteristics(cameraId)
            val range = chars.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
            if (range != null && range.lower > 0 && range.upper > range.lower) {
                exposureMinNs = range.lower
                exposureMaxNs = minOf(range.upper, MAX_FIXED_ISO_EXPOSURE_NS).coerceAtLeast(exposureMinNs)
            }
        }
        activeFixedIso = null
        manualExposureNs = 0L
        lastAeExposureNs = 0L
        lastAeIso = 0
        selectedAfMode = chooseAfMode(
            runCatching { manager.getCameraCharacteristics(cameraId) }.getOrNull()
        )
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
                        prepareFixedIsoForSession()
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

    private fun buildPreviewRequest(camera: CameraDevice, surface: Surface, sel: CameraSelection): CaptureRequest {
        val builder = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
        builder.addTarget(surface)
        builder.set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
        builder.trySet(CaptureRequest.CONTROL_AF_MODE, if (selectedAfMode != CaptureRequest.CONTROL_AF_MODE_OFF) selectedAfMode else CaptureRequest.CONTROL_AF_MODE_OFF)
        val fixedIso = activeFixedIso
        if (fixedIso != null && manualExposureNs > 0L) {
            builder.trySet(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
            builder.trySet(CaptureRequest.SENSOR_SENSITIVITY, fixedIso)
            builder.trySet(CaptureRequest.SENSOR_EXPOSURE_TIME, manualExposureNs)
        } else {
            builder.trySet(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
        }
        builder.trySet(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE, CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_OFF)
        if (sel.capabilities.cfaArrangement >= 0 && sel.rawFormat != null) {
            builder.trySet(CaptureRequest.NOISE_REDUCTION_MODE, CaptureRequest.NOISE_REDUCTION_MODE_OFF)
            builder.trySet(CaptureRequest.EDGE_MODE, CaptureRequest.EDGE_MODE_OFF)
        }
        return builder.build()
    }

    private fun buildStillRequest(camera: CameraDevice, sel: CameraSelection): CaptureRequest {
        val builder = camera.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE)
        builder.addTarget(captureSurface ?: error("缺少拍照输出 Surface"))
        builder.set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
        builder.trySet(CaptureRequest.CONTROL_AF_MODE, selectedAfMode)
        val fixedIso = activeFixedIso
        if (fixedIso != null && manualExposureNs > 0L) {
            builder.trySet(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
            builder.trySet(CaptureRequest.SENSOR_SENSITIVITY, fixedIso)
            builder.trySet(CaptureRequest.SENSOR_EXPOSURE_TIME, manualExposureNs)
        } else {
            builder.trySet(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
        }
        builder.trySet(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION, 0)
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
    // Fixed-ISO auto-shutter metering
    // ---------------------------------------------------------------------------------------------

    private fun setFixedIsoInternal(iso: Int?) {
        desiredFixedIso = iso
        val caps = selection?.capabilities
        val previous = activeFixedIso
        val previousExposure = manualExposureNs
        val newActive = if (iso != null && caps?.manualSensorSupported == true && cameraDevice != null) {
            iso.coerceIn(isoMin, isoMax)
        } else null
        if (newActive == null) {
            activeFixedIso = null
            manualExposureNs = 0L
            // Returning to auto AE: restart preview so the camera resumes its own metering.
            if (previous != null) restartPreviewIfActive()
            return
        }
        if (newActive == previous) return
        activeFixedIso = newActive
        manualExposureNs = clampExposure(
            when {
                previous != null && previousExposure > 0L ->
                    (previousExposure.toDouble() * previous / newActive).toLong()
                lastAeExposureNs > 0L && lastAeIso > 0 ->
                    (lastAeExposureNs.toDouble() * lastAeIso / newActive).toLong()
                else -> (START_FIXED_ISO_EXPOSURE_NS * 100L / newActive)
            }
        )
        restartPreviewIfActive()
    }

    private fun prepareFixedIsoForSession() {
        val target = desiredFixedIso
        val caps = selection?.capabilities
        if (target == null || caps == null || !caps.manualSensorSupported) {
            activeFixedIso = null
            manualExposureNs = 0L
            return
        }
        val iso = target.coerceIn(isoMin, isoMax)
        activeFixedIso = iso
        val initial = if (lastAeExposureNs > 0L && lastAeIso > 0) {
            (lastAeExposureNs.toDouble() * lastAeIso / iso).toLong()
        } else {
            START_FIXED_ISO_EXPOSURE_NS * 100L / iso
        }
        manualExposureNs = clampExposure(initial)
    }

    private fun onPreviewMetering(generation: Int, meanLuma: Float) {
        if (generation != openGeneration || activeFixedIso == null || capturing) return
        if (meanLuma < 2f) return
        // Auto-shutter only: scale exposure time toward a mid-grey preview luminance. The ISO is
        // never changed here, so the saved frame stays aligned with the selected film stock.
        val ratio = (TARGET_PREVIEW_LUMA / meanLuma).coerceIn(0.5f, 2.0f)
        val factor = ratio.toDouble().pow(METERING_GAIN).toFloat()
        if (factor in 0.965f..1.035f) return
        val newExposure = clampExposure((manualExposureNs * factor).toLong())
        if (newExposure != manualExposureNs) {
            manualExposureNs = newExposure
            restartPreviewIfActive()
        }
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

    private fun clampExposure(ns: Long): Long = ns.coerceIn(exposureMinNs, exposureMaxNs)

    private val previewCaptureCallback = object : CameraCaptureSession.CaptureCallback() {
        override fun onCaptureCompleted(
            session: CameraCaptureSession,
            request: CaptureRequest,
            result: TotalCaptureResult,
        ) {
            // Remember the last automatic exposure so switching to fixed ISO starts close to correct.
            if (activeFixedIso == null) {
                val exposure = result.get(CaptureResult.SENSOR_EXPOSURE_TIME)
                val iso = result.get(CaptureResult.SENSOR_SENSITIVITY)
                if (exposure != null && exposure > 0L && iso != null && iso > 0) {
                    lastAeExposureNs = exposure
                    lastAeIso = iso
                }
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Still capture
    // ---------------------------------------------------------------------------------------------

    private fun takePictureInternal() {
        if (released) return
        val camera = cameraDevice
        val session = captureSession
        val sel = selection
        if (camera == null || session == null || sel == null) {
            post { listener.onCaptureFailed("相机尚未就绪") }
            return
        }
        if (capturing) return
        capturing = true
        pendingFrame = null
        pendingResult = null
        try {
            val request = buildStillRequest(camera, sel)
            session.capture(request, captureCallback, cameraHandler)
        } catch (e: Exception) {
            capturing = false
            pendingFrame = null
            pendingResult = null
            Log.e(TAG, "capture failed", e)
            post { listener.onCaptureFailed("无法触发快门：${e.message ?: e.javaClass.simpleName}") }
        }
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
        activeFixedIso = null
        manualExposureNs = 0L
        lastAeExposureNs = 0L
        lastAeIso = 0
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
        private const val TARGET_PREVIEW_LUMA = 112f
        private const val METERING_GAIN = 0.42
    }
}
