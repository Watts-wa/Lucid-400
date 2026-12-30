package com.example.lucid400.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lucid400.camera.LensOption
import com.example.lucid400.camera.lensIconKind
import com.example.lucid400.ui.theme.Amber
import com.example.lucid400.ui.theme.Muted
import com.example.lucid400.ui.theme.Paper
import com.example.lucid400.ui.theme.PaperDim
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Compact lens chooser shown just above the bottom-right lens icon.
 *
 * Only eligible lenses are ever passed in; the list intentionally shows just the type name and the
 * 35mm-equivalent focal length. There is no modal scrim or giant dialog: the caller hosts this card
 * in a small overlay and dismisses it on an outside tap / Back.
 */
@Composable
fun LensQuickPicker(
    lenses: List<LensOption>,
    currentCameraId: String?,
    onSelect: (LensOption) -> Unit,
    modifier: Modifier = Modifier,
) {
    val visible = lenses.filter { it.eligible }
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .width(204.dp)
            .shadow(18.dp, shape, clip = false)
            .clip(shape)
            .background(Color(0xFA1B1916))
            .border(1.dp, Color.White.copy(alpha = 0.13f), shape)
            .padding(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .padding(top = 3.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "镜头",
                color = Paper,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                letterSpacing = 1.1.sp,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "35mm 等效",
                color = Muted,
                fontFamily = FontFamily.Monospace,
                fontSize = 8.sp,
                letterSpacing = 0.4.sp,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 292.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            if (visible.isEmpty()) {
                Text(
                    text = "没有可切换的 RAW 镜头",
                    color = Muted,
                    fontSize = 11.5.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                )
            }
            visible.forEach { lens ->
                val current = lens.cameraId == currentCameraId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (current) Amber.copy(alpha = 0.11f) else Color.Transparent)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = if (current) "当前为${lens.displayName}" else "切换到${lens.displayName}",
                        ) { onSelect(lens) }
                        .padding(horizontal = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SideLensIcon(
                        modifier = Modifier.width(32.dp).height(21.dp),
                        kind = lensIconKind(lens),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = lens.displayName,
                        color = Paper,
                        fontSize = 13.5.sp,
                        fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = focalLabel(lens),
                        color = if (current) Amber else PaperDim,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        letterSpacing = 0.3.sp,
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(6.dp))
                    if (current) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(Amber),
                        )
                    } else {
                        Spacer(Modifier.size(6.dp))
                    }
                }
            }
        }
    }
}

private fun focalLabel(lens: LensOption): String {
    val equivalent = lens.equivalentFocalLengthMm?.takeIf { it.isFinite() && it > 0f }
    if (equivalent != null) return "${equivalent.roundToInt()}mm"
    val physical = lens.focalLengthMm?.takeIf { it.isFinite() && it > 0f } ?: return "—"
    return String.format(Locale.US, "%.1fmm", physical)
}
