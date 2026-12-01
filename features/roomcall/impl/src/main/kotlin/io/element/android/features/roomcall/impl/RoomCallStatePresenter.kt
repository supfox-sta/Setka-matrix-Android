/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2024, 2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.roomcall.impl

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import dev.zacsweers.metro.Inject
import io.element.android.features.call.api.CurrentCall
import io.element.android.features.call.api.CurrentCallService
import io.element.android.appconfig.SetkaChannelCallPolicy
import io.element.android.features.enterprise.api.SessionEnterpriseService
import io.element.android.features.roomcall.api.RoomCallState
import io.element.android.libraries.architecture.Presenter
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.room.JoinedRoom
import io.element.android.libraries.matrix.api.room.powerlevels.canCall
import io.element.android.libraries.matrix.api.room.powerlevels.permissionsAsState

@Inject
class RoomCallStatePresenter(
    private val room: JoinedRoom,
    private val client: MatrixClient,
    private val currentCallService: CurrentCallService,
    private val sessionEnterpriseService: SessionEnterpriseService,
) : Presenter<RoomCallState> {
    @Composable
    override fun present(): RoomCallState {
        val isAvailable by produceState(false) {
            value = sessionEnterpriseService.isElementCallAvailable()
        }
        val roomInfo by room.roomInfoFlow.collectAsState()
        // Fallback to the Rust SDK flag: read the call membership state events directly, so calls started by any client
        // (native Setka, Element Call in the web) are always noticed.
        val joinedCount = roomInfo.joinedMembersCount
        val restParticipants by produceState(emptySet<String>(), room.roomId) {
            while (true) {
                if (joinedCount <= 300) {
                    value = fetchActiveCallParticipants(client, room.roomId.value)
                }
                kotlinx.coroutines.delay(6_000)
            }
        }
        val homeserver = room.sessionId.domainName.orEmpty()
        val canJoinCallFromPermissions by room.permissionsAsState(false) { perms -> perms.canCall() }
        val canJoinCall by remember {
            derivedStateOf {
                SetkaChannelCallPolicy.canUseRoomCall(
                    roomInfo = roomInfo,
                    sessionId = room.sessionId,
                    homeserver = homeserver,
                    permissionsCanCall = canJoinCallFromPermissions,
                )
            }
        }
        val isUserInTheCall by remember {
            derivedStateOf {
                room.sessionId in roomInfo.activeRoomCallParticipants || room.sessionId.value in restParticipants
            }
        }
        val currentCall by currentCallService.currentCall.collectAsState()
        val isUserLocallyInTheCall by remember {
            derivedStateOf {
                (currentCall as? CurrentCall.RoomCall)?.roomId == room.roomId
            }
        }
        val callState by remember {
            derivedStateOf {
                when {
                    isAvailable.not() -> RoomCallState.Unavailable
                    (roomInfo.hasRoomCall || restParticipants.isNotEmpty()) -> RoomCallState.OnGoing(
                        canJoinCall = canJoinCall,
                        isUserInTheCall = isUserInTheCall,
                        isUserLocallyInTheCall = isUserLocallyInTheCall,
                    )
                    else -> RoomCallState.StandBy(canStartCall = canJoinCall)
                }
            }
        }
        return callState
    }
}

private const val CALL_MEMBER_TYPE = "org.matrix.msc3401.call.member"

/** Senders of non-expired MatrixRTC call membership events in the room (both the new and the legacy format). */
private suspend fun fetchActiveCallParticipants(client: MatrixClient, roomId: String): Set<String> {
    return runCatching {
        val path = "/_matrix/client/v3/rooms/" + android.net.Uri.encode(roomId) + "/state"
        val bytes = client.executeAuthenticatedRequest(method = "GET", path = path).getOrThrow()
        val array = org.json.JSONArray(bytes.decodeToString())
        val now = System.currentTimeMillis()
        val result = mutableSetOf<String>()
        for (i in 0 until array.length()) {
            val event = array.optJSONObject(i) ?: continue
            if (event.optString("type") != CALL_MEMBER_TYPE) continue
            val content = event.optJSONObject("content") ?: continue
            val sender = event.optString("sender")
            val originTs = event.optLong("origin_server_ts", now)
            if (content.has("application")) {
                val expires = content.optLong("expires", 14_400_000L)
                val created = content.optLong("created_ts", originTs)
                if (created + expires > now) result.add(sender)
            } else {
                val memberships = content.optJSONArray("memberships") ?: continue
                for (j in 0 until memberships.length()) {
                    val m = memberships.optJSONObject(j) ?: continue
                    val expiresTs = m.optLong("expires_ts", 0L)
                    val expires = m.optLong("expires", 14_400_000L)
                    val created = m.optLong("created_ts", originTs)
                    val end = if (expiresTs > 0) expiresTs else created + expires
                    if (end > now) result.add(sender)
                }
            }
        }
        result.toSet()
    }.getOrDefault(emptySet())
}
