package com.example.lucid400.ui.components

import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import com.example.lucid400.model.FilmCatalog
import com.example.lucid400.model.FilmStock
import com.example.lucid400.ui.theme.Amber
import com.example.lucid400.ui.theme.Ink
import com.example.lucid400.ui.theme.Muted
import com.example.lucid400.ui.theme.Paper
import com.example.lucid400.ui.theme.PaperDim

/**
 * Non-fullscreen, two-row film library. Tap a canister to inspect its large icon and notes; the
 * selection only takes effect when the confirm button is pressed.
 */
@Composable
fun FilmPickerDialog(
    currentFilmId: String,
    onDismiss: () -> Unit,
    onConfirm: (FilmStock) -> Unit,
) {
    var selectedId by rememberSaveable { mutableStateOf(currentFilmId) }
    val selected = FilmCatalog.byId(selectedId)
    val films = remember { FilmCatalog.films }
    val rows = remember(films.size) { (films.size + 1) / 2 }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val windowProvider = LocalView.current.parent as? DialogWindowProvider
        SideEffect {
            windowProvider?.window?.let { window ->
                window.setDimAmount(0.58f)
                window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
                runCatching { window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND) }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    runCatching {
                        val attrs = window.attributes
                        attrs.blurBehindRadius = 34
                        window.attributes = attrs
                    }
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 18.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            val cardHeight = (maxHeight - 4.dp).coerceAtMost(648.dp).coerceAtLeast(280.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(cardHeight)
                    .clip(RoundedCornerShape(30.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xF51D1A17), Color(0xF2100F0D)),
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Paper.copy(alpha = 0.32f),
                                Paper.copy(alpha = 0.06f),
                                Paper.copy(alpha = 0.18f),
                            )
                        ),
                        shape = RoundedCornerShape(30.dp),
                    )
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                // Header.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "FILM LIBRARY  ·  ${films.size} STOCKS",
                            color = Amber,
                            style = MaterialTheme.typography.labelSmall,
                            letterSpacing = 1.5.sp,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "换一卷胶卷",
                            color = Paper,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp,
                            lineHeight = 30.sp,
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "关闭胶卷库",
                            tint = PaperDim,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))

                // Two-row, horizontally scrollable contact sheet.
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(208.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
                ) {
                    items(rows) { columnIndex ->
                        Column(
                            modifier = Modifier.width(84.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp),
                        ) {
                            for (row in 0..1) {
                                val index = columnIndex * 2 + row
                                if (index < films.size) {
                                    val film = films[index]
                                    FilmGridItem(
                                        film = film,
                                        selected = film.id == selectedId,
                                        onClick = { selectedId = film.id },
                                    )
                                } else {
                                    Spacer(Modifier.height(96.dp))
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))

                // Selected stock: large canister, name, badges.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilmCanisterIcon(
                        film = selected,
                        large = true,
                        modifier = Modifier.width(108.dp).height(108.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selected.label,
                            color = Paper,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            lineHeight = 26.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(7.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            InfoPill("ISO ${selected.iso}", accent = true)
                            InfoPill(selected.type.label)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${selected.type.english}  ·  PRESET v${selected.version}",
                            color = Muted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            letterSpacing = 0.4.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))

                // Scrollable notes so the window never needs to become fullscreen.
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                ) {
                    NoteBlock("风格", selected.style)
                    NoteBlock("成像特点", selected.traits)
                    NoteBlock("色彩敏感与响应", selected.colorSensitivity)
                    NoteBlock("适合拍什么", selected.targetNote)
                    Text(
                        text = "基于官方资料与公开实拍观察的参数化估算模拟，并非官方授权、合作或物理级光谱还原。",
                        color = Muted.copy(alpha = 0.85f),
                        fontSize = 10.5.sp,
                        lineHeight = 15.sp,
                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))

                // Confirm / cancel.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text("取消", color = PaperDim, fontSize = 14.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = { onConfirm(selected) },
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = Ink),
                        contentPadding = PaddingValues(horizontal = 22.dp),
                    ) {
                        Text(
                            text = if (selected.id == currentFilmId) "确定 · 继续使用" else "确定 · 装入新卷",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilmGridItem(
    film: FilmStock,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(17.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(96.dp)
            .clip(shape)
            .background(
                if (selected) {
                    Brush.verticalGradient(listOf(Amber.copy(alpha = 0.22f), Color(0xFF231C15)))
                } else {
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.025f)))
                }
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) Amber else Color.White.copy(alpha = 0.08f),
                shape = shape,
            )
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(top = 3.dp, bottom = 5.dp, start = 4.dp, end = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            FilmCanisterIcon(
                film = film,
                modifier = Modifier.width(60.dp).height(60.dp),
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = film.shortName,
                color = if (selected) Paper else PaperDim,
                fontFamily = FontFamily.SansSerif,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 9.2.sp,
                lineHeight = 11.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            )
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Amber),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "当前选择",
                    tint = Ink,
                    modifier = Modifier.size(11.dp),
                )
            }
        }
    }
}

@Composable
private fun InfoPill(text: String, accent: Boolean = false) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (accent) Amber.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f))
            .border(
                width = 1.dp,
                color = if (accent) Amber.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.09f),
                shape = RoundedCornerShape(50),
            )
            .padding(horizontal = 9.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            color = if (accent) Amber else PaperDim,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.3.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun NoteBlock(label: String, value: String) {
    Column(modifier = Modifier.padding(bottom = 7.dp)) {
        Text(
            text = label.uppercase(),
            color = Amber.copy(alpha = 0.85f),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 9.5.sp,
            letterSpacing = 1.1.sp,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            color = PaperDim,
            fontFamily = FontFamily.SansSerif,
            fontSize = 13.sp,
            lineHeight = 20.sp,
        )
    }
}
