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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.graphics.Path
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lucid400.model.ShutterColor
import com.example.lucid400.ui.theme.Amber
import com.example.lucid400.ui.theme.GlassLight
import com.example.lucid400.ui.theme.Ink
import com.example.lucid400.ui.theme.Paper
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
 * Side-on lens drawing shared by the bottom-right button and the quick lens picker. It is a
 * hand-drawn 3D silhouette of a zoom lens: flared hood on the left, ribbed zoom ring, distance
 * scale band, rear barrel and chrome mount on the right.
 */
@Composable
fun SideLensIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cy = h * 0.48f

        // Soft ground shadow.
        drawOval(
            color = Color.Black.copy(alpha = 0.55f),
            topLeft = Offset(w * 0.09f, h * 0.82f),
            size = Size(w * 0.84f, h * 0.13f),
        )

        // Large flared lens hood (left side).
        val hood = Path().apply {
            moveTo(w * 0.055f, h * 0.14f)
            cubicTo(w * 0.13f, h * 0.17f, w * 0.21f, h * 0.21f, w * 0.26f, h * 0.26f)
            lineTo(w * 0.26f, h * 0.74f)
            cubicTo(w * 0.21f, h * 0.79f, w * 0.13f, h * 0.83f, w * 0.055f, h * 0.86f)
            cubicTo(w * 0.095f, h * 0.70f, w * 0.095f, h * 0.30f, w * 0.055f, h * 0.14f)
            close()
        }
        drawPath(
            path = hood,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF777A7C), Color(0xFF35373A), Color(0xFF18191B), Color(0xFF060607)),
                startY = h * 0.14f,
                endY = h * 0.86f,
            ),
        )
        drawPath(hood, color = Color.Black.copy(alpha = 0.45f), style = Stroke(width = w * 0.014f))
        // A thin petal highlight along the top of the hood.
        drawArc(
            color = Color.White.copy(alpha = 0.22f),
            startAngle = 212f,
            sweepAngle = 56f,
            useCenter = false,
            topLeft = Offset(w * 0.075f, h * 0.17f),
            size = Size(w * 0.19f, h * 0.55f),
            style = Stroke(width = w * 0.012f, cap = StrokeCap.Round),
        )

        // Front collar.
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF707478), Color(0xFF2B2D30), Color(0xFF08090A)),
                startY = cy - h * 0.30f,
                endY = cy + h * 0.30f,
            ),
            topLeft = Offset(w * 0.24f, h * 0.24f),
            size = Size(w * 0.11f, h * 0.52f),
            cornerRadius = CornerRadius(w * 0.018f, w * 0.018f),
        )

        // Zoom barrel.
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF5D6063), Color(0xFF25272A), Color(0xFF111214), Color(0xFF020203)),
                startY = cy - h * 0.30f,
                endY = cy + h * 0.30f,
            ),
            topLeft = Offset(w * 0.33f, h * 0.25f),
            size = Size(w * 0.30f, h * 0.50f),
            cornerRadius = CornerRadius(w * 0.012f, w * 0.012f),
        )

        // Ribbed zoom ring.
        drawRoundRect(
            color = Color(0xFF2E3032),
            topLeft = Offset(w * 0.355f, h * 0.265f),
            size = Size(w * 0.17f, h * 0.47f),
            cornerRadius = CornerRadius(w * 0.006f, w * 0.006f),
        )
        for (i in 0..12) {
            val x = w * (0.365f + i * 0.0127f)
            drawLine(
                color = if (i % 2 == 0) Color.White.copy(alpha = 0.17f) else Color.Black.copy(alpha = 0.55f),
                start = Offset(x, h * 0.28f),
                end = Offset(x, h * 0.72f),
                strokeWidth = w * 0.005f,
            )
        }
        drawRoundRect(
            color = Color.White.copy(alpha = 0.18f),
            topLeft = Offset(w * 0.355f, h * 0.265f),
            size = Size(w * 0.17f, h * 0.035f),
            cornerRadius = CornerRadius(w * 0.004f, w * 0.004f),
        )

        // Distance-scale band with tiny focus marks and an amber index.
        drawRect(
            color = Color(0xFF1E2022),
            topLeft = Offset(w * 0.585f, h * 0.27f),
            size = Size(w * 0.065f, h * 0.45f),
        )
        for (i in 0..4) {
            drawLine(
                color = Color(0xFFD8D3C6).copy(alpha = 0.65f),
                start = Offset(w * 0.602f, h * (0.32f + i * 0.06f)),
                end = Offset(w * 0.622f, h * (0.32f + i * 0.06f)),
                strokeWidth = w * 0.0045f,
            )
        }
        drawCircle(Color(0xFFE69A4A), radius = w * 0.009f, center = Offset(w * 0.612f, h * 0.62f))

        // Rear barrel, tapering into the mount.
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF5A5D60), Color(0xFF25272A), Color(0xFF070809)),
                startY = cy - h * 0.26f,
                endY = cy + h * 0.26f,
            ),
            topLeft = Offset(w * 0.635f, h * 0.29f),
            size = Size(w * 0.150f, h * 0.42f),
            cornerRadius = CornerRadius(w * 0.018f, w * 0.018f),
        )
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.48f),
            topLeft = Offset(w * 0.635f, h * 0.29f),
            size = Size(w * 0.150f, h * 0.42f),
            cornerRadius = CornerRadius(w * 0.018f, w * 0.018f),
            style = Stroke(width = w * 0.008f),
        )

        // Chrome mount.
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFFE7E4DC), Color(0xFF9A9DA0), Color(0xFF4A4C4F), Color(0xFFC8C7C1)),
                startY = cy - h * 0.16f,
                endY = cy + h * 0.16f,
            ),
            topLeft = Offset(w * 0.77f, h * 0.37f),
            size = Size(w * 0.105f, h * 0.24f),
            cornerRadius = CornerRadius(w * 0.016f, w * 0.016f),
        )
        drawRoundRect(
            color = Color(0xFF202225),
            topLeft = Offset(w * 0.86f, h * 0.405f),
            size = Size(w * 0.045f, h * 0.15f),
            cornerRadius = CornerRadius(w * 0.010f, w * 0.010f),
        )
        for (i in 0..2) {
            drawCircle(
                color = Color.White.copy(alpha = 0.35f),
                radius = w * 0.008f,
                center = Offset(w * (0.79f + i * 0.027f), h * 0.42f),
            )
        }
        // Soft top-edge reflection across the barrel.
        drawLine(
            color = Color.White.copy(alpha = 0.18f),
            start = Offset(w * 0.315f, h * 0.285f),
            end = Offset(w * 0.755f, h * 0.300f),
            strokeWidth = w * 0.012f,
            cap = StrokeCap.Round,
        )
    }
}

/** Side-view lens entry for the bottom-right corner. Opens the compact lens picker. */
@Composable
fun LensButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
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
        SideLensIcon(modifier = Modifier.size(width = 68.dp, height = 42.dp))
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
