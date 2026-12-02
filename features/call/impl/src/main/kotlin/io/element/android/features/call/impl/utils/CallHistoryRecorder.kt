/*
 * Copyright (c) 2026 Setka Matrix
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 */

package io.element.android.features.call.impl.utils

import android.content.Context
import dev.zacsweers.metro.Inject
import io.element.android.libraries.di.annotations.ApplicationContext

/**
 * Retained as a no-op stub because Google Play prohibits non-dialer apps
 * from declaring WRITE_CALL_LOG / READ_CALL_LOG or writing to CallLog.Calls.
 */
@Inject
class CallHistoryRecorder(
    @Suppress("UNUSED_PARAMETER")
    @ApplicationContext private val context: Context,
) {
    fun onCallPrepared(peerName: String?, peerId: String?, incoming: Boolean) = Unit

    fun onCallConnected() = Unit

    fun onCallEnded(wasConnected: Boolean) = Unit

    fun recordMissedCall(peerName: String?, peerId: String?) = Unit
}
