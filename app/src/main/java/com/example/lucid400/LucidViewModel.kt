package com.example.lucid400

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.IntentSender
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lucid400.audio.ShutterSound
import com.example.lucid400.camera.CameraController
import com.example.lucid400.camera.CameraDetector
import com.example.lucid400.camera.CameraPipeline
import com.example.lucid400.camera.CapturePayload
import com.example.lucid400.camera.CropLensCatalog
import com.example.lucid400.camera.DeviceCapabilities
import com.example.lucid400.camera.DeviceOrientationTracker
import com.example.lucid400.camera.ExposureReadout
import com.example.lucid400.camera.LensOption
import com.example.lucid400.camera.ProExposurePolicy
import com.example.lucid400.camera.ProExposureState
import com.example.lucid400.camera.captureResultExposureTimeNs
import com.example.lucid400.camera.captureResultIso
import com.example.lucid400.camera.captureResultExposureLabel
import com.example.lucid400.data.MediaRepository
import com.example.lucid400.data.PhotoRecord
import com.example.lucid400.data.toCompactJson
import com.example.lucid400.film.DevelopOptions
import com.example.lucid400.film.DigitalCrop
import com.example.lucid400.film.FilmDevelopPipeline
import com.example.lucid400.film.FilmMath
import com.example.lucid400.model.FilmAspect
import com.example.lucid400.model.FlashMode
import com.example.lucid400.model.SettingsState
import com.example.lucid400.model.SettingsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.ArrayDeque

/** Maximum number of frames owned by the develop queue (one developing + up to three waiting). */
const val MAX_PENDING_FRAMES = 4

enum class CapturePhase { IDLE, CAPTURING }

data class UiNotice(
    val message: String,
    val isError: Boolean = false,
    val id: Long = System.nanoTime(),
)

/** A system delete-confirmation request raised when MediaStore will not delete directly. */
data class PendingDeleteRequest(
    val intentSender: IntentSender,
    val photoCount: Int,
    val id: Long = System.nanoTime(),
)

/** Live view of the frame currently being developed, shown on the Album overview page. */
data class DevelopingJobUi(
    val id: Long,
    val filmId: String,
    val filmName: String,
    val thumbnail: Bitmap?,
    val progress: Float,
    val stage: String,
)

data class CameraUiState(
    val settings: SettingsState = SettingsState(),
    val phase: CapturePhase = CapturePhase.IDLE,
    val capabilities: DeviceCapabilities? = null,
    val lenses: List<LensOption> = emptyList(),
    val permissionGranted: Boolean = false,
    val detectionInProgress: Boolean = false,
    val cameraOpening: Boolean = false,
    val cameraOpen: Boolean = false,
    val cameraError: String? = null,
    /** One-time first-run hint: long-press the top-left Lucid-400 wordmark to open Settings. */
    val showOnboarding: Boolean = false,
    /** One-time highlights after installing or updating to a new version code. */
    val showWhatsNew: Boolean = false,
    val versionName: String = "",
    /** Currently developing frame; null when the queue is idle. */
    val developing: DevelopingJobUi? = null,
    /** Frames waiting behind the one being developed (does not include the active job). */
    val queuedJobs: Int = 0,
    val gallery: List<PhotoRecord> = emptyList(),
    /** Number of frames captured/queued so far; also drives the next frame number. */
    val exposureCount: Int = 0,
    val notice: UiNotice? = null,
    /** In-memory professional exposure choices; reset when pro mode is turned off. */
    val proExposure: ProExposureState = ProExposureState(),
    /** Live ISO / shutter values reported by Camera2 or the software metering loops. */
    val exposureReadout: ExposureReadout = ExposureReadout(),
    /** Id of the native or cropped focal option currently selected. */
    val selectedLensId: String? = null,
    /** One-shot system delete request for the host activity to launch. */
    val pendingDeleteRequest: PendingDeleteRequest? = null,
) {
    /** True only while the camera is actually taking a still. Develop time never sets this. */
    val isBusy: Boolean get() = phase == CapturePhase.CAPTURING
    val pendingCount: Int get() = queuedJobs + if (developing != null) 1 else 0
    /** Shooting stays available while previous frames develop, until the safety queue is full. */
    val canShoot: Boolean
        get() = phase == CapturePhase.IDLE && cameraOpen && !cameraOpening && pendingCount < MAX_PENDING_FRAMES
}

class LucidViewModel(application: Application) : AndroidViewModel(application) {
    private data class PendingJob(
        val id: Long,
        val payload: CapturePayload,
        val options: DevelopOptions,
        val exposureLabel: String,
        val caps: DeviceCapabilities,
        val thumbnail: Bitmap?,
        val frameNumber: Int,
        val seed: Int,
        val capturedAt: Long,
        val cameraModel: String,
        val lensLabel: String,
        val focalLengthMm: Float?,
    )

