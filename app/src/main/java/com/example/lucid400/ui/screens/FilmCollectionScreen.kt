package com.example.lucid400.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lucid400.data.PhotoRecord
import com.example.lucid400.model.FilmCatalog
import com.example.lucid400.ui.components.DeleteConfirmDialog
import com.example.lucid400.ui.components.GalleryAutoRefresh
import com.example.lucid400.ui.theme.Amber
import com.example.lucid400.ui.theme.ErrorRed
import com.example.lucid400.ui.theme.GlassLight
import com.example.lucid400.ui.theme.Ink
import com.example.lucid400.ui.theme.InkRaised
import com.example.lucid400.ui.theme.Muted
import com.example.lucid400.ui.theme.Paper
import com.example.lucid400.ui.theme.PaperDim
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The complete archive in newest-first order. Entering selection mode turns every card into a
 * checkbox; deletion goes through the same confirmation dialog as the single-photo contact sheet.
 */
@Composable
fun FilmCollectionScreen(
    photos: List<PhotoRecord>,
    onBack: () -> Unit,
    onOpenPhoto: (PhotoRecord) -> Unit,
    onDeletePhotos: (List<PhotoRecord>) -> Unit,
    onRefreshGallery: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GalleryAutoRefresh(onRefreshGallery)
    var selecting by remember { mutableStateOf(false) }
    var selectedUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    LaunchedEffect(photos) {
        val present = photos.map { it.uri.toString() }.toSet()
        selectedUris = selectedUris.intersect(present)
        if (photos.isEmpty()) selecting = false
    }
    val selectedPhotos = photos.filter { selectedUris.contains(it.uri.toString()) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF12110F), Ink, Color(0xFF080807)),
                )
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            CollectionTopBar(
                photoCount = photos.size,
                selecting = selecting,
                canSelect = photos.isNotEmpty(),
                onBack = onBack,
                onToggleSelecting = {
                    selecting = !selecting
                    if (!selecting) selectedUris = emptySet()
                },
            )
            if (photos.isEmpty()) {
                EmptyCollection(modifier = Modifier.weight(1f))
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 22.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(photos, key = { it.uri }) { photo ->
                        val selected = selectedUris.contains(photo.uri.toString())
                        CollectionPhotoCard(
                            photo = photo,
                            selecting = selecting,
                            selected = selected,
                            onClick = {
                                if (selecting) {
                                    selectedUris = if (selected) {
                                        selectedUris - photo.uri.toString()
                                    } else {
                                        selectedUris + photo.uri.toString()
                                    }
                                } else {
                                    onOpenPhoto(photo)
                                }
                            },
                        )
                    }
                }
            }
            AnimatedVisibility(visible = selecting && photos.isNotEmpty()) {
                CollectionSelectionBar(
                    selectedCount = selectedPhotos.size,
                    onDelete = { if (selectedPhotos.isNotEmpty()) showDeleteConfirm = true },
                )
            }
        }
    }

    if (showDeleteConfirm) {
        DeleteConfirmDialog(
            photoCount = selectedPhotos.size,
            onConfirm = {
                val targets = selectedPhotos
                showDeleteConfirm = false
                selecting = false
                selectedUris = emptySet()
                onDeletePhotos(targets)
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }
}

@Composable
private fun CollectionTopBar(
    photoCount: Int,
    selecting: Boolean,
    canSelect: Boolean,
    onBack: () -> Unit,
    onToggleSelecting: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .padding(top = 8.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Color(0xCC1C1A16))
                .border(1.dp, GlassLight, CircleShape)
                .clickable(role = Role.Button, onClickLabel = "返回相册", onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "返回相册",
                tint = Paper,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "LUCID FILM INDEX",
                color = Amber,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                letterSpacing = 1.5.sp,
            )
            Text(
                text = "胶片集",
                color = Paper,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
                lineHeight = 32.sp,
                letterSpacing = (-0.4).sp,
            )
        }
        if (canSelect) {
            Text(
                text = if (selecting) "取消" else "选择",
                color = if (selecting) Amber else Paper,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.055f))
                    .border(1.dp, Color.White.copy(alpha = 0.11f), RoundedCornerShape(50))
                    .clickable(role = Role.Button, onClickLabel = if (selecting) "退出选择" else "选择照片") {
                        onToggleSelecting()
                    }
                    .padding(horizontal = 15.dp, vertical = 8.dp),
            )
        } else {
            Text(
                text = if (photoCount == 0) "空" else "$photoCount 张",
                color = PaperDim,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
            )
        }
    }
}

@Composable
private fun CollectionPhotoCard(
    photo: PhotoRecord,
    selecting: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(initialValue = null, photo.uri) {
        value = withContext(Dispatchers.IO) { loadAlbumBitmap(context, photo.uri, 720) }
    }
    val shape = RoundedCornerShape(18.dp)
    val borderColor = if (selected) Amber.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.08f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(InkRaised)
            .border(1.dp, borderColor, shape)
            .semantics {
                contentDescription = if (selecting) {
                    "${photo.filmName}，${if (selected) "已选择" else "未选择"}"
                } else {
                    "查看 ${photo.filmName}"
                }
                role = Role.Button
            }
            .clickable(
                role = Role.Button,
                onClickLabel = if (selecting) {
                    if (selected) "取消选择" else "选择照片"
                } else "打开底片册",
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.82f)
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            val image = bitmap
            if (image != null) {
                Image(
                    bitmap = image.asImageBitmap(),
                    contentDescription = photo.filmName,
                    // Fill the existing two-column frame; no black letterbox bars around the photo.
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = null,
                    tint = Muted.copy(alpha = 0.6f),
                    modifier = Modifier.size(28.dp),
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.26f)),
                )
            }
            if (photo.favorite) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .size(25.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.56f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = "已收藏",
                        tint = Amber,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            if (selecting) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(if (selected) Amber else Color.Black.copy(alpha = 0.52f))
                        .border(1.3.dp, if (selected) Amber else Color.White.copy(alpha = 0.75f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Ink,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
        ) {
            Text(
                text = photo.filmName.ifBlank { FilmCatalog.byId(photo.filmId).label },
                color = Paper,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = formatCollectionDate(photo.capturedAt),
                    color = PaperDim,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = photo.aspect,
                    color = Muted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun CollectionSelectionBar(
    selectedCount: Int,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xF21B1916))
            .border(1.dp, Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(
                text = "已选 $selectedCount 张",
                color = Paper,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "选中照片后统一删除",
                color = Muted,
                fontSize = 10.5.sp,
            )
        }
        Spacer(Modifier.weight(1f))
        Button(
            onClick = onDelete,
            enabled = selectedCount > 0,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ErrorRed,
                contentColor = Color.White,
                disabledContainerColor = Color.White.copy(alpha = 0.08f),
                disabledContentColor = Muted,
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "删除",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun EmptyCollection(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 34.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.04f))
                .border(1.dp, Paper.copy(alpha = 0.12f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PhotoLibrary,
                contentDescription = null,
                tint = PaperDim,
                modifier = Modifier.size(36.dp),
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "胶片集里还没有照片",
            color = Paper,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "回到取景器按下快门，冲洗完成的照片会\n按最新在前显示在这里。",
            color = Muted,
            fontSize = 13.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
        )
    }
}

private fun formatCollectionDate(ms: Long): String {
    val format = SimpleDateFormat("yyyy.MM.dd", Locale.getDefault())
    return format.format(Date(ms))
}
