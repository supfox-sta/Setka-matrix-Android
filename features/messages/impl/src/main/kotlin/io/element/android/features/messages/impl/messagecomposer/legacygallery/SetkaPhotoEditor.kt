/*
 * Copyright (c) 2025 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.messagecomposer.legacygallery

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import coil3.request.allowHardware
import coil3.toBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.libraries.designsystem.theme.components.Icon
import androidx.compose.material3.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private class EditorStroke(
    val color: Color,
    val width: Float,
    val points: List<Offset>,
    val erase: Boolean = false,
    val kind: BrushKind = BrushKind.Pen,
)

/** Telegram-like brush types. */
private enum class BrushKind(val label: String) {
    Pen("Кисть"),
    Marker("Маркер"),
    Neon("Неон"),
    Arrow("Стрелка"),
}

private class StrokeLayer(val color: Color, val widthMul: Float, val round: Boolean)

private fun layersFor(kind: BrushKind, color: Color): List<StrokeLayer> = when (kind) {
    BrushKind.Pen, BrushKind.Arrow -> listOf(StrokeLayer(color, 1f, true))
    BrushKind.Marker -> listOf(StrokeLayer(color.copy(alpha = 0.5f), 2f, false))
    BrushKind.Neon -> listOf(
        StrokeLayer(color.copy(alpha = 0.22f), 3f, true),
        StrokeLayer(color.copy(alpha = 0.5f), 1.9f, true),
        StrokeLayer(Color.White, 0.8f, true),
    )
}

/** Two short segments (in px) forming the arrow head at the end of a stroke. */
private fun arrowHeadSegments(points: List<Offset>, w: Float, h: Float, widthPx: Float): List<Pair<Offset, Offset>> {
    if (points.size < 2) return emptyList()
    val tip = Offset(points.last().x * w, points.last().y * h)
    val minDist = widthPx * 3f
    val ref = points.asReversed().drop(1).map { Offset(it.x * w, it.y * h) }
        .firstOrNull { (it - tip).getDistance() >= minDist } ?: return emptyList()
    val angle = kotlin.math.atan2((tip.y - ref.y).toDouble(), (tip.x - ref.x).toDouble())
    val len = maxOf(widthPx * 5f, w * 0.04f)
    return listOf(0.5, -0.5).map { delta ->
        val a = angle + Math.PI + delta
        tip to Offset(tip.x + (len * kotlin.math.cos(a)).toFloat(), tip.y + (len * kotlin.math.sin(a)).toFloat())
    }
}

/** Text or emoji laid over the photo. Position is the centre, normalised to the (rotated) image. */
private class EditorOverlay(
    val isEmoji: Boolean,
    text: String,
    color: Color,
    /** Setka sticker image (when set, it is drawn instead of the text). */
    val bitmap: Bitmap? = null,
) {
    var text by mutableStateOf(text)
    var color by mutableStateOf(color)
    var cx by mutableFloatStateOf(0.5f)
    var cy by mutableFloatStateOf(0.5f)
    var scale by mutableFloatStateOf(1f)
    var rotationDeg by mutableFloatStateOf(0f)
    /** Dark rounded plate behind the text. */
    var bg by mutableStateOf(false)
    /** Unscaled laid-out size in px (for placing the resize handle). */
    var wPx by mutableFloatStateOf(0f)
    var hPx by mutableFloatStateOf(0f)
}

private enum class EditorTool { Draw, Text, Sticker, Crop, Light }

private enum class CropPreset(val label: String, val ratio: Float?) {
    Original("Свободно", null),
    Square("1:1", 1f),
    FourThree("4:3", 4f / 3f),
    SixteenNine("16:9", 16f / 9f),
    ThreeFour("3:4", 3f / 4f),
    NineSixteen("9:16", 9f / 16f),
}

private val PALETTE = listOf(
    Color.White, Color.Black, Color(0xFFE5282E), Color(0xFFFF9500), Color(0xFFFFCC00),
    Color(0xFF34C759), Color(0xFF0A84FF), Color(0xFFAF52DE), Color(0xFFFF2D92),
)

private val EMOJIS = listOf(
    "😀", "😂", "🥰", "😍", "😎", "🤩", "😭", "😡", "👍", "👎", "🙏", "👏", "🔥", "❤️", "💔", "✨",
    "🎉", "💯", "🌹", "🌈", "⭐", "☀️", "🌙", "🍕", "🎂", "🎁", "🚀", "💎", "👑", "🐱", "🐶", "🦊",
)

private const val TEXT_BASE = 0.06f // text height as a fraction of the image width at scale 1
private const val EMOJI_BASE = 0.14f
private const val STICKER_FACTOR = 1.9f

private suspend fun loadStickerBitmap(context: Context, data: Any): Bitmap? = runCatching {
    val request = coil3.request.ImageRequest.Builder(context).data(data).allowHardware(false).build()
    val result = coil3.SingletonImageLoader.get(context).execute(request)
    (result as? coil3.request.SuccessResult)?.image?.toBitmap()
}.getOrNull()

