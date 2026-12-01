/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.ui.utils.time

import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** One process-wide listener instead of registering/unregistering one per timeline row. */
private object TalkbackObserver {
    val state = mutableStateOf(false)
    private var registered = false

    fun ensureRegistered(context: android.content.Context) {
        if (registered) return
        registered = true
        val manager = context.applicationContext.getSystemService(AccessibilityManager::class.java) ?: return
        state.value = manager.isTouchExplorationEnabled
        manager.addTouchExplorationStateChangeListener { enabled -> state.value = enabled }
    }
}

@Composable
fun isTalkbackActive(): Boolean {
    val context = LocalContext.current
    TalkbackObserver.ensureRegistered(context)
    return TalkbackObserver.state.value
}