    private val app: Application = application
    private val store = SettingsStore(app)
    private val prefs = app.getSharedPreferences(SettingsStore.PREFS_NAME, Context.MODE_PRIVATE)
    private val appPackageInfo = runCatching { app.packageManager.getPackageInfo(app.packageName, 0) }.getOrNull()
    private val currentVersionCode: Int = appPackageInfo?.longVersionCode?.toInt() ?: 0
    private val currentVersionName: String = appPackageInfo?.versionName ?: "1.2.4"
    private val repository = MediaRepository(app)
    private val pipeline = FilmDevelopPipeline(app)
    private val sound = ShutterSound(app)
    private val orientationTracker = DeviceOrientationTracker(app) { degrees ->
        deviceRotationDegrees = degrees
    }

    @Volatile
    private var deviceRotationDegrees: Int = 0
    // Deliberately in-memory only: a cold start always defaults to the main lens. Within one app
    // process the user's explicit lens switch is remembered while backgrounding/resuming.
    private var preferredLensId: String? = null
    private var preferredLensOptionId: String? = null
    private var nativeLenses: List<LensOption> = emptyList()
    private var captureDeviceRotationDegrees: Int = 0
    private var lastFixedIsoNoticeKey: String? = null
    private var galleryRefreshJob: Job? = null
    private val recentlySaved = LinkedHashMap<Uri, Long>()
    private var pendingDeletePhotoCount: Int = 0

    // Serial develop queue; all mutations happen on the main dispatcher. Pipeline progress updates are
    // the only background writes and use StateFlow.update (atomic copy).
    private val developQueue = ArrayDeque<PendingJob>()
    private var developWorker: Job? = null
    private var nextJobId = 1L

    private val _ui = MutableStateFlow(
        CameraUiState(
            settings = store.load(),
            permissionGranted = hasPermission(),
            exposureCount = prefs.getInt(KEY_EXPOSURE_COUNT, 0),
            showOnboarding = !prefs.getBoolean(KEY_ONBOARDING_SEEN, false),
            showWhatsNew = prefs.getInt(KEY_WHATS_NEW_SEEN_VERSION, 0) < currentVersionCode,
            versionName = currentVersionName,
        )
    )
    val ui: StateFlow<CameraUiState> = _ui.asStateFlow()

    private val _preview = MutableStateFlow<Bitmap?>(null)
    val preview: StateFlow<Bitmap?> = _preview.asStateFlow()

    private var hostStarted = false
    private var cameraScreenActive = true

    private val cameraListener = object : CameraController.Listener {
        override fun onCameraOpening(cameraId: String) {
            _ui.update {
                it.copy(
                    cameraOpening = true,
                    cameraOpen = false,
                    cameraError = null,
                    exposureReadout = ExposureReadout(),
                )
            }
        }

        override fun onCameraOpened(capabilities: DeviceCapabilities) {
            val before = _ui.value
            val activeOption = before.lenses.firstOrNull {
                it.id == before.selectedLensId && it.cameraId == capabilities.cameraId
            } ?: before.lenses.firstOrNull { !it.isCrop && it.cameraId == capabilities.cameraId }
            val pro = ProExposurePolicy.sanitize(_ui.value.proExposure, _ui.value.settings, capabilities)
            _ui.update {
                it.copy(
                    cameraOpen = true,
                    cameraOpening = false,
                    cameraError = null,
                    capabilities = capabilities,
                    selectedLensId = activeOption?.id ?: it.selectedLensId,
                    proExposure = pro,
                    exposureReadout = ExposureReadout(),
                )
            }
            val state = _ui.value
            if (state.selectedLensId != null) preferredLensOptionId = state.selectedLensId
            cameraController.setFixedIso(if (state.settings.fixedIso) state.settings.film.iso else null)
            cameraController.setProExposure(ProExposurePolicy.toConfig(pro, state.settings.proMode))
            cameraController.setTapFocusEnabled(state.settings.tapFocusEnabled)
            cameraController.setFlashMode(state.settings.flashMode)
            val notice = fixedIsoNotice(state.settings, capabilities)
            val noticeKey = "${capabilities.cameraId}:${state.settings.film.id}:${state.settings.fixedIso}"
            if (notice != null && noticeKey != lastFixedIsoNoticeKey) {
                lastFixedIsoNoticeKey = noticeKey
                _ui.update { it.copy(notice = notice) }
            }
        }

        override fun onCameraClosed() {
            _preview.value = null
            _ui.update {
                it.copy(
                    cameraOpen = false,
                    cameraOpening = false,
                    exposureReadout = ExposureReadout(),
                )
            }
        }

        override fun onCameraError(message: String) {
            Log.w(TAG, "camera error: $message")
            _preview.value = null
            _ui.update {
                it.copy(
                    cameraOpen = false,
                    cameraOpening = false,
                    cameraError = message,
                    exposureReadout = ExposureReadout(),
                )
            }
        }

        override fun onPreviewFrame(bitmap: Bitmap) {
            val state = _ui.value
            // Publish frames only while the finder is showing live. During still capture or while
            // the camera is being switched, skip bitmap churn; processing does not stop the feed.
            if (state.cameraOpen && state.phase == CapturePhase.IDLE) _preview.value = bitmap
        }

        override fun onCaptureComplete(payload: CapturePayload) {
            handleCaptureComplete(payload)
        }

        override fun onCaptureFailed(message: String) {
            _ui.update {
                it.copy(
                    phase = CapturePhase.IDLE,
                    notice = UiNotice("拍摄失败：$message", isError = true),
                )
            }
        }

        override fun onTapFocusUnavailable(message: String) {
            _ui.update { it.copy(notice = UiNotice(message, isError = true)) }
        }

        override fun onFlashFallback(message: String) {
            _ui.update { it.copy(notice = UiNotice(message, isError = true)) }
        }

        override fun onExposureReadoutChanged(readout: ExposureReadout) {
            _ui.update { it.copy(exposureReadout = readout) }
        }
    }

