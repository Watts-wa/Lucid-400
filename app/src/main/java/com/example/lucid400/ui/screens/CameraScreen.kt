package com.example.lucid400.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lucid400.CameraUiState
import com.example.lucid400.CapturePhase
import com.example.lucid400.MAX_PENDING_FRAMES
import com.example.lucid400.UiNotice
import com.example.lucid400.camera.CameraPipeline
import com.example.lucid400.camera.LensOption
import com.example.lucid400.camera.ExposureReadout
import com.example.lucid400.camera.ProExposurePolicy
import com.example.lucid400.camera.ProExposureState
import com.example.lucid400.camera.focalLabel
import com.example.lucid400.film.FilmMath
import com.example.lucid400.model.FilmAspect
import com.example.lucid400.model.FilmStock
import com.example.lucid400.model.FlashMode
import com.example.lucid400.model.SettingsState
import com.example.lucid400.ui.components.AlbumButton
import com.example.lucid400.ui.components.FilmCanisterIcon
import com.example.lucid400.ui.components.FilmPickerDialog
import com.example.lucid400.ui.components.FirstRunNotice
import com.example.lucid400.ui.components.FlashModeButton
import com.example.lucid400.ui.components.FocalLengthButton
import com.example.lucid400.ui.components.LensQuickPicker
import com.example.lucid400.ui.components.PRO_CONTROLS_HEIGHT
import com.example.lucid400.ui.components.PRO_PANEL_HEIGHT
import com.example.lucid400.ui.components.ProExposureControls
import com.example.lucid400.ui.components.ProPanel
import com.example.lucid400.ui.components.ProPanelPopup
import com.example.lucid400.ui.components.ShutterButton
import com.example.lucid400.ui.components.WhatsNewNotice
import com.example.lucid400.ui.theme.Amber
import com.example.lucid400.ui.theme.ConsolasStyle
import com.example.lucid400.ui.theme.ErrorRed
import com.example.lucid400.ui.theme.Ink
import com.example.lucid400.ui.theme.Muted
import com.example.lucid400.ui.theme.Moss
import com.example.lucid400.ui.theme.Paper
import com.example.lucid400.ui.theme.PaperDim
import com.example.lucid400.ui.theme.Warning
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun CameraScreen(
    ui: CameraUiState,
    previewFlow: StateFlow<Bitmap?>,
    onShutter: () -> Unit,
    onSwitchLens: (LensOption) -> Unit,
    onOpenGallery: () -> Unit,
    onOpenSettings: () -> Unit,
    onUpdateSettings: ((SettingsState) -> SettingsState) -> Unit,
    onDismissNotice: () -> Unit,
    onRetryCamera: () -> Unit,
    onDismissOnboarding: () -> Unit,
    onDismissWhatsNew: () -> Unit,
    onTapFocus: (Float, Float) -> Unit,
    onCycleFlash: () -> Unit,
    onUpdateProExposure: ((ProExposureState) -> ProExposureState) -> Unit,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showFilmPicker by rememberSaveable { mutableStateOf(false) }
    var showLensPicker by rememberSaveable { mutableStateOf(false) }
    var proPanel by rememberSaveable { mutableStateOf<ProPanel?>(null) }
    var proControlsBounds by remember { mutableStateOf<Rect?>(null) }
    val proScrimInteraction = remember { MutableInteractionSource() }
    val film = ui.settings.film
    val haptics = LocalHapticFeedback.current
    val lensDismissInteraction = remember { MutableInteractionSource() }
    val previewColorFilter = remember(film.id) {
        ColorFilter.colorMatrix(ColorMatrix(FilmMath.previewColorMatrix(film)))
    }
    val selectedLens = ui.lenses.firstOrNull { it.id == ui.selectedLensId }
        ?: ui.lenses.firstOrNull { !it.isCrop && it.cameraId == ui.capabilities?.cameraId }
    val focalDisplay = selectedLens?.focalLabel() ?: "—"
    val cropFactor = selectedLens?.cropFactor?.takeIf { it.isFinite() && it >= 1f } ?: 1f
    val mirrorPreview = ui.settings.mirrorFrontCamera && selectedLens?.isFrontFacing == true

    BackHandler(enabled = showLensPicker || proPanel != null) {
        if (proPanel != null) proPanel = null else showLensPicker = false
    }
    LaunchedEffect(ui.settings.proMode, ui.permissionGranted) {
        if (!ui.settings.proMode || !ui.permissionGranted) proPanel = null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF11100E), Color(0xFF080807), Color(0xFF0C0B0A)),
                )
            )
    ) {
        CameraBackdropTexture(Modifier.fillMaxSize())
        if (!ui.permissionGranted) {
            CameraPermissionLayout(
                ui = ui,
                onOpenGallery = onOpenGallery,
                onOpenSettings = onOpenSettings,
                onSwitchFilm = { showFilmPicker = true },
                onRequestPermission = onRequestPermission,
                onOpenAppSettings = onOpenAppSettings,
            )
        } else {
            val isBusy = ui.isBusy
            val isRaw = ui.capabilities?.pipeline == CameraPipeline.RAW_DNG
            val fixedIsoActive = ui.settings.fixedIso && ui.capabilities?.manualSensorSupported == true
            val shutterEnabled = ui.canShoot
            val albumEnabled = !isBusy
            val lensEnabled = !isBusy && ui.lenses.isNotEmpty()
            val flashAvailable = ui.capabilities?.flashAvailable == true
            val flashUsable = ProExposurePolicy.flashUsable(ui.settings, ui.proExposure, ui.capabilities)
            val effectiveFlashMode = if (flashUsable) ui.settings.flashMode else FlashMode.OFF
            val flashDescription = when {
                !flashAvailable -> "当前镜头不支持闪光灯"
                fixedIsoActive -> "固定 ISO 开启时无法使用闪光灯"
                !flashUsable -> "手动曝光时无法使用闪光灯"
                else -> "闪光灯：${ui.settings.flashMode.label}，点按切换"
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                CameraTopBar(
                    film = film,
                    chipText = when {
                        ui.detectionInProgress -> "检测中"
                        ui.capabilities == null && ui.cameraError != null -> "不可用"
                        ui.capabilities == null -> "等待相机"
                        isRaw -> "RAW · 16F"
                        else -> "JPG 降级"
                    },
                    chipColor = when {
                        ui.capabilities == null -> Muted
                        isRaw -> Moss
                        else -> Warning
                    },
                    enabled = !isBusy,
                    onOpenSettings = onOpenSettings,
                    onSwitchFilm = { showFilmPicker = true },
                )

                // The viewfinder lives in a fixed-weight box. The fallback banner and warning notices
                // are overlays in this box, so they never push the viewfinder or controls around.
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    BoxWithConstraints(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopStart,
                    ) {
                        val layout = cameraFinderLayout(
                            width = maxWidth,
                            height = maxHeight,
                            aspect = ui.settings.aspect,
                            proMode = ui.settings.proMode,
                        )
                        Viewfinder(
                            ui = ui,
                            previewFlow = previewFlow,
                            previewColorFilter = previewColorFilter,
                            onRetryCamera = onRetryCamera,
                            onTapFocus = onTapFocus,
                            cropFactor = cropFactor,
                            mirrorPreview = mirrorPreview,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = layout.viewfinderTop)
                                .width(layout.viewfinderWidth)
                                .height(layout.viewfinderHeight),
                        )
                        if (ui.settings.proMode) {
                            ProExposureControls(
                                caps = ui.capabilities,
                                settings = ui.settings,
                                state = ui.proExposure,
                                readout = ui.exposureReadout,
                                expanded = proPanel,
                                cameraReady = ui.cameraOpen && !isBusy,
                                onOpenPanel = { panel ->
                                    proPanel = if (proPanel == panel) null else panel
                                },
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = layout.controlsTop)
                                    .fillMaxWidth()
                                    .onGloballyPositioned { proControlsBounds = it.boundsInRoot() },
                            )
                        }

                        if (ui.capabilities != null && !ui.capabilities.rawSupported) {
                            RawFallbackBanner(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                            )
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = ui.notice != null,
                            enter = fadeIn() + slideInVertically { it / 4 },
                            exit = fadeOut() + slideOutVertically { it / 4 },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(
                                    start = 4.dp,
                                    end = 4.dp,
                                    bottom = cameraNoticeBottomPadding(
                                        height = maxHeight,
                                        proMode = ui.settings.proMode,
                                        controlsTop = layout.controlsTop,
                                    ),
                                ),
                        ) {
                            ui.notice?.let { notice ->
                                NoticeBanner(notice = notice, onDismiss = onDismissNotice)
                            }
                        }
                    }
                }

                // Film / exposure read-out. Only this compact strip separates the finder from controls.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 2.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = buildString {
                            append(film.shortName.uppercase())
                            append("  ·  ISO ")
                            append(film.iso)
                            if (fixedIsoActive) append("  ·  固定")
                        },
                        color = if (fixedIsoActive) Amber else PaperDim,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        letterSpacing = 1.0.sp,
                        maxLines = 1,
                    )
                    Text(
                        text = when {
                            ui.pendingCount >= MAX_PENDING_FRAMES -> "暗房已满  ·  等待出片"
                            ui.developing != null -> buildString {
                                append("冲洗中 ")
                                append("${(ui.developing.progress * 100f).coerceIn(0f, 100f).roundToInt()}%")
                                if (ui.queuedJobs > 0) {
                                    append("  ·  排队 ")
                                    append(ui.queuedJobs)
                                }
                            }
                            else -> "FRAME ${(ui.exposureCount + 1).toString().padStart(3, '0')}  ·  ${ui.settings.aspect.label}"
                        },
                        color = if (ui.pendingCount >= MAX_PENDING_FRAMES) Warning else if (ui.developing != null) Amber else Muted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        letterSpacing = 1.0.sp,
                        maxLines = 1,
                    )
                }

                // Bottom controls: album left, shutter centre, focal read-out + flash right.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 2.dp, bottom = 8.dp)
                        .height(98.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        AlbumButton(
                            enabled = albumEnabled,
                            photoCount = ui.gallery.size,
                            onClick = onOpenGallery,
                        )
                    }
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        ShutterButton(
                            color = ui.settings.shutterColor,
                            enabled = shutterEnabled,
                            onPress = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onShutter()
                            },
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        FocalLengthButton(
                            focalText = focalDisplay,
                            isCrop = selectedLens?.isCrop == true,
                            enabled = lensEnabled,
                            onClick = {
                                proPanel = null
                                showLensPicker = true
                            },
                        )
                        Spacer(Modifier.height(2.dp))
                        FlashModeButton(
                            mode = effectiveFlashMode,
                            enabled = flashUsable && !isBusy,
                            description = flashDescription,
                            onClick = onCycleFlash,
                        )
                    }
                }
            }
        }

        // Small focal picker above the focal read-out. The transparent scrim makes any tap outside the
        // card dismiss it; BackHandler above does the same for the system back gesture.
        if (showLensPicker) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(
                        interactionSource = lensDismissInteraction,
                        indication = null,
                        onClickLabel = "关闭焦段选择",
                    ) { showLensPicker = false },
            )
            LensQuickPicker(
                lenses = ui.lenses,
                selectedLensId = selectedLens?.id,
                onSelect = { lens ->
                    showLensPicker = false
                    if (lens.id != selectedLens?.id) onSwitchLens(lens)
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 10.dp, bottom = 132.dp),
            )
        }

        // Professional slider / dial. Placed after the main layout so the transparent scrim and the
        // floating panel are above every control; the scrim dismisses on any tap outside the panel.
        val openProPanel = proPanel
        if (openProPanel != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(
                        interactionSource = proScrimInteraction,
                        indication = null,
                        onClickLabel = "关闭专业调整",
                    ) { proPanel = null },
            )
            val anchor = proControlsBounds
            if (anchor != null) {
                // The scrim covers the original strip, so draw an interactive copy above the scrim at
                // the exact same position. Tapping another parameter button then switches directly
                // to that panel instead of first consuming the tap to dismiss the current one.
                val controlsTopPx = anchor.top.toInt()
                ProExposureControls(
                    caps = ui.capabilities,
                    settings = ui.settings,
                    state = ui.proExposure,
                    readout = ui.exposureReadout,
                    expanded = openProPanel,
                    cameraReady = ui.cameraOpen && !ui.isBusy,
                    onOpenPanel = { panel ->
                        proPanel = if (proPanel == panel) null else panel
                    },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset { IntOffset(0, controlsTopPx) }
                        .fillMaxWidth(),
                )
                val panelTop = with(LocalDensity.current) {
                    (anchor.top.toInt() - PRO_PANEL_HEIGHT.roundToPx() - 8.dp.roundToPx())
                        .coerceAtLeast(12.dp.roundToPx())
                }
                ProPanelPopup(
                    panel = openProPanel,
                    caps = ui.capabilities,
                    settings = ui.settings,
                    state = ui.proExposure,
                    readout = ui.exposureReadout,
                    onUpdate = onUpdateProExposure,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset { IntOffset(0, panelTop) },
                )
            }
        }
    }

    if (showFilmPicker) {
        FilmPickerDialog(
            currentFilmId = film.id,
            onDismiss = { showFilmPicker = false },
            onConfirm = { selected ->
                onUpdateSettings { it.copy(selectedFilmId = selected.id) }
                showFilmPicker = false
            },
        )
    }

    if (ui.permissionGranted) {
        if (ui.showOnboarding) {
            FirstRunNotice(onDismiss = onDismissOnboarding)
        } else if (ui.showWhatsNew) {
            WhatsNewNotice(versionName = ui.versionName, onDismiss = onDismissWhatsNew)
        }
    }

}

