/*
 * Copyright (c) 2026 Setka Matrix
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 */

package io.element.android.libraries.setkalite.impl

import dev.zacsweers.metro.Inject
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.timeline.Timeline
import timber.log.Timber

class SetkaLiteTimelineRefresher @Inject constructor(
    private val matrixClient: MatrixClient,
) {
    suspend fun refreshAllJoinedRooms(pagesPerRoom: Int) {
        val roomIds = matrixClient.getJoinedRoomIds().getOrNull().orEmpty()
        if (roomIds.isEmpty()) return
        val pages = pagesPerRoom.coerceIn(1, 10)
        var refreshed = 0
        // Setka: refreshing every room at once saturates the SDK and makes the UI stutter.
        for (roomId in roomIds.take(MAX_ROOMS)) {
            kotlinx.coroutines.yield()
            val room = matrixClient.getJoinedRoom(roomId) ?: continue
            repeat(pages) {
                room.liveTimeline.paginate(Timeline.PaginationDirection.BACKWARDS)
            }
            refreshed++
            kotlinx.coroutines.delay(ROOM_PACING_MS)
        }
        Timber.d("Setka Lite: refreshed timelines for $refreshed rooms ($pages pages each)")
    }

    private companion object {
        const val MAX_ROOMS = 20
        const val ROOM_PACING_MS = 250L
    }
}
