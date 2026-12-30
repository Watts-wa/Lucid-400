package com.example.lucid400.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import com.example.lucid400.DevelopingJobUi
import com.example.lucid400.MAX_PENDING_FRAMES
import com.example.lucid400.data.PhotoRecord
import com.example.lucid400.model.FilmCatalog
import com.example.lucid400.ui.components.FilmCanisterIcon
import com.example.lucid400.ui.components.GalleryAutoRefresh
import com.example.lucid400.ui.theme.Amber
import com.example.lucid400.ui.theme.AmberDeep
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
import kotlin.math.roundToInt

/**
 * The library's first page: a small archive with two clearly separated shelves.
 *
 * - "已冲洗" shows the newest finished frame; tapping it opens the contact sheet (GalleryScreen).
 * - "冲洗中" shows the frame currently in the darkroom with its live stage and progress. It is
 *   deliberately NOT clickable: it is a status card, not a preview browser.
 */
@Composable
fun AlbumOverviewScreen(
    photos: List<PhotoRecord>,
    developing: DevelopingJobUi?,
    queuedJobs: Int,
    onBack: () -> Unit,
    onOpenPhoto: (PhotoRecord) -> Unit,
    onOpenCollection: () -> Unit,
    onRefreshGallery: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GalleryAutoRefresh(onRefreshGallery)
    val latest = photos.firstOrNull()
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
            AlbumTopBar(
                finishedCount = photos.size,
                darkroomActive = developing != null,
                queuedJobs = queuedJobs,
                onBack = onBack,
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(top = 2.dp, bottom = 30.dp),
            ) {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    AlbumSectionHeader(
                        title = "已冲洗",
                        overline = "DEVELOPED",
                        trailing = if (photos.isEmpty()) null else "最新一张  ·  共 ${photos.size} 张",
                    )
                }
                if (latest != null) {
                    LatestDevelopedCard(
                        photos = photos,
                        onOpenPhoto = onOpenPhoto,
                        onOpenCollection = onOpenCollection,
                    )
                } else {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        EmptyDevelopedCard()
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                ) {
                    Spacer(Modifier.height(26.dp))
                    AlbumSectionHeader(
                        title = "冲洗中",
                        overline = "IN THE DARKROOM",
                        trailing = developing?.let { "${(it.progress * 100f).coerceIn(0f, 100f).roundToInt()}%" }
                            ?: if (queuedJobs > 0) "等待 $queuedJobs 张" else "空闲",
                    )
                    if (developing != null) {
                        DevelopingCard(developing = developing, queuedJobs = queuedJobs)
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 5.dp)
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(Muted),
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = "暗房一次只冲洗一张；新拍的照片会自动排队，等待区最多 ${MAX_PENDING_FRAMES - 1} 张。",
                                color = Muted,
                                fontSize = 10.5.sp,
                                lineHeight = 16.sp,
                            )
                        }
                    } else {
                        EmptyDevelopingCard(queuedJobs = queuedJobs)
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumTopBar(
    finishedCount: Int,
    darkroomActive: Boolean,
    queuedJobs: Int,
    onBack: () -> Unit,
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
                .clickable(role = Role.Button, onClickLabel = "返回相机", onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "返回相机",
                tint = Paper,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "LUCID ARCHIVE",
                color = Amber,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                letterSpacing = 1.5.sp,
            )
            Text(
                text = "相册",
                color = Paper,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
                lineHeight = 32.sp,
                letterSpacing = (-0.4).sp,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = if (finishedCount == 0) "还没有成片" else "$finishedCount 张已冲洗",
                color = PaperDim,
                fontFamily = FontFamily.Monospace,
                fontSize = 9.5.sp,
                letterSpacing = 0.2.sp,
            )
            if (darkroomActive) {
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(Amber),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (queuedJobs > 0) "暗房 · 另排队 $queuedJobs 张" else "暗房工作中",
                        color = Amber,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        letterSpacing = 0.3.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumSectionHeader(title: String, overline: String, trailing: String?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 9.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = overline,
                color = Muted,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 8.5.sp,
                letterSpacing = 1.4.sp,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = title,
                color = Paper,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                lineHeight = 23.sp,
            )
        }
        if (trailing != null) {
            Text(
                text = trailing,
                color = Amber.copy(alpha = 0.9f),
                fontFamily = FontFamily.Monospace,
                fontSize = 9.5.sp,
                letterSpacing = 0.2.sp,
                maxLines = 1,
                modifier = Modifier.padding(bottom = 3.dp),
            )
        }
    }
}