private data class CameraFinderLayout(
    val viewfinderTop: Dp,
    val viewfinderWidth: Dp,
    val viewfinderHeight: Dp,
    val controlsTop: Dp,
)

/**
 * Finder geometry. Without pro mode the finder is simply centred as before. With pro mode, 3:2 and
 * 16:9 share one reserved frame/control position, and 4:3 and 1:1 share the other; both groups keep
 * the controls below the finder while the group frame keeps the whole block vertically centred.
 */
private fun cameraFinderLayout(
    width: Dp,
    height: Dp,
    aspect: FilmAspect,
    proMode: Boolean,
): CameraFinderLayout {
    val ratio = aspect.ratio
    if (!proMode) {
        var boxW = width
        var boxH = boxW * ratio
        if (boxH > height) {
            boxH = height
            boxW = boxH / ratio
        }
        return CameraFinderLayout(
            viewfinderTop = (height - boxH) * 0.5f,
            viewfinderWidth = boxW,
            viewfinderHeight = boxH,
            controlsTop = height,
        )
    }
    val groupA = aspect == FilmAspect.RATIO_3_2 || aspect == FilmAspect.RATIO_16_9
    val groupMaxFactor = if (groupA) 16f / 9f else 4f / 3f
    val gap = 12.dp
    val verticalMargin = 4.dp
    val available = (height - PRO_CONTROLS_HEIGHT - gap - verticalMargin * 2f).coerceAtLeast(1.dp)
    val groupFrameHeight = minOf(width * groupMaxFactor, available)
    val naturalHeight = width * ratio
    val actualHeight = minOf(naturalHeight, groupFrameHeight).coerceAtLeast(1.dp)
    val actualWidth = actualHeight / ratio
    val blockHeight = groupFrameHeight + gap + PRO_CONTROLS_HEIGHT
    val blockTop = (height - blockHeight) * 0.5f
    return CameraFinderLayout(
        viewfinderTop = blockTop + (groupFrameHeight - actualHeight) * 0.5f,
        viewfinderWidth = actualWidth,
        viewfinderHeight = actualHeight,
        controlsTop = blockTop + groupFrameHeight + gap,
    )
}