/** Setka: full photo editor (draw, text, emoji stickers, crop, rotate). Returns a new image Uri via [onDone]. */
@Composable
fun SetkaPhotoEditor(
    source: Uri,
    onDismiss: () -> Unit,
    onDone: (Uri) -> Unit,
    stickerPacks: List<io.element.android.features.messages.impl.messagecomposer.setka.SetkaStickerPack> = emptyList(),
    initialTool: Int = 0,
    squareOnly: Boolean = false,
) {
    val context = LocalContext.current
    var stickerPackIndex by remember { mutableStateOf(if (stickerPacks.isEmpty()) -1 else 0) }
    val scope = rememberCoroutineScope()
    var original by remember(source) { mutableStateOf<Bitmap?>(null) }
    var rotation by remember { mutableStateOf(0) }
    var crop by remember { mutableStateOf(if (squareOnly) CropPreset.Square else CropPreset.Original) }
    var brightness by remember { mutableStateOf(0f) }
    var contrast by remember { mutableStateOf(1f) }
    var saturation by remember { mutableStateOf(1f) }
    val adjustMatrix = adjustColorMatrix(brightness, contrast, saturation)
    val isAdjusted = brightness != 0f || contrast != 1f || saturation != 1f
    var tool by remember { mutableStateOf(EditorTool.entries.getOrElse(initialTool) { EditorTool.Draw }) }
    var color by remember { mutableStateOf(Color(0xFFE5282E)) }
    var brush by remember { mutableFloatStateOf(0.008f) }
    var saving by remember { mutableStateOf(false) }
    var eraser by remember { mutableStateOf(false) }
    var brushKind by remember { mutableStateOf(BrushKind.Pen) }
    var textBg by remember { mutableStateOf(false) }
    var cropRect by remember { mutableStateOf(androidx.compose.ui.geometry.Rect(0f, 0f, 1f, 1f)) }
    var draggingOverlay by remember { mutableStateOf<EditorOverlay?>(null) }
    var selectedOverlay by remember { mutableStateOf<EditorOverlay?>(null) }
    var editingText by remember { mutableStateOf<EditorOverlay?>(null) }
    var addingText by remember { mutableStateOf(false) }
    val strokes = remember { mutableStateListOf<EditorStroke>() }
    val overlays = remember { mutableStateListOf<EditorOverlay>() }

    fun squareRectFor(rot: Int): androidx.compose.ui.geometry.Rect {
        val b = original ?: return androidx.compose.ui.geometry.Rect(0f, 0f, 1f, 1f)
        val full = if (rot % 2 == 0) b.width.toFloat() / b.height else b.height.toFloat() / b.width
        return if (full > 1f) {
            val ww = 1f / full
            androidx.compose.ui.geometry.Rect((1f - ww) / 2f, 0f, (1f + ww) / 2f, 1f)
        } else {
            androidx.compose.ui.geometry.Rect(0f, (1f - full) / 2f, 1f, (1f + full) / 2f)
        }
    }

    LaunchedEffect(overlays.size) { selectedOverlay = overlays.lastOrNull() }

    LaunchedEffect(source) {
        original = withContext(Dispatchers.IO) { decodeSampled(context, source, 2048) }
        if (squareOnly) cropRect = squareRectFor(rotation)
    }

    fun save() {
        val bmp = original ?: return
        saving = true
        scope.launch {
            val uri = withContext(Dispatchers.IO) {
                runCatching { render(context, bmp, rotation, cropRect, strokes.toList(), overlays.toList(), if (isAdjusted) adjustMatrix else null) }.getOrNull()
            }
            saving = false
            if (uri != null) onDone(uri) else onDismiss()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0E0E10))
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Top bar: clearly visible close and a big "Done" pill.
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                EditorRoundButton(CompoundIcons.Close(), onClick = onDismiss)
                Box(modifier = Modifier.weight(1f))
                if (strokes.isNotEmpty() || overlays.isNotEmpty()) {
                    Text(
                        text = "Очистить",
                        color = Color.White,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable { strokes.clear(); overlays.clear() }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                    )
                }
                if (tool == EditorTool.Draw) {
                    EditorRoundButton(CompoundIcons.ArrowLeft(), enabled = strokes.isNotEmpty(), onClick = {
                        strokes.removeAt(strokes.lastIndex)
                    })
                }
                EditorRoundButton(CompoundIcons.Restart(), onClick = {
                    rotation = (rotation + 1) % 4
                    if (squareOnly) {
                        crop = CropPreset.Square
                        cropRect = squareRectFor(rotation)
                    } else {
                        crop = CropPreset.Original
                        cropRect = androidx.compose.ui.geometry.Rect(0f, 0f, 1f, 1f)
                    }
                })
                Box(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(if (original != null && !saving) Color(0xFFE5282E) else Color.Gray)
                        .clickable(enabled = original != null && !saving, onClick = ::save)
                        .padding(horizontal = 22.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = if (saving) "…" else "Готово", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }

            // Canvas area
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val bmp = original
                if (bmp != null) {
                    val shown = remember(bmp, rotation) {
                        if (rotation == 0) bmp else Bitmap.createBitmap(
                            bmp, 0, 0, bmp.width, bmp.height,
                            Matrix().apply { postRotate(rotation * 90f) }, true,
                        )
                    }
                    val ratio = shown.width.toFloat() / shown.height
                    BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        val fitWidth = if (maxWidth / maxHeight > ratio) maxHeight * ratio else maxWidth
                        val boxModifier = Modifier.width(fitWidth).aspectRatio(ratio).clipToBounds()
                        val widthPx = with(LocalDensity.current) { fitWidth.toPx() }
                        Box(modifier = boxModifier) {
                            Image(
                                bitmap = shown.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.FillBounds,
                                colorFilter = if (isAdjusted) androidx.compose.ui.graphics.ColorFilter.colorMatrix(
                                    androidx.compose.ui.graphics.ColorMatrix(adjustMatrix)
                                ) else null,
                                modifier = Modifier.fillMaxSize(),
                            )
                            var current by remember { mutableStateOf<List<Offset>>(emptyList()) }
                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen },
                            ) {
                                strokes.forEach { drawStrokePath(it.color, it.points, size.width, size.height, it.width * size.width, it.erase, it.kind) }
                                if (current.size > 1) drawStrokePath(color, current, size.width, size.height, brush * size.width, eraser, brushKind)
                            }
                            val cropActive = tool == EditorTool.Crop || cropRect != androidx.compose.ui.geometry.Rect(0f, 0f, 1f, 1f)
                            if (cropActive) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val l = cropRect.left * size.width
                                    val t = cropRect.top * size.height
                                    val r = cropRect.right * size.width
                                    val b = cropRect.bottom * size.height
                                    val dim = Color.Black.copy(alpha = 0.62f)
                                    drawRect(dim, Offset(0f, 0f), Size(size.width, t))
                                    drawRect(dim, Offset(0f, b), Size(size.width, size.height - b))
                                    drawRect(dim, Offset(0f, t), Size(l, b - t))
                                    drawRect(dim, Offset(r, t), Size(size.width - r, b - t))
                                    drawRect(Color.White, Offset(l, t), Size(r - l, b - t), style = Stroke(width = 2f))
                                    if (tool == EditorTool.Crop) {
                                        val grid = Color.White.copy(alpha = 0.35f)
                                        for (i in 1..2) {
                                            drawLine(grid, Offset(l + (r - l) * i / 3f, t), Offset(l + (r - l) * i / 3f, b), 1f)
                                            drawLine(grid, Offset(l, t + (b - t) * i / 3f), Offset(r, t + (b - t) * i / 3f), 1f)
                                        }
                                        // Thick corner brackets and edge bars: big, easy to grab.
                                        val len = 28.dp.toPx()
                                        val thick = 5.dp.toPx()
                                        val white = Color.White
                                        fun corner(cx: Float, cy: Float, sx: Float, sy: Float) {
                                            drawLine(white, Offset(cx - thick / 2 * sx, cy), Offset(cx + len * sx, cy), thick)
                                            drawLine(white, Offset(cx, cy - thick / 2 * sy), Offset(cx, cy + len * sy), thick)
                                        }
                                        corner(l, t, 1f, 1f)
                                        corner(r, t, -1f, 1f)
                                        corner(l, b, 1f, -1f)
                                        corner(r, b, -1f, -1f)
                                        if (crop.ratio == null) {
                                            val bar = 22.dp.toPx()
                                            val mx = (l + r) / 2f
                                            val my = (t + b) / 2f
                                            drawLine(white, Offset(mx - bar, t), Offset(mx + bar, t), thick)
                                            drawLine(white, Offset(mx - bar, b), Offset(mx + bar, b), thick)
                                            drawLine(white, Offset(l, my - bar), Offset(l, my + bar), thick)
                                            drawLine(white, Offset(r, my - bar), Offset(r, my + bar), thick)
                                        }
                                    }
                                }
                            }
                            overlays.forEach { overlay ->
                                OverlayView(
                                    overlay = overlay,
                                    widthPx = widthPx,
                                    heightPx = widthPx / ratio,
                                    selected = selectedOverlay === overlay && tool != EditorTool.Draw && tool != EditorTool.Crop,
                                    onTap = {
                                        if (selectedOverlay === overlay && !overlay.isEmoji) editingText = overlay
                                        selectedOverlay = overlay
                                    },
                                    onDelete = { overlays.remove(overlay) },
                                    onDragState = { active ->
                                        draggingOverlay = if (active) overlay else null
                                        if (!active && overlay.cy > 0.9f) overlays.remove(overlay)
                                    },
                                )
                            }
                            if (draggingOverlay != null) {
                                val inTrash = (draggingOverlay?.cy ?: 0f) > 0.9f
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 12.dp)
                                        .size(if (inTrash) 64.dp else 52.dp)
                                        .clip(CircleShape)
                                        .background(if (inTrash) Color(0xFFE5282E) else Color.Black.copy(alpha = 0.55f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(CompoundIcons.Delete(), contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                                }
                            }
                            if (tool == EditorTool.Crop) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .pointerInput(crop, ratio) {
                                            var mode = 0 // 0 none, 1 move, 2..5 corners TL,TR,BL,BR
                                            val hit = 52.dp.toPx()
                                            detectDragGestures(
                                                onDragStart = { o ->
                                                    val w = size.width.toFloat()
                                                    val h = size.height.toFloat()
                                                    val r = cropRect
                                                    fun near(x: Float, y: Float) = kotlin.math.abs(o.x - x * w) < hit && kotlin.math.abs(o.y - y * h) < hit
                                                    val free = crop.ratio == null
                                                    fun nearX(x: Float) = kotlin.math.abs(o.x - x * w) < hit
                                                    fun nearY(y: Float) = kotlin.math.abs(o.y - y * h) < hit
                                                    val inY = o.y / h in (r.top - hit / h)..(r.bottom + hit / h)
                                                    val inX = o.x / w in (r.left - hit / w)..(r.right + hit / w)
                                                    mode = when {
                                                        near(r.left, r.top) -> 2
                                                        near(r.right, r.top) -> 3
                                                        near(r.left, r.bottom) -> 4
                                                        near(r.right, r.bottom) -> 5
                                                        free && nearX(r.left) && inY -> 6
                                                        free && nearX(r.right) && inY -> 7
                                                        free && nearY(r.top) && inX -> 8
                                                        free && nearY(r.bottom) && inX -> 9
                                                        o.x / w in r.left..r.right && o.y / h in r.top..r.bottom -> 1
                                                        else -> 0
                                                    }
                                                },
                                                onDrag = { change, drag ->
                                                    change.consume()
                                                    val w = size.width.toFloat()
                                                    val h = size.height.toFloat()
                                                    val dx = drag.x / w
                                                    val dy = drag.y / h
                                                    val r = cropRect
                                                    val minS = 0.12f
                                                    var l = r.left; var t = r.top; var rr = r.right; var b = r.bottom
                                                    when (mode) {
                                                        1 -> {
                                                            val mx = dx.coerceIn(-l, 1f - rr)
                                                            val my = dy.coerceIn(-t, 1f - b)
                                                            l += mx; rr += mx; t += my; b += my
                                                        }
                                                        6 -> l = (l + dx).coerceIn(0f, rr - minS)
                                                        7 -> rr = (rr + dx).coerceIn(l + minS, 1f)
                                                        8 -> t = (t + dy).coerceIn(0f, b - minS)
                                                        9 -> b = (b + dy).coerceIn(t + minS, 1f)
                                                        2, 3, 4, 5 -> {
                                                            if (mode == 2 || mode == 4) l = (l + dx).coerceIn(0f, rr - minS) else rr = (rr + dx).coerceIn(l + minS, 1f)
                                                            if (mode == 2 || mode == 3) t = (t + dy).coerceIn(0f, b - minS) else b = (b + dy).coerceIn(t + minS, 1f)
                                                            crop.ratio?.let { target ->
                                                                // keep the chosen aspect ratio: derive height from width (in pixels)
                                                                val pxW = (rr - l) * w
                                                                val newH = (pxW / target) / h
                                                                if (mode == 2 || mode == 3) t = (b - newH).coerceAtLeast(0f) else b = (t + newH).coerceAtMost(1f)
                                                                val fixedH = (b - t) * h
                                                                val fixedW = fixedH * target
                                                                if (mode == 2 || mode == 4) l = rr - fixedW / w else rr = l + fixedW / w
                                                                l = l.coerceAtLeast(0f); rr = rr.coerceAtMost(1f)
                                                            }
                                                        }
                                                    }
                                                    if (mode != 0) cropRect = androidx.compose.ui.geometry.Rect(l, t, rr, b)
                                                },
                                            )
                                        },
                                )
                            }
                            if (tool == EditorTool.Draw) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .pointerInput(color, brush, rotation, eraser, brushKind) {
                                            detectDragGestures(
                                                onDragStart = { o -> current = listOf(Offset(o.x / size.width, o.y / size.height)) },
                                                onDrag = { change, _ ->
                                                    change.consume()
                                                    current = current + Offset(change.position.x / size.width, change.position.y / size.height)
                                                },
                                                onDragEnd = {
                                                    if (current.size > 1) strokes.add(EditorStroke(color, brush, current, eraser, brushKind))
                                                    current = emptyList()
                                                },
                                                onDragCancel = { current = emptyList() },
                                            )
                                        },
                                )
                            }
                        }
                    }
                }
            }

            // Tool panel (changes with the selected tool)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF18181B))
                    .padding(top = 10.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (tool) {
                    EditorTool.Draw -> {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BrushKind.entries.forEach { k ->
                                ToolChip(k.label, !eraser && brushKind == k) { eraser = false; brushKind = k }
                            }
                            ToolChip("Ластик", eraser) { eraser = true }
                        }
                        if (!eraser) ColorRow(selected = color, onSelect = { color = it })
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(text = "Толщина", color = Color.White.copy(alpha = 0.7f))
                            Slider(
                                value = brush,
                                onValueChange = { brush = it },
                                valueRange = 0.003f..0.03f,
                                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                            )
                        }
                    }
                    EditorTool.Text -> {
                        ColorRow(selected = color, onSelect = { color = it })
                        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .clickable { addingText = true },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(text = "＋  Добавить текст", color = Color.White, fontWeight = FontWeight.Medium)
                            }
                        }
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ToolChip("Без фона", !textBg) { textBg = false }
                            ToolChip("Рамка", textBg) { textBg = true }
                        }
                        Text(
                            text = "Тап — изменить, потяни вниз в корзину — удалить, двумя пальцами — размер и поворот",
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                    }
                    EditorTool.Sticker -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LazyRow(
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(stickerPacks.size + 1) { index ->
                                    val packIndex = if (index == stickerPacks.size) -1 else index
                                    val title = if (packIndex == -1) "😀" else stickerPacks[packIndex].name
                                    Text(
                                        text = title,
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(if (stickerPackIndex == packIndex) Color(0xFFE5282E) else Color.White.copy(alpha = 0.12f))
                                            .clickable { stickerPackIndex = packIndex }
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                    )
                                }
                            }
                            LazyRow(
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (stickerPackIndex in stickerPacks.indices) {
                                    items(stickerPacks[stickerPackIndex].stickers) { sticker ->
                                        val request = io.element.android.libraries.matrix.ui.media.MediaRequestData(
                                            io.element.android.libraries.matrix.api.media.MediaSource(sticker.mxcUrl),
                                            io.element.android.libraries.matrix.ui.media.MediaRequestData.Kind.Content,
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(Color.White.copy(alpha = 0.08f))
                                                .clickable {
                                                    scope.launch {
                                                        val bmp = withContext(Dispatchers.IO) { loadStickerBitmap(context, request) }
                                                        if (bmp != null) overlays.add(EditorOverlay(true, "", Color.White, bmp))
                                                    }
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            coil3.compose.AsyncImage(
                                                model = request,
                                                contentDescription = sticker.name,
                                                modifier = Modifier.size(56.dp),
                                            )
                                        }
                                    }
                                } else {
                                    items(EMOJIS) { e ->
                                        Box(
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(Color.White.copy(alpha = 0.1f))
                                                .clickable { overlays.add(EditorOverlay(true, e, Color.White)) },
                                            contentAlignment = Alignment.Center,
                                        ) { Text(text = e, fontSize = 28.sp) }
                                    }
                                }
                            }
                        }
                    }
                    EditorTool.Light -> {
                        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                            LightSlider("Яркость", brightness, -0.5f..0.5f) { brightness = it }
                            LightSlider("Контраст", contrast, 0.6f..1.6f) { contrast = it }
                            LightSlider("Насыщенность", saturation, 0f..2f) { saturation = it }
                        }
                    }
                    EditorTool.Crop -> {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CropPreset.values().filter { !squareOnly }.forEach { preset ->
                                Text(
                                    text = preset.label,
                                    color = Color.White,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(if (preset == crop) Color(0xFFE5282E) else Color.White.copy(alpha = 0.14f))
                                        .clickable {
                                            crop = preset
                                            val full = (original?.let { b -> if (rotation % 2 == 0) b.width.toFloat() / b.height else b.height.toFloat() / b.width }) ?: 1f
                                            val r = preset.ratio
                                            cropRect = if (r == null) {
                                                androidx.compose.ui.geometry.Rect(0f, 0f, 1f, 1f)
                                            } else if (r > full) {
                                                val hh = full / r
                                                androidx.compose.ui.geometry.Rect(0f, (1f - hh) / 2f, 1f, (1f + hh) / 2f)
                                            } else {
                                                val ww = r / full
                                                androidx.compose.ui.geometry.Rect((1f - ww) / 2f, 0f, (1f + ww) / 2f, 1f)
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 9.dp),
                                )
                            }
                        }
                    }
                }
                // Tool tabs with labels
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    ToolTab("Рисунок", CompoundIcons.Edit(), tool == EditorTool.Draw) { tool = EditorTool.Draw }
                    ToolTab("Текст", CompoundIcons.TextFormatting(), tool == EditorTool.Text) { tool = EditorTool.Text }
                    ToolTab("Стикеры", CompoundIcons.ReactionAdd(), tool == EditorTool.Sticker) { tool = EditorTool.Sticker }
                    ToolTab("Кадр", CompoundIcons.Image(), tool == EditorTool.Crop) { tool = EditorTool.Crop }
                    ToolTab("Свет", CompoundIcons.Settings(), tool == EditorTool.Light) { tool = EditorTool.Light }
                }
            }
        }
    }

    if (addingText || editingText != null) {
        TextInputDialog(
            initial = editingText?.text.orEmpty(),
            onDismiss = { addingText = false; editingText = null },
            onConfirm = { text ->
                val target = editingText
                if (text.isNotBlank()) {
                    if (target != null) {
                        target.text = text
                        target.color = color
                        target.bg = textBg
                    } else {
                        overlays.add(EditorOverlay(false, text, color).also { it.bg = textBg })
                    }
                }
                addingText = false
                editingText = null
            },
        )
    }
}

