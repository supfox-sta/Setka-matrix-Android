/*
 * Copyright (c) 2025 Setka.
 */

package io.element.android.features.messages.impl.timeline.components

import androidx.compose.runtime.compositionLocalOf
import io.element.android.features.messages.impl.timeline.model.TimelineItem
import io.element.android.libraries.matrix.api.core.EventId

/** Ids of own events that were read by someone (the newest read own message and every own message before it). */
val LocalSetkaReadEventIds = compositionLocalOf<Set<EventId>> { emptySet() }

/** [items] is ordered newest first. */
fun computeSetkaReadEventIds(items: List<TimelineItem>): Set<EventId> {
    val result = HashSet<EventId>()
    var seenRead = false
    for (item in items) {
        val event = item as? TimelineItem.Event ?: continue
        if (!event.isMine) continue
        if (!seenRead && event.readReceiptState.receipts.isNotEmpty()) seenRead = true
        if (seenRead) event.eventId?.let { result.add(it) }
    }
    return result
}