private fun cameraNoticeBottomPadding(height: Dp, proMode: Boolean, controlsTop: Dp): Dp {
    if (!proMode) return 4.dp
    return (height - controlsTop - PRO_CONTROLS_HEIGHT + 6.dp).coerceAtLeast(6.dp)
}

@Composable
private fun CameraBackdropTexture(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x1FE69A4A), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.90f),
                radius = size.width * 0.62f,
            ),
            radius = size.width * 0.62f,
            center = Offset(size.width * 0.5f, size.height * 0.90f),
        )
        for (i in 0..17) {
            val y = size.height * (0.04f + i * 0.055f)
            val alpha = 0.012f + (i % 3) * 0.006f
            drawLine(
                color = Paper.copy(alpha = alpha),
                start = Offset(0f, y),
                end = Offset(size.width, y + size.width * 0.004f),
                strokeWidth = 1f,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CameraTopBar(
    film: FilmStock,
    chipText: String,
    chipColor: Color,
    enabled: Boolean,
    onOpenSettings: () -> Unit,
    onSwitchFilm: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(66.dp)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .combinedClickable(
                    enabled = enabled,
                    onClick = {},
                    onLongClick = onOpenSettings,
                    onLongClickLabel = "打开相机设置",
                    onClickLabel = "Lucid-400 标志，长按进入设置",
                )
                .padding(horizontal = 2.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = "Lucid",
                color = Paper,
                fontFamily = ConsolasStyle,
                fontWeight = FontWeight.Bold,
                fontSize = 31.sp,
                letterSpacing = (-0.8).sp,
                lineHeight = 32.sp,
            )
            Text(
                text = "-400",
                color = Amber,
                fontFamily = ConsolasStyle,
                fontWeight = FontWeight.Normal,
                fontSize = 29.sp,
                letterSpacing = (-0.4).sp,
                lineHeight = 32.sp,
                modifier = Modifier.padding(bottom = 1.dp),
            )
        }
        Spacer(Modifier.width(8.dp))

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.055f))
                .border(1.dp, Color.White.copy(alpha = 0.11f), RoundedCornerShape(50))
                .clickable(
                    enabled = enabled,
                    onClickLabel = "切换胶卷，当前 ${film.name}",
                    onClick = onSwitchFilm,
                )
                .padding(start = 5.dp, end = 7.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilmCanisterIcon(
                film = film,
                modifier = Modifier.width(31.dp).height(31.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "换卷",
                color = Paper.copy(alpha = if (enabled) 0.9f else 0.45f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.4.sp,
            )
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = PaperDim.copy(alpha = if (enabled) 0.8f else 0.4f),
                modifier = Modifier.size(16.dp),
            )
        }

        Spacer(Modifier.weight(1f))
        PipelineStatusLabel(text = chipText, color = chipColor)
    }
}

