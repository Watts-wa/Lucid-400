package com.example.lucid400.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lucid400.camera.DeviceCapabilities
import com.example.lucid400.camera.ExposureReadout
import com.example.lucid400.camera.ProExposurePolicy
import com.example.lucid400.camera.ProExposureState
import com.example.lucid400.camera.formatExposureTime
import com.example.lucid400.model.SettingsState
import com.example.lucid400.ui.theme.Paper
import com.example.lucid400.ui.theme.PaperDim
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

enum class ProPanel { EV, SHUTTER, ISO }

/** Height reserved in the finder area for the three-button pro strip. */
val PRO_CONTROLS_HEIGHT = 42.dp

/** Fixed height of the floating slider / dial panel above the strip. */
val PRO_PANEL_HEIGHT = 112.dp

private val PRO_EV_SLOT_WIDTH = 50.dp
private val PRO_AUTO_SLOT_WIDTH = 48.dp

/**
 * Three compact translucent controls that sit under the viewfinder when pro mode is on. The middle
 * button always occupies the same slot; the shutter and ISO buttons grow outward from it as their
 * live read-outs get longer.
 */
@Composable
fun ProExposureControls(
    caps: DeviceCapabilities?,
    settings: SettingsState,
    state: ProExposureState,
    readout: ExposureReadout,
    expanded: ProPanel?,
    cameraReady: Boolean,
    onOpenPanel: (ProPanel) -> Unit,
    modifier: Modifier = Modifier,
) {
    val manualIso = ProExposurePolicy.effectiveManualIso(settings, state, caps)
    val manualShutter = ProExposurePolicy.effectiveManualShutter(settings, state, caps)
    val fixedIso = ProExposurePolicy.fixedIsoActive(settings, caps)
    val manualSupported = caps?.manualSensorSupported == true
    val shutterEnabled = cameraReady && manualSupported && ProExposurePolicy.manualShutterAllowed(caps)
    val isoEnabled = cameraReady && manualSupported && !fixedIso && ProExposurePolicy.manualIsoAllowed(caps)
    val evEnabled = cameraReady && ProExposurePolicy.evEnabled(settings, state, caps)
    val shutterText = manualShutter?.let(::formatExposureTime)
        ?: readout.exposureTimeNs?.let(::formatExposureTime)
        ?: "AUTO"
    val isoText = manualIso?.let { "ISO $it" }
        ?: readout.iso?.let { "ISO $it" }
        ?: "ISO AUTO"
    val evHighlighted = expanded == ProPanel.EV
    val shutterHighlighted = expanded == ProPanel.SHUTTER
    val isoHighlighted = expanded == ProPanel.ISO
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(PRO_CONTROLS_HEIGHT)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            ProValueButton(
                enabled = shutterEnabled,
                highlighted = shutterHighlighted,
                description = "快门 $shutterText，${if (manualShutter == null) "自动" else "手动"}",
                onClick = { onOpenPanel(ProPanel.SHUTTER) },
            ) { Text(shutterText, style = ProValueTextStyle) }
        }
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.width(PRO_EV_SLOT_WIDTH), contentAlignment = Alignment.Center) {
            ProEvButton(
                enabled = evEnabled,
                highlighted = evHighlighted,
                state = state,
                description = if (state.evAuto) "曝光补偿自动" else "曝光补偿 ${ProExposurePolicy.formatEv(state.ev)}",
                onClick = { onOpenPanel(ProPanel.EV) },
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            ProValueButton(
                enabled = isoEnabled,
                highlighted = isoHighlighted,
                description = when {
                    fixedIso -> "$isoText，固定 ISO 开启时不可调整"
                    manualIso != null -> "$isoText，手动"
                    else -> "$isoText，自动"
                },
                onClick = { onOpenPanel(ProPanel.ISO) },
            ) { Text(isoText, style = ProValueTextStyle) }
        }
    }
}

private val ProValueTextStyle = androidx.compose.ui.text.TextStyle(
    color = Paper,
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.Bold,
    fontSize = 13.5.sp,
    letterSpacing = 0.2.sp,
)

/**
 * The exposure-compensation button is deliberately round. In Auto it shows a small sun with the
 * bottom-right ray replaced by a small "A"; once the user moves the slider it shows only the value.
 */
