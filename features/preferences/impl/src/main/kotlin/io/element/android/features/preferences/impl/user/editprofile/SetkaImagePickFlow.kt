/*
 * Copyright (c) 2026 Setka Matrix
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 */

package io.element.android.features.preferences.impl.user.editprofile

import android.Manifest
import android.content.ContentUris
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

private val Accent = Color(0xFFE5282E)

/**
 * Setka picker for avatars / profile backgrounds: our own gallery grid, then a crop step
 * (pan + pinch, circular frame for avatars) that returns a ready cropped JPEG.
 */
@Composable
internal fun SetkaImagePickFlow(
    circle: Boolean,
    aspect: Float,
    title: String,
    onDismiss: () -> Unit,
    onResult: (Uri) -> Unit,
    allowVideo: Boolean = false,
) {
    var picked by remember { mutableStateOf<Uri?>(null) }
    var pickedIsVideo by remember { mutableStateOf(false) }
    Dialog(
        onDismissRequest = { if (picked != null) picked = null else onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFF111114)).safeDrawingPadding()) {
            val current = picked
            if (current == null) {
                GalleryStep(
                    title = title,
                    allowVideo = allowVideo,
                    onDismiss = onDismiss,
                    onPick = { uri, isVideo -> pickedIsVideo = isVideo; picked = uri },
                )
            } else if (pickedIsVideo) {
                VideoTrimStep(uri = current, onBack = { picked = null }, onDone = onResult)
            } else {
                CropStep(
                    uri = current,
                    circle = circle,
                    aspect = aspect,
                    onBack = { picked = null },
                    onDone = onResult,
                )
            }
        }
    }
}