/** Borderless pipeline status: just a coloured dot and a small monospaced label. */
@Composable
private fun PipelineStatusLabel(text: String, color: Color) {
    Row(
        modifier = Modifier.padding(horizontal = 2.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            color = color,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 9.5.sp,
            letterSpacing = 0.7.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun RawFallbackBanner(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(Color(0xE61B1710))
            .border(1.dp, Warning.copy(alpha = 0.36f), RoundedCornerShape(15.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = Warning,
            modifier = Modifier.size(18.dp).padding(top = 1.dp),
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "JPG 兼容模式 · 已显式降级",
                color = Warning,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.2.sp,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = "当前设备/镜头未提供 Camera2 RAW。成片仍会经过完整胶片显影，但输入是 ISP 后的 8-bit JPG，高光余量与 RAW 光学信息无法恢复。",
                color = PaperDim,
                fontSize = 10.5.sp,
                lineHeight = 15.5.sp,
            )
        }
    }
}

@Composable
private fun Viewfinder(
    ui: CameraUiState,
    previewFlow: StateFlow<Bitmap?>,
    previewColorFilter: ColorFilter,
    onRetryCamera: () -> Unit,
    onTapFocus: (Float, Float) -> Unit,
    cropFactor: Float,
    mirrorPreview: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(24.dp)
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            Paper.copy(alpha = 0.44f),
            Paper.copy(alpha = 0.12f),
            Paper.copy(alpha = 0.25f),
            Paper.copy(alpha = 0.08f),
        )
    )
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color.Black)
            .border(1.dp, borderBrush, shape),
    ) {
        // Preview state is read ONLY in this child, so 15–30 fps camera frames do not recompose the
        // top bar, shutter, album or page overlays.
        ViewfinderPreviewLayer(
            ui = ui,
            previewFlow = previewFlow,
            previewColorFilter = previewColorFilter,
            onRetryCamera = onRetryCamera,
            onTapFocus = onTapFocus,
            cropFactor = cropFactor,
            mirrorPreview = mirrorPreview,
        )

        // A still capture is only a short camera operation. Developing happens off-screen in the
        // serial queue, so it never covers this finder and never disable the shutter.
        if (ui.phase == CapturePhase.CAPTURING) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x70070605)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 22.dp),
                ) {
                    CircularProgressIndicator(
                        color = Amber,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(32.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "正在拍摄…",
                        color = Paper,
                        fontFamily = ConsolasStyle,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        letterSpacing = 0.4.sp,
                    )
                }
            }
        }

        // Subtle film-gate edge treatment.
        ViewfinderEdgeTexture(Modifier.fillMaxSize())
    }
}