@Composable
private fun ProEvButton(
    enabled: Boolean,
    highlighted: Boolean,
    state: ProExposureState,
    description: String,
    onClick: () -> Unit,
) {
    val shape = CircleShape
    val background = if (highlighted) Color.White.copy(alpha = 0.27f) else Color.White.copy(alpha = 0.105f)
    val border = if (highlighted) Color.White.copy(alpha = 0.58f) else Color.White.copy(alpha = 0.15f)
    Box(
        modifier = Modifier
            .size(42.dp)
            .alpha(if (enabled) 1f else 0.48f)
            .clip(shape)
            .background(background)
            .border(1.dp, border, shape)
            .semantics {
                contentDescription = description
                role = Role.Button
            }
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = "调整曝光补偿", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (state.evAuto) {
            AutoExposureCompensationIcon(modifier = Modifier.size(26.dp))
        } else {
            Text(
                text = ProExposurePolicy.formatEv(state.ev),
                style = ProValueTextStyle.copy(fontSize = 12.5.sp),
            )
        }
    }
}

@Composable
private fun AutoExposureCompensationIcon(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centre = Offset(size.width * 0.47f, size.height * 0.45f)
            val coreRadius = size.width * 0.175f
            val rayStart = size.width * 0.285f
            val rayEnd = size.width * 0.415f
            drawCircle(color = Paper, radius = coreRadius, center = centre)
            for (step in 0 until 8) {
                // 45 degrees points to the lower-right; that ray is replaced by the small "A".
                if (step == 1) continue
                val angle = step * (Math.PI / 4.0)
                val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat())
                drawLine(
                    color = Paper,
                    start = Offset(centre.x + direction.x * rayStart, centre.y + direction.y * rayStart),
                    end = Offset(centre.x + direction.x * rayEnd, centre.y + direction.y * rayEnd),
                    strokeWidth = 1.35.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
        Text(
            text = "A",
            color = Paper,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 8.5.sp,
            lineHeight = 9.sp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 0.5.dp, bottom = 0.5.dp),
        )
    }
}