@Composable
private fun OverlayView(
    overlay: EditorOverlay,
    widthPx: Float,
    heightPx: Float,
    selected: Boolean = false,
    onTap: () -> Unit,
    onDelete: () -> Unit,
    onDragState: (Boolean) -> Unit = {},
) {
    val density = LocalDensity.current
    val base = if (overlay.isEmoji) EMOJI_BASE else TEXT_BASE
    val fontSizeSp = with(density) { (widthPx * base).toSp() }
    Box(
        modifier = Modifier
            .graphicsLayer {
                translationX = overlay.cx * widthPx - size.width / 2f
                translationY = overlay.cy * heightPx - size.height / 2f
                scaleX = overlay.scale
                scaleY = overlay.scale
                rotationZ = overlay.rotationDeg
            }
            .pointerInput(overlay) {
                // Move + pinch zoom + rotate, with an explicit end so the trash can react.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onDragState(true)
                    do {
                        val event = awaitPointerEvent()
                        val pan = event.calculatePan()
                        val zoom = event.calculateZoom()
                        val rotation = event.calculateRotation()
                        val rad = Math.toRadians(overlay.rotationDeg.toDouble())
                        val dx = (pan.x * kotlin.math.cos(rad) - pan.y * kotlin.math.sin(rad)).toFloat() * overlay.scale
                        val dy = (pan.x * kotlin.math.sin(rad) + pan.y * kotlin.math.cos(rad)).toFloat() * overlay.scale
                        overlay.cx = (overlay.cx + dx / widthPx).coerceIn(0f, 1f)
                        overlay.cy = (overlay.cy + dy / heightPx).coerceIn(0f, 1f)
                        overlay.scale = (overlay.scale * zoom).coerceIn(0.3f, maxScaleFor(overlay, widthPx, heightPx))
                        overlay.rotationDeg += rotation
                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                    } while (event.changes.any { it.pressed })
                    onDragState(false)
                }
            }
            .pointerInput(overlay) {
                detectTapGestures(onTap = { onTap() }, onDoubleTap = { onDelete() })
            }
            .androidx_onSize(overlay)
            .then(if (selected) Modifier.border(1.5.dp, Color.White, RoundedCornerShape(8.dp)) else Modifier)
            .padding(14.dp),
    ) {
        if (overlay.bitmap != null) {
            androidx.compose.foundation.Image(
                bitmap = overlay.bitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.size(with(density) { (widthPx * EMOJI_BASE * STICKER_FACTOR).toDp() }),
            )
        } else Text(
            text = overlay.text,
            color = if (overlay.bg) contrastOn(overlay.color) else overlay.color,
            fontSize = fontSizeSp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = if (overlay.bg) {
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(overlay.color)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            } else Modifier,
            style = TextStyle(
                shadow = if (overlay.bg) null else androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.7f), Offset(2f, 2f), 6f),
            ),
        )
    }

    if (selected && overlay.wPx > 0f) {
        // Telegram-style resize/rotate handle on the bottom-right corner of the selected object.
        val handleSize = with(density) { 36.dp.toPx() }
        val rad = Math.toRadians(overlay.rotationDeg.toDouble())
        val hx = overlay.wPx / 2f * overlay.scale
        val hy = overlay.hPx / 2f * overlay.scale
        val cornerX = (hx * kotlin.math.cos(rad) - hy * kotlin.math.sin(rad)).toFloat()
        val cornerY = (hx * kotlin.math.sin(rad) + hy * kotlin.math.cos(rad)).toFloat()
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (overlay.cx * widthPx + cornerX - handleSize / 2f).roundToInt(),
                        (overlay.cy * heightPx + cornerY - handleSize / 2f).roundToInt(),
                    )
                }
                .size(36.dp)
                .clip(CircleShape)
                .background(Color.White)
                .border(3.dp, Color(0xFFE5282E), CircleShape)
                .pointerInput(overlay) {
                    detectDragGestures(
                        onDragStart = { onDragState(false) },
                        onDrag = { change, drag ->
                            change.consume()
                            val r = Math.toRadians(overlay.rotationDeg.toDouble())
                            val ox = ((overlay.wPx / 2f) * overlay.scale * kotlin.math.cos(r) - (overlay.hPx / 2f) * overlay.scale * kotlin.math.sin(r)).toFloat()
                            val oy = ((overlay.wPx / 2f) * overlay.scale * kotlin.math.sin(r) + (overlay.hPx / 2f) * overlay.scale * kotlin.math.cos(r)).toFloat()
                            val nx = ox + drag.x
                            val ny = oy + drag.y
                            val oldLen = kotlin.math.hypot(ox, oy)
                            val newLen = kotlin.math.hypot(nx, ny)
                            if (oldLen > 1f && newLen > 1f) {
                                overlay.scale = (overlay.scale * newLen / oldLen).coerceIn(0.3f, maxScaleFor(overlay, widthPx, heightPx))
                                val da = Math.toDegrees((kotlin.math.atan2(ny, nx) - kotlin.math.atan2(oy, ox)).toDouble()).toFloat()
                                overlay.rotationDeg += da
                            }
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(CompoundIcons.ChevronRight(), contentDescription = null, tint = Color(0xFFE5282E), modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun TextInputDialog(initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF232327))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            androidx.compose.material3.OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Введите текст", color = Color.Gray) },
                textStyle = TextStyle(color = Color.White, fontSize = 18.sp),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Отмена", color = Color.White) }
                androidx.compose.material3.TextButton(onClick = { onConfirm(value) }) {
                    Text("Готово", color = Color(0xFFE5282E), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private val SPECTRUM = listOf(
    Color.White, Color(0xFFFF3B30), Color(0xFFFF9500), Color(0xFFFFCC00), Color(0xFF34C759),
    Color(0xFF00C7BE), Color(0xFF0A84FF), Color(0xFFAF52DE), Color(0xFFFF2D92), Color.Black,
)

private fun spectrumColor(f: Float): Color {
    val x = f.coerceIn(0f, 1f) * (SPECTRUM.size - 1)
    val i = x.toInt().coerceAtMost(SPECTRUM.size - 2)
    return androidx.compose.ui.graphics.lerp(SPECTRUM[i], SPECTRUM[i + 1], x - i)
}

/** Telegram-like continuous colour slider. */
@Composable
private fun ColorSlider(selected: Color, onSelect: (Color) -> Unit) {
    var fraction by remember { mutableFloatStateOf(0.5f) }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .height(32.dp)
            .pointerInput(Unit) {
                detectTapGestures { o ->
                    fraction = (o.x / size.width).coerceIn(0f, 1f)
                    onSelect(spectrumColor(fraction))
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    fraction = (change.position.x / size.width).coerceIn(0f, 1f)
                    onSelect(spectrumColor(fraction))
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(androidx.compose.ui.graphics.Brush.horizontalGradient(SPECTRUM)),
        )
        Box(
            modifier = Modifier
                .offset(x = maxWidth * fraction - 13.dp)
                .size(26.dp)
                .clip(CircleShape)
                .background(selected)
                .border(3.dp, Color.White, CircleShape),
        )
    }
}

@Composable
private fun ColorRow(selected: Color, onSelect: (Color) -> Unit) {
    ColorSlider(selected = selected, onSelect = onSelect)
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PALETTE.forEach { c ->
            Box(
                modifier = Modifier
                    .size(if (c == selected) 34.dp else 28.dp)
                    .clip(CircleShape)
                    .background(c)
                    .border(2.dp, if (c == selected) Color.White else Color.White.copy(alpha = 0.35f), CircleShape)
                    .clickable { onSelect(c) },
            )
        }
    }
}

@Composable
private fun ToolTab(label: String, icon: ImageVector, active: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) Color(0xFFE5282E) else Color.White.copy(alpha = 0.75f),
            modifier = Modifier.size(24.dp),
        )
        Text(
            text = label,
            fontSize = 12.sp,
            color = if (active) Color(0xFFE5282E) else Color.White.copy(alpha = 0.75f),
        )
    }
}

@Composable
private fun EditorRoundButton(icon: ImageVector, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (enabled) 0.16f else 0.06f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) Color.White else Color.Gray,
            modifier = Modifier.size(24.dp),
        )
    }
}

