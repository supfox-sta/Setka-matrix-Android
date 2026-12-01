/*
 * Copyright (c) 2025 Setka.
 */

package io.element.android.libraries.matrix.api.setka

import android.net.Uri
import io.element.android.libraries.matrix.api.MatrixClient

/**
 * Synapse base push rules have no rule for the RTC ring event, so no push (FCM) is sent for incoming calls.
 * Idempotently install user-level override rules that notify with a ring sound for it.
 */
suspend fun MatrixClient.ensureSetkaCallPushRules() {
    val types = listOf(
        "setka.rtc_ring" to "org.matrix.msc4075.rtc.notification",
        "setka.rtc_ring_stable" to "m.rtc.notification",
    )
    for ((ruleId, eventType) in types) {
        val body = """
            {"conditions":[{"kind":"event_match","key":"type","pattern":"$eventType"}],
             "actions":["notify",{"set_tweak":"sound","value":"ring"},{"set_tweak":"highlight","value":false}]}
        """.trimIndent().toByteArray()
        executeAuthenticatedRequest(
            method = "PUT",
            path = "/_matrix/client/v3/pushrules/global/override/${Uri.encode(ruleId)}",
            body = body,
        )
    }
}
