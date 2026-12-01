/*
 * Copyright (c) 2025 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.forward.api

import io.element.android.libraries.matrix.api.core.EventId

/**
 * Setka: lets the multi-selection bar forward several messages through the single-event forward flow.
 * The first event goes through the normal navigation; the whole list is consumed by the forward presenter.
 */
object SetkaForwardQueue {
    @Volatile
    private var pending: List<EventId> = emptyList()

    fun set(ids: List<EventId>) {
        pending = ids
    }

    /** Returns the queued ids if [first] is the head of the queue, otherwise just [first]. */
    fun consume(first: EventId): List<EventId> {
        val queued = pending
        pending = emptyList()
        return if (queued.firstOrNull() == first) queued else listOf(first)
    }
}
