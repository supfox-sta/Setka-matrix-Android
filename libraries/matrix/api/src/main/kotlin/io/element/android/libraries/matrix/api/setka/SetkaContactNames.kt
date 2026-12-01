/*
 * Copyright (c) 2025 Setka.
 */

package io.element.android.libraries.matrix.api.setka

import java.util.concurrent.ConcurrentHashMap

/**
 * Names the user saved for their contacts. Used instead of the nickname in the chat list, the room header
 * and the timeline. Filled when the contacts list loads.
 */
object SetkaContactNames {
    private val byUser = ConcurrentHashMap<String, String>()
    private val byRoom = ConcurrentHashMap<String, String>()

    fun update(entries: List<Triple<String?, String, String>>) {
        // (userId, roomId, name)
        byUser.clear()
        byRoom.clear()
        entries.forEach { (userId, roomId, name) ->
            if (name.isBlank()) return@forEach
            if (!userId.isNullOrBlank()) byUser[userId] = name
            byRoom[roomId] = name
        }
    }

    fun forUser(userId: String): String? = byUser[userId]
    fun forRoom(roomId: String): String? = byRoom[roomId]
}
