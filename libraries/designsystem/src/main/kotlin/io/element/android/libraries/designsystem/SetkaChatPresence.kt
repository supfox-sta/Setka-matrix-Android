/*
 * Copyright (c) 2026 Setka Matrix
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 */

package io.element.android.libraries.designsystem

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Tracks whether a chat screen is currently open (used to hide the global "return to call" bar inside chats). */
object SetkaChatPresence {
    private val openChats = MutableStateFlow(0)
    val inChat: StateFlow<Boolean> get() = _inChat
    private val _inChat = MutableStateFlow(false)

    fun enter() {
        openChats.update { it + 1 }
        _inChat.value = true
    }

    fun leave() {
        openChats.update { (it - 1).coerceAtLeast(0) }
        _inChat.value = openChats.value > 0
    }
}
