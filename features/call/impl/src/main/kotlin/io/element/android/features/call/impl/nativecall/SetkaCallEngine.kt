/*
 * Copyright (c) 2026 Setka Matrix
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 */

package io.element.android.features.call.impl.nativecall

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.features.call.impl.di.CallBindings
import io.element.android.libraries.architecture.bindings
import io.livekit.android.LiveKit
import io.livekit.android.RoomOptions
import io.livekit.android.e2ee.BaseKeyProvider
import io.livekit.android.e2ee.E2EEOptions
import livekit.org.webrtc.FrameCryptorKeyDerivationAlgorithm
import io.livekit.android.events.RoomEvent
import io.element.android.libraries.matrix.api.room.isDm
import io.livekit.android.room.Room
import io.livekit.android.room.track.Track
import io.livekit.android.room.track.VideoTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import timber.log.Timber
import java.net.HttpURLConnection
import java.net.URL

private const val TAG = "SetkaCall"
private const val LIVEKIT_JWT_SERVICE = "https://call.setka-matrix.ru/livekit/jwt"
private const val MEMBER_EVENT_TYPE = "org.matrix.msc3401.call.member"
private const val NOTIFICATION_EVENT_TYPE = "org.matrix.msc4075.rtc.notification"

enum class SetkaCallStatus { Idle, Connecting, Connected, Failed, Ended }

data class SetkaCallParticipant(
    val id: String,
    val name: String,
    val isLocal: Boolean,
    val isSpeaking: Boolean,
    val micOn: Boolean,
    val videoTrack: VideoTrack?,
    val userId: String = "",
    val avatarUrl: String? = null,
    /** Screen share of this participant, if any. */
    val screenTrack: VideoTrack? = null,
    /** Playback volume for this participant (remote only), 1.0 = normal. */
    val volume: Float = 1f,
)

data class SetkaCallState(
    val screenShareOn: Boolean = false,
    val status: SetkaCallStatus = SetkaCallStatus.Idle,
    val error: String? = null,
    val participants: List<SetkaCallParticipant> = emptyList(),
    val micOn: Boolean = true,
    val cameraOn: Boolean = false,
    val durationSeconds: Int = 0,
    /** Direct (1:1) room: the call UI shows the peer avatar and name instead of a participants grid. */
    val isDm: Boolean = false,
    val title: String = "",
    val avatarId: String = "",
    val avatarUrl: String? = null,
    /** Media is end-to-end encrypted with a per-call key (LiveKit E2EE). */
    val encrypted: Boolean = false,
    /** Own connection quality: 0 (lost) .. 3 (excellent). */
    val quality: Int = 3,
    /** Connection dropped, LiveKit is trying to restore it. */
    val reconnecting: Boolean = false,
)

/**
 * Native Setka call: homeserver OpenID -> LiveKit JWT service -> LiveKit room, plus the MatrixRTC membership
 * event so other clients (web, Element Call) see us. Media is end-to-end encrypted with per-participant keys exchanged like Element Call does (see SetkaKeyExchange).
 */