@Composable
private fun GalleryStep(title: String, allowVideo: Boolean, onDismiss: () -> Unit, onPick: (Uri, Boolean) -> Unit) {
    val context = LocalContext.current
    val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(permission) }
    var videoGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
        )
    }
    val videoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { videoGranted = it }
    LaunchedEffect(allowVideo, granted) {
        if (allowVideo && granted && !videoGranted) videoLauncher.launch(Manifest.permission.READ_MEDIA_VIDEO)
    }

    val videos by produceState<List<Pair<Uri, Long>>>(emptyList(), granted, videoGranted, allowVideo) {
        if (!allowVideo || !granted || !videoGranted) return@produceState
        value = withContext(Dispatchers.IO) {
            val list = mutableListOf<Pair<Uri, Long>>()
            runCatching {
                context.contentResolver.query(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    arrayOf(MediaStore.Video.Media._ID, MediaStore.Video.Media.DURATION),
                    null,
                    null,
                    "${MediaStore.Video.Media.DATE_ADDED} DESC",
                )?.use { c ->
                    val idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                    val durCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                    while (c.moveToNext() && list.size < 200) {
                        list.add(ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, c.getLong(idCol)) to c.getLong(durCol))
                    }
                }
            }
            list
        }
    }

    val images by produceState<List<Uri>>(emptyList(), granted) {
        if (!granted) return@produceState
        value = withContext(Dispatchers.IO) {
            val list = mutableListOf<Uri>()
            runCatching {
                context.contentResolver.query(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    arrayOf(MediaStore.Images.Media._ID),
                    null,
                    null,
                    "${MediaStore.Images.Media.DATE_ADDED} DESC",
                )?.use { c ->
                    val idCol = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                    while (c.moveToNext() && list.size < 600) {
                        list.add(ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, c.getLong(idCol)))
                    }
                }
            }
            list
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Отмена",
                color = Color.White,
                fontSize = 16.sp,
                modifier = Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp)).clickable(onClick = onDismiss).padding(8.dp),
            )
            Text(
                text = title,
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Box(modifier = Modifier.padding(horizontal = 30.dp))
        }
        if (!granted) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Разрешить доступ к фото",
                    color = Color.White,
                    modifier = Modifier
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                        .background(Accent)
                        .clickable { launcher.launch(permission) }
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                )
            }
        } else if (images.isEmpty() && videos.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = "Фото не найдены", color = Color.White.copy(alpha = 0.7f))
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(videos, key = { "v" + it.first.toString() }) { (uri, durationMs) ->
                    Box(modifier = Modifier.aspectRatio(1f).background(Color(0xFF222226)).clickable { onPick(uri, true) }) {
                        val thumb by produceState<Bitmap?>(null, uri) {
                            value = withContext(Dispatchers.IO) {
                                runCatching {
                                    if (Build.VERSION.SDK_INT >= 29) {
                                        context.contentResolver.loadThumbnail(uri, android.util.Size(360, 360), null)
                                    } else {
                                        val r = android.media.MediaMetadataRetriever()
                                        try {
                                            r.setDataSource(context, uri)
                                            r.getFrameAtTime(0)
                                        } finally {
                                            r.release()
                                        }
                                    }
                                }.getOrNull()
                            }
                        }
                        thumb?.let {
                            Image(
                                bitmap = it.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        val sec = (durationMs / 1000L).toInt()
                        Text(
                            text = "%d:%02d".format(sec / 60, sec % 60),
                            color = Color.White,
                            fontSize = 11.sp,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(6.dp)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(alpha = 0.5f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                items(images, key = { it.toString() }) { uri ->
                    AsyncImage(
                        model = uri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.aspectRatio(1f).background(Color(0xFF222226)).clickable { onPick(uri, false) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CropStep(uri: Uri, circle: Boolean, aspect: Float, onBack: () -> Unit, onDone: (Uri) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bitmap by produceState<Bitmap?>(null, uri) {
        value = withContext(Dispatchers.IO) { decodeBitmap(context, uri, 2400) }
    }
    var zoom by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var saving by remember { mutableStateOf(false) }
    var frame by remember { mutableStateOf(Size(1f, 1f)) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Назад",
                color = Color.White,
                fontSize = 16.sp,
                modifier = Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp)).clickable(onClick = onBack).padding(8.dp),
            )
            Text(
                text = "Кадр",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Text(
                text = if (saving) "…" else "Готово",
                color = Accent,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                    .clickable(enabled = bitmap != null && !saving) {
                        val bmp = bitmap ?: return@clickable
                        saving = true
                        val z = zoom
                        val o = offset
                        val f = frame
                        scope.launch {
                            val out = withContext(Dispatchers.IO) { renderCrop(context, bmp, f, z, o, circle, aspect) }
                            saving = false
                            if (out != null) onDone(out)
                        }
                    }
                    .padding(8.dp),
            )
        }
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val density = LocalDensity.current
            val maxW = with(density) { (maxWidth - 32.dp).toPx() }
            val maxH = with(density) { (maxHeight - 32.dp).toPx() }
            val frameW = if (maxW / aspect <= maxH) maxW else maxH * aspect
            val frameH = frameW / aspect
            frame = Size(frameW, frameH)
            val bmp = bitmap
            if (bmp == null) {
                Text(text = "Загрузка…", color = Color.White.copy(alpha = 0.7f))
            } else {
                val base = max(frameW / bmp.width, frameH / bmp.height)
                fun clamp(z: Float, off: Offset): Offset {
                    val dispW = bmp.width * base * z
                    val dispH = bmp.height * base * z
                    val mx = ((dispW - frameW) / 2f).coerceAtLeast(0f)
                    val my = ((dispH - frameH) / 2f).coerceAtLeast(0f)
                    return Offset(off.x.coerceIn(-mx, mx), off.y.coerceIn(-my, my))
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(bmp) {
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                val newZoom = (zoom * gestureZoom).coerceIn(1f, 8f)
                                zoom = newZoom
                                offset = clamp(newZoom, offset + pan)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .graphicsLayer {
                                scaleX = base * zoom
                                scaleY = base * zoom
                                translationX = offset.x
                                translationY = offset.y
                            }
                            .requiredSize(
                                with(density) { bmp.width.toDp() },
                                with(density) { bmp.height.toDp() },
                            ),
                    )
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val left = (size.width - frameW) / 2f
                        val top = (size.height - frameH) / 2f
                        val dim = Color.Black.copy(alpha = 0.6f)
                        drawRect(dim, Offset(0f, 0f), Size(size.width, top))
                        drawRect(dim, Offset(0f, top + frameH), Size(size.width, size.height - top - frameH))
                        drawRect(dim, Offset(0f, top), Size(left, frameH))
                        drawRect(dim, Offset(left + frameW, top), Size(size.width - left - frameW, frameH))
                        if (circle) {
                            val radius = frameW / 2f
                            drawCircle(Color.White, radius, Offset(size.width / 2f, size.height / 2f), style = Stroke(width = 3f))
                        } else {
                            drawRect(Color.White, Offset(left, top), Size(frameW, frameH), style = Stroke(width = 3f))
                        }
                    }
                }
            }
        }
        Text(
            text = "Двигайте и масштабируйте фото двумя пальцами",
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 13.sp,
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

private fun decodeBitmap(context: android.content.Context, uri: Uri, maxSide: Int): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / sample > maxSide) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    val raw = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return@runCatching null
    // Respect EXIF rotation.
    val rotation = context.contentResolver.openInputStream(uri)?.use {
        when (android.media.ExifInterface(it).getAttributeInt(
            android.media.ExifInterface.TAG_ORIENTATION,
            android.media.ExifInterface.ORIENTATION_NORMAL,
        )) {
            android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    } ?: 0f
    if (rotation == 0f) raw else {
        val m = android.graphics.Matrix().apply { postRotate(rotation) }
        Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
    }
}.getOrNull()

private fun renderCrop(
    context: android.content.Context,
    bmp: Bitmap,
    frame: Size,
    zoom: Float,
    offset: Offset,
    circle: Boolean,
    aspect: Float,
): Uri? = runCatching {
    val base = max(frame.width / bmp.width, frame.height / bmp.height)
    val scale = base * zoom
    val dispW = bmp.width * scale
    val dispH = bmp.height * scale
    val tlx = frame.width / 2f + offset.x - dispW / 2f
    val tly = frame.height / 2f + offset.y - dispH / 2f
    val x0 = (-tlx / scale).roundToInt().coerceIn(0, bmp.width - 2)
    val y0 = (-tly / scale).roundToInt().coerceIn(0, bmp.height - 2)
    val w = (frame.width / scale).roundToInt().coerceIn(2, bmp.width - x0)
    val h = (frame.height / scale).roundToInt().coerceIn(2, bmp.height - y0)
    val cropped = Bitmap.createBitmap(bmp, x0, y0, w, h)
    val outW = minOf(if (circle) 1024 else 1600, w)
    val outH = (outW / aspect).roundToInt().coerceAtLeast(2)
    val finalBmp = Bitmap.createScaledBitmap(cropped, outW, outH, true)
    val file = File(context.cacheDir, "setka_crop_${System.currentTimeMillis()}.jpg")
    file.outputStream().use { finalBmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
    Uri.fromFile(file)
}.getOrNull()

private const val MAX_BG_VIDEO_MS = 10_000L

/** Choose a segment (up to 10 s) of a video for the profile background; returns a trimmed mp4. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun VideoTrimStep(uri: Uri, onBack: () -> Unit, onDone: (Uri) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val durationMs by produceState(0L, uri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val r = android.media.MediaMetadataRetriever()
                try {
                    r.setDataSource(context, uri)
                    r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: 0L
                } finally {
                    r.release()
                }
            }.getOrDefault(0L)
        }
    }
    var range by remember(durationMs) {
        mutableStateOf(0f..minOf(durationMs, MAX_BG_VIDEO_MS).toFloat())
    }
    var saving by remember { mutableStateOf(false) }
    var videoView by remember { mutableStateOf<android.widget.VideoView?>(null) }
    var failed by remember { mutableStateOf(false) }

    // Loop the chosen segment in the preview.
    LaunchedEffect(range, videoView) {
        val v = videoView ?: return@LaunchedEffect
        v.seekTo(range.start.toInt())
        v.start()
        while (true) {
            kotlinx.coroutines.delay(150)
            if (v.currentPosition >= range.endInclusive.toInt() || !v.isPlaying) {
                v.seekTo(range.start.toInt())
                v.start()
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Назад",
                color = Color.White,
                fontSize = 16.sp,
                modifier = Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp)).clickable(onClick = onBack).padding(8.dp),
            )
            Text(
                text = "Отрезок видео",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Text(
                text = if (saving) "…" else "Готово",
                color = Accent,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                    .clickable(enabled = durationMs > 0 && !saving) {
                        saving = true
                        val start = range.start.toLong()
                        val end = range.endInclusive.toLong()
                        scope.launch {
                            val out = withContext(Dispatchers.IO) { trimVideoSegment(context, uri, start, end) }
                            saving = false
                            if (out != null) onDone(out) else failed = true
                        }
                    }
                    .padding(8.dp),
            )
        }
        androidx.compose.ui.viewinterop.AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { ctx ->
                val container = android.widget.FrameLayout(ctx)
                val v = android.widget.VideoView(ctx)
                container.addView(
                    v,
                    android.widget.FrameLayout.LayoutParams(
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                        android.view.Gravity.CENTER,
                    ),
                )
                v.setVideoURI(uri)
                v.setOnPreparedListener { it.setVolume(0f, 0f) }
                videoView = v
                container
            },
            onRelease = { (it.getChildAt(0) as? android.widget.VideoView)?.stopPlayback() },
        )
        if (durationMs > 0) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                val len = (range.endInclusive - range.start).toLong()
                Text(
                    text = "%s – %s  (%.1f с, макс. 10 с)".format(
                        formatMs(range.start.toLong()),
                        formatMs(range.endInclusive.toLong()),
                        len / 1000f,
                    ),
                    color = Color.White,
                    fontSize = 14.sp,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                androidx.compose.material3.RangeSlider(
                    value = range,
                    onValueChange = { new ->
                        var s0 = new.start
                        var e0 = new.endInclusive
                        if (e0 - s0 > MAX_BG_VIDEO_MS) {
                            if (s0 != range.start) e0 = s0 + MAX_BG_VIDEO_MS else s0 = e0 - MAX_BG_VIDEO_MS
                        }
                        if (e0 - s0 < 1000f) {
                            if (s0 != range.start) s0 = (e0 - 1000f).coerceAtLeast(0f) else e0 = (s0 + 1000f).coerceAtMost(durationMs.toFloat())
                        }
                        range = s0..e0
                    },
                    valueRange = 0f..durationMs.toFloat(),
                    colors = androidx.compose.material3.SliderDefaults.colors(
                        thumbColor = Accent,
                        activeTrackColor = Accent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                    ),
                )
                if (failed) {
                    Text(text = "Не удалось обрезать видео", color = Color(0xFFFF8A8A), fontSize = 13.sp)
                }
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val total = (ms / 1000).toInt()
    val tenths = ((ms % 1000) / 100).toInt()
    return "%d:%02d.%d".format(total / 60, total % 60, tenths)
}

/** Lossless cut of [startMs, endMs] (starts at the previous keyframe) into a cache mp4. */
private fun trimVideoSegment(context: android.content.Context, uri: Uri, startMs: Long, endMs: Long): Uri? {
    val out = File(context.cacheDir, "setka_bg_${System.currentTimeMillis()}.mp4")
    val extractor = android.media.MediaExtractor()
    var muxer: android.media.MediaMuxer? = null
    var started = false
    return try {
        extractor.setDataSource(context, uri, null)
        val mux = android.media.MediaMuxer(out.path, android.media.MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        muxer = mux
        val retriever = android.media.MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull()?.let { mux.setOrientationHint(it) }
        } finally {
            retriever.release()
        }
        val trackMap = HashMap<Int, Int>()
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(android.media.MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                extractor.selectTrack(i)
                trackMap[i] = mux.addTrack(format)
            }
        }
        if (trackMap.isEmpty()) return null
        mux.start()
        started = true
        extractor.seekTo(startMs * 1000, android.media.MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
        val buffer = java.nio.ByteBuffer.allocate(2 * 1024 * 1024)
        val info = android.media.MediaCodec.BufferInfo()
        var base = -1L
        while (true) {
            buffer.clear()
            val size = extractor.readSampleData(buffer, 0)
            if (size < 0) break
            val time = extractor.sampleTime
            if (time > endMs * 1000) break
            if (base < 0) base = time
            val track = trackMap[extractor.sampleTrackIndex]
            if (track != null && time - base >= 0) {
                info.offset = 0
                info.size = size
                info.presentationTimeUs = time - base
                info.flags = extractor.sampleFlags
                mux.writeSampleData(track, buffer, info)
            }
            extractor.advance()
        }
        Uri.fromFile(out)
    } catch (t: Throwable) {
        null
    } finally {
        runCatching { if (started) muxer?.stop() }
        runCatching { muxer?.release() }
        runCatching { extractor.release() }
    }
}
