/*
 * Copyright (c) 2026 Setka Matrix
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 */

package io.element.android.features.home.impl.feed

import android.net.Uri
import androidx.compose.material3.Text
import android.media.MediaMetadataRetriever
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.util.Patterns
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.media.MediaFile
import io.element.android.libraries.matrix.api.media.MediaSource
import java.io.File
import kotlinx.collections.immutable.toImmutableMap

/**
 * Bridge between the feed UI and the session media loader (installed by [SetkaFeedPresenter]).
 */
object SetkaFeedMediaFiles {
    @Volatile
    private var client: MatrixClient? = null

    fun install(matrixClient: MatrixClient) {
        client = matrixClient
    }

    suspend fun load(mxc: String): MediaFile? {
        val c = client ?: return null
        return c.matrixMediaLoader
            .downloadMediaFile(MediaSource(mxc), "video/mp4", "feed_video.mp4")
            .getOrNull()
    }
}

/** True when the post is a Setka round video note ("video-note..." body with m.video). */
internal fun SetkaFeedPost.isVideoNote(): Boolean =
    msgtype == "m.video" && body.trim().startsWith("video-note", ignoreCase = true)

/** Key of the feed video that is currently playing; starting another one stops the previous. */
private val playingFeedVideo = mutableStateOf<String?>(null)