@Composable
private fun ProValueButton(
    enabled: Boolean,
    highlighted: Boolean,
    description: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(50)
    val background = if (highlighted) Color.White.copy(alpha = 0.27f) else Color.White.copy(alpha = 0.105f)
    val border = if (highlighted) Color.White.copy(alpha = 0.58f) else Color.White.copy(alpha = 0.15f)
    Box(
        modifier = Modifier
            .height(38.dp)
            .widthIn(min = 52.dp)
            .alpha(if (enabled) 1f else 0.48f)
            .clip(shape)
            .background(background)
            .border(1.dp, border, shape)
            .semantics {
                contentDescription = description
                role = Role.Button
            }
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = "调整", onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/**
 * Full-width floating panel above the pro strip. Rendered by CameraScreen after a transparent scrim,
 * so a tap anywhere outside dismisses it and the background controls are not clickable meanwhile.
 */
@Composable
fun ProPanelPopup(
    panel: ProPanel,
    caps: DeviceCapabilities?,
    settings: SettingsState,
    state: ProExposureState,
    readout: ExposureReadout,
    onUpdate: ((ProExposureState) -> ProExposureState) -> Unit,
    modifier: Modifier = Modifier,
) {
    val manualIso = ProExposurePolicy.effectiveManualIso(settings, state, caps)
    val manualShutter = ProExposurePolicy.effectiveManualShutter(settings, state, caps)
    val evValues = ProExposurePolicy.hardwareEvValues(caps)
    val isoValues = ProExposurePolicy.isoValues(caps)
    val shutterValues = ProExposurePolicy.shutterValuesNs(caps)
    val evIndex = ProExposurePolicy.nearestEvIndex(evValues, state.ev)
    val isoReference = manualIso ?: readout.iso ?: caps?.isoMin ?: 100
    val isoIndex = ProExposurePolicy.nearestIsoIndex(isoValues, isoReference)
    val shutterReference = manualShutter
        ?: readout.exposureTimeNs
        ?: shutterValues.minByOrNull { abs(it - 8_000_000L) }
        ?: 0L
    val shutterIndex = ProExposurePolicy.nearestShutterIndex(shutterValues, shutterReference)
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(PRO_PANEL_HEIGHT)
            .clip(shape)
            .background(Color(0xF41B1916))
            .border(1.dp, Color.White.copy(alpha = 0.16f), shape)
            // Consume taps on the panel itself; otherwise the transparent full-screen scrim behind
            // it would receive a tap on the panel's empty background and dismiss the panel.
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        when (panel) {
            ProPanel.EV -> {
                Text(
                    text = ProExposurePolicy.formatEv(state.ev),
                    color = Paper,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.width(PRO_AUTO_SLOT_WIDTH),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        ProAutoButton(
                            active = state.evAuto,
                            onClick = { onUpdate { it.copy(ev = 0f, evAuto = true) } },
                        )
                    }
                    ProEvSlider(
                        values = evValues,
                        currentIndex = evIndex,
                        enabled = evValues.size > 1,
                        onSelectIndex = { index ->
                            val value = evValues.getOrNull(index) ?: return@ProEvSlider
                            onUpdate { it.copy(ev = value, evAuto = false) }
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                    )
                    // Mirror the Auto slot on the right so the slider itself is centred in the panel.
                    Spacer(Modifier.width(PRO_AUTO_SLOT_WIDTH))
                }
            }
            ProPanel.SHUTTER -> {
                Text(
                    text = manualShutter?.let(::formatExposureTime)
                        ?: readout.exposureTimeNs?.let(::formatExposureTime)
                        ?: "AUTO",
                    color = Paper,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.width(PRO_AUTO_SLOT_WIDTH),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        ProAutoButton(
                            active = manualShutter == null,
                            onClick = { onUpdate { it.copy(shutterNs = null) } },
                        )
                    }
                    ProTickDial(
                        count = shutterValues.size,
                        currentIndex = shutterIndex,
                        auto = manualShutter == null,
                        enabled = shutterValues.isNotEmpty(),
                        onSelectIndex = { index ->
                            val value = shutterValues.getOrNull(index) ?: return@ProTickDial
                            onUpdate { it.copy(shutterNs = value) }
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                    )
                    Spacer(Modifier.width(PRO_AUTO_SLOT_WIDTH))
                }
            }
            ProPanel.ISO -> {
                Text(
                    text = manualIso?.let { "ISO $it" }
                        ?: readout.iso?.let { "ISO $it" }
                        ?: "ISO AUTO",
                    color = Paper,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.width(PRO_AUTO_SLOT_WIDTH),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        ProAutoButton(
                            active = manualIso == null,
                            onClick = { onUpdate { it.copy(iso = null) } },
                        )
                    }
                    ProTickDial(
                        count = isoValues.size,
                        currentIndex = isoIndex,
                        auto = manualIso == null,
                        enabled = isoValues.isNotEmpty(),
                        onSelectIndex = { index ->
                            val value = isoValues.getOrNull(index) ?: return@ProTickDial
                            onUpdate { it.copy(iso = value) }
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                    )
                    Spacer(Modifier.width(PRO_AUTO_SLOT_WIDTH))
                }
            }
        }
    }
}

@Composable
private fun ProAutoButton(active: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .height(30.dp)
            .widthIn(min = 42.dp)
            .clip(shape)
            .background(if (active) Color.White.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.07f))
            .border(1.dp, if (active) Color.White.copy(alpha = 0.62f) else Color.White.copy(alpha = 0.13f), shape)
            .semantics { role = Role.Button }
            .clickable(role = Role.Button, onClickLabel = "自动", onClick = onClick)
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "Auto",
            color = if (active) Paper else PaperDim,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            fontSize = 10.sp,
            letterSpacing = 0.2.sp,
        )
    }
}

/**
 * Grey EV rail with a white thumb. Values are discrete hardware AE-compensation steps; dragging to
 * either endpoint stops at that step.
 */
@Composable
private fun ProEvSlider(
    values: List<Float>,
    currentIndex: Int,
    enabled: Boolean,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestCurrent by rememberUpdatedState(currentIndex.coerceIn(0, (values.size - 1).coerceAtLeast(0)))
    val latestSelect by rememberUpdatedState(onSelectIndex)
    val latestCount by rememberUpdatedState(values.size)
    val thumbRadiusPx = with(LocalDensity.current) { 9.dp.toPx() }
    val latestEnabled by rememberUpdatedState(enabled)
    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.45f)
            .pointerInput(Unit) {
                if (!latestEnabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var lastIndex = latestCurrent
                    fun updateFromX(x: Float) {
                        val count = latestCount
                        if (count <= 1) return
                        val usable = (size.width - thumbRadiusPx * 2f).coerceAtLeast(1f)
                        val fraction = ((x - thumbRadiusPx) / usable).coerceIn(0f, 1f)
                        val index = (fraction * (count - 1)).roundToInt().coerceIn(0, count - 1)
                        if (index != lastIndex) {
                            lastIndex = index
                            latestSelect(index)
                        }
                    }
                    updateFromX(down.position.x)
                    down.consume()
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.pressed) {
                            updateFromX(change.position.x)
                            change.consume()
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cy = size.height / 2f
            val left = thumbRadiusPx
            val right = size.width - thumbRadiusPx
            val count = values.size
            val fraction = if (count <= 1) 0f else currentIndex.toFloat() / (count - 1).toFloat()
            val thumbX = left + (right - left) * fraction

            drawRoundRect(
                color = Color.White.copy(alpha = 0.17f),
                topLeft = Offset(left, cy - 2.dp.toPx()),
                size = Size((right - left).coerceAtLeast(1f), 4.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.30f),
                topLeft = Offset(left, cy - 2.dp.toPx()),
                size = Size((thumbX - left).coerceAtLeast(0f), 4.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            )
            drawCircle(
                color = Color.Black.copy(alpha = 0.28f),
                radius = thumbRadiusPx + 1.5.dp.toPx(),
                center = Offset(thumbX, cy + 1.dp.toPx()),
            )
            drawCircle(
                color = Color.White,
                radius = thumbRadiusPx,
                center = Offset(thumbX, cy),
            )
            drawCircle(
                color = Color.Black.copy(alpha = 0.10f),
                radius = thumbRadiusPx,
                center = Offset(thumbX, cy),
                style = Stroke(width = 1.dp.toPx()),
            )
        }
    }
}

