package com.example.lucid400.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lucid400.camera.LensIconKind
import com.example.lucid400.model.FlashMode
import com.example.lucid400.model.ShutterColor
import com.example.lucid400.ui.theme.Amber
import com.example.lucid400.ui.theme.GlassLight
import com.example.lucid400.ui.theme.Ink
import com.example.lucid400.ui.theme.Paper
import com.example.lucid400.ui.theme.PaperDim
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Clean, machined-metal shutter release. The chosen colour is anodised into a simple concentric
 * metal button: no gem, no oversized gloss arcs, no knurled bezel.
 *
 * The callback fires on pointer DOWN (not on release) so the shutter sound and capture request start
 * immediately when the user presses.
 */
@Composable
fun ShutterButton(
    color: ShutterColor,
    enabled: Boolean,
    onPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.955f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 1100f),
        label = "shutterPress",
    )
    val highlight = Color(color.highlight)
    val base = Color(color.base)
    val shade = Color(color.shade)
    val ink = Color(color.ink)

    Canvas(
        modifier = modifier
            .size(90.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.42f
            }
            .semantics {
                contentDescription = "快门"
                role = androidx.compose.ui.semantics.Role.Button
                onClick(label = "拍照") {
                    if (enabled) {
                        onPress()
                        true
                    } else false
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    pressed = true
                    try {
                        onPress()
                        waitForUpOrCancellation()
                    } finally {
                        pressed = false
                    }
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val c = Offset(w * 0.5f, h * 0.475f)
        val r = min(w, h) * 0.405f

        // Ground shadow.
        drawCircle(
            color = Color.Black.copy(alpha = 0.58f),
            radius = r * 1.02f,
            center = c + Offset(0f, r * 0.085f),
        )
        if (enabled) {
            drawCircle(color = base.copy(alpha = 0.07f), radius = r * 1.16f, center = c)
        }

        // Subtle machining marks on the outer metal rim.
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(
                    lerp(base, Color.White, 0.58f),
                    lerp(base, shade, 0.55f),
                    lerp(base, Color.Black, 0.30f),
                    base,
                    lerp(base, Color.White, 0.42f),
                    shade,
                    lerp(base, Color.White, 0.58f),
                ),
                center = c,
            ),
            radius = r,
            center = c,
        )
        for (i in 0 until 44) {
            val a = i * 360f / 44f * PI.toFloat() / 180f
            val rr0 = r * 0.86f
            val rr1 = r * 0.965f
            drawLine(
                color = if (i % 2 == 0) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.14f),
                start = c + Offset(cos(a) * rr0, sin(a) * rr0),
                end = c + Offset(cos(a) * rr1, sin(a) * rr1),
                strokeWidth = maxOf(1f, r * 0.012f),
            )
        }
        drawCircle(
            color = Color.Black.copy(alpha = 0.42f),
            radius = r,
            center = c,
            style = Stroke(width = r * 0.035f),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.40f),
            radius = r * 0.972f,
            center = c,
            style = Stroke(width = r * 0.018f),
        )

        // Single machined step down to the concave metal face.
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(lerp(base, Color.White, 0.22f), base, lerp(base, shade, 0.82f)),
                start = c + Offset(-r * 0.78f, -r * 0.82f),
                end = c + Offset(r * 0.82f, r * 0.86f),
            ),
            radius = r * 0.80f,
            center = c,
        )
        drawCircle(
            color = Color.Black.copy(alpha = 0.34f),
            radius = r * 0.80f,
            center = c,
            style = Stroke(width = r * 0.030f),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.24f),
            radius = r * 0.755f,
            center = c,
            style = Stroke(width = r * 0.018f),
        )

        // Shallow concave dish.
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    lerp(base, Color.White, 0.30f),
                    base,
                    lerp(base, shade, 0.72f),
                    shade,
                ),
                center = c + Offset(-r * 0.22f, -r * 0.24f),
                radius = r * 1.03f,
            ),
            radius = r * 0.66f,
            center = c,
        )
        // One soft rim reflection only.
        drawArc(
            color = Color.White.copy(alpha = 0.26f),
            startAngle = 204f,
            sweepAngle = 72f,
            useCenter = false,
            topLeft = Offset(c.x - r * 0.61f, c.y - r * 0.61f),
            size = Size(r * 1.22f, r * 1.22f),
            style = Stroke(width = r * 0.020f, cap = StrokeCap.Round),
        )
        drawCircle(
            color = Color.Black.copy(alpha = 0.22f),
            radius = r * 0.64f,
            center = c,
            style = Stroke(width = r * 0.020f),
        )

        // A small turned-metal centre cap.
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(lerp(base, Color.White, 0.42f), base, lerp(shade, Color.Black, 0.10f)),
                start = c + Offset(-r * 0.19f, -r * 0.20f),
                end = c + Offset(r * 0.20f, r * 0.21f),
            ),
            radius = r * 0.205f,
            center = c,
        )
        drawCircle(
            color = ink.copy(alpha = 0.55f),
            radius = r * 0.205f,
            center = c,
            style = Stroke(width = r * 0.026f),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.28f),
            radius = r * 0.035f,
            center = c + Offset(-r * 0.05f, -r * 0.055f),
        )
    }
}