/** Inline feed video: poster frame + play button, plays on tap (one at a time). Round for video notes. */
@Composable
internal fun SetkaFeedVideo(
    mediaMxc: String,
    circle: Boolean,
    modifier: Modifier = Modifier,
) {
    var file by remember(mediaMxc) { mutableStateOf<MediaFile?>(null) }
    var failed by remember(mediaMxc) { mutableStateOf(false) }
    var attempt by remember(mediaMxc) { mutableStateOf(0) }
    var poster by remember(mediaMxc) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var durationMs by remember(mediaMxc) { mutableStateOf(0L) }
    val playing = playingFeedVideo.value == mediaMxc

    LaunchedEffect(mediaMxc, attempt) {
        failed = false
        val loaded = SetkaFeedMediaFiles.load(mediaMxc)
        if (loaded == null) {
            failed = true
            return@LaunchedEffect
        }
        file = loaded
        withContext(Dispatchers.IO) {
            runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(loaded.path())
                    poster = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                } finally {
                    retriever.release()
                }
            }
        }
    }
    DisposableEffect(mediaMxc) {
        onDispose {
            runCatching { file?.close() }
            if (playingFeedVideo.value == mediaMxc) playingFeedVideo.value = null
        }
    }
    val path = file?.path()
    val shape = if (circle) CircleShape else RoundedCornerShape(12.dp)
    val sizeModifier = if (circle) {
        modifier.size(240.dp)
    } else {
        modifier.fillMaxWidth().aspectRatio(16f / 9f)
    }
    Box(
        modifier = sizeModifier
            .clip(shape)
            .background(Color(0xFF1C1C1E))
            .clickable {
                if (failed) {
                    attempt++
                } else if (path != null) {
                    playingFeedVideo.value = if (playing) null else mediaMxc
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val frame = poster
        if (frame != null && !playing) {
            Image(
                bitmap = frame.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
        if (playing && path != null) {
            val context = LocalContext.current
            val player = remember(path) {
                ExoPlayer.Builder(context).build().apply {
                    setMediaItem(MediaItem.fromUri(Uri.fromFile(File(path))))
                    repeatMode = if (circle) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
                    playWhenReady = true
                    prepare()
                }
            }
            DisposableEffect(player) { onDispose { player.release() } }
            AndroidView(
                modifier = Modifier.matchParentSize(),
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                        resizeMode = if (circle) {
                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        } else {
                            AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                        this.player = player
                    }
                },
            )
        } else {
            // Play / loading / error overlay
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    failed -> Text(text = "↻", color = Color.White, fontSize = 26.sp)
                    path == null -> CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        color = Color.White,
                        strokeWidth = 2.dp,
                    )
                    else -> Canvas(modifier = Modifier.size(24.dp)) {
                        val tri = Path().apply {
                            moveTo(size.width * 0.28f, size.height * 0.15f)
                            lineTo(size.width * 0.28f, size.height * 0.85f)
                            lineTo(size.width * 0.88f, size.height * 0.5f)
                            close()
                        }
                        drawPath(tri, Color.White)
                    }
                }
            }
            if (durationMs > 0 && !failed) {
                val total = (durationMs / 1000).toInt()
                Text(
                    text = "%d:%02d".format(total / 60, total % 60),
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .align(if (circle) Alignment.BottomCenter else Alignment.BottomStart)
                        .padding(if (circle) 14.dp else 8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.5f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            if (failed) {
                Text(
                    text = "Не удалось загрузить. Нажмите, чтобы повторить",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(10.dp),
                )
            }
        }
    }
}

private val LINK_COLOR = Color(0xFF6EA8FF)

/** Turns plain text with URLs into an [AnnotatedString] with clickable links. */
internal fun linkifyFeedBody(text: String): AnnotatedString {
    val matcher = Patterns.WEB_URL.matcher(text)
    return buildAnnotatedString {
        var last = 0
        while (matcher.find()) {
            val start = matcher.start()
            val end = matcher.end()
            if (start < last) continue
            append(text.substring(last, start))
            val raw = text.substring(start, end).trimEnd('.', ',', ')', '!', '?', ';', ':')
            val url = if (raw.startsWith("http://", true) || raw.startsWith("https://", true)) raw else "https://$raw"
            withLink(
                LinkAnnotation.Url(
                    url = url,
                    styles = TextLinkStyles(
                        style = SpanStyle(color = LINK_COLOR, textDecoration = TextDecoration.Underline),
                    ),
                )
            ) {
                append(raw)
            }
            last = start + raw.length
        }
        if (last < text.length) append(text.substring(last))
    }
}

internal class FeedText(
    val text: AnnotatedString,
    val inlineContent: kotlinx.collections.immutable.ImmutableMap<String, androidx.compose.foundation.text.InlineTextContent>,
)

private val EMOTICON_IMG = Regex("<img[^>]*data-mx-emoticon[^>]*>", RegexOption.IGNORE_CASE)
private val ATTR_SRC = Regex("src=\"([^\"]+)\"", RegexOption.IGNORE_CASE)
private val ATTR_ALT = Regex("alt=\"([^\"]*)\"", RegexOption.IGNORE_CASE)
private val HTML_BREAK = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)
private val HTML_TAG = Regex("<[^>]+>")

/**
 * Builds the feed text. When the post carries a formatted body with custom emoji
 * (`<img data-mx-emoticon src="mxc://...">`) they are rendered inline, links stay clickable.
 */
internal fun buildFeedText(post: SetkaFeedPost): FeedText {
    val formatted = post.formattedBody
    if (formatted.isNullOrBlank() || !formatted.contains("data-mx-emoticon", ignoreCase = true)) {
        return FeedText(linkifyFeedBody(post.body), kotlinx.collections.immutable.persistentMapOf())
    }
    val inline = LinkedHashMap<String, androidx.compose.foundation.text.InlineTextContent>()
    val sizeSp = androidx.compose.ui.unit.TextUnit(22f, androidx.compose.ui.unit.TextUnitType.Sp)
    fun plain(segment: String): String {
        val withBreaks = segment.replace(HTML_BREAK, "\n")
        val stripped = withBreaks.replace(HTML_TAG, "")
        return android.text.Html.fromHtml(stripped, android.text.Html.FROM_HTML_MODE_LEGACY)
            .toString()
            .trimEnd('\n')
    }
    val annotated = buildAnnotatedString {
        var last = 0
        var index = 0
        for (match in EMOTICON_IMG.findAll(formatted)) {
            append(linkifyFeedBody(plain(formatted.substring(last, match.range.first))))
            val src = ATTR_SRC.find(match.value)?.groupValues?.get(1)
            val alt = ATTR_ALT.find(match.value)?.groupValues?.get(1).orEmpty().ifBlank { "🙂" }
            if (src != null && src.startsWith("mxc://")) {
                val id = "emoji-" + index++
                inline[id] = androidx.compose.foundation.text.InlineTextContent(
                    androidx.compose.ui.text.Placeholder(
                        width = sizeSp,
                        height = sizeSp,
                        placeholderVerticalAlign = androidx.compose.ui.text.PlaceholderVerticalAlign.Center,
                    )
                ) {
                    coil3.compose.AsyncImage(
                        model = io.element.android.libraries.matrix.ui.media.MediaRequestData(
                            MediaSource(src),
                            io.element.android.libraries.matrix.ui.media.MediaRequestData.Kind.Content,
                        ),
                        contentDescription = alt,
                        modifier = Modifier.size(22.dp),
                    )
                }
                appendInlineContent(id, alt)
            } else {
                append(alt)
            }
            last = match.range.last + 1
        }
        append(linkifyFeedBody(plain(formatted.substring(last))))
    }
    return FeedText(annotated, inline.toImmutableMap())
}
