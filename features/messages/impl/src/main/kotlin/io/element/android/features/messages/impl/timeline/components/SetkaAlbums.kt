/*
 * Copyright (c) 2026 Setka Matrix
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 */

package io.element.android.features.messages.impl.timeline.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.element.android.features.messages.impl.timeline.model.TimelineItem
import io.element.android.features.messages.impl.timeline.model.event.TimelineItemImageContent

/** Several photos sent one after another by one person, shown as a single grid bubble. */
class SetkaAlbum(val items: List<Pair<TimelineItem.Event, TimelineItemImageContent>>)

/** Set for the one timeline row that shows the album (the newest photo of the run). */
val LocalSetkaAlbum = compositionLocalOf<SetkaAlbum?> { null }

/** Opens the viewer on the tapped photo. */
val LocalSetkaAlbumClick = compositionLocalOf<(TimelineItem.Event) -> Unit> { {} }

class SetkaAlbumsResult(
    /** timeline item identifier -> album (only for the head row). */
    val heads: Map<String, SetkaAlbum>,
    /** identifiers of rows that are folded into an album head and must not render. */
    val hidden: Set<String>,
)

private const val ALBUM_MAX_GAP_MS = 5 * 60 * 1000L

/** [items] is ordered newest first. */
fun computeSetkaAlbums(items: List<TimelineItem>): SetkaAlbumsResult {
    val heads = HashMap<String, SetkaAlbum>()
    val hidden = HashSet<String>()
    var run = ArrayList<TimelineItem.Event>()

    fun flush() {
        if (run.size >= 2) {
            val ordered = run.reversed() // oldest first
            val album = SetkaAlbum(ordered.map { it to (it.content as TimelineItemImageContent) })
            heads[run.first().identifier().toString()] = album
            run.drop(1).forEach { hidden.add(it.identifier().toString()) }
        }
        run = ArrayList()
    }

    for (item in items) {
        val event = item as? TimelineItem.Event
        val content = event?.content as? TimelineItemImageContent
        val eligible = event != null && content != null && content.caption == null && event.eventId != null
        if (!eligible) {
            flush()
            continue
        }
        val last = run.lastOrNull()
        if (last != null && (last.senderId != event!!.senderId || kotlin.math.abs(last.sentTimeMillis - event.sentTimeMillis) > ALBUM_MAX_GAP_MS)) {
            flush()
        }
        run.add(event!!)
    }
    flush()
    return SetkaAlbumsResult(heads, hidden)
}

@Composable
fun SetkaAlbumGrid(album: SetkaAlbum, modifier: Modifier = Modifier) {
    val onClick = LocalSetkaAlbumClick.current
    val shown = album.items.take(6)
    val extra = album.items.size - shown.size
    val rows: List<List<Int>> = if (shown.size == 3) {
        listOf(listOf(0), listOf(1, 2))
    } else {
        shown.indices.chunked(2)
    }
    Column(modifier = modifier.clip(RoundedCornerShape(12.dp)), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        rows.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                row.forEach { index ->
                    val (event, content) = shown[index]
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(if (row.size == 1) 1.9f else 1f)
                            .background(Color.Black.copy(alpha = 0.12f))
                            .clickable { onClick(event) },
                    ) {
                        AsyncImage(
                            modifier = Modifier.fillMaxSize(),
                            model = content.thumbnailMediaRequestData,
                            contentScale = ContentScale.Crop,
                            contentDescription = null,
                        )
                        if (extra > 0 && index == shown.lastIndex) {
                            Box(
                                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(text = "+$extra", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