/**
 * Side-on lens, facing right: a short chrome mount at the rear (left), the ribbed barrel and a
 * straight cylindrical hood at the front (right). Ultra-wide, main and telephoto lenses use
 * different barrel lengths so the bottom-right icon follows the active focal-length class.
 */
@Composable
fun SideLensIcon(
    modifier: Modifier = Modifier,
    kind: LensIconKind = LensIconKind.MAIN,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val axisY = h * 0.45f
        val totalW = w * when (kind) {
            LensIconKind.ULTRA_WIDE -> 0.62f
            LensIconKind.MAIN -> 0.74f
            LensIconKind.TELEPHOTO -> 0.92f
        }
        val x0 = (w - totalW) / 2f
        val x1 = x0 + totalW

        val mountW = w * 0.046f
        val rearW = w * 0.060f
        val hoodW = w * when (kind) {
            LensIconKind.ULTRA_WIDE -> 0.130f
            LensIconKind.MAIN -> 0.155f
            LensIconKind.TELEPHOTO -> 0.205f
        }
        val barrelX = x0 + mountW + rearW
        val barrelEnd = x1 - hoodW
        val barrelW = (barrelEnd - barrelX).coerceAtLeast(w * 0.10f)

        // A single soft contact shadow.
        drawOval(
            color = Color.Black.copy(alpha = 0.46f),
            topLeft = Offset(x0 + totalW * 0.07f, h * 0.80f),
            size = Size(totalW * 0.86f, h * 0.085f),
        )

        val barrelH = h * 0.47f
        val barrelTop = axisY - barrelH / 2f
        // Only a little larger than the barrel: a real cylindrical hood, not a flared block.
        val hoodH = barrelH * 1.08f
        val hoodTop = axisY - hoodH / 2f
        val mountH = h * 0.32f
        val mountTop = axisY - mountH / 2f
        val fine = w * 0.006f

        // Short chrome bayonet mount at the rear.
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFFF0EDE4), Color(0xFFA6A9AC), Color(0xFF535558), Color(0xFFD4D2CA)),
                startY = mountTop,
                endY = mountTop + mountH,
            ),
            topLeft = Offset(x0, mountTop),
            size = Size(mountW, mountH),
            cornerRadius = CornerRadius(w * 0.010f, w * 0.010f),
        )
        drawRoundRect(
            color = Color(0xFF1D1F22),
            topLeft = Offset(x0 + mountW * 0.26f, mountTop + mountH * 0.22f),
            size = Size(mountW * 0.22f, mountH * 0.56f),
            cornerRadius = CornerRadius(w * 0.005f, w * 0.005f),
        )
        drawLine(
            color = Color.White.copy(alpha = 0.55f),
            start = Offset(x0 + mountW * 0.15f, mountTop + mountH * 0.16f),
            end = Offset(x0 + mountW * 0.85f, mountTop + mountH * 0.16f),
            strokeWidth = w * 0.005f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color.Black.copy(alpha = 0.30f),
            start = Offset(x0 + mountW * 0.15f, mountTop + mountH * 0.88f),
            end = Offset(x0 + mountW * 0.85f, mountTop + mountH * 0.88f),
            strokeWidth = w * 0.006f,
            cap = StrokeCap.Round,
        )

        // Narrow rear barrel, then the main barrel.
        val rearH = h * 0.42f
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF66696C), Color(0xFF2B2D30), Color(0xFF0A0B0C)),
                startY = axisY - rearH / 2f,
                endY = axisY + rearH / 2f,
            ),
            topLeft = Offset(x0 + mountW, axisY - rearH / 2f),
            size = Size(rearW, rearH),
            cornerRadius = CornerRadius(w * 0.010f, w * 0.010f),
        )
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF73777A), Color(0xFF303337), Color(0xFF151719), Color(0xFF040405)),
                startY = barrelTop,
                endY = barrelTop + barrelH,
            ),
            topLeft = Offset(barrelX, barrelTop),
            size = Size(barrelW, barrelH),
            cornerRadius = CornerRadius(w * 0.009f, w * 0.009f),
        )
        // Subtle bright lip where the rear barrel meets the main barrel.
        drawLine(
            color = Color.White.copy(alpha = 0.18f),
            start = Offset(barrelX + w * 0.006f, barrelTop + barrelH * 0.14f),
            end = Offset(barrelX + w * 0.006f, barrelTop + barrelH * 0.86f),
            strokeWidth = w * 0.0045f,
            cap = StrokeCap.Round,
        )

        // Ribbed zoom ring, kept close to the rear like a real short-tele zoom.
        val ringX = barrelX + barrelW * 0.21f
        val ringW = barrelW * 0.39f
        val ringTop = barrelTop - h * 0.014f
        val ringH = barrelH + h * 0.028f
        drawRoundRect(
            color = Color(0xFF1F2124),
            topLeft = Offset(ringX, ringTop),
            size = Size(ringW, ringH),
            cornerRadius = CornerRadius(w * 0.007f, w * 0.007f),
        )
        val ribCount = 16
        for (i in 0 until ribCount) {
            val x = ringX + ringW * (i + 0.5f) / ribCount
            drawLine(
                color = if (i % 2 == 0) Color.White.copy(alpha = 0.15f) else Color.Black.copy(alpha = 0.48f),
                start = Offset(x, ringTop + h * 0.028f),
                end = Offset(x, ringTop + ringH - h * 0.028f),
                strokeWidth = w * 0.004f,
            )
        }
        drawRoundRect(
            color = Color.White.copy(alpha = 0.15f),
            topLeft = Offset(ringX, ringTop + h * 0.005f),
            size = Size(ringW, h * 0.012f),
            cornerRadius = CornerRadius(w * 0.004f, w * 0.004f),
        )
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.35f),
            topLeft = Offset(ringX, ringTop + ringH - h * 0.017f),
            size = Size(ringW, h * 0.012f),
            cornerRadius = CornerRadius(w * 0.004f, w * 0.004f),
        )

        // Small distance-scale window with fine ticks and an amber index.
        val windowX = barrelX + barrelW * 0.69f
        val windowW = w * 0.045f
        val windowH = barrelH * 0.62f
        val windowTop = axisY - windowH / 2f
        drawRoundRect(
            color = Color(0xFF111214),
            topLeft = Offset(windowX, windowTop),
            size = Size(windowW, windowH),
            cornerRadius = CornerRadius(w * 0.006f, w * 0.006f),
        )
        for (i in 0..4) {
            val y = windowTop + windowH * (0.16f + i * 0.15f)
            drawLine(
                color = Color(0xFFD8D3C6).copy(alpha = 0.62f),
                start = Offset(windowX + windowW * 0.20f, y),
                end = Offset(windowX + windowW * (if (i % 2 == 0) 0.78f else 0.58f), y),
                strokeWidth = fine,
            )
        }
        drawCircle(
            color = Color(0xFFE69A4A),
            radius = w * 0.006f,
            center = Offset(windowX + windowW * 0.50f, windowTop + windowH * 0.88f),
        )

        // Tiny AF/MF switch on the lower barrel.
        val switchW = w * 0.046f
        val switchH = h * 0.085f
        val switchX = barrelX + barrelW * 0.08f
        val switchTop = axisY + barrelH * 0.24f
        drawRoundRect(
            color = Color(0xFF111214),
            topLeft = Offset(switchX, switchTop),
            size = Size(switchW, switchH),
            cornerRadius = CornerRadius(w * 0.006f, w * 0.006f),
        )
        drawRoundRect(
            color = Color(0xFF777B7E),
            topLeft = Offset(switchX + switchW * 0.20f, switchTop + switchH * 0.16f),
            size = Size(switchW * 0.26f, switchH * 0.50f),
            cornerRadius = CornerRadius(w * 0.003f, w * 0.003f),
        )

        // Soft top-edge reflection along the barrel.
        drawLine(
            color = Color.White.copy(alpha = 0.20f),
            start = Offset(barrelX + barrelW * 0.03f, barrelTop + barrelH * 0.12f),
            end = Offset(barrelEnd - barrelW * 0.03f, barrelTop + barrelH * 0.12f),
            strokeWidth = w * 0.009f,
            cap = StrokeCap.Round,
        )

        // Front collar between the barrel and the hood.
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF9A9DA0), Color(0xFF404346), Color(0xFF0B0C0D)),
                startY = axisY - hoodH * 0.47f,
                endY = axisY + hoodH * 0.47f,
            ),
            topLeft = Offset(barrelEnd - w * 0.010f, axisY - hoodH * 0.47f),
            size = Size(w * 0.030f, hoodH * 0.94f),
            cornerRadius = CornerRadius(w * 0.008f, w * 0.008f),
        )
        for (i in 0..2) {
            val x = barrelEnd - w * 0.006f + i * w * 0.0055f
            drawLine(
                color = Color.Black.copy(alpha = 0.25f),
                start = Offset(x, axisY - hoodH * 0.40f),
                end = Offset(x, axisY + hoodH * 0.40f),
                strokeWidth = w * 0.0025f,
            )
        }

        // Cylindrical lens hood: parallel top and bottom edges, rounded ends, no flare.
        drawRoundRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF85898C),
                    0.10f to Color(0xFF45484B),
                    0.36f to Color(0xFF202224),
                    0.75f to Color(0xFF0A0B0C),
                    1.00f to Color(0xFF030304),
                ),
                startY = hoodTop,
                endY = hoodTop + hoodH,
            ),
            topLeft = Offset(x1 - hoodW, hoodTop),
            size = Size(hoodW, hoodH),
            cornerRadius = CornerRadius(w * 0.010f, w * 0.010f),
        )
        // Fine top highlight and a darker bottom edge follow the cylinder.
        drawRoundRect(
            color = Color.White.copy(alpha = 0.22f),
            topLeft = Offset(x1 - hoodW + w * 0.012f, hoodTop + hoodH * 0.12f),
            size = Size(hoodW - w * 0.024f, w * 0.006f),
            cornerRadius = CornerRadius(w * 0.003f, w * 0.003f),
        )
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.35f),
            topLeft = Offset(x1 - hoodW + w * 0.008f, hoodTop + hoodH * 0.86f),
            size = Size(hoodW - w * 0.016f, w * 0.006f),
            cornerRadius = CornerRadius(w * 0.003f, w * 0.003f),
        )
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.46f),
            topLeft = Offset(x1 - hoodW, hoodTop),
            size = Size(hoodW, hoodH),
            cornerRadius = CornerRadius(w * 0.010f, w * 0.010f),
            style = Stroke(width = w * 0.0045f),
        )
        // Narrow metal lip at the very front of the hood.
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFFC7C3B9), Color(0xFF74777A), Color(0xFF242628), Color(0xFF090A0A)),
                startY = hoodTop + hoodH * 0.06f,
                endY = hoodTop + hoodH * 0.94f,
            ),
            topLeft = Offset(x1 - w * 0.020f, hoodTop + hoodH * 0.06f),
            size = Size(w * 0.015f, hoodH * 0.88f),
            cornerRadius = CornerRadius(w * 0.005f, w * 0.005f),
        )
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.44f),
            topLeft = Offset(x1 - w * 0.027f, hoodTop + hoodH * 0.085f),
            size = Size(w * 0.0045f, hoodH * 0.83f),
            cornerRadius = CornerRadius(w * 0.002f, w * 0.002f),
        )
    }
}

