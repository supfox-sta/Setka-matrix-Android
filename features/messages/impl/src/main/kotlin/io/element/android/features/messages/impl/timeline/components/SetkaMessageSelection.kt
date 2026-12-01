/*
 * Copyright (c) 2025 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.timeline.components

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.staticCompositionLocalOf
import io.element.android.features.messages.impl.timeline.model.TimelineItem

/** Setka: multi-selection of timeline messages (long press starts it, tap toggles while active). */
class SetkaMessageSelection {
    val selected = mutableStateListOf<TimelineItem.Event>()

    val active: Boolean get() = selected.isNotEmpty()

    fun isSelected(event: TimelineItem.Event): Boolean = selected.any { it.id == event.id }

    fun toggle(event: TimelineItem.Event) {
        val index = selected.indexOfFirst { it.id == event.id }
        if (index >= 0) selected.removeAt(index) else selected.add(event)
    }

    fun clear() = selected.clear()
}

val LocalSetkaMessageSelection = staticCompositionLocalOf<SetkaMessageSelection?> { null }