private fun DrawScope.drawStrokePath(
    color: Color,
    points: List<Offset>,
    w: Float,
    h: Float,
    width: Float,
    erase: Boolean = false,
    kind: BrushKind = BrushKind.Pen,
) {
    val path = Path()
    points.forEachIndexed { i, p ->
        val x = p.x * w
        val y = p.y * h
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    if (erase) {
        drawPath(
            path,
            Color.Transparent,
            style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round),
            blendMode = androidx.compose.ui.graphics.BlendMode.Clear,
        )
        return
    }
    layersFor(kind, color).forEach { layer ->
        drawPath(
            path,
            layer.color,
            style = Stroke(
                width = width * layer.widthMul,
                cap = if (layer.round) StrokeCap.Round else StrokeCap.Square,
                join = StrokeJoin.Round,
            ),
        )
    }
    if (kind == BrushKind.Arrow) {
        arrowHeadSegments(points, w, h, width).forEach { (a, b) ->
            drawLine(color, a, b, strokeWidth = width, cap = StrokeCap.Round)
        }
    }
}

@Composable
private fun ToolChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        color = Color.White,
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) Color(0xFFE5282E) else Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

private fun decodeSampled(context: Context, uri: Uri, maxSide: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (bounds.outWidth / sample > maxSide || bounds.outHeight / sample > maxSide) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    val decoded = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
    val orientation = runCatching {
        context.contentResolver.openInputStream(uri)?.use {
            androidx.exifinterface.media.ExifInterface(it).getAttributeInt(
                androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION,
                androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL,
            )
        }
    }.getOrNull() ?: androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL
    val degrees = when (orientation) {
        androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
    return if (degrees == 0f) decoded else Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, Matrix().apply { postRotate(degrees) }, true)
}

