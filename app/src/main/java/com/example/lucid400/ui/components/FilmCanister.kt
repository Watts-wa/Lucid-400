package com.example.lucid400.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.example.lucid400.model.FilmStock
import com.example.lucid400.ui.theme.ConsolasStyle
import kotlin.math.max
import kotlin.math.min

/**
 * A dimensional, stock-specific 35 mm canister illustration. Shape, colour blocks, label text and
 * small motifs are all drawn in Compose Canvas; each preset has its own design (see FilmPackDesign).
 */
@Composable
fun FilmCanisterIcon(
    film: FilmStock,
    modifier: Modifier = Modifier,
    large: Boolean = false,
) {
    val d = remember(film.id) { FilmPackDesigns.of(film) }
    BoxWithConstraints(modifier = modifier) {
        val boxW = maxWidth
        val boxH = maxHeight
        val sideDp = minOf(boxW, boxH)
        val side = sideDp.value
        val labelTextWidth = boxW.value * 0.49f
        val showTop = side >= 44f
        val showBottom = side >= 74f
        // Small chips show the ISO digits; 60dp grid icons show the first line + ISO; large detail
        // illustrations (74dp+) show all three lines, including the full stock code.
        val mainText = if (side >= 72f) d.line2 else d.line2.filter { it.isDigit() }.take(4).ifEmpty { d.line2 }
        val mainPx = min(
            (side * 0.195f).coerceIn(7.0f, 21.5f),
            labelTextWidth / (0.62f * max(1, mainText.length)),
        ).coerceAtLeast(6.2f)
        val topPx = min(
            (side * 0.055f).coerceIn(3.0f, 6.2f),
            labelTextWidth / (0.62f * max(1, d.line1.length)),
        ).coerceAtLeast(2.8f)
        val bottomPx = min(
            (side * 0.048f).coerceIn(2.7f, 5.2f),
            labelTextWidth / (0.62f * max(1, d.line3.length)),
        ).coerceAtLeast(2.6f)

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val minD = min(w, h)
            val bodyTopColor = Color(d.bodyTop)
            val bodyMidColor = Color(d.bodyMid)
            val bodyBottomColor = Color(d.bodyBottom)
            val capTopColor = Color(d.capTop)
            val capMidColor = Color(d.capMid)
            val capBottomColor = Color(d.capBottom)
            val ink = Color(d.labelInk)
            val accent = Color(d.accent)

            // Soft two-layer contact shadow.
            drawOval(
                color = Color.Black.copy(alpha = 0.20f),
                topLeft = Offset(w * 0.15f, h * 0.855f),
                size = Size(w * 0.72f, h * 0.095f),
            )
            drawOval(
                color = Color.Black.copy(alpha = 0.42f),
                topLeft = Offset(w * 0.21f, h * 0.878f),
                size = Size(w * 0.58f, h * 0.060f),
            )

            val bodyLeft = w * 0.125f
            val bodyW = w * 0.61f
            val bodyRight = bodyLeft + bodyW
            val bodyTop = h * 0.145f
            val bodyH = h * 0.715f
            val bodyBottom = bodyTop + bodyH

            // --- Exposed film tongue/leader behind the canister on the right ---
            val leaderLeft = w * 0.655f
            val leaderTop = h * 0.395f
            val leaderBottom = h * 0.615f
            val leaderW = w * 0.325f
            if (side >= 40f) {
                val leaderPath = Path().apply {
                    moveTo(leaderLeft, leaderTop)
                    lineTo(leaderLeft + leaderW * 0.88f, leaderTop)
                    lineTo(leaderLeft + leaderW, leaderTop + h * 0.045f)
                    lineTo(leaderLeft + leaderW, leaderBottom - h * 0.045f)
                    lineTo(leaderLeft + leaderW * 0.88f, leaderBottom)
                    lineTo(leaderLeft, leaderBottom)
                    close()
                }
                val shadowPath = Path().apply {
                    moveTo(leaderLeft + w * 0.012f, leaderTop + h * 0.028f)
                    lineTo(leaderLeft + leaderW * 0.89f, leaderTop + h * 0.028f)
                    lineTo(leaderLeft + leaderW * 1.01f, leaderTop + h * 0.073f)
                    lineTo(leaderLeft + leaderW * 1.01f, leaderBottom - h * 0.017f)
                    lineTo(leaderLeft + leaderW * 0.89f, leaderBottom + h * 0.028f)
                    lineTo(leaderLeft + w * 0.012f, leaderBottom + h * 0.028f)
                    close()
                }
                drawPath(shadowPath, Color.Black.copy(alpha = 0.38f))
                drawPath(
                    leaderPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            lerp(Color(d.leader), Color.White, 0.20f),
                            Color(d.leader),
                            lerp(Color(d.leader), Color.Black, 0.26f),
                        ),
                        startY = leaderTop,
                        endY = leaderBottom,
                    ),
                )
                // Accent stripe running down the exposed film.
                drawRect(
                    color = accent.copy(alpha = 0.85f),
                    topLeft = Offset(leaderLeft + leaderW * 0.02f, leaderTop + (leaderBottom - leaderTop) * 0.43f),
                    size = Size(leaderW * 0.9f, (leaderBottom - leaderTop) * 0.14f),
                )
                // Sprocket holes, top and bottom.
                val holeW = w * 0.035f
                val holeH = h * 0.030f
                for (i in 0..2) {
                    val hx = leaderLeft + leaderW * (0.15f + 0.26f * i)
                    drawRoundRect(
                        color = Color(0xFF131210).copy(alpha = 0.88f),
                        topLeft = Offset(hx, leaderTop + h * 0.022f),
                        size = Size(holeW, holeH),
                        cornerRadius = CornerRadius(holeW * 0.26f, holeW * 0.26f),
                    )
                    drawRoundRect(
                        color = Color(0xFF131210).copy(alpha = 0.88f),
                        topLeft = Offset(hx, leaderBottom - h * 0.022f - holeH),
                        size = Size(holeW, holeH),
                        cornerRadius = CornerRadius(holeW * 0.26f, holeW * 0.26f),
                    )
                }
                drawLine(
                    color = Color.White.copy(alpha = 0.25f),
                    start = Offset(leaderLeft + leaderW * 0.04f, leaderTop + 1.5f),
                    end = Offset(leaderLeft + leaderW * 0.86f, leaderTop + 1.5f),
                    strokeWidth = max(1f, minD * 0.008f),
                )
            } else {
                // Tiny chip: a simple tongue tab instead of visible sprocket holes.
                drawRoundRect(
                    color = Color(d.leader),
                    topLeft = Offset(leaderLeft - w * 0.015f, h * 0.455f),
                    size = Size(leaderW * 0.60f, h * 0.12f),
                    cornerRadius = CornerRadius(w * 0.025f, w * 0.025f),
                )
                drawRect(
                    color = accent.copy(alpha = 0.85f),
                    topLeft = Offset(leaderLeft - w * 0.015f, h * 0.498f),
                    size = Size(leaderW * 0.60f, h * 0.035f),
                )
            }

            // --- Canister body: layered cylindrical gradients ---
            val bodyShape = CornerRadius(w * 0.075f, w * 0.075f)
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.00f to lerp(bodyMidColor, Color.White, 0.42f),
                        0.16f to lerp(bodyTopColor, Color.White, 0.10f),
                        0.42f to bodyMidColor,
                        0.72f to lerp(bodyMidColor, bodyBottomColor, 0.55f),
                        0.90f to lerp(bodyBottomColor, Color.Black, 0.18f),
                        1.00f to lerp(bodyBottomColor, Color.Black, 0.50f),
                    ),
                    startX = bodyLeft,
                    endX = bodyRight,
                ),
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyW, bodyH),
                cornerRadius = bodyShape,
            )
            // Top/bottom falloff makes the cylinder read as rounded even where the label sits.
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to Color.Black.copy(alpha = 0.26f),
                        0.10f to Color.Transparent,
                        0.84f to Color.Transparent,
                        1.00f to Color.Black.copy(alpha = 0.34f),
                    ),
                    startY = bodyTop,
                    endY = bodyBottom,
                ),
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyW, bodyH),
                cornerRadius = bodyShape,
            )
            // Vertical specular highlight.
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.34f), Color.Transparent),
                    startX = bodyLeft + bodyW * 0.085f,
                    endX = bodyLeft + bodyW * 0.175f,
                ),
                topLeft = Offset(bodyLeft + bodyW * 0.085f, bodyTop + bodyH * 0.045f),
                size = Size(bodyW * 0.09f, bodyH * 0.86f),
                cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
            )
            // Soft reflected light near the right edge, then a darker rim.
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.14f), Color.Black.copy(alpha = 0.18f)),
                    startX = bodyRight - bodyW * 0.16f,
                    endX = bodyRight,
                ),
                topLeft = Offset(bodyRight - bodyW * 0.16f, bodyTop + bodyH * 0.04f),
                size = Size(bodyW * 0.16f, bodyH * 0.88f),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
            )

            // --- Wrap-around paper label ---
            val labelInset = bodyW * 0.050f
            val labelLeft = bodyLeft + labelInset
            val labelW = bodyW - labelInset * 2f
            val labelTop = h * 0.335f
            val labelH = h * 0.390f
            val labelBottom = labelTop + labelH
            val labelColor = Color(d.labelBg)
            drawRect(
                brush = Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.0f to lerp(labelColor, Color.White, 0.16f),
                        0.18f to labelColor,
                        0.75f to labelColor,
                        1.0f to lerp(labelColor, Color.Black, 0.26f),
                    ),
                    startX = labelLeft,
                    endX = labelLeft + labelW,
                ),
                topLeft = Offset(labelLeft, labelTop),
                size = Size(labelW, labelH),
            )
            // Thin accent edges at the top and bottom of the label, leaving the centre clean for text.
            val bandH = labelH * 0.080f
            drawRect(Color(d.bandTop), Offset(labelLeft, labelTop), Size(labelW, bandH))
            drawRect(Color(d.bandBottom), Offset(labelLeft, labelBottom - bandH), Size(labelW, bandH))
            drawLine(
                color = Color.Black.copy(alpha = 0.22f),
                start = Offset(labelLeft, labelTop - 1f),
                end = Offset(labelLeft + labelW, labelTop - 1f),
                strokeWidth = max(1f, minD * 0.010f),
            )
            drawLine(
                color = Color.White.copy(alpha = 0.20f),
                start = Offset(labelLeft, labelTop + 1f),
                end = Offset(labelLeft + labelW, labelTop + 1f),
                strokeWidth = max(1f, minD * 0.006f),
            )

            drawPackMotif(
                style = d.style,
                accent = accent,
                ink = ink,
                labelColor = labelColor,
                bodyLeft = bodyLeft,
                bodyRight = bodyRight,
                bodyTop = bodyTop,
                bodyBottom = bodyBottom,
                labelLeft = labelLeft,
                labelRight = labelLeft + labelW,
                labelTop = labelTop,
                labelBottom = labelBottom,
                topBandBottom = labelTop + bandH,
                bottomBandTop = labelBottom - bandH,
                w = w, h = h, minD = minD,
            )

            // --- Top cap and spindle nub ---
            val capLeft = bodyLeft + bodyW * 0.07f
            val capW = bodyW * 0.86f
            val capBrush = Brush.horizontalGradient(
                colors = listOf(
                    lerp(capTopColor, Color.White, 0.40f),
                    capTopColor,
                    capMidColor,
                    capBottomColor,
                ),
                startX = capLeft,
                endX = capLeft + capW,
            )
            drawRoundRect(
                brush = capBrush,
                topLeft = Offset(bodyLeft + bodyW * 0.34f, h * 0.030f),
                size = Size(bodyW * 0.32f, h * 0.075f),
                cornerRadius = CornerRadius(w * 0.035f, w * 0.035f),
            )
            drawRoundRect(
                brush = capBrush,
                topLeft = Offset(capLeft, h * 0.075f),
                size = Size(capW, h * 0.108f),
                cornerRadius = CornerRadius(w * 0.055f, w * 0.055f),
            )
            // Bevel highlights and two dark ridges.
            drawLine(
                color = Color.White.copy(alpha = 0.38f),
                start = Offset(capLeft + capW * 0.08f, h * 0.086f),
                end = Offset(capLeft + capW * 0.86f, h * 0.086f),
                strokeWidth = max(1f, minD * 0.010f),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color.Black.copy(alpha = 0.26f),
                start = Offset(capLeft + capW * 0.04f, h * 0.135f),
                end = Offset(capLeft + capW * 0.96f, h * 0.135f),
                strokeWidth = max(1f, minD * 0.012f),
            )
            drawLine(
                color = Color.Black.copy(alpha = 0.34f),
                start = Offset(capLeft + capW * 0.02f, h * 0.180f),
                end = Offset(capLeft + capW * 0.98f, h * 0.180f),
                strokeWidth = max(1f, minD * 0.014f),
            )
            drawLine(
                color = Color.White.copy(alpha = 0.22f),
                start = Offset(capLeft + capW * 0.06f, h * 0.142f),
                end = Offset(capLeft + capW * 0.94f, h * 0.142f),
                strokeWidth = max(1f, minD * 0.006f),
            )

            // --- Bottom cap ---
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        lerp(capTopColor, Color.White, 0.22f),
                        capMidColor,
                        capBottomColor,
                        lerp(capBottomColor, Color.Black, 0.35f),
                    ),
                    startX = capLeft,
                    endX = capLeft + capW,
                ),
                topLeft = Offset(capLeft, h * 0.800f),
                size = Size(capW, h * 0.120f),
                cornerRadius = CornerRadius(w * 0.050f, w * 0.050f),
            )
            drawLine(
                color = Color.White.copy(alpha = 0.24f),
                start = Offset(capLeft + capW * 0.07f, h * 0.812f),
                end = Offset(capLeft + capW * 0.93f, h * 0.812f),
                strokeWidth = max(1f, minD * 0.008f),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color.Black.copy(alpha = 0.32f),
                start = Offset(capLeft + capW * 0.03f, h * 0.862f),
                end = Offset(capLeft + capW * 0.97f, h * 0.862f),
                strokeWidth = max(1f, minD * 0.012f),
            )
            drawLine(
                color = Color.Black.copy(alpha = 0.42f),
                start = Offset(capLeft + capW * 0.03f, h * 0.918f),
                end = Offset(capLeft + capW * 0.97f, h * 0.918f),
                strokeWidth = max(1f, minD * 0.014f),
            )

            // Crisp outer outline.
            drawRoundRect(
                color = Color.White.copy(alpha = 0.12f),
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyW, bodyH),
                cornerRadius = bodyShape,
                style = Stroke(width = max(1f, minD * 0.008f)),
            )
        }

        // --- Printed label typography (Inconsolata, the open Consolas-style face) ---
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = boxW * 0.1555f, y = boxH * 0.030f)
                .width(boxW * 0.549f)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (showTop) {
                Text(
                    text = d.line1,
                    color = Color(d.labelInk),
                    fontFamily = ConsolasStyle,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = topPx.sp,
                    letterSpacing = 0.25.sp,
                    lineHeight = (topPx * 1.15f).sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Text(
                text = mainText,
                color = Color(d.labelInk),
                fontFamily = ConsolasStyle,
                fontWeight = FontWeight.Bold,
                fontSize = mainPx.sp,
                letterSpacing = (-0.3).sp,
                lineHeight = (mainPx * 1.06f).sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
            )
            if (showBottom) {
                Text(
                    text = d.line3,
                    color = Color(d.labelInk).copy(alpha = 0.92f),
                    fontFamily = ConsolasStyle,
                    fontWeight = FontWeight.Medium,
                    fontSize = bottomPx.sp,
                    letterSpacing = 0.15.sp,
                    lineHeight = (bottomPx * 1.18f).sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/**
 * Small per-stock graphics: colour rules, slashes, rings and stamp-like marks. Kept around the
 * label edges / body margins so the printed text in the centre always stays legible.
 */
private fun DrawScope.drawPackMotif(
    style: PackStyle, accent: Color, ink: Color, labelColor: Color,
    bodyLeft: Float, bodyRight: Float, bodyTop: Float, bodyBottom: Float,
    labelLeft: Float, labelRight: Float, labelTop: Float, labelBottom: Float,
    topBandBottom: Float, bottomBandTop: Float,
    w: Float, h: Float, minD: Float,
) {
    val bodyW = bodyRight - bodyLeft
    val labelW = labelRight - labelLeft
    val labelH = labelBottom - labelTop
    val fine = max(1f, minD * 0.010f)
    val upperBandTop = bodyTop + (labelTop - bodyTop) * 0.38f
    val lowerBandTop = labelBottom + (bodyBottom - labelBottom) * 0.25f
    val lowerBandH = (bodyBottom - labelBottom) * 0.50f
    fun line(color: Color, y: Float, x0: Float = bodyLeft + bodyW * 0.06f, x1: Float = bodyRight - bodyW * 0.06f, width: Float = fine) =
        drawLine(color, Offset(x0, y), Offset(x1, y), width, cap = StrokeCap.Round)
    fun diag(color: Color, yTop: Float, yBottom: Float, x0: Float, x1: Float, width: Float = fine) =
        drawLine(color, Offset(x0, yTop), Offset(x1, yBottom), width, cap = StrokeCap.Round)

    when (style) {
        PackStyle.PORTRA -> {
            line(Color(0xFF1E3A6C).copy(alpha = 0.85f), upperBandTop, width = fine * 1.3f)
            line(Color(0xFFE0702A).copy(alpha = 0.9f), upperBandTop + h * 0.020f, width = fine * 1.3f)
            drawRect(Color(0xFFE0702A), Offset(labelRight - labelW * 0.045f, labelTop), Size(labelW * 0.045f, labelH))
        }
        PackStyle.GOLD -> {
            line(Color(0xFFD42520).copy(alpha = 0.8f), upperBandTop, width = fine * 1.3f)
            line(Color(0xFFD42520).copy(alpha = 0.8f), upperBandTop + h * 0.021f, width = fine)
            line(Color(0xFFD42520).copy(alpha = 0.55f), topBandBottom + labelH * 0.020f, labelLeft + labelW * 0.12f, labelRight - labelW * 0.12f, fine * 0.9f)
            line(Color(0xFFD42520).copy(alpha = 0.55f), bottomBandTop - labelH * 0.020f, labelLeft + labelW * 0.12f, labelRight - labelW * 0.12f, fine * 0.9f)
        }
        PackStyle.EKTAR -> {
            val colors = listOf(Color(0xFFE8612A), Color(0xFFF2C21B), Color(0xFF4AA46B), Color(0xFFF4EFE2), Color(0xFF263C59))
            val y = labelTop + (topBandBottom - labelTop) * 0.5f
            for (i in colors.indices) {
                val x = labelLeft + labelW * (0.16f + i * 0.17f)
                drawLine(colors[i], Offset(x, y), Offset(x + labelW * 0.09f, y), fine * 1.4f, cap = StrokeCap.Round)
            }
            diag(Color(0xFFE8612A).copy(alpha = 0.75f), lowerBandTop, lowerBandTop + lowerBandH, bodyLeft + bodyW * 0.25f, bodyLeft + bodyW * 0.07f, fine * 2.0f)
            diag(Color(0xFFF1B62D).copy(alpha = 0.8f), lowerBandTop, lowerBandTop + lowerBandH, bodyLeft + bodyW * 0.83f, bodyLeft + bodyW * 0.92f, fine * 2.0f)
        }
        PackStyle.ULTRAMAX -> {
            line(Color(0xFFD42127).copy(alpha = 0.9f), upperBandTop, width = fine * 1.4f)
            line(Color(0xFF1F4E9C).copy(alpha = 0.9f), upperBandTop + h * 0.022f, width = fine * 1.4f)
            drawRoundRect(Color(0xFFD42127), Offset(labelLeft + labelW * 0.035f, labelTop), Size(labelW * 0.03f, labelH))
            drawRoundRect(Color(0xFF1F4E9C), Offset(labelRight - labelW * 0.065f, labelTop), Size(labelW * 0.03f, labelH))
        }
        PackStyle.E100 -> {
            line(Color(0xFFF4EFE2).copy(alpha = 0.85f), upperBandTop, width = fine)
            val ys = arrayOf(Color(0xFFE97824), Color(0xFFF2C448), Color(0xFF8AB7DD))
            for (i in ys.indices) {
                val x = bodyLeft + bodyW * (0.28f + i * 0.15f)
                diag(ys[i].copy(alpha = 0.95f), lowerBandTop - h * 0.005f, lowerBandTop + lowerBandH + h * 0.005f, x, x - w * 0.055f, fine * 2.2f)
            }
        }
        PackStyle.SUPERIA -> {
            line(Color(0xFFE2CE49).copy(alpha = 0.85f), upperBandTop, width = fine)
            val cx = bodyLeft + bodyW * 0.75f
            val cy = lowerBandTop + lowerBandH * 0.5f
            drawArc(Color(0xFFD12B7C).copy(alpha = 0.9f), 160f, 200f, false, Offset(cx - w * 0.085f, cy - w * 0.085f), Size(w * 0.17f, w * 0.17f), style = Stroke(fine * 2.0f))
            drawArc(Color(0xFFE2CE49).copy(alpha = 0.9f), 170f, 195f, false, Offset(cx - w * 0.060f, cy - w * 0.060f), Size(w * 0.12f, w * 0.12f), style = Stroke(fine * 1.8f))
            drawArc(Color(0xFF7BCA8D).copy(alpha = 0.8f), 175f, 185f, false, Offset(cx - w * 0.040f, cy - w * 0.040f), Size(w * 0.08f, w * 0.08f), style = Stroke(fine * 1.6f))
        }
        PackStyle.PRO400H -> {
            val y0 = upperBandTop
            diag(Color(0xFF86BDA4).copy(alpha = 0.8f), y0, y0 + h * 0.052f, bodyLeft + bodyW * 0.28f, bodyLeft + bodyW * 0.17f, fine * 2.4f)
            diag(Color(0xFFE2B7BF).copy(alpha = 0.85f), y0, y0 + h * 0.052f, bodyLeft + bodyW * 0.38f, bodyLeft + bodyW * 0.27f, fine * 2.4f)
            diag(Color(0xFF86BDA4).copy(alpha = 0.8f), lowerBandTop, lowerBandTop + lowerBandH, bodyLeft + bodyW * 0.78f, bodyLeft + bodyW * 0.88f, fine * 2.2f)
            diag(Color(0xFFE2B7BF).copy(alpha = 0.85f), lowerBandTop, lowerBandTop + lowerBandH, bodyLeft + bodyW * 0.87f, bodyLeft + bodyW * 0.97f, fine * 2.2f)
        }
        PackStyle.VELVIA -> {
            drawRect(
                Color(0xFFB5943C).copy(alpha = 0.80f),
                Offset(labelLeft + labelW * 0.025f, labelTop + labelH * 0.105f),
                Size(labelW * 0.95f, fine),
            )
            drawRect(
                Color(0xFFB5943C).copy(alpha = 0.80f),
                Offset(labelLeft + labelW * 0.025f, labelBottom - labelH * 0.105f - fine),
                Size(labelW * 0.95f, fine),
            )
            drawRect(Color(0xFF1C4A32).copy(alpha = 0.85f), Offset(labelLeft, labelTop), Size(labelW * 0.030f, labelH))
            drawRect(Color(0xFFB5943C).copy(alpha = 0.85f), Offset(labelRight - labelW * 0.030f, labelTop), Size(labelW * 0.030f, labelH))
        }
        PackStyle.PROVIA -> {
            line(Color(0xFFE8EFF2).copy(alpha = 0.80f), upperBandTop, width = fine)
            diag(Color(0xFFAEB9C1).copy(alpha = 0.85f), lowerBandTop, lowerBandTop + lowerBandH, bodyLeft + bodyW * 0.22f, bodyLeft + bodyW * 0.13f, fine * 2.4f)
            diag(Color(0xFF3D8994).copy(alpha = 0.9f), lowerBandTop, lowerBandTop + lowerBandH, bodyLeft + bodyW * 0.32f, bodyLeft + bodyW * 0.23f, fine * 2.4f)
            line(Color(0xFF26656A).copy(alpha = 0.85f), topBandBottom + labelH * 0.020f, labelLeft + labelW * 0.08f, labelRight - labelW * 0.08f, fine * 0.9f)
        }
        PackStyle.ACROS -> {
            diag(Color(0xFF8FB4C8).copy(alpha = 0.85f), lowerBandTop, lowerBandTop + lowerBandH, bodyLeft + bodyW * 0.30f, bodyLeft + bodyW * 0.20f, fine * 2.0f)
            diag(Color(0xFF8FB4C8).copy(alpha = 0.55f), lowerBandTop, lowerBandTop + lowerBandH, bodyLeft + bodyW * 0.42f, bodyLeft + bodyW * 0.32f, fine * 1.2f)
            drawRect(Color(0xFF7E9CAE).copy(alpha = 0.9f), Offset(labelRight - labelW * 0.035f, labelTop), Size(labelW * 0.035f, labelH))
        }
        PackStyle.TRIX -> {
            line(Color(0xFF111111).copy(alpha = 0.75f), topBandBottom + labelH * 0.022f, labelLeft + labelW * 0.12f, labelRight - labelW * 0.12f, fine * 0.9f)
            line(Color(0xFF111111).copy(alpha = 0.75f), bottomBandTop - labelH * 0.022f, labelLeft + labelW * 0.12f, labelRight - labelW * 0.12f, fine * 0.9f)
            for (i in 0..4) {
                val x = bodyLeft + bodyW * (0.17f + i * 0.155f)
                drawRoundRect(
                    color = if (i % 2 == 0) Color(0xFFF2C21B).copy(alpha = 0.92f) else Color(0xFF111111).copy(alpha = 0.9f),
                    topLeft = Offset(x, lowerBandTop + lowerBandH * 0.22f),
                    size = Size(bodyW * 0.075f, lowerBandH * 0.55f),
                    cornerRadius = CornerRadius(fine, fine),
                )
            }
        }
        PackStyle.HP5 -> {
            line(Color(0xFFEDE7D8).copy(alpha = 0.8f), upperBandTop, width = fine)
            diag(Color(0xFF2E7D4F).copy(alpha = 0.9f), lowerBandTop, lowerBandTop + lowerBandH, bodyLeft + bodyW * 0.22f, bodyLeft + bodyW * 0.12f, fine * 2.5f)
            diag(Color(0xFFEDE7D8).copy(alpha = 0.8f), lowerBandTop, lowerBandTop + lowerBandH, bodyLeft + bodyW * 0.33f, bodyLeft + bodyW * 0.23f, fine * 2.0f)
            diag(Color(0xFF2E7D4F).copy(alpha = 0.9f), lowerBandTop, lowerBandTop + lowerBandH, bodyLeft + bodyW * 0.44f, bodyLeft + bodyW * 0.34f, fine * 2.5f)
        }
        PackStyle.DELTA -> {
            drawRect(Color(0xFFE5C231).copy(alpha = 0.95f), Offset(labelLeft, labelTop), Size(labelW * 0.035f, labelH))
            diag(Color(0xFF111111).copy(alpha = 0.85f), lowerBandTop, lowerBandTop + lowerBandH, bodyLeft + bodyW * 0.24f, bodyLeft + bodyW * 0.11f, fine * 2.5f)
            diag(Color(0xFFE5C231).copy(alpha = 0.9f), lowerBandTop, lowerBandTop + lowerBandH, bodyLeft + bodyW * 0.86f, bodyLeft + bodyW * 0.73f, fine * 2.5f)
        }
        PackStyle.CINESTILL -> {
            // Cream stamp-like frame around the red label.
            val inset = labelW * 0.035f
            drawRect(
                color = Color(0xFFF1E5D2).copy(alpha = 0.82f),
                topLeft = Offset(labelLeft + inset, topBandBottom + labelH * 0.020f),
                size = Size(labelW - inset * 2f, bottomBandTop - topBandBottom - labelH * 0.040f),
                style = Stroke(width = fine),
            )
            val y = lowerBandTop + lowerBandH * 0.5f
            drawRect(
                color = Color(0xFFF1E5D2).copy(alpha = 0.85f),
                topLeft = Offset(bodyLeft + bodyW * 0.20f, y - lowerBandH * 0.24f),
                size = Size(bodyW * 0.16f, lowerBandH * 0.48f),
                style = Stroke(width = fine * 1.2f),
            )
            line(Color(0xFFF1E5D2).copy(alpha = 0.75f), y, bodyLeft + bodyW * 0.42f, bodyRight - bodyW * 0.16f, fine)
            line(Color(0xFFE07B62).copy(alpha = 0.75f), y + h * 0.020f, bodyLeft + bodyW * 0.42f, bodyRight - bodyW * 0.24f, fine * 0.9f)
        }
        PackStyle.LOMO -> {
            line(Color(0xFF49D5C4).copy(alpha = 0.80f), upperBandTop, width = fine * 1.4f)
            line(Color(0xFFE53D9A).copy(alpha = 0.85f), upperBandTop + h * 0.022f, width = fine * 1.4f)
            diag(Color(0xFF49D5C4).copy(alpha = 0.80f), lowerBandTop, lowerBandTop + lowerBandH, bodyLeft + bodyW * 0.20f, bodyLeft + bodyW * 0.10f, fine * 2.0f)
            diag(Color(0xFFE53D9A).copy(alpha = 0.85f), lowerBandTop, lowerBandTop + lowerBandH, bodyLeft + bodyW * 0.31f, bodyLeft + bodyW * 0.21f, fine * 2.2f)
            diag(Color.White.copy(alpha = 0.55f), lowerBandTop, lowerBandTop + lowerBandH, bodyLeft + bodyW * 0.42f, bodyLeft + bodyW * 0.32f, fine * 1.2f)
            drawCircle(Color.White.copy(alpha = 0.55f), radius = fine * 1.3f, center = Offset(labelLeft + labelW * 0.06f, labelTop + labelH * 0.10f))
            drawCircle(Color(0xFF49D5C4), radius = fine * 1.3f, center = Offset(labelRight - labelW * 0.06f, labelBottom - labelH * 0.10f))
        }
        PackStyle.LUCKY_C400 -> {
            line(Color(0xFFF1C453).copy(alpha = 0.85f), topBandBottom + labelH * 0.020f, labelLeft + labelW * 0.10f, labelRight - labelW * 0.10f, fine * 0.9f)
            line(Color(0xFFF1C453).copy(alpha = 0.85f), bottomBandTop - labelH * 0.020f, labelLeft + labelW * 0.10f, labelRight - labelW * 0.10f, fine * 0.9f)
            diag(Color(0xFFF1C453).copy(alpha = 0.9f), lowerBandTop, lowerBandTop + lowerBandH, bodyLeft + bodyW * 0.23f, bodyLeft + bodyW * 0.11f, fine * 2.3f)
            diag(Color(0xFFB51D25).copy(alpha = 0.95f), lowerBandTop, lowerBandTop + lowerBandH, bodyLeft + bodyW * 0.34f, bodyLeft + bodyW * 0.22f, fine * 2.3f)
            val cx = bodyLeft + bodyW * 0.72f
            val cy = lowerBandTop + lowerBandH * 0.5f
            val r = w * 0.045f
            val diamond = Path().apply { moveTo(cx, cy - r); lineTo(cx + r, cy); lineTo(cx, cy + r); lineTo(cx - r, cy); close() }
            drawPath(diamond, Color(0xFFF1C453))
            drawPath(diamond, Color(0xFFB51D25), style = Stroke(fine))
        }
        PackStyle.LUCKY_C200 -> {
            line(Color(0xFF2B8C92).copy(alpha = 0.9f), upperBandTop, width = fine * 1.3f)
            line(Color(0xFFF6D4A4).copy(alpha = 0.9f), upperBandTop + h * 0.022f, width = fine * 1.3f)
            diag(Color(0xFF2B8C92).copy(alpha = 0.85f), lowerBandTop, lowerBandTop + lowerBandH, bodyLeft + bodyW * 0.24f, bodyLeft + bodyW * 0.12f, fine * 2.3f)
            diag(Color(0xFFF6D4A4).copy(alpha = 0.9f), lowerBandTop, lowerBandTop + lowerBandH, bodyLeft + bodyW * 0.35f, bodyLeft + bodyW * 0.23f, fine * 2.3f)
            val cx = bodyLeft + bodyW * 0.74f
            val cy = lowerBandTop + lowerBandH * 0.5f
            val r = w * 0.042f
            val diamond = Path().apply { moveTo(cx, cy - r); lineTo(cx + r, cy); lineTo(cx, cy + r); lineTo(cx - r, cy); close() }
            drawPath(diamond, Color(0xFF2B8C92))
            drawPath(diamond, Color(0xFFF6D4A4), style = Stroke(fine))
        }
        PackStyle.LUCKY_SHD100 -> {
            drawRect(Color(0xFFB5222A).copy(alpha = 0.92f), Offset(labelLeft, labelTop), Size(labelW * 0.038f, labelH))
            line(Color(0xFFB5222A).copy(alpha = 0.85f), upperBandTop, width = fine * 1.2f)
            diag(Color(0xFFE9E2D2).copy(alpha = 0.8f), lowerBandTop, lowerBandTop + lowerBandH, bodyLeft + bodyW * 0.24f, bodyLeft + bodyW * 0.12f, fine * 2.2f)
            diag(Color(0xFFB5222A).copy(alpha = 0.95f), lowerBandTop, lowerBandTop + lowerBandH, bodyLeft + bodyW * 0.35f, bodyLeft + bodyW * 0.23f, fine * 2.2f)
            drawRoundRect(Color(0xFFB5222A), Offset(bodyLeft + bodyW * 0.72f, lowerBandTop + lowerBandH * 0.25f), Size(bodyW * 0.10f, lowerBandH * 0.50f), CornerRadius(fine, fine))
        }
        PackStyle.LUCKY_SHD400 -> {
            drawRect(Color(0xFF111111).copy(alpha = 0.92f), Offset(labelLeft, labelTop), Size(labelW * 0.038f, labelH))
            drawRect(Color(0xFFB5222A).copy(alpha = 0.92f), Offset(labelRight - labelW * 0.038f, labelTop), Size(labelW * 0.038f, labelH))
            line(Color(0xFFB5222A).copy(alpha = 0.85f), upperBandTop, width = fine * 1.2f)
            diag(Color(0xFF111111).copy(alpha = 0.95f), lowerBandTop, lowerBandTop + lowerBandH, bodyLeft + bodyW * 0.24f, bodyLeft + bodyW * 0.12f, fine * 2.2f)
            diag(Color(0xFFB5222A).copy(alpha = 0.95f), lowerBandTop, lowerBandTop + lowerBandH, bodyLeft + bodyW * 0.35f, bodyLeft + bodyW * 0.23f, fine * 2.2f)
            drawRoundRect(Color(0xFFB5222A), Offset(bodyLeft + bodyW * 0.72f, lowerBandTop + lowerBandH * 0.25f), Size(bodyW * 0.10f, lowerBandH * 0.50f), CornerRadius(fine, fine))
        }
    }
}
