package com.example.lucid400.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.lucid400.data.MediaRepository
import com.example.lucid400.data.PhotoRecord
import com.example.lucid400.model.FilmCatalog
import com.example.lucid400.ui.components.FilmCanisterIcon
import com.example.lucid400.ui.theme.Amber
import com.example.lucid400.ui.theme.GlassLight
import com.example.lucid400.ui.theme.Ink
import com.example.lucid400.ui.theme.Muted
import com.example.lucid400.ui.theme.Paper
import com.example.lucid400.ui.theme.PaperDim
import com.example.lucid400.ui.theme.Warning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

private const val MAX_GALLERY_ZOOM = 4f

/**
 * In-app contact sheet. Pure black canvas, horizontal paging between Lucid 400 frames, and a
 * translucent information window pinned to the bottom with a button to the phone's own gallery.
 */
@Composable
fun GalleryScreen(
    photos: List<PhotoRecord>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(context) { context.findActivity() }
    var chromeVisible by remember { mutableStateOf(true) }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        if (photos.isEmpty()) {
            EmptyGallery(onBack = onBack)
            return@Box
        }

        val pagerState = rememberPagerState(initialPage = 0, pageCount = { photos.size })
        LaunchedEffect(photos.size) {
            if (photos.isEmpty()) return@LaunchedEffect
            if (pagerState.currentPage >= photos.size) {
                pagerState.scrollToPage(photos.size - 1)
            }
        }

        // Single-tap fullscreen mode: hide both the app chrome and the system bars. Tapping the
        // photo again (or leaving this screen) restores them.
        DisposableEffect(chromeVisible, activity, view) {
            activity?.let {
                val controller = WindowCompat.getInsetsController(it.window, view)
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (chromeVisible) {
                    controller.show(WindowInsetsCompat.Type.systemBars())
                } else {
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                }
            }
            onDispose { }
        }
        DisposableEffect(activity, view) {
            onDispose {
                activity?.let {
                    WindowCompat.getInsetsController(it.window, view)
                        .show(WindowInsetsCompat.Type.systemBars())
                }
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            pageSpacing = 12.dp,
        ) { page ->
            val photo = photos.getOrNull(page) ?: return@HorizontalPager
            GalleryPage(
                photo = photo,
                context = context,
                onToggleChrome = { chromeVisible = !chromeVisible },
            )
        }

        // Top gradient + back / counter.
        AnimatedVisibility(
            visible = chromeVisible,
            modifier = Modifier.align(Alignment.TopCenter),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.92f), Color.Black.copy(alpha = 0.45f), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color(0x661A1815))
                        .border(1.dp, GlassLight, CircleShape)
                        .clickable(onClickLabel = "返回相册", onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowBack,
                        contentDescription = "返回相册",
                        tint = Paper,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "LUCID CONTACTS",
                        color = Amber,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        letterSpacing = 1.5.sp,
                    )
                    Text(
                        text = "底片册",
                        color = Paper,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        lineHeight = 25.sp,
                    )
                }
                Text(
                    text = "${pagerState.currentPage + 1} / ${photos.size}",
                    color = PaperDim,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x661A1815))
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                )
            }
        }

        val currentPhoto = photos.getOrNull(pagerState.currentPage.coerceIn(0, photos.lastIndex)) ?: photos.first()
        AnimatedVisibility(
            visible = chromeVisible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            GalleryInfoPanel(
                photo = currentPhoto,
                onOpenSystemGallery = {
                    try {
                        context.startActivity(MediaRepository.systemGalleryIntent(currentPhoto.uri))
                    } catch (t: ActivityNotFoundException) {
                        Toast.makeText(context, "没有找到可用的系统相册或图片查看器", Toast.LENGTH_SHORT).show()
                    } catch (t: Throwable) {
                        Toast.makeText(context, "无法打开系统相册：${t.message ?: "未知错误"}", Toast.LENGTH_SHORT).show()
                    }
                },
            )
        }
    }
}