/** Compact strip-style flash switch. Tap cycles Off → Auto → On. */
@Composable
fun FlashModeButton(
    mode: FlashMode,
    enabled: Boolean,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val icon = when (mode) {
        FlashMode.OFF -> Icons.Rounded.FlashOff
        FlashMode.AUTO -> Icons.Rounded.FlashAuto
        FlashMode.ON -> Icons.Rounded.FlashOn
    }
    val label = when (mode) {
        FlashMode.OFF -> "闪光 关闭"
        FlashMode.AUTO -> "闪光 自动"
        FlashMode.ON -> "闪光 开启"
    }
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .size(width = 96.dp, height = 30.dp)
            .alpha(if (enabled) 1f else 0.50f)
            .clip(shape)
            .background(if (mode == FlashMode.OFF) Color.White.copy(alpha = 0.055f) else Amber.copy(alpha = 0.12f))
            .border(1.dp, if (mode == FlashMode.OFF) Color.White.copy(alpha = 0.11f) else Amber.copy(alpha = 0.30f), shape)
            .semantics {
                this.contentDescription = description
                role = androidx.compose.ui.semantics.Role.Button
            }
            .clickable(
                enabled = enabled,
                role = androidx.compose.ui.semantics.Role.Button,
                onClickLabel = "切换闪光灯",
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (mode == FlashMode.OFF) PaperDim else Amber,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                color = if (mode == FlashMode.OFF) PaperDim else Amber,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                letterSpacing = 0.2.sp,
                maxLines = 1,
            )
        }
    }
}