class SetkaCallEngine(
    private val appContext: Context,
    private val client: MatrixClient,
    private val roomId: RoomId,
    private val withVideo: Boolean,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(SetkaCallState(cameraOn = withVideo))
    val state: StateFlow<SetkaCallState> = _state.asStateFlow()

    private var keyProvider: BaseKeyProvider? = null
    private var keyExchange: SetkaKeyExchange? = null
    private var useE2ee = false
    private var e2eeActive = false

    /** True once [room] exists. Touching [room] earlier would create it before the E2EE decision is made. */
    @Volatile
    private var roomCreated = false

    /** Created on first use, after [connect] has decided whether the room needs media encryption. */
    val room: Room by lazy {
        roomCreated = true
        if (useE2ee) {
            runCatching {
                val provider = createKeyProvider()
                keyProvider = provider
                LiveKit.create(appContext, options = RoomOptions(e2eeOptions = E2EEOptions(keyProvider = provider)))
                    .also { e2eeActive = true }
            }.getOrElse {
                Timber.tag(TAG).e(it, "E2EE setup failed, call is not encrypted")
                e2eeActive = false
                LiveKit.create(appContext)
            }
        } else {
            LiveKit.create(appContext)
        }
    }

    private fun createKeyProvider(): BaseKeyProvider {
        // Do NOT call System.loadLibrary here: loading the WebRTC library a second time aborts the process (jvm.cc fatal check).
        return try {
            BaseKeyProvider(
                enableSharedKey = false,
                keyDerivationAlgorithm = FrameCryptorKeyDerivationAlgorithm.HKDF,
            )
        } catch (e: UnsatisfiedLinkError) {
            // Creating any Room initialises WebRTC, which loads the native library.
            runCatching { LiveKit.create(appContext).release() }
            BaseKeyProvider(
                enableSharedKey = false,
                keyDerivationAlgorithm = FrameCryptorKeyDerivationAlgorithm.HKDF,
            )
        }
    }

    private val receivedKeys = java.util.concurrent.ConcurrentHashMap<Pair<String, Int>, ByteArray>()

    private fun applyKeyFor(identity: String, index: Int, bytes: ByteArray) {
        runCatching { keyProvider?.rtcKeyProvider?.setKey(identity, index, bytes) }
            .onFailure { Timber.tag(TAG).w(it, "setKey failed") }
    }

    /** Remote participants that show up after their key arrived get it under their real SFU identity. */
    private fun reapplyKeysForRemotes() {
        if (receivedKeys.isEmpty()) return
        room.remoteParticipants.values.forEach { p ->
            val identity = p.identity?.value ?: return@forEach
            receivedKeys.forEach { (k, bytes) ->
                if (k.first == identity || identity.endsWith(k.first.substringAfterLast(':'))) {
                    applyKeyFor(identity, k.second, bytes)
                }
            }
        }
    }

    private suspend fun startKeyExchange() {
        val identity = "${client.sessionId.value}:${client.deviceId.value}"
        val exchange = SetkaKeyExchange(
            widgetProvider = appContext.bindings<CallBindings>().callWidgetProvider(),
            client = client,
            roomId = roomId,
            scope = scope,
            ownIdentity = identity,
            applyKey = { id, index, bytes ->
                receivedKeys[id to index] = bytes
                applyKeyFor(id, index, bytes)
                // The SFU identity may be formatted differently from "user:device"; match by device id too.
                val device = id.substringAfterLast(':')
                room.remoteParticipants.values.forEach { p ->
                    val identity = p.identity?.value ?: return@forEach
                    if (identity != id && identity.endsWith(device)) applyKeyFor(identity, index, bytes)
                }
            },
        )
        keyExchange = exchange
        exchange.applyInitialKey()
        runCatching { exchange.start() }.onFailure { Timber.tag(TAG).e(it, "key exchange failed to start") }
    }

    private var eventsJob: Job? = null
    private var timerJob: Job? = null
    private var memberStateKey: String? = null
    private var hadRemote = false
    private var remoteGoneSinceMs = 0L
    private var aloneSeconds = 0
    private var left = false
    private var lastRemoteCount = 0
    private var tone: ToneGenerator? = null
    private var ringbackJob: Job? = null
    private var declineJob: Job? = null

    private fun playTone(type: Int, durationMs: Int) {
        runCatching {
            tone?.release()
            tone = ToneGenerator(AudioManager.STREAM_VOICE_CALL, 70).also { it.startTone(type, durationMs) }
        }
    }

    /**
     * Routes call audio to the loudspeaker or the earpiece. LiveKit's audio handler owns routing, so
     * go through it first (via reflection, its audio-switch types aren't on our compile classpath),
     * then fall back to the platform API.
     */
    fun setSpeaker(on: Boolean) {
        val am = appContext.getSystemService(android.content.Context.AUDIO_SERVICE) as AudioManager
        var routed = false
        if (roomCreated) runCatching {
            val handler = room.javaClass.getMethod("getAudioHandler").invoke(room)
            if (handler != null) {
                val devices = handler.javaClass.getMethod("getAvailableAudioDevices").invoke(handler) as? List<*>
                val wanted = if (on) "Speakerphone" else "Earpiece"
                val target = devices?.firstOrNull { it?.javaClass?.simpleName == wanted }
                if (target != null) {
                    val deviceClass = Class.forName("com.twilio.audioswitch.AudioDevice")
                    handler.javaClass.getMethod("selectDevice", deviceClass).invoke(handler, target)
                    routed = true
                }
            }
        }
        am.mode = AudioManager.MODE_IN_COMMUNICATION
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            runCatching {
                val type = if (on) android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER else android.media.AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                am.availableCommunicationDevices.firstOrNull { it.type == type }?.let { am.setCommunicationDevice(it) }
            }
        } else {
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = on
        }
        if (!routed && android.os.Build.VERSION.SDK_INT < 31) {
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = on
        }
    }

    private fun startRingback() {
        if (ringbackJob?.isActive == true) return
        ringbackJob = scope.launch {
            // Outgoing "calling" beeps until somebody joins (or 45 s pass).
            // In rooms keep ringing for the whole 10 minute wait.
            repeat(if (_state.value.isDm) 11 else 150) {
                if (room.remoteParticipants.isNotEmpty()) return@launch
                playTone(ToneGenerator.TONE_SUP_RINGTONE, 1000)
                delay(4000)
            }
        }
    }

    private fun stopRingback() {
        ringbackJob?.cancel()
        ringbackJob = null
        runCatching { tone?.stopTone() }
    }

    fun start() {
        if (_state.value.status != SetkaCallStatus.Idle) return
        _state.value = _state.value.copy(status = SetkaCallStatus.Connecting)
        scope.launch {
            runCatching { connect() }
                .onFailure { error ->
                    Timber.tag(TAG).e(error, "Failed to start call")
                    timerJob?.cancel()
                    eventsJob?.cancel()
                    declineJob?.cancel()
                    keyExchange?.stop()
                    stopRingback()
                    releaseRoom()
                    runCatching { publishMembership(join = false) }
                    _state.value = _state.value.copy(status = SetkaCallStatus.Failed, error = error.message ?: error.javaClass.simpleName)
                }
        }
    }

    private suspend fun loadRoomInfo() {
        runCatching {
            val baseRoom = client.getRoom(roomId) ?: return
            val dm = baseRoom.isDm()
            val peer = if (dm) baseRoom.getDirectRoomMember() else null
            val info = baseRoom.info()
            _state.value = _state.value.copy(
                isDm = dm,
                title = (peer?.displayName?.takeIf { it.isNotBlank() }
                    ?: info.name?.takeIf { it.isNotBlank() }
                    ?: peer?.userId?.value
                    ?: roomId.value),
                avatarId = peer?.userId?.value ?: roomId.value,
                avatarUrl = peer?.avatarUrl ?: info.avatarUrl,
            )
        }
    }

    private suspend fun connect() {
        loadRoomInfo()
        useE2ee = client.getJoinedRoom(roomId)?.let { r ->
            r.info().isEncrypted ?: r.getUpdatedIsEncrypted().getOrNull()
        } == true
        room // create the room now (with or without E2EE)
        if (e2eeActive) startKeyExchange()
        _state.value = _state.value.copy(encrypted = e2eeActive)
        val (url, jwt) = fetchLiveKitCredentials()
        eventsJob = scope.launch {
            room.events.events.collect { event ->
                if (event is RoomEvent.Disconnected) {
                    leave()
                } else if (event is RoomEvent.Reconnecting) {
                    _state.value = _state.value.copy(reconnecting = true, quality = 0)
                } else if (event is RoomEvent.Reconnected) {
                    _state.value = _state.value.copy(reconnecting = false, quality = 3)
                } else if (event is RoomEvent.ConnectionQualityChanged) {
                    if (event.participant == room.localParticipant) {
                        val q = when (event.quality.name) {
                            "EXCELLENT" -> 3
                            "GOOD" -> 2
                            "POOR" -> 1
                            else -> 0
                        }
                        _state.value = _state.value.copy(quality = q)
                    }
                } else if (event is RoomEvent.TrackE2EEStateEvent) {
                    Timber.tag(TAG).d("E2EE state: ${event.state} track=${event.publication.sid}")
                    refreshParticipants()
                } else {
                    refreshParticipants()
                }
            }
        }
        room.connect(url, jwt)
        Timber.tag(TAG).d("connected, local identity=${room.localParticipant.identity?.value}, own=${client.sessionId.value}:${client.deviceId.value}")
        room.localParticipant.identity?.value?.let { keyExchange?.setOwnIdentity(it) }
        room.localParticipant.setMicrophoneEnabled(true)
        if (withVideo) room.localParticipant.setCameraEnabled(true)
        _state.value = _state.value.copy(status = SetkaCallStatus.Connected)
        refreshParticipants()
        startTimer()
        publishMembership(join = true)
        if (room.remoteParticipants.isEmpty()) startRingback()
    }

    private fun startTimer() {
        timerJob = scope.launch {
            while (true) {
                delay(1000)
                _state.value = _state.value.copy(durationSeconds = _state.value.durationSeconds + 1)
                refreshParticipants()
                // Nobody joined (or everybody left) for 10 minutes: hang up.
                if (room.remoteParticipants.isEmpty()) aloneSeconds++ else aloneSeconds = 0
                if (aloneSeconds >= 600) {
                    leave()
                    return@launch
                }
                if (_state.value.durationSeconds % 1800 == 0) {
                    runCatching { publishMembership(join = true, ring = false) }
                }
            }
        }
    }

    private val profiles = java.util.concurrent.ConcurrentHashMap<String, io.element.android.libraries.matrix.api.room.RoomMember>()
    private val profileRequested = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val volumes = java.util.concurrent.ConcurrentHashMap<String, Float>()

    private fun ensureProfile(userId: String) {
        if (userId.isBlank() || profiles.containsKey(userId) || !profileRequested.add(userId)) return
        scope.launch {
            runCatching {
                client.getRoom(roomId)
                    ?.getUpdatedMember(io.element.android.libraries.matrix.api.core.UserId(userId))
                    ?.getOrNull()
            }.getOrNull()?.let {
                profiles[userId] = it
                refreshParticipants()
            }
        }
    }

    /** Playback volume of one remote participant (0 = muted for me, 1 = normal, up to 2 = louder). */
    fun setVolume(identity: String, value: Float) {
        volumes[identity] = value.coerceIn(0f, 2f)
        refreshParticipants()
    }

    private fun applyVolumes() {
        room.remoteParticipants.values.forEach { p ->
            val v = volumes[p.identity?.value] ?: return@forEach
            runCatching {
                (p.getTrackPublication(Track.Source.MICROPHONE)?.track as? io.livekit.android.room.track.RemoteAudioTrack)
                    ?.setVolume(v.toDouble())
            }
        }
    }

    private fun refreshParticipants() {
        applyVolumes()
        val list = buildList {
            val local = room.localParticipant
            val myUserId = client.sessionId.value
            ensureProfile(myUserId)
            add(
                SetkaCallParticipant(
                    id = local.identity?.value ?: "local",
                    name = profiles[myUserId]?.displayName?.takeIf { it.isNotBlank() }
                        ?: local.name?.takeIf { it.isNotBlank() } ?: myUserId,
                    isLocal = true,
                    isSpeaking = local.isSpeaking,
                    micOn = local.isMicrophoneEnabled,
                    videoTrack = local.getTrackPublication(Track.Source.CAMERA)
                        ?.takeIf { !it.muted && local.isCameraEnabled }?.track as? VideoTrack,
                    userId = myUserId,
                    avatarUrl = profiles[myUserId]?.avatarUrl,
                )
            )
            room.remoteParticipants.values.forEach { p ->
                val identity = p.identity?.value ?: p.sid.value
                val userId = identity.substringBeforeLast(':')
                ensureProfile(userId)
                add(
                    SetkaCallParticipant(
                        id = identity,
                        name = profiles[userId]?.displayName?.takeIf { it.isNotBlank() }
                            ?: p.name?.takeIf { it.isNotBlank() && !it.startsWith("@") }
                            ?: userId.removePrefix("@").substringBefore(':'),
                        isLocal = false,
                        isSpeaking = p.isSpeaking,
                        micOn = p.isMicrophoneEnabled,
                        videoTrack = p.getTrackPublication(Track.Source.CAMERA)
                            ?.takeIf { !it.muted && it.subscribed }?.track as? VideoTrack,
                        userId = userId,
                        avatarUrl = profiles[userId]?.avatarUrl,
                        screenTrack = p.getTrackPublication(Track.Source.SCREEN_SHARE)
                            ?.takeIf { !it.muted && it.subscribed }?.track as? VideoTrack,
                        volume = volumes[identity] ?: 1f,
                    )
                )
            }
        }
        _state.value = _state.value.copy(
            participants = list,
            micOn = room.localParticipant.isMicrophoneEnabled,
            cameraOn = room.localParticipant.isCameraEnabled,
        )
        val remoteCount = room.remoteParticipants.size
        if (remoteCount != lastRemoteCount) {
            Timber.tag(TAG).d("remote identities: ${room.remoteParticipants.values.map { it.identity?.value }}")
            reapplyKeysForRemotes()
        }
        if (remoteCount > lastRemoteCount) {
            stopRingback()
            playTone(ToneGenerator.TONE_PROP_BEEP2, 300)
        } else if (remoteCount < lastRemoteCount) {
            playTone(ToneGenerator.TONE_PROP_NACK, 250)
        }
        lastRemoteCount = remoteCount
        // 1:1 call: when the peer hangs up (they were here, now gone) the call ends for us too.
        if (room.remoteParticipants.isNotEmpty()) {
            hadRemote = true
            remoteGoneSinceMs = 0L
        } else if (hadRemote && _state.value.isDm && _state.value.status == SetkaCallStatus.Connected) {
            val now = System.currentTimeMillis()
            if (remoteGoneSinceMs == 0L) remoteGoneSinceMs = now
            else if (now - remoteGoneSinceMs > 2500) leave()
        }
    }

    fun toggleMic() {
        scope.launch {
            room.localParticipant.setMicrophoneEnabled(!room.localParticipant.isMicrophoneEnabled)
            refreshParticipants()
        }
    }

    fun toggleCamera() {
        scope.launch {
            room.localParticipant.setCameraEnabled(!room.localParticipant.isCameraEnabled)
            refreshParticipants()
        }
    }

    fun flipCamera() {
        scope.launch {
            val track = room.localParticipant.getTrackPublication(io.livekit.android.room.track.Track.Source.CAMERA)?.track
                as? io.livekit.android.room.track.LocalVideoTrack
            runCatching { track?.switchCamera() }
        }
    }

    private var roomReleased = false

    private fun releaseRoom() {
        if (roomReleased) return
        roomReleased = true
        runCatching { room.disconnect() }
        runCatching { room.release() }
    }

    fun leave() {
        if (left) return
        left = true
        timerJob?.cancel()
        eventsJob?.cancel()
        declineJob?.cancel()
        keyExchange?.stop()
        stopRingback()
        scope.launch {
            withContext(kotlinx.coroutines.NonCancellable) {
                // Remove our MatrixRTC membership reliably, otherwise other clients keep showing "Join".
                var published = false
                repeat(3) { attempt ->
                    if (!published) {
                        published = runCatching { publishMembership(join = false) }.isSuccess
                        if (!published) delay(700L * (attempt + 1))
                    }
                }
                releaseRoom()
                playTone(ToneGenerator.TONE_PROP_PROMPT, 350)
                delay(450)
                runCatching { tone?.release() }
                tone = null
                _state.value = _state.value.copy(status = SetkaCallStatus.Ended)
            }
        }
    }

    // region Matrix / LiveKit plumbing

    private suspend fun fetchLiveKitCredentials(): Pair<String, String> {
        val userId = client.sessionId.value
        val openIdBytes = client.executeAuthenticatedRequest(
            method = "POST",
            path = "/_matrix/client/v3/user/${Uri.encode(userId)}/openid/request_token",
            body = "{}".encodeToByteArray(),
        ).getOrThrow()
        val openId = JSONObject(openIdBytes.decodeToString())
        val body = JSONObject()
            .put("room", roomId.value)
            .put("openid_token", openId)
            .put("device_id", client.deviceId.value)
            .toString()
        return withContext(Dispatchers.IO) {
            val connection = (URL("$LIVEKIT_JWT_SERVICE/sfu/get").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Content-Type", "application/json")
            }
            try {
                connection.outputStream.use { it.write(body.encodeToByteArray()) }
                val code = connection.responseCode
                val text = (if (code in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                check(code in 200..299) { "JWT service $code: ${text.take(200)}" }
                val json = JSONObject(text)
                json.getString("url") to json.getString("jwt")
            } finally {
                connection.disconnect()
            }
        }
    }

    private suspend fun publishMembership(join: Boolean, ring: Boolean = true) {
        val userId = client.sessionId.value
        val deviceId = client.deviceId.value
        val stateKey = memberStateKey ?: "_${userId}_${deviceId}_m.call".also { memberStateKey = it }
        val content = if (join) {
            JSONObject()
                .put("application", "m.call")
                .put("call_id", "")
                .put("scope", "m.room")
                .put("device_id", deviceId)
                .put("expires", 3_600_000)
                .put("focus_active", JSONObject().put("type", "livekit").put("focus_selection", "oldest_membership"))
                .put(
                    "foci_preferred",
                    org.json.JSONArray().put(
                        JSONObject()
                            .put("type", "livekit")
                            .put("livekit_alias", roomId.value)
                            .put("livekit_service_url", LIVEKIT_JWT_SERVICE)
                    )
                )
                .put("m.call.intent", if (withVideo) "video" else "audio")
        } else {
            JSONObject()
        }
        val response = client.executeAuthenticatedRequest(
            method = "PUT",
            path = "/_matrix/client/v3/rooms/${Uri.encode(roomId.value)}/state/${Uri.encode(MEMBER_EVENT_TYPE)}/${Uri.encode(stateKey)}",
            body = content.toString().encodeToByteArray(),
        ).getOrThrow()
        if (join && ring && room.remoteParticipants.isEmpty()) {
            val memberEventId = runCatching { JSONObject(response.decodeToString()).getString("event_id") }.getOrNull()
            val notificationId = sendRingNotification(memberEventId)
            if (notificationId != null) watchForDecline(notificationId)
        }
    }

    private suspend fun sendRingNotification(memberEventId: String?): String? {
        val content = JSONObject()
            .put("notification_type", "ring")
            .put("sender_ts", System.currentTimeMillis())
            .put("lifetime", 30_000)
            .put("m.mentions", JSONObject().put("room", true).put("user_ids", org.json.JSONArray()))
        if (memberEventId != null) {
            content.put(
                "m.relates_to",
                JSONObject().put("rel_type", "m.reference").put("event_id", memberEventId)
            )
        }
        val result = client.executeAuthenticatedRequest(
            method = "PUT",
            path = "/_matrix/client/v3/rooms/${Uri.encode(roomId.value)}/send/${Uri.encode(NOTIFICATION_EVENT_TYPE)}/setka-${System.currentTimeMillis()}",
            body = content.toString().encodeToByteArray(),
        ).onFailure { Timber.tag(TAG).w(it, "Failed to send call notification") }
        return result.getOrNull()?.let { bytes ->
            runCatching { JSONObject(bytes.decodeToString()).getString("event_id") }.getOrNull()
        }
    }

    /** The callee pressed "decline": end the call on our side too instead of ringing into the void. */
    private fun watchForDecline(notificationEventId: String) {
        declineJob?.cancel()
        declineJob = scope.launch {
            runCatching {
                val baseRoom = client.getRoom(roomId) ?: return@launch
                baseRoom.subscribeToCallDecline(io.element.android.libraries.matrix.api.core.EventId(notificationEventId))
                    .collect { decliner ->
                        if (decliner != client.sessionId && room.remoteParticipants.isEmpty()) {
                            playTone(ToneGenerator.TONE_SUP_BUSY, 900)
                            leave()
                        }
                    }
            }.onFailure { Timber.tag(TAG).w(it, "Decline watcher failed") }
        }
    }

    // endregion
}
