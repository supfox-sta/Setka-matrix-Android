package io.element.android.features.messages.impl.messagecomposer.setka

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.element.android.compound.theme.ElementTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min

private const val STICKER_SIZE_PX = 512

/**
 * Telegram-like preview with an editor: the picked media is shown under a square frame that marks what ends up
 * in the sticker. Pinch to zoom, drag to move, rotate, then "Добавить". Animated media (gif/video) is not
 * re-encoded: it is shown with the frame and uploaded as it is.
 */
@Composable
fun SetkaStickerCropScreen(
    uri: Uri,
    onCancel: () -> Unit,
    onConfirm: (Uri) -> Unit,
) {
    val context = LocalContext.current
    val accent = ElementTheme.colors.iconAccentPrimary
    var source by remember(uri) { mutableStateOf<Bitmap?>(null) }
    var keepOriginal by remember(uri) { mutableStateOf(false) }
    var zoom by remember(uri) { mutableStateOf(1f) }
    var offsetX by remember(uri) { mutableStateOf(0f) }
    var offsetY by remember(uri) { mutableStateOf(0f) }
    var busy by remember(uri) { mutableStateOf(false) }
    var viewSide by remember(uri) { mutableStateOf(0f) }

    LaunchedEffect(uri) {
        withContext(Dispatchers.IO) {
            val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
            keepOriginal = mime.contains("gif") || mime.startsWith("video") || mime.contains("webm")
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (max(bounds.outWidth, bounds.outHeight) / sample > 2048) sample *= 2
                val options = BitmapFactory.Options().apply { inSampleSize = sample }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            }.getOrNull()?.let { source = it } ?: run { keepOriginal = true }
        }
    }
    val appear by animateFloatAsState(targetValue = 1f, label = "stickerCropAppear")

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0E0E10))
                .statusBarsPadding()
                .navigationBarsPadding()
                .alpha(appear),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Отмена",
                    color = Color.White,
                    fontSize = 16.sp,
                    modifier = Modifier.clickable(onClick = onCancel),
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(text = "Стикер", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
                Text(text = "Отмена", color = Color.Transparent, fontSize = 16.sp)
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(uri) {
                        detectTransformGestures { _, pan, gestureZoom, _ ->
                            zoom = (zoom * gestureZoom).coerceIn(1f, 8f)
                            offsetX += pan.x
                            offsetY += pan.y
                        }
                    },
            ) {
                val widthPx = constraints.maxWidth.toFloat()
                val heightPx = constraints.maxHeight.toFloat()
                val frame = min(widthPx, heightPx) * 0.86f
                viewSide = frame
                val bmp = source
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val centerX = size.width / 2f
                    val centerY = size.height / 2f
                    if (bmp != null) {
                        val base = frame / min(bmp.width, bmp.height).toFloat()
                        val s = base * zoom
                        val maxX = max(0f, (bmp.width * s - frame) / 2f)
                        val maxY = max(0f, (bmp.height * s - frame) / 2f)
                        offsetX = offsetX.coerceIn(-maxX, maxX)
                        offsetY = offsetY.coerceIn(-maxY, maxY)
                        translate(left = centerX + offsetX, top = centerY + offsetY) {
                            scale(scaleX = s, scaleY = s, pivot = Offset.Zero) {
                                drawImage(bmp.asImageBitmap(), topLeft = Offset(-bmp.width / 2f, -bmp.height / 2f))
                            }
                        }
                    }
                    // Dim everything outside the square frame.
                    val left = centerX - frame / 2f
                    val top = centerY - frame / 2f
                    val dim = Color.Black.copy(alpha = 0.62f)
                    drawRect(dim, Offset.Zero, Size(size.width, top))
                    drawRect(dim, Offset(0f, top + frame), Size(size.width, size.height - top - frame))
                    drawRect(dim, Offset(0f, top), Size(left, frame))
                    drawRect(dim, Offset(left + frame, top), Size(size.width - left - frame, frame))
                    // Frame and thirds grid.
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(left, top),
                        size = Size(frame, frame),
                        cornerRadius = CornerRadius(14.dp.toPx()),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                    val grid = Color.White.copy(alpha = 0.35f)
                    for (i in 1..2) {
                        val d = frame * i / 3f
                        drawLine(grid, Offset(left + d, top), Offset(left + d, top + frame), strokeWidth = 1.dp.toPx())
                        drawLine(grid, Offset(left, top + d), Offset(left + frame, top + d), strokeWidth = 1.dp.toPx())
                    }
                }
            }

            Text(
                text = "Выберите, что будет видно на стикере",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 13.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 8.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!keepOriginal) {
                    CropChip("Повернуть", Modifier.weight(1f)) {
                        source?.let { b ->
                            val m = Matrix().apply { postRotate(90f) }
                            source = Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
                            zoom = 1f
                            offsetX = 0f
                            offsetY = 0f
                        }
                    }
                    CropChip("Сбросить", Modifier.weight(1f)) {
                        zoom = 1f
                        offsetX = 0f
                        offsetY = 0f
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1.4f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (busy) accent.copy(alpha = 0.5f) else accent)
                        .clickable(enabled = !busy) {
                            val bmp = source
                            if (keepOriginal || bmp == null) {
                                onConfirm(uri)
                            } else {
                                busy = true
                                val side = viewSide
                                val base = side / min(bmp.width, bmp.height).toFloat()
                                val s = base * zoom
                                val cropSide = side / s
                                val cx = bmp.width / 2f - offsetX / s
                                val cy = bmp.height / 2f - offsetY / s
                                val out = runCatching {
                                    val result = Bitmap.createBitmap(STICKER_SIZE_PX, STICKER_SIZE_PX, Bitmap.Config.ARGB_8888)
                                    val canvas = android.graphics.Canvas(result)
                                    val srcRect = android.graphics.Rect(
                                        (cx - cropSide / 2f).toInt().coerceAtLeast(0),
                                        (cy - cropSide / 2f).toInt().coerceAtLeast(0),
                                        (cx + cropSide / 2f).toInt().coerceAtMost(bmp.width),
                                        (cy + cropSide / 2f).toInt().coerceAtMost(bmp.height),
                                    )
                                    canvas.drawBitmap(
                                        bmp,
                                        srcRect,
                                        android.graphics.Rect(0, 0, STICKER_SIZE_PX, STICKER_SIZE_PX),
                                        android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG),
                                    )
                                    val file = File(context.cacheDir, "setka_sticker_${System.currentTimeMillis()}.png")
                                    file.outputStream().use { result.compress(Bitmap.CompressFormat.PNG, 100, it) }
                                    Uri.fromFile(file)
                                }.getOrDefault(uri)
                                onConfirm(out)
                            }
                        }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = "Добавить", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun CropChip(label: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = label, color = Color.White, fontSize = 15.sp)
    }
}