/** Side-view lens entry for the bottom-right corner. Opens the compact lens picker. */
@Composable
fun LensButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    lensKind: LensIconKind = LensIconKind.MAIN,
) {
    Box(
        modifier = modifier
            .size(width = 74.dp, height = 46.dp)
            .alpha(if (enabled) 1f else 0.42f)
            .clip(RoundedCornerShape(12.dp))
            .semantics {
                contentDescription = "切换镜头"
                role = androidx.compose.ui.semantics.Role.Button
            }
            .clickable(
                enabled = enabled,
                role = androidx.compose.ui.semantics.Role.Button,
                onClickLabel = "打开镜头选择",
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        SideLensIcon(
            modifier = Modifier.size(width = 68.dp, height = 42.dp),
            kind = lensKind,
        )
    }
}

/**
 * Bottom-left album entry. Disabled while a frame is capturing or developing.
 */
@Composable
fun AlbumButton(
    enabled: Boolean,
    photoCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.size(66.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .clip(RoundedCornerShape(19.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF2B2722).copy(alpha = if (enabled) 1f else 0.55f),
                            Color(0xFF141311).copy(alpha = if (enabled) 1f else 0.55f),
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    color = if (enabled) GlassLight else GlassLight.copy(alpha = 0.06f),
                    shape = RoundedCornerShape(19.dp),
                )
                .semantics {
                    contentDescription = "打开 Lucid 相册，共 $photoCount 张照片"
                }
                .clickable(
                    enabled = enabled,
                    role = androidx.compose.ui.semantics.Role.Button,
                    onClickLabel = "打开相册",
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PhotoLibrary,
                contentDescription = null,
                tint = Paper.copy(alpha = if (enabled) 0.94f else 0.32f),
                modifier = Modifier.size(28.dp),
            )
        }
        if (photoCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-2).dp, y = 2.dp)
                    .sizeIn(minWidth = 20.dp, minHeight = 20.dp)
                    .clip(CircleShape)
                    .background(if (enabled) Amber else Amber.copy(alpha = 0.45f))
                    .padding(horizontal = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (photoCount > 99) "99+" else photoCount.toString(),
                    color = Ink,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}