private val DEVELOPED_STRIP_HEIGHT = 260.dp
private val ALBUM_CONTENT_INSET = 16.dp

@Composable
private fun LatestDevelopedCard(
    photos: List<PhotoRecord>,
    onOpenPhoto: (PhotoRecord) -> Unit,
    onOpenCollection: () -> Unit,
) {
    val latest = photos.firstOrNull() ?: return
    val listState = rememberLazyListState()
    val activeIndex = listState.firstVisibleItemIndex.coerceIn(0, photos.lastIndex)
    val activePhoto = photos.getOrNull(activeIndex) ?: latest
    LaunchedEffect(photos.size) {
        if (photos.isNotEmpty() && listState.firstVisibleItemIndex > photos.lastIndex) {
            listState.scrollToItem(photos.lastIndex)
        }
    }
    // Square top corners: the info card starts directly under the photos, while its bottom keeps
    // the original rounded corners.
    val infoShape = RoundedCornerShape(
        topStart = 0.dp,
        topEnd = 0.dp,
        bottomEnd = 26.dp,
        bottomStart = 26.dp,
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        // No enclosing image frame: the photographs themselves are the cards. The strip and the
        // info card below share ALBUM_CONTENT_INSET, so their left edges line up exactly. The strip
        // clips photos at that edge on the left, while its right side runs all the way to the screen
        // edge so photos continue off-screen instead of ending at the info card's right margin.
        LazyRow(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = ALBUM_CONTENT_INSET)
                .height(DEVELOPED_STRIP_HEIGHT)
                .clipToBounds(),
            contentPadding = PaddingValues(end = ALBUM_CONTENT_INSET),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            flingBehavior = rememberSnapFlingBehavior(listState, SnapPosition.Start),
        ) {
            items(photos, key = { it.uri }) { photo ->
                CarouselPhoto(
                    photo = photo,
                    width = carouselPhotoWidth(photo),
                    height = DEVELOPED_STRIP_HEIGHT,
                    onClick = { onOpenPhoto(photo) },
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ALBUM_CONTENT_INSET)
                .clip(infoShape)
                .background(InkRaised)
                .border(1.dp, Paper.copy(alpha = 0.10f), infoShape)
                .padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilmCanisterIcon(
                film = FilmCatalog.byId(activePhoto.filmId),
                modifier = Modifier.size(52.dp),
            )
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activePhoto.filmName.ifBlank { FilmCatalog.byId(activePhoto.filmId).label },
                    color = Paper,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 21.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "${formatAlbumDate(activePhoto.capturedAt)}  ·  ${activePhoto.exposureLabel.ifBlank { "自动曝光" }}",
                    color = PaperDim,
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${activePhoto.aspect}  ·  ${activePhoto.width}×${activePhoto.height}",
                    color = Muted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                )
            }
            Spacer(Modifier.width(6.dp))
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "打开胶片集",
                        onClick = onOpenCollection,
                    )
                    .padding(horizontal = 4.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = Amber,
                    modifier = Modifier.size(24.dp),
                )
                Text(
                    text = "胶片集",
                    color = Amber.copy(alpha = 0.9f),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

/**
 * Every photograph in the developed strip uses the same height. Its width follows the image's
 * original aspect ratio, so no fixed-width thumbnail box or letterbox padding is involved.
 */
private fun carouselPhotoWidth(photo: PhotoRecord): Dp {
    val ratio = if (photo.width > 0 && photo.height > 0) {
        photo.width.toFloat() / photo.height.toFloat()
    } else {
        2f / 3f
    }
    return DEVELOPED_STRIP_HEIGHT * ratio.coerceIn(0.3f, 3f)
}

@Composable
private fun CarouselPhoto(
    photo: PhotoRecord,
    width: Dp,
    height: Dp,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(initialValue = null, photo.uri) {
        value = withContext(Dispatchers.IO) { loadAlbumBitmap(context, photo.uri, 900) }
    }
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .clip(shape)
            .clickable(
                role = Role.Button,
                onClickLabel = "在底片册中查看 ${photo.filmName}",
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap
        if (image != null) {
            Image(
                bitmap = image.asImageBitmap(),
                contentDescription = "已冲洗胶片照片：${photo.filmName}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            CircularProgressIndicator(
                color = Amber,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(26.dp),
            )
        }
        // Outline the photo itself rather than a larger letterbox frame.
        Box(
            modifier = Modifier
                .matchParentSize()
                .border(1.dp, Color.White.copy(alpha = 0.22f), shape),
        )
    }
}

@Composable
private fun EmptyDevelopedCard() {
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(InkRaised)
            .border(1.dp, Paper.copy(alpha = 0.08f), shape)
            .padding(horizontal = 22.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.04f))
                .border(1.dp, Paper.copy(alpha = 0.13f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PhotoLibrary,
                contentDescription = null,
                tint = PaperDim,
                modifier = Modifier.size(30.dp),
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = "还没有已冲洗的照片",
            color = Paper,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "回到取景器按下快门。冲洗完成的最新一张，会最先出现在这里。",
            color = Muted,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun DevelopingCard(developing: DevelopingJobUi, queuedJobs: Int) {
    val film = FilmCatalog.byId(developing.filmId)
    val progress = developing.progress.coerceIn(0f, 1f)
    val percent = (progress * 100f).roundToInt().coerceIn(0, 100)
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF1B1814), Color(0xFF12110F)),
                )
            )
            .border(1.dp, Amber.copy(alpha = 0.24f), shape)
            // Deliberately no clickable/pointerInput: this card only reports status.
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .width(116.dp)
                    .height(148.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(Color.Black)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(17.dp)),
                contentAlignment = Alignment.Center,
            ) {
                val thumbnail = developing.thumbnail
                if (thumbnail != null && !thumbnail.isRecycled) {
                    Image(
                        bitmap = thumbnail.asImageBitmap(),
                        contentDescription = "正在冲洗的照片缩略图",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    FilmCanisterIcon(
                        film = film,
                        large = true,
                        modifier = Modifier.size(92.dp),
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(148.dp),
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "正在冲洗",
                            color = Amber,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            letterSpacing = 1.0.sp,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = developing.filmName,
                            color = Paper,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 21.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "$percent%",
                        color = Amber,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 21.sp,
                        lineHeight = 23.sp,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Paper.copy(alpha = 0.12f))
                        .semantics {
                            contentDescription = "冲洗进度"
                            progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceAtLeast(0.015f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(AmberDeep, Amber),
                                )
                            ),
                    )
                }
                Spacer(Modifier.height(9.dp))
                Text(
                    text = developing.stage.ifBlank { "准备药液…" },
                    color = PaperDim,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "过程与进度实时更新",
                    color = Muted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 8.5.sp,
                    letterSpacing = 0.2.sp,
                    maxLines = 1,
                )
            }
        }
        if (queuedJobs > 0) {
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.07f))
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Amber.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HourglassEmpty,
                        contentDescription = null,
                        tint = Amber,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(Modifier.width(9.dp))
                Text(
                    text = "另有 $queuedJobs 张已拍好，正在排队等待冲洗",
                    color = PaperDim,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    maxLines = 2,
                )
            }
        }
    }
}