/**
 * Horizontal ruler: a row of vertical ticks, a fixed centre selection, and edge alpha that fades to
 * nothing. Dragging slides the ticks under the centre; the index is clamped to the hardware range.
 */
@Composable
private fun ProTickDial(
    count: Int,
    currentIndex: Int,
    auto: Boolean,
    enabled: Boolean,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeCount = count.coerceAtLeast(0)
    val safeIndex = if (safeCount == 0) 0 else currentIndex.coerceIn(0, safeCount - 1)
    val latestIndex by rememberUpdatedState(safeIndex)
    val latestAuto by rememberUpdatedState(auto)
    val latestSelect by rememberUpdatedState(onSelectIndex)
    val latestCount by rememberUpdatedState(safeCount)
    val latestEnabled by rememberUpdatedState(enabled)
    val spacingPx = with(LocalDensity.current) { 18.dp.toPx() }
    var dragDistance by remember { mutableFloatStateOf(0f) }
    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.42f)
            .pointerInput(Unit) {
                if (!latestEnabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startIndex = latestIndex
                    dragDistance = 0f
                    var lastIndex = startIndex
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.pressed) {
                            // The ruler follows the finger: sliding the marks to the left moves the
                            // selection to the right (later / slower / higher values), and vice versa.
                            dragDistance -= change.positionChange().x
                            val steps = (dragDistance / spacingPx).roundToInt()
                            val candidate = (startIndex + steps).coerceIn(0, (latestCount - 1).coerceAtLeast(0))
                            if (candidate != lastIndex) {
                                lastIndex = candidate
                                latestSelect(candidate)
                            }
                            change.consume()
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (safeCount == 0) return@Canvas
            val spacing = 18.dp.toPx()
            val centerX = size.width / 2f
            val centerY = size.height * 0.46f
            val visible = (size.width / 2f / spacing).toInt() + 1
            val stroke = 1.dp.toPx()
            val accent = if (auto) Color.White.copy(alpha = 0.72f) else Color.White
            for (offset in -visible..visible) {
                val index = safeIndex + offset
                if (index !in 0 until safeCount) continue
                val distance = abs(offset).toFloat() / visible.toFloat()
                val edgeAlpha = (1f - distance).coerceIn(0f, 1f).pow(1.15f)
                val isCentre = offset == 0
                val major = index % 3 == 0
                val tickHeight = when {
                    isCentre -> 27.dp.toPx()
                    major -> 18.dp.toPx()
                    else -> 12.dp.toPx()
                }
                val x = centerX + offset * spacing
                val color = if (isCentre) accent.copy(alpha = edgeAlpha.coerceAtLeast(0.65f))
                else Color.White.copy(alpha = 0.52f * edgeAlpha)
                drawLine(
                    color = color,
                    start = Offset(x, centerY - tickHeight / 2f),
                    end = Offset(x, centerY + tickHeight / 2f),
                    strokeWidth = if (isCentre) stroke * 1.8f else stroke,
                    cap = StrokeCap.Round,
                )
            }
            // Small fixed pointer under the selected tick.
            drawCircle(
                color = Color.White.copy(alpha = 0.72f),
                radius = 1.8.dp.toPx(),
                center = Offset(centerX, size.height - 3.dp.toPx()),
            )
            drawLine(
                color = Color.White.copy(alpha = 0.15f),
                start = Offset(0f, centerY),
                end = Offset(size.width, centerY),
                strokeWidth = stroke * 0.7f,
            )
        }
    }
}