private data class FocusMarker(val id: Int, val center: Offset)

@Composable
private fun ViewfinderPreviewLayer(
    ui: CameraUiState,
    previewFlow: StateFlow<Bitmap?>,
    previewColorFilter: ColorFilter,
    onRetryCamera: () -> Unit,
    onTapFocus: (Float, Float) -> Unit,
    cropFactor: Float,
    mirrorPreview: Boolean,
) {
    val preview by previewFlow.collectAsStateWithLifecycle()
    val focusSupported = ui.settings.tapFocusEnabled && ui.capabilities?.afRegionsSupported == true
    val focusEnabled = focusSupported && ui.cameraOpen && ui.phase == CapturePhase.IDLE && preview != null
    val latestPreview by rememberUpdatedState(preview)
    val latestTapHandler by rememberUpdatedState(onTapFocus)
    var marker by remember { mutableStateOf<FocusMarker?>(null) }
    var markerSequence by remember { mutableStateOf(0) }

    LaunchedEffect(focusSupported) {
        if (!focusSupported) marker = null
    }
    LaunchedEffect(marker?.id) {
        val markerId = marker?.id ?: return@LaunchedEffect
        delay(1150)
        if (marker?.id == markerId) marker = null
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (ui.cameraOpen && preview != null) {
            val imageBitmap = preview!!.asImageBitmap()
            val safeCrop = cropFactor.coerceAtLeast(1f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(focusEnabled, safeCrop, mirrorPreview) {
                        if (!focusEnabled) return@pointerInput
                        detectTapGestures { tap ->
                            val image = latestPreview ?: return@detectTapGestures
                            if (image.width <= 0 || image.height <= 0) return@detectTapGestures
                            // The preview is drawn with ContentScale.Crop and scaled by the software
                            // focal crop. Undo both so the point belongs to the full Camera2 bitmap.
                            val scale = max(
                                size.width / image.width.toFloat(),
                                size.height / image.height.toFloat(),
                            ) * safeCrop
                            val drawWidth = image.width * scale
                            val drawHeight = image.height * scale
                            val originX = (size.width - drawWidth) / 2f
                            val originY = (size.height - drawHeight) / 2f
                            val rawNx = ((tap.x - originX) / drawWidth).coerceIn(0f, 1f)
                            // The displayed preview is mirrored on the front camera; map the tap back
                            // to the unmirrored Camera2 sensor coordinate before focusing.
                            val nx = if (mirrorPreview) 1f - rawNx else rawNx
                            val ny = ((tap.y - originY) / drawHeight).coerceIn(0f, 1f)
                            markerSequence += 1
                            marker = FocusMarker(markerSequence, tap)
                            latestTapHandler(nx, ny)
                        }
                    },
            ) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = "相机实时取景画面",
                    contentScale = ContentScale.Crop,
                    colorFilter = previewColorFilter,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            // Flip around the centre so the cropped viewfinder stays in place while
                            // the live image and the eventual JPEG both read mirror-corrected.
                            scaleX = if (mirrorPreview) -safeCrop else safeCrop
                            scaleY = safeCrop
                        },
                )
            }
        } else {
            ViewfinderPlaceholder(ui = ui, onRetryCamera = onRetryCamera)
        }
        marker?.let { current -> FocusReticle(current) }
    }
}