@Composable
private fun EmptyDevelopingCard(queuedJobs: Int) {
    val shape = RoundedCornerShape(26.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(InkRaised.copy(alpha = 0.72f))
            .border(1.dp, Paper.copy(alpha = 0.07f), shape)
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White.copy(alpha = 0.035f))
                .border(1.dp, Paper.copy(alpha = 0.10f), RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.HourglassEmpty,
                contentDescription = null,
                tint = PaperDim,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "当前没有正在冲洗的照片",
                color = Paper,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (queuedJobs > 0) {
                    "还有 $queuedJobs 张在等待，暗房马上开始处理。"
                } else {
                    "按下快门后，下一张会立刻进入暗房；你可以继续拍摄。"
                },
                color = Muted,
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
            )
        }
    }
}

private fun formatAlbumDate(ms: Long): String {
    val format = SimpleDateFormat("yyyy.MM.dd  HH:mm", Locale.getDefault())
    return format.format(Date(ms))
}

/**
 * Decodes a thumbnail for the library card on an IO thread. The input size is known before the
 * pixels are allocated, so the full 12–50 MP JPEG is never inflated into memory just for this page.
 */
internal fun loadAlbumBitmap(context: Context, uri: Uri, targetMaxDim: Int): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (maxDim / (sample * 2) >= targetMaxDim) sample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        }
    } catch (t: Throwable) {
        null
    }
}
