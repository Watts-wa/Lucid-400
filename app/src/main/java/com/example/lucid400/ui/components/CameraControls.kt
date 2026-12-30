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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
 * Small, low-key flash switch. Off is completely frameless; a subtle translucent frame only appears
 * once the user has selected Auto or On. Tap cycles Off → Auto → On.
 */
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
        FlashMode.OFF -> "关闭"
        FlashMode.AUTO -> "自动"
        FlashMode.ON -> "开启"
    }
    val shape = RoundedCornerShape(50)
    val active = mode != FlashMode.OFF
    Box(
        modifier = modifier
            .height(30.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .clip(shape)
            .background(if (active) Amber.copy(alpha = 0.10f) else Color.Transparent)
            .border(1.dp, if (active) Amber.copy(alpha = 0.24f) else Color.Transparent, shape)
            .semantics {
                this.contentDescription = description
                role = androidx.compose.ui.semantics.Role.Button
            }
            .clickable(
                enabled = enabled,
                role = androidx.compose.ui.semantics.Role.Button,
                onClickLabel = "切换闪光灯",
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) Amber else PaperDim.copy(alpha = 0.78f),
                modifier = Modifier.size(12.dp),
            )
            Spacer(Modifier.width(3.dp))
            Text(
                text = label,
                color = if (active) Amber else PaperDim.copy(alpha = 0.78f),
                fontFamily = FontFamily.Monospace,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                fontSize = 8.5.sp,
                letterSpacing = 0.1.sp,
                maxLines = 1,
            )
        }
    }
}

/** Borderless current-focal-length entry for the bottom-right corner. Opens the focal picker. */
@Composable
fun FocalLengthButton(
    focalText: String,
    isCrop: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(36.dp)
            .widthIn(min = 62.dp)
            .alpha(if (enabled) 1f else 0.40f)
            .clip(RoundedCornerShape(10.dp))
            .semantics {
                contentDescription = "当前焦段 $focalText${if (isCrop) "，裁切" else ""}，点按切换"
                role = androidx.compose.ui.semantics.Role.Button
            }
            .clickable(
                enabled = enabled,
                role = androidx.compose.ui.semantics.Role.Button,
                onClickLabel = "打开焦段选择",
                onClick = onClick,
            )
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = focalText,
                color = Paper,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                letterSpacing = (-0.3).sp,
                maxLines = 1,
            )
            if (isCrop) {
                Spacer(Modifier.width(3.dp))
                Text(
                    text = "裁切",
                    color = PaperDim,
                    fontSize = 7.5.sp,
                    letterSpacing = 0.4.sp,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
        }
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