    private val cameraController: CameraController = CameraController(app, cameraListener)

    init {
        refreshGallery()
    }

    // ---------------------------------------------------------------------------------------------
    // Host lifecycle / camera opening
    // ---------------------------------------------------------------------------------------------

    fun onHostStart() {
        hostStarted = true
        orientationTracker.start()
        deviceRotationDegrees = orientationTracker.rotationDegrees
        val permission = hasPermission()
        _ui.update { it.copy(permissionGranted = permission) }
        if (permission) openCameraIfNeeded()
    }

    fun onHostStop() {
        hostStarted = false
        orientationTracker.stop()
        closeCameraNow()
    }

    fun onCameraScreenVisible(visible: Boolean) {
        cameraScreenActive = visible
        if (visible) {
            val permission = hasPermission()
            _ui.update { it.copy(permissionGranted = permission) }
            if (permission) openCameraIfNeeded()
        } else {
            closeCameraNow()
        }
    }

    fun onPermissionResult(granted: Boolean) {
        _ui.update { it.copy(permissionGranted = granted, cameraError = if (granted) null else it.cameraError) }
        if (granted) openCameraIfNeeded() else closeCameraNow()
    }

    private fun openCameraIfNeeded() {
        if (!hostStarted || !cameraScreenActive) return
        if (!hasPermission()) {
            _ui.update { it.copy(permissionGranted = false) }
            return
        }
        val state = _ui.value
        if (state.cameraOpen || state.cameraOpening || state.detectionInProgress) return
        val caps = state.capabilities
        if (caps != null) {
            _ui.update { it.copy(cameraOpening = true, cameraError = null) }
            cameraController.open(caps.cameraId)
        } else {
            detectCapabilitiesAndOpen()
        }
    }