/**
 * A short-lived focus box. It only visualises where the user tapped; no exposure or metering
 * controls are attached to it.
 */
@Composable
private fun FocusReticle(marker: FocusMarker) {
    val alpha = remember { Animatable(1f) }
    val scale = remember { Animatable(1.14f) }
    LaunchedEffect(marker.id) {
        alpha.snapTo(1f)
        scale.snapTo(1.14f)
        scale.animateTo(1f, tween(160))
        delay(700)
        alpha.animateTo(0f, tween(220))
    }
    Canvas(modifier = Modifier.fillMaxSize()) {
        val half = 25.dp.toPx() * scale.value
        val arm = 10.dp.toPx()
        val stroke = 1.8.dp.toPx()
        val c = marker.center
        val color = Color(0xFFF6ECDD).copy(alpha = alpha.value)
        val shadow = Color.Black.copy(alpha = 0.42f * alpha.value)
        fun corner(signX: Float, signY: Float, lineColor: Color, width: Float) {
            val x = c.x + signX * half
            val y = c.y + signY * half
            drawLine(lineColor, Offset(x, y), Offset(x - signX * arm, y), width, cap = StrokeCap.Round)
            drawLine(lineColor, Offset(x, y), Offset(x, y - signY * arm), width, cap = StrokeCap.Round)
        }
        for (sx in listOf(-1f, 1f)) {
            for (sy in listOf(-1f, 1f)) {
                corner(sx, sy, shadow, stroke * 2.2f)
            }
        }
        for (sx in listOf(-1f, 1f)) {
            for (sy in listOf(-1f, 1f)) {
                corner(sx, sy, color, stroke)
            }
        }
    }
}