private fun Color.toArgb(): Int = android.graphics.Color.argb(
    (alpha * 255).roundToInt(), (red * 255).roundToInt(), (green * 255).roundToInt(), (blue * 255).roundToInt(),
)

private fun render(
    context: Context,
    source: Bitmap,
    rotation: Int,
    cropRect: androidx.compose.ui.geometry.Rect,
    strokes: List<EditorStroke>,
    overlays: List<EditorOverlay>,
    adjust: FloatArray? = null,
): Uri {
    val rotated0 = if (rotation == 0) {
        source.copy(Bitmap.Config.ARGB_8888, true)
    } else {
        Bitmap.createBitmap(source, 0, 0, source.width, source.height, Matrix().apply { postRotate(rotation * 90f) }, true)
            .copy(Bitmap.Config.ARGB_8888, true)
    }
    val rotated = if (adjust == null) rotated0 else {
        val out = Bitmap.createBitmap(rotated0.width, rotated0.height, Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(out).drawBitmap(
            rotated0, 0f, 0f,
            android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix(adjust))
            },
        )
        rotated0.recycle()
        out
    }
    val w = rotated.width.toFloat()
    val h = rotated.height.toFloat()
    val canvas = android.graphics.Canvas(rotated)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.STROKE
        strokeCap = android.graphics.Paint.Cap.ROUND
        strokeJoin = android.graphics.Paint.Join.ROUND
    }
    // Strokes go to their own transparent layer so the eraser only removes drawing, never the photo.
    val layer = Bitmap.createBitmap(rotated.width, rotated.height, Bitmap.Config.ARGB_8888)
    val layerCanvas = android.graphics.Canvas(layer)
    strokes.forEach { stroke ->
        val path = android.graphics.Path()
        stroke.points.forEachIndexed { i, p ->
            if (i == 0) path.moveTo(p.x * w, p.y * h) else path.lineTo(p.x * w, p.y * h)
        }
        if (stroke.erase) {
            paint.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
            paint.strokeCap = android.graphics.Paint.Cap.ROUND
            paint.strokeWidth = w * stroke.width
            layerCanvas.drawPath(path, paint)
        } else {
            paint.xfermode = null
            layersFor(stroke.kind, stroke.color).forEach { layer ->
                paint.color = layer.color.toArgb()
                paint.strokeCap = if (layer.round) android.graphics.Paint.Cap.ROUND else android.graphics.Paint.Cap.SQUARE
                paint.strokeWidth = w * stroke.width * layer.widthMul
                layerCanvas.drawPath(path, paint)
            }
            if (stroke.kind == BrushKind.Arrow) {
                paint.color = stroke.color.toArgb()
                paint.strokeCap = android.graphics.Paint.Cap.ROUND
                paint.strokeWidth = w * stroke.width
                arrowHeadSegments(stroke.points, w, h, w * stroke.width).forEach { (a, b) ->
                    layerCanvas.drawLine(a.x, a.y, b.x, b.y, paint)
                }
            }
        }
    }
    paint.xfermode = null
    canvas.drawBitmap(layer, 0f, 0f, null)
    layer.recycle()
    val textPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = android.graphics.Paint.Align.CENTER
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        style = android.graphics.Paint.Style.FILL
    }
    overlays.forEach { o ->
        if (o.bitmap != null) {
            val side = w * EMOJI_BASE * STICKER_FACTOR * o.scale
            val dst = android.graphics.RectF(o.cx * w - side / 2f, o.cy * h - side / 2f, o.cx * w + side / 2f, o.cy * h + side / 2f)
            canvas.save()
            canvas.rotate(o.rotationDeg, o.cx * w, o.cy * h)
            canvas.drawBitmap(o.bitmap, null, dst, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
            return@forEach
        }
        val size = w * (if (o.isEmoji) EMOJI_BASE else TEXT_BASE) * o.scale
        textPaint.textSize = size
        textPaint.color = (if (o.bg && !o.isEmoji) contrastOn(o.color) else o.color).toArgb()
        if (!o.isEmoji) textPaint.setShadowLayer(size * 0.12f, size * 0.04f, size * 0.04f, android.graphics.Color.argb(180, 0, 0, 0))
        else textPaint.clearShadowLayer()
        canvas.save()
        canvas.rotate(o.rotationDeg, o.cx * w, o.cy * h)
        val lines = o.text.split('\n')
        if (o.bg) {
            val widest = lines.maxOf { textPaint.measureText(it) }
            val padX = size * 0.35f
            val padY = size * 0.2f
            val totalH = size * 1.2f * lines.size
            val bgPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = o.color.toArgb()
            }
            canvas.drawRoundRect(
                o.cx * w - widest / 2f - padX, o.cy * h - totalH / 2f - padY,
                o.cx * w + widest / 2f + padX, o.cy * h + totalH / 2f + padY,
                size * 0.3f, size * 0.3f, bgPaint,
            )
            textPaint.clearShadowLayer()
        }
        val lineHeight = size * 1.2f
        var y = o.cy * h - (lines.size - 1) * lineHeight / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
        lines.forEach { line ->
            canvas.drawText(line, o.cx * w, y, textPaint)
            y += lineHeight
        }
        canvas.restore()
    }
    val cl = (cropRect.left * rotated.width).toInt().coerceIn(0, rotated.width - 2)
    val ct = (cropRect.top * rotated.height).toInt().coerceIn(0, rotated.height - 2)
    val cw = ((cropRect.right - cropRect.left) * rotated.width).toInt().coerceIn(2, rotated.width - cl)
    val ch = ((cropRect.bottom - cropRect.top) * rotated.height).toInt().coerceIn(2, rotated.height - ct)
    val result = if (cl == 0 && ct == 0 && cw == rotated.width && ch == rotated.height) rotated
    else Bitmap.createBitmap(rotated, cl, ct, cw, ch)
    val dir = File(context.cacheDir, "setka_edits").apply { mkdirs() }
    val file = File(dir, "edit_${System.currentTimeMillis()}.jpg")
    file.outputStream().use { result.compress(Bitmap.CompressFormat.JPEG, 92, it) }
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