    private fun detectCapabilitiesAndOpen() {
        if (_ui.value.detectionInProgress) return
        _ui.update { it.copy(detectionInProgress = true, cameraError = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { CameraDetector.detect(app, preferredLensId) }
            val caps = result.selection?.capabilities
            nativeLenses = result.lenses
            _ui.update { state ->
                val expanded = CropLensCatalog.expand(result.lenses, state.settings.cropLensesEnabled)
                val preferred = preferredLensOptionId?.let { id -> expanded.firstOrNull { it.id == id } }
                val selected = preferred?.takeIf { it.cameraId == caps?.cameraId }
                    ?: expanded.firstOrNull { !it.isCrop && it.cameraId == caps?.cameraId }
                state.copy(
                    detectionInProgress = false,
                    capabilities = caps,
                    lenses = expanded,
                    selectedLensId = selected?.id,
                    cameraError = result.error ?: if (caps == null) "未检测到可用的后置摄像头" else null,
                    cameraOpening = false,
                )
            }
            if (caps != null) preferredLensOptionId = _ui.value.selectedLensId
            if (caps != null && hostStarted && cameraScreenActive && hasPermission()) {
                _ui.update { it.copy(cameraOpening = true, cameraError = null) }
                cameraController.open(caps.cameraId)
            }
        }
    }

    fun retryCamera() {
        if (!hasPermission()) return
        val state = _ui.value
        if (state.isBusy || state.detectionInProgress) return
        val caps = state.capabilities
        if (caps == null) {
            detectCapabilitiesAndOpen()
        } else {
            _preview.value = null
            _ui.update {
                it.copy(
                    cameraOpen = false,
                    cameraOpening = true,
                    cameraError = null,
                    exposureReadout = ExposureReadout(),
                )
            }
            cameraController.open(caps.cameraId)
        }
    }

    /**
     * Switch either to another native Camera2 lens or to a software crop of one. Crops of the
     * currently open camera switch instantly; a different source camera is opened first.
     */
    fun switchLens(lens: LensOption) {
        if (!hostStarted || !cameraScreenActive || !hasPermission()) return
        val state = _ui.value
        if (state.isBusy || state.detectionInProgress || state.cameraOpening) return
        val caps = lens.capabilities ?: return
        if (!lens.eligible) return
        val sameCamera = caps.cameraId == state.capabilities?.cameraId
        preferredLensId = lens.cameraId
        preferredLensOptionId = lens.id
        if (sameCamera) {
            _ui.update { it.copy(selectedLensId = lens.id, notice = null) }
            return
        }
        _preview.value = null
        _ui.update {
            it.copy(
                capabilities = caps,
                cameraOpen = false,
                cameraOpening = true,
                cameraError = null,
                notice = null,
                selectedLensId = lens.id,
                exposureReadout = ExposureReadout(),
            )
        }
        // open() tears down the previous session on the camera thread; queued develop jobs keep
        // running independently in viewModelScope.
        cameraController.open(lens.cameraId)
    }

    /** Keep the selected focal option valid after the crop setting or the lens list changes. */
    private fun refreshLensesForCropSetting(
        state: CameraUiState,
        settings: SettingsState,
    ): Pair<List<LensOption>, String?> {
        val expanded = CropLensCatalog.expand(nativeLenses, settings.cropLensesEnabled)
        val current = state.lenses.firstOrNull { it.id == state.selectedLensId }
        val stillThere = expanded.any { it.id == state.selectedLensId }
        val selectedId = when {
            stillThere -> state.selectedLensId
            else -> {
                val sourceCamera = current?.cameraId ?: state.capabilities?.cameraId
                expanded.firstOrNull { !it.isCrop && it.cameraId == sourceCamera }?.id
                    ?: expanded.firstOrNull { it.cameraId == state.capabilities?.cameraId }?.id
                    ?: state.selectedLensId
            }
        }
        return expanded to selectedId
    }

    private fun closeCameraNow() {
        _preview.value = null
        val state = _ui.value
        if (state.cameraOpen || state.cameraOpening) {
            cameraController.close()
            _ui.update {
                it.copy(cameraOpen = false, cameraOpening = false, exposureReadout = ExposureReadout())
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Capture: camera work is short, develop work is queued and never blocks the next shot
    // ---------------------------------------------------------------------------------------------

    fun onShutterPressed() {
        val state = _ui.value
        if (!state.canShoot) return
        captureDeviceRotationDegrees = deviceRotationDegrees
        _ui.update { it.copy(phase = CapturePhase.CAPTURING, notice = null) }
        // Sound and capture request happen immediately on pointer-down.
        sound.playShutter(state.settings.shutterSound)
        cameraController.takePicture()
    }

    fun tapToFocus(normalizedX: Float, normalizedY: Float) {
        val state = _ui.value
        if (!state.settings.tapFocusEnabled || !state.cameraOpen || state.phase != CapturePhase.IDLE) return
        if (state.capabilities?.afRegionsSupported != true) return
        cameraController.tapToFocus(normalizedX, normalizedY)
    }

    fun cycleFlashMode() {
        val state = _ui.value
        if (state.isBusy) return
        val caps = state.capabilities
        if (caps?.flashAvailable != true) return
        if (state.settings.fixedIso && caps.manualSensorSupported) {
            _ui.update {
                it.copy(notice = UiNotice("固定 ISO 开启时无法使用闪光灯，请先关闭固定 ISO。", isError = true))
            }
            return
        }
        updateSettings { it.copy(flashMode = it.flashMode.next()) }
    }

    private fun handleCaptureComplete(payload: CapturePayload) {
        val state = _ui.value
        if (state.phase != CapturePhase.CAPTURING) return
        val caps = state.capabilities
        if (caps == null) {
            _ui.update { it.copy(phase = CapturePhase.IDLE, notice = UiNotice("能力信息丢失，无法处理这张照片", true)) }
            return
        }
        val settingsSnapshot = state.settings
        val capturedAt = System.currentTimeMillis()
        val frameNumber = state.exposureCount + 1
        val seed = ((capturedAt xor (capturedAt ushr 32)) and 0x7FFFFFFFL).toInt()
        val selectedLens = state.lenses.firstOrNull { it.id == state.selectedLensId }
            ?: state.lenses.firstOrNull { !it.isCrop && it.cameraId == caps.cameraId }
        val cropFactor = selectedLens?.cropFactor?.takeIf { it.isFinite() && it >= 1f } ?: 1f
        val mirrorFront = settingsSnapshot.mirrorFrontCamera && caps.isFrontFacing
        val options = DevelopOptions.from(
            settings = settingsSnapshot,
            seed = seed,
            frameNumber = frameNumber,
            capturedAt = capturedAt,
            deviceRotationDegrees = captureDeviceRotationDegrees,
            isFrontFacing = caps.isFrontFacing,
            mirrorHorizontal = mirrorFront,
            cropFactor = cropFactor,
        )
        val exposureLabel = captureResultExposureLabel(payload.result)
        val captureRotation = FilmMath.captureRotationDegrees(
            caps.sensorOrientation, captureDeviceRotationDegrees, caps.isFrontFacing
        )
        val rotationDelta = ((captureRotation - caps.sensorOrientation) % 360 + 360) % 360
        val landscapeOutput = captureRotation == 0 || captureRotation == 180
        val thumbnail = makeJobThumbnail(
            _preview.value, rotationDelta, settingsSnapshot.aspect, landscapeOutput, cropFactor,
            mirrorHorizontal = mirrorFront,
        )
        val modelName = buildString {
            val maker = caps.manufacturer.trim()
            val model = payload.deviceModel.trim()
            if (maker.isNotEmpty() && !model.startsWith(maker, ignoreCase = true)) append(maker).append(' ')
            append(model)
        }.trim().ifEmpty { caps.model }
        val job = PendingJob(
            id = nextJobId++,
            payload = payload,
            options = options,
            exposureLabel = exposureLabel,
            caps = caps,
            thumbnail = thumbnail,
            frameNumber = frameNumber,
            seed = seed,
            capturedAt = capturedAt,
            cameraModel = modelName,
            lensLabel = selectedLens?.lensLabel ?: caps.lensLabel,
            focalLengthMm = selectedLens?.focalLengthMm ?: caps.focalLengthMm,
        )
        // Immediately free the camera for the next shot; only the serial develop queue remains busy.
        _ui.update {
            it.copy(
                phase = CapturePhase.IDLE,
                exposureCount = it.exposureCount + 1,
                notice = null,
            )
        }
        prefs.edit().putInt(KEY_EXPOSURE_COUNT, _ui.value.exposureCount).apply()
        developQueue.addLast(job)
        pumpDevelopQueue()
    }

    private fun pumpDevelopQueue() {
        if (developWorker?.isActive == true) {
            _ui.update { it.copy(queuedJobs = developQueue.size) }
            return
        }
        val next = developQueue.pollFirst()
        if (next == null) {
            _ui.update { it.copy(developing = null, queuedJobs = 0) }
            return
        }
        _ui.update {
            it.copy(
                developing = DevelopingJobUi(
                    id = next.id,
                    filmId = next.options.film.id,
                    filmName = next.options.film.label,
                    thumbnail = next.thumbnail,
                    progress = 0.02f,
                    stage = "装入暗盒 · 等待冲洗",
                ),
                queuedJobs = developQueue.size,
            )
        }
        developWorker = viewModelScope.launch {
            try {
                processJob(next)
            } finally {
                developWorker = null
                if (isActive) {
                    pumpDevelopQueue()
                } else {
                    developQueue.clear()
                }
            }
        }
    }

    private suspend fun processJob(job: PendingJob) {
        var tempDng: File? = null
        try {
            val output = withContext(Dispatchers.Default) {
                pipeline.develop(job.payload, job.options) { update ->
                    _ui.update { current ->
                        val developing = current.developing
                        if (developing != null && developing.id == job.id) {
                            current.copy(
                                developing = developing.copy(
                                    progress = update.fraction.coerceIn(0f, 1f),
                                    stage = update.stage,
                                )
                            )
                        } else current
                    }
                }
            }
            tempDng = output.dngTempFile
            val draft = PhotoRecord(
                filmId = job.options.film.id,
                filmName = job.options.film.label,
                capturedAt = job.capturedAt,
                width = output.width,
                height = output.height,
                aspect = job.options.aspect.label,
                pipeline = output.report.pipeline.name,
                cameraModel = job.cameraModel,
                lensLabel = job.lensLabel,
                exposureLabel = job.exposureLabel,
                focalLengthMm = job.focalLengthMm,
                aperture = job.caps.aperture,
                presetVersion = job.options.film.version,
                seed = job.seed,
                warnings = output.report.warnings,
                reportJson = output.report.toCompactJson(),
                iso = captureResultIso(job.payload.result),
                exposureTimeNs = captureResultExposureTimeNs(job.payload.result),
            )
            val saved = withContext(Dispatchers.IO) { repository.savePhoto(output.jpegBytes, tempDng, draft) }
            tempDng = null
            val notice = warningNotice(saved, output.report.pipeline)
            _ui.update { current ->
                current.copy(
                    gallery = listOf(saved) + current.gallery.filterNot { it.uri == saved.uri },
                    notice = notice ?: current.notice,
                )
            }
            recentlySaved[saved.uri] = System.currentTimeMillis()
            refreshGallery(force = true)
        } catch (t: Throwable) {
            runCatching { tempDng?.delete() }
            if (t is CancellationException) throw t
            Log.e(TAG, "develop/save failed", t)
            _ui.update {
                it.copy(notice = UiNotice("冲洗失败：${t.message ?: t.javaClass.simpleName}", isError = true))
            }
        }
    }

    private fun warningNotice(saved: PhotoRecord, pipeline: CameraPipeline): UiNotice? {
        if (pipeline == CameraPipeline.JPG_FALLBACK) return null
        return saved.warnings.firstOrNull()?.let { warning ->
            UiNotice("成片已保存，但 ${warning}", isError = true)
        }
    }

    /**
     * Cheap in-memory thumbnail for the "developing" panel, taken from the last viewfinder frame and
     * rotated/cropped to the orientation and aspect the final JPEG will have.
     */
    private fun makeJobThumbnail(
        preview: Bitmap?,
        rotationDelta: Int,
        aspect: FilmAspect,
        landscapeOutput: Boolean,
        cropFactor: Float,
        mirrorHorizontal: Boolean = false,
    ): Bitmap? {
        val source = preview?.takeIf { !it.isRecycled } ?: return null
        return runCatching {
            val delta = ((rotationDelta % 360) + 360) % 360
            val rotated = if (delta == 0) source else Bitmap.createBitmap(
                source, 0, 0, source.width, source.height,
                Matrix().apply { postRotate(delta.toFloat()) }, true,
            )
            val w = rotated.width
            val h = rotated.height
            val targetAspect = if (landscapeOutput) aspect.ratio else 1f / aspect.ratio
            val focal = DigitalCrop.region(w, h, cropFactor)
            val finalRegion = DigitalCrop.aspectRegion(focal.width, focal.height, targetAspect)
            val cropX = focal.x + finalRegion.x
            val cropY = focal.y + finalRegion.y
            val cropW = finalRegion.width
            val cropH = finalRegion.height
            val cropped = Bitmap.createBitmap(rotated, cropX, cropY, cropW, cropH)
            val mirrored = if (mirrorHorizontal) {
                Bitmap.createBitmap(
                    cropped, 0, 0, cropped.width, cropped.height,
                    Matrix().apply { postScale(-1f, 1f) }, true,
                )
            } else cropped
            val maxDim = maxOf(cropW, cropH)
            if (maxDim > 360) {
                val scale = 360f / maxDim
                Bitmap.createScaledBitmap(
                    mirrored,
                    (cropW * scale).toInt().coerceAtLeast(1),
                    (cropH * scale).toInt().coerceAtLeast(1),
                    true,
                )
            } else mirrored
        }.getOrNull()
    }

    // ---------------------------------------------------------------------------------------------
    // Settings / gallery
    // ---------------------------------------------------------------------------------------------

    fun updateSettings(transform: (SettingsState) -> SettingsState) {
        val state = _ui.value
        if (state.isBusy) return
        val transformed = transform(state.settings)
        val newSettings = transformed.copy(
            selectedFilmId = if (com.example.lucid400.model.FilmCatalog.exists(transformed.selectedFilmId)) {
                transformed.selectedFilmId
            } else state.settings.selectedFilmId,
        )
        val fixedIsoEffective = newSettings.fixedIso && state.capabilities?.manualSensorSupported == true
        val forcedFlashOff = fixedIsoEffective && newSettings.flashMode != FlashMode.OFF
        val settingsToSave = newSettings.copy(
            flashMode = if (fixedIsoEffective) FlashMode.OFF else newSettings.flashMode,
        )
        store.save(settingsToSave)

        val fixedIsoRelevant = state.settings.fixedIso != settingsToSave.fixedIso ||
            state.settings.selectedFilmId != settingsToSave.selectedFilmId
        if (fixedIsoRelevant) {
            cameraController.setFixedIso(if (settingsToSave.fixedIso) settingsToSave.film.iso else null)
        }
        val proRelevant = state.settings.proMode != settingsToSave.proMode
        val sanitizedPro = if (settingsToSave.proMode) {
            ProExposurePolicy.sanitize(state.proExposure, settingsToSave, state.capabilities)
        } else {
            ProExposureState()
        }
        val proChanged = proRelevant || sanitizedPro != state.proExposure
        if (proChanged) {
            cameraController.setProExposure(ProExposurePolicy.toConfig(sanitizedPro, settingsToSave.proMode))
        }

        val cropChanged = state.settings.cropLensesEnabled != settingsToSave.cropLensesEnabled
        val lensPair = if (cropChanged) {
            refreshLensesForCropSetting(state, settingsToSave)
        } else {
            state.lenses to state.selectedLensId
        }
        val lensesToUse = lensPair.first
        val selectedLensId = lensPair.second
        if (cropChanged) preferredLensOptionId = selectedLensId

        val tapFocusRelevant = state.settings.tapFocusEnabled != settingsToSave.tapFocusEnabled
        if (tapFocusRelevant) {
            cameraController.setTapFocusEnabled(settingsToSave.tapFocusEnabled)
        }
        if (state.settings.flashMode != settingsToSave.flashMode) {
            cameraController.setFlashMode(settingsToSave.flashMode)
        }
        val tapFocusNotice = if (
            tapFocusRelevant && settingsToSave.tapFocusEnabled &&
            state.capabilities != null && !state.capabilities.afRegionsSupported
        ) {
            UiNotice("当前镜头不支持点按对焦。", isError = true)
        } else null
        val proUnsupportedNotice = if (
            proRelevant && settingsToSave.proMode &&
            state.capabilities != null && !state.capabilities.manualSensorSupported
        ) {
            UiNotice("当前镜头不支持手动 ISO / 快门，专业模式只有曝光补偿可用。", isError = true)
        } else null
        val flashConflictNotice = if (forcedFlashOff) {
            UiNotice("固定 ISO 开启时无法使用闪光灯，已关闭闪光灯。", isError = true)
        } else null
        val fixedNotice = if (fixedIsoRelevant) fixedIsoNotice(settingsToSave, state.capabilities) else null
        if (fixedIsoRelevant && fixedNotice != null) {
            lastFixedIsoNoticeKey = "${state.capabilities?.cameraId}:${settingsToSave.film.id}:true"
        }
        val combinedFixedNotice = listOfNotNull(
            fixedNotice?.message,
            flashConflictNotice?.message,
        ).joinToString(" ").takeIf { it.isNotBlank() }
        _ui.update {
            it.copy(
                settings = settingsToSave,
                lenses = lensesToUse,
                selectedLensId = selectedLensId,
                proExposure = sanitizedPro,
                notice = when {
                    tapFocusNotice != null -> tapFocusNotice
                    proUnsupportedNotice != null -> proUnsupportedNotice
                    fixedIsoRelevant || flashConflictNotice != null ->
                        combinedFixedNotice?.let { message -> UiNotice(message, isError = true) } ?: it.notice
                    else -> it.notice
                },
            )
        }
    }

    /**
     * Update the in-memory pro exposure choices. EV, shutter and ISO are all clamped/quantised to
     * the current lens's Camera2 range before they reach the controller and the UI.
     */
    fun updateProExposure(transform: (ProExposureState) -> ProExposureState) {
        val state = _ui.value
        if (state.isBusy || !state.settings.proMode) return
        val sanitized = ProExposurePolicy.sanitize(
            transform(state.proExposure),
            state.settings,
            state.capabilities,
        )
        if (sanitized == state.proExposure) return
        _ui.update { it.copy(proExposure = sanitized) }
        cameraController.setProExposure(ProExposurePolicy.toConfig(sanitized, enabled = true))
    }

    private fun fixedIsoNotice(settings: SettingsState, caps: DeviceCapabilities?): UiNotice? {
        if (!settings.fixedIso) return null
        if (caps == null) return null
        if (!caps.manualSensorSupported) {
            return UiNotice("当前镜头不支持手动 ISO / 快门控制，固定 ISO 未生效，已保持自动曝光。", isError = true)
        }
        val min = caps.isoMin.takeIf { it > 0 }
        val max = caps.isoMax.takeIf { it > 0 }
        if (min != null && max != null && max >= min) {
            val applied = settings.film.iso.coerceIn(min, max)
            if (applied != settings.film.iso) {
                return UiNotice(
                    "ISO ${settings.film.iso} 超出当前镜头范围（${caps.isoRange}），固定 ISO 已取最接近的 $applied。",
                    isError = true,
                )
            }
        }
        return null
    }

    fun dismissNotice() {
        _ui.update { it.copy(notice = null) }
    }

    fun dismissOnboarding() {
        prefs.edit().putBoolean(KEY_ONBOARDING_SEEN, true).apply()
        _ui.update { it.copy(showOnboarding = false) }
    }

    fun dismissWhatsNew() {
        prefs.edit().putInt(KEY_WHATS_NEW_SEEN_VERSION, currentVersionCode).apply()
        _ui.update { it.copy(showWhatsNew = false) }
    }

    /**
     * Re-scan MediaStore. External deletions are reflected immediately; only a very recent save
     * (which some MediaStore providers expose a moment later) is merged back for a few seconds.
     */
    fun refreshGallery(force: Boolean = false) {
        if (!force && galleryRefreshJob?.isActive == true) return
        if (force) galleryRefreshJob?.cancel()
        val job = viewModelScope.launch {
            val scan = withContext(Dispatchers.IO) { repository.scanPhotos() }
            if (!scan.ok && _ui.value.gallery.isNotEmpty()) return@launch
            val now = System.currentTimeMillis()
            val expired = recentlySaved.filterValues { now - it > RECENT_SAVE_GRACE_MS }.keys.toList()
            expired.forEach { recentlySaved.remove(it) }
            _ui.update { current ->
                val stillFresh = recentlySaved.keys
                val localRecent = current.gallery.filter { it.uri in stillFresh }
                val merged = (localRecent + scan.photos)
                    .distinctBy { it.uri }
                    .sortedByDescending { it.capturedAt }
                current.copy(gallery = merged)
            }
        }
        galleryRefreshJob = job
    }

    fun toggleFavorite(photo: PhotoRecord) {
        val current = _ui.value.gallery.firstOrNull { it.uri == photo.uri } ?: photo
        if (current.uri == Uri.EMPTY) return
        val target = !current.favorite
        _ui.update { state ->
            state.copy(
                gallery = state.gallery.map {
                    if (it.uri == current.uri) it.copy(favorite = target) else it
                }
            )
        }
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { repository.setFavorite(current.uri, target) }.getOrDefault(false)
            }
            if (ok) {
                refreshGallery(force = true)
            } else {
                _ui.update { state ->
                    state.copy(
                        gallery = state.gallery.map {
                            if (it.uri == current.uri) it.copy(favorite = !target) else it
                        }
                    )
                }
                toast("收藏状态保存失败")
            }
        }
    }

    /** Delete selected photos after the UI's confirmation dialog (and maybe a system prompt). */
    fun deletePhotos(photos: List<PhotoRecord>) {
        if (photos.isEmpty()) return
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) { repository.deletePhotos(photos) }
            photos.forEach { recentlySaved.remove(it.uri) }
            if (outcome.deletedCount > 0) refreshGallery(force = true)
            val sender = outcome.pendingIntentSender
            if (sender != null) {
                pendingDeletePhotoCount = photos.size
                _ui.update {
                    it.copy(
                        pendingDeleteRequest = PendingDeleteRequest(
                            intentSender = sender,
                            photoCount = photos.size,
                        )
                    )
                }
                if (outcome.deletedCount == 0 && outcome.pendingCount == 0) {
                    toast("删除失败：${outcome.error ?: "系统拒绝删除"}")
                }
            } else if (outcome.error != null) {
                toast("删除失败：${outcome.error}")
            } else {
                refreshGallery(force = true)
                toast(if (photos.size == 1) "已删除照片" else "已删除 ${photos.size} 张照片")
            }
        }
    }

    fun consumePendingDeleteRequest() {
        _ui.update { it.copy(pendingDeleteRequest = null) }
    }

    fun onSystemDeleteResult(granted: Boolean) {
        val count = pendingDeletePhotoCount
        pendingDeletePhotoCount = 0
        refreshGallery(force = true)
        toast(
            when {
                !granted -> "已取消删除"
                count == 1 -> "已删除照片"
                count > 1 -> "已删除 $count 张照片"
                else -> "已删除"
            }
        )
    }

    private fun toast(message: String) {
        Toast.makeText(app, message, Toast.LENGTH_SHORT).show()
    }

    override fun onCleared() {
        developQueue.clear()
        orientationTracker.stop()
        cameraController.release()
        sound.release()
        super.onCleared()
    }

    private fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(app, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    companion object {
        private const val TAG = "LucidViewModel"
        private const val RECENT_SAVE_GRACE_MS = 6_000L
        private const val KEY_EXPOSURE_COUNT = "exposure_count"
        private const val KEY_ONBOARDING_SEEN = "onboarding_seen"
        private const val KEY_WHATS_NEW_SEEN_VERSION = "whats_new_seen_version"
    }
}