@Composable
private fun ViewfinderPlaceholder(ui: CameraUiState, onRetryCamera: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF1D1A16), Color(0xFF070706)),
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 26.dp),
        ) {
            val loading = ui.detectionInProgress || ui.cameraOpening || (ui.cameraOpen && ui.cameraError == null)
            if (loading) {
                CircularProgressIndicator(
                    color = Amber,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(30.dp),
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = when {
                        ui.detectionInProgress -> "正在检测相机与 RAW 能力"
                        ui.cameraOpening -> "正在打开相机"
                        else -> "等待第一帧取景"
                    },
                    color = Paper,
                    fontFamily = ConsolasStyle,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Lucid 400 会优先选择支持 Camera2 RAW 的原生镜头",
                    color = Muted,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                )
            } else if (ui.cameraError != null) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(ErrorRed.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoCamera,
                        contentDescription = null,
                        tint = ErrorRed,
                        modifier = Modifier.size(25.dp),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "取景器暂时不可用",
                    color = Paper,
                    fontFamily = ConsolasStyle,
                    fontWeight = FontWeight.Bold,
                    fontSize = 21.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = ui.cameraError,
                    color = PaperDim,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onRetryCamera,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = Ink),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("重新尝试", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            } else {
                Text(
                    text = "等待相机就绪",
                    color = PaperDim,
                    fontFamily = ConsolasStyle,
                    fontSize = 19.sp,
                )
            }
        }
    }
}