private fun Modifier.androidx_onSize(overlay: EditorOverlay): Modifier = this.then(
    Modifier.onSizeChanged { overlay.wPx = it.width.toFloat(); overlay.hPx = it.height.toFloat() }
)

/** Largest scale at which the object still fits inside the photo (never bigger than the picture itself). */
private fun maxScaleFor(o: EditorOverlay, widthPx: Float, heightPx: Float): Float {
    if (o.wPx <= 0f || o.hPx <= 0f) return 6f
    return minOf(widthPx / o.wPx, heightPx / o.hPx, 8f).coerceAtLeast(0.3f)
}


/** 4x5 colour matrix: saturation, then contrast around mid-grey, then brightness. */
private fun adjustColorMatrix(brightness: Float, contrast: Float, saturation: Float): FloatArray {
    val sat = android.graphics.ColorMatrix().apply { setSaturation(saturation) }
    val t = (1f - contrast) * 128f + brightness * 255f
    val con = android.graphics.ColorMatrix(
        floatArrayOf(
            contrast, 0f, 0f, 0f, t,
            0f, contrast, 0f, 0f, t,
            0f, 0f, contrast, 0f, t,
            0f, 0f, 0f, 1f, 0f,
        )
    )
    sat.postConcat(con)
    return sat.array
}

@Composable
private fun LightSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, color = Color.White, fontSize = 13.sp, modifier = Modifier.width(110.dp))
        androidx.compose.material3.Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.weight(1f))
    }
}

/** Black or white, whichever reads better on [c] (framed text style). */
private fun contrastOn(c: Color): Color {
    val lum = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue
    return if (lum > 0.6f) Color.Black else Color.White
}