@Composable
private fun GalleryPage(
    photo: PhotoRecord,
    context: Context,
    onToggleChrome: () -> Unit,
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, photo.uri) {
        value = withContext(Dispatchers.IO) { loadSampledBitmap(context, photo.uri) }
    }
    val image = bitmap
    var scale by remember(photo.uri) { mutableFloatStateOf(1f) }
    var offset by remember(photo.uri) { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    fun contentSizeFor(scaleValue: Float): Pair<Float, Float> {
        if (image == null || containerSize.width == 0 || containerSize.height == 0) {
            return containerSize.width * scaleValue to containerSize.height * scaleValue
        }
        val fit = min(
            containerSize.width.toFloat() / max(1, image.width),
            containerSize.height.toFloat() / max(1, image.height),
        )
        return image.width * fit * scaleValue to image.height * fit * scaleValue
    }

    fun clampPan(candidate: Offset, scaleValue: Float): Offset {
        if (image == null || containerSize.width == 0 || containerSize.height == 0) return Offset.Zero
        val (contentW, contentH) = contentSizeFor(scaleValue)
        val maxX = max(0f, (contentW - containerSize.width) / 2f)
        val maxY = max(0f, (contentH - containerSize.height) / 2f)
        return Offset(candidate.x.coerceIn(-maxX, maxX), candidate.y.coerceIn(-maxY, maxY))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { containerSize = it },
        contentAlignment = Alignment.Center,
    ) {
        if (image != null) {
            Image(
                bitmap = image.asImageBitmap(),
                contentDescription = "${photo.filmName}，拍摄于 ${photo.displayName}",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin.Center
                    }
                    // Two-finger pinch zoom + drag; single-finger drags are only consumed when zoomed,
                    // so the outer HorizontalPager keeps its swipe gesture at 1x.
                    .pointerInput(photo.uri, image) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.size >= 2) {
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    val centroid = event.calculateCentroid(useCurrent = false)
                                    val newScale = (scale * zoomChange).coerceIn(1f, MAX_GALLERY_ZOOM)
                                    val c = Offset(containerSize.width / 2f, containerSize.height / 2f)
                                    val effectiveCentroid = if (centroid == Offset.Unspecified) c else centroid
                                    val candidate = if (newScale <= 1.001f) {
                                        Offset.Zero
                                    } else {
                                        val z = newScale / scale
                                        val zoomed = Offset(
                                            (1f - z) * (effectiveCentroid.x - c.x) + z * offset.x + panChange.x,
                                            (1f - z) * (effectiveCentroid.y - c.y) + z * offset.y + panChange.y,
                                        )
                                        clampPan(zoomed, newScale)
                                    }
                                    scale = newScale
                                    offset = candidate
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                } else if (pressed.size == 1 && scale > 1.001f) {
                                    val change = pressed.first()
                                    if (change.positionChanged()) {
                                        val delta = change.position - change.previousPosition
                                        offset = clampPan(offset + delta, scale)
                                        change.consume()
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                    .pointerInput(photo.uri, image) {
                        detectTapGestures(
                            onDoubleTap = { tap ->
                                if (scale > 1.01f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    val newScale = 2.25f
                                    val c = Offset(containerSize.width / 2f, containerSize.height / 2f)
                                    val candidate = Offset(
                                        -(newScale - 1f) * (tap.x - c.x),
                                        -(newScale - 1f) * (tap.y - c.y),
                                    )
                                    scale = newScale
                                    offset = clampPan(candidate, newScale)
                                }
                            },
                            onTap = { onToggleChrome() },
                        )
                    },
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(
                    color = Amber,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(30.dp),
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "读取底片…",
                    color = Muted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    letterSpacing = 1.0.sp,
                )
            }
        }
    }
}

@Composable
private fun GalleryInfoPanel(
    photo: PhotoRecord,
    onOpenSystemGallery: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val film = FilmCatalog.byId(photo.filmId)
    val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xF01F1C18), Color(0xF50D0C0A)),
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(Paper.copy(alpha = 0.28f), Paper.copy(alpha = 0.05f))
                ),
                shape = shape,
            )
            .navigationBarsPadding()
            .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilmCanisterIcon(
                film = film,
                large = true,
                modifier = Modifier.width(60.dp).height(60.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1.05f)) {
                Text(
                    text = photo.filmName.ifBlank { film.label },
                    color = Paper,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    lineHeight = 22.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "${film.type.label}  ·  ISO ${film.iso}",
                    color = PaperDim,
                    fontSize = 10.5.sp,
                    letterSpacing = 0.2.sp,
                    maxLines = 1,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = photo.cameraLine.ifBlank { "Lucid 400 · ${photo.aspect}" },
                    color = Muted,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(
                modifier = Modifier.weight(0.95f),
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = photo.exposureLabel.ifBlank { "自动曝光" },
                    color = Paper,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 0.2.sp,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = photo.pipelineLabel,
                    color = if (photo.isRaw) com.example.lucid400.ui.theme.Moss else if (photo.pipeline == "UNKNOWN") Muted else Warning,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    letterSpacing = 0.3.sp,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = buildString {
                        append(photo.aspect)
                        if (photo.width > 0 && photo.height > 0) {
                            append("  ·  ${photo.width}×${photo.height}")
                        }
                    },
                    color = Muted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    letterSpacing = 0.2.sp,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                )
                if (photo.presetVersion.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "PRESET v${photo.presetVersion}",
                        color = Muted.copy(alpha = 0.8f),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.sp,
                        letterSpacing = 0.6.sp,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onOpenSystemGallery,
            modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = RoundedCornerShape(15.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Paper, contentColor = Ink),
            contentPadding = PaddingValues(horizontal = 18.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.OpenInNew,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "在系统相册中查看这张照片",
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                letterSpacing = 0.2.sp,
            )
        }
    }
}

@Composable
private fun EmptyGallery(onBack: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(20.dp),
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Color(0xFF1A1815))
                .border(1.dp, GlassLight, CircleShape)
                .clickable(onClickLabel = "返回相册", onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.ArrowBack, contentDescription = "返回相册", tint = Paper)
        }
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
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
                text = "还没有底片",
                color = Paper,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 25.sp,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "回到取景器，装上一卷胶卷，按下第一张。\n冲洗完成的照片会出现在这里。",
                color = Muted,
                fontSize = 13.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun loadSampledBitmap(context: Context, uri: Uri): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        var sample = 1
        val target = 1800
        while (maxDim / (sample * 2) >= target) sample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    } catch (t: Throwable) {
        null
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