@Composable
private fun ViewfinderEdgeTexture(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val paper = Color(0xFFF1E8D8)
        val inset = 7.dp.toPx()
        drawRoundRect(
            color = paper.copy(alpha = 0.11f),
            topLeft = Offset(inset, inset),
            size = Size(w - inset * 2f, h - inset * 2f),
            cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
            style = Stroke(width = 1.dp.toPx()),
        )
        val band = 26.dp.toPx()
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color.Black.copy(alpha = 0.34f), Color.Transparent),
                startY = 0f,
                endY = band,
            ),
            topLeft = Offset(0f, 0f),
            size = Size(w, band),
        )
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color.Transparent, Color.Black.copy(alpha = 0.42f)),
                startY = h - band,
                endY = h,
            ),
            topLeft = Offset(0f, h - band),
            size = Size(w, band),
        )
        drawRect(
            brush = Brush.horizontalGradient(
                listOf(Color.Black.copy(alpha = 0.24f), Color.Transparent),
                startX = 0f,
                endX = band * 0.8f,
            ),
            topLeft = Offset(0f, 0f),
            size = Size(band * 0.8f, h),
        )
        drawRect(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, Color.Black.copy(alpha = 0.26f)),
                startX = w - band * 0.8f,
                endX = w,
            ),
            topLeft = Offset(w - band * 0.8f, 0f),
            size = Size(band * 0.8f, h),
        )

        val cInset = 28.dp.toPx()
        val tick = 17.dp.toPx()
        val stroke = 1.35.dp.toPx()
        val alpha = 0.50f
        fun bracket(x: Float, y: Float, sx: Float, sy: Float) {
            drawLine(paper.copy(alpha = alpha), Offset(x, y), Offset(x + sx * tick, y), stroke, cap = StrokeCap.Round)
            drawLine(paper.copy(alpha = alpha), Offset(x, y), Offset(x, y + sy * tick), stroke, cap = StrokeCap.Round)
        }
        bracket(cInset, cInset, 1f, 1f)
        bracket(w - cInset, cInset, -1f, 1f)
        bracket(cInset, h - cInset, 1f, -1f)
        bracket(w - cInset, h - cInset, -1f, -1f)

        drawLine(
            color = paper.copy(alpha = 0.36f),
            start = Offset(w * 0.5f, 9.dp.toPx()),
            end = Offset(w * 0.5f, 16.dp.toPx()),
            strokeWidth = 1.2.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = paper.copy(alpha = 0.36f),
            start = Offset(w * 0.5f, h - 9.dp.toPx()),
            end = Offset(w * 0.5f, h - 16.dp.toPx()),
            strokeWidth = 1.2.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun NoticeBanner(notice: UiNotice, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val accent = if (notice.isError) Warning else Moss
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(Color(0xF21B1915))
            .border(1.dp, accent.copy(alpha = 0.38f), RoundedCornerShape(15.dp))
            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Spacer(Modifier.width(9.dp))
        Text(
            text = notice.message,
            color = Paper,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "关闭提示",
                tint = PaperDim,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun CameraPermissionLayout(
    ui: CameraUiState,
    onOpenGallery: () -> Unit,
    onOpenSettings: () -> Unit,
    onSwitchFilm: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    val film = ui.settings.film
    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        CameraTopBar(
            film = film,
            chipText = "未授权",
            chipColor = Muted,
            enabled = true,
            onOpenSettings = onOpenSettings,
            onSwitchFilm = onSwitchFilm,
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(94.dp)
                        .clip(CircleShape)
                        .background(Amber.copy(alpha = 0.12f))
                        .border(1.dp, Amber.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    FilmCanisterIcon(
                        film = film,
                        large = true,
                        modifier = Modifier.width(66.dp).height(66.dp),
                    )
                }
                Spacer(Modifier.height(22.dp))
                Text(
                    text = "先让相机睁眼",
                    color = Paper,
                    fontFamily = ConsolasStyle,
                    fontWeight = FontWeight.Bold,
                    fontSize = 28.sp,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Lucid 400 需要相机权限，才能读取实时取景并在支持的设备上直接获取 RAW 传感器数据。照片只保存在你的手机里。",
                    color = PaperDim,
                    fontSize = 13.5.sp,
                    lineHeight = 21.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = onRequestPermission,
                    shape = RoundedCornerShape(17.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = Ink),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 26.dp, vertical = 14.dp),
                ) {
                    Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("允许使用相机", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onOpenAppSettings) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = Muted, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("曾拒绝过？前往系统设置开启", color = Muted, fontSize = 12.sp)
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AlbumButton(
                enabled = ui.gallery.isNotEmpty(),
                photoCount = ui.gallery.size,
                onClick = onOpenGallery,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = if (ui.gallery.isEmpty()) "还没有冲洗好的底片" else "可以先看看已经冲洗好的底片",
                color = Muted,
                fontSize = 12.sp,
            )
        }
    }
}
