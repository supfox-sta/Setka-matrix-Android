/*
 * Copyright (c) 2026 Setka Matrix
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial
 */

package io.element.android.features.call.impl.nativecall

import android.net.Uri
import android.util.Base64
import io.element.android.features.call.impl.utils.CallWidgetProvider
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.widget.MatrixWidgetDriver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import java.security.SecureRandom
import java.util.UUID

private const val TAG = "SetkaKeys"
private const val KEYS_EVENT_TYPE = "io.element.call.encryption_keys"
private const val MEMBER_EVENT_TYPE = "org.matrix.msc3401.call.member"
private const val GRACE_PERIOD_MS = 10_000L
private const val ROTATION_APPLY_DELAY_MS = 1_000L

/**
 * MatrixRTC per-participant media key exchange, the same one Element Call speaks (so web/iOS/EC clients and this
 * native call decrypt each other). Keys travel as encrypted to-device events (`io.element.call.encryption_keys`);
 * the Rust SDK widget driver does the olm encryption for us, we only talk its widget-API JSON.
 */
class SetkaKeyExchange(
    private val widgetProvider: CallWidgetProvider,
    private val client: MatrixClient,
    private val roomId: RoomId,
    private val scope: CoroutineScope,
    /** Identity of our own LiveKit participant: "@user:server:DEVICE". */
    private var ownIdentity: String,
    /** Apply a media key: (participant identity, key index, key bytes). */
    private val applyKey: (String, Int, ByteArray) -> Unit,
) {
    private var driver: MatrixWidgetDriver? = null
    private var widgetId: String = ""
    private var readJob: Job? = null
    private var pollJob: Job? = null

    private val random = SecureRandom()
    private var keyIndex = 0
    private var key: ByteArray = ByteArray(16).also { random.nextBytes(it) }
    private var keyCreatedAt = System.currentTimeMillis()

    private data class Target(val userId: String, val deviceId: String) {
        override fun toString() = "$userId|$deviceId"
    }

    private val sharedWith = mutableSetOf<Target>()

    /** The SFU may report our identity differently from what we guessed; re-apply our key under the real one. */
    fun setOwnIdentity(identity: String) {
        if (identity == ownIdentity) return
        ownIdentity = identity
        applyKey(ownIdentity, keyIndex, key)
    }

    /** The first key is applied locally right away, before we publish any media. */
    fun applyInitialKey() {
        applyKey(ownIdentity, keyIndex, key)
    }

    suspend fun start() {
        val result = widgetProvider.getWidget(
            sessionId = client.sessionId,
            roomId = roomId,
            isAudioOnly = true,
            clientId = "setka-native-call",
            languageTag = null,
            theme = null,
        ).getOrThrow()
        val d = result.driver
        driver = d
        widgetId = d.id
        readJob = scope.launch {
            d.incomingMessages.collect { message ->
                runCatching { handleIncoming(message) }.onFailure { Timber.tag(TAG).w(it, "widget message failed") }
            }
        }
        d.run()
        // Tell the driver our "widget" is ready, it then starts the capabilities negotiation.
        d.send(request("fromWidget", "supported_api_versions", JSONObject()))
        d.send(request("fromWidget", "content_loaded", JSONObject()))
        pollJob = scope.launch {
            while (true) {
                runCatching { distribute() }.onFailure { Timber.tag(TAG).w(it, "key distribution failed") }
                delay(2000)
            }
        }
    }

    fun stop() {
        pollJob?.cancel()
        readJob?.cancel()
        runCatching { driver?.close() }
        driver = null
    }

    private fun request(api: String, action: String, data: JSONObject): String = JSONObject()
        .put("api", api)
        .put("widgetId", widgetId)
        .put("requestId", UUID.randomUUID().toString())
        .put("action", action)
        .put("data", data)
        .toString()

    private suspend fun handleIncoming(message: String) {
        val json = JSONObject(message)
        if (json.optString("api") != "toWidget") return
        val action = json.optString("action")
        when (action) {
            "capabilities" -> reply(
                json,
                JSONObject().put(
                    "capabilities",
                    JSONArray()
                        .put("org.matrix.msc3819.send.to_device:$KEYS_EVENT_TYPE")
                        .put("org.matrix.msc3819.receive.to_device:$KEYS_EVENT_TYPE")
                ),
            )
            "send_to_device" -> {
                val data = json.optJSONObject("data")
                if (data != null) onToDevice(data)
                reply(json, JSONObject())
            }
            "notify_capabilities", "update_state", "send_event", "update_turn_servers" -> reply(json, JSONObject())
            else -> Unit
        }
    }

    private suspend fun reply(request: JSONObject, response: JSONObject) {
        request.put("response", response)
        driver?.send(request.toString())
    }

    private fun onToDevice(data: JSONObject) {
        if (data.optString("type") != KEYS_EVENT_TYPE) return
        val sender = data.optString("sender")
        val content = data.optJSONObject("content") ?: return
        if (content.optString("room_id") != roomId.value) return
        val keys = content.optJSONObject("keys") ?: return
        val index = keys.optInt("index", -1)
        val base64 = keys.optString("key")
        val device = content.optJSONObject("member")?.optString("claimed_device_id").orEmpty()
        if (sender.isEmpty() || device.isEmpty() || index < 0 || base64.isEmpty()) return
        val bytes = runCatching { Base64.decode(base64, Base64.DEFAULT) }.getOrNull() ?: return
        Timber.tag(TAG).d("got key index=$index from $sender:$device")
        applyKey("$sender:$device", index, bytes)
    }

    private suspend fun fetchMembers(): Set<Target> {
        val bytes = client.executeAuthenticatedRequest(
            method = "GET",
            path = "/_matrix/client/v3/rooms/${Uri.encode(roomId.value)}/state",
        ).getOrThrow()
        val events = JSONArray(bytes.decodeToString())
        val own = ownIdentity
        val result = mutableSetOf<Target>()
        for (i in 0 until events.length()) {
            val event = events.getJSONObject(i)
            if (event.optString("type") != MEMBER_EVENT_TYPE) continue
            val content = event.optJSONObject("content") ?: continue
            if (content.length() == 0) continue
            val sender = event.optString("sender")
            var device = content.optString("device_id")
            if (device.isEmpty()) {
                // "_@user:server_DEVICE_m.call"
                val stateKey = event.optString("state_key").removePrefix("_").removeSuffix("_m.call")
                device = stateKey.substringAfterLast('_', "")
            }
            if (sender.isEmpty() || device.isEmpty()) continue
            if ("$sender:$device" == own) continue
            result.add(Target(sender, device))
        }
        return result
    }

    /** Same policy as Element Call: someone left -> rotate for everybody; someone joined -> send the current key. */
    private suspend fun distribute() {
        val members = fetchMembers()
        val left = sharedWith.any { it !in members }
        val joined = members.filter { it !in sharedWith }
        when {
            left -> {
                sharedWith.retainAll(members)
                rotateAndSend(members)
            }
            joined.isNotEmpty() -> {
                if (System.currentTimeMillis() - keyCreatedAt < GRACE_PERIOD_MS || sharedWith.isEmpty()) {
                    sendKey(joined, keyIndex, key)
                    sharedWith.addAll(joined)
                } else {
                    rotateAndSend(members)
                }
            }
        }
    }

    private suspend fun rotateAndSend(targets: Collection<Target>) {
        val newIndex = (keyIndex + 1) % 256
        val newKey = ByteArray(16).also { random.nextBytes(it) }
        sendKey(targets, newIndex, newKey)
        sharedWith.clear()
        sharedWith.addAll(targets)
        // Others receive the key first, we start encrypting with it a little later.
        delay(ROTATION_APPLY_DELAY_MS)
        keyIndex = newIndex
        key = newKey
        keyCreatedAt = System.currentTimeMillis()
        applyKey(ownIdentity, keyIndex, key)
    }

    private suspend fun sendKey(targets: Collection<Target>, index: Int, keyBytes: ByteArray) {
        if (targets.isEmpty()) return
        val userId = client.sessionId.value
        val deviceId = client.deviceId.value
        val content = JSONObject()
            .put("keys", JSONObject().put("index", index).put("key", Base64.encodeToString(keyBytes, Base64.NO_WRAP)))
            .put("room_id", roomId.value)
            .put("member", JSONObject().put("claimed_device_id", deviceId).put("id", "$userId:$deviceId"))
            .put("session", JSONObject().put("call_id", "").put("application", "m.call").put("scope", "m.room"))
            .put("sent_ts", System.currentTimeMillis())
        val messages = JSONObject()
        targets.groupBy { it.userId }.forEach { (user, devices) ->
            val perDevice = JSONObject()
            devices.forEach { perDevice.put(it.deviceId, content) }
            messages.put(user, perDevice)
        }
        val data = JSONObject().put("type", KEYS_EVENT_TYPE).put("encrypted", true).put("messages", messages)
        driver?.send(request("fromWidget", "send_to_device", data))
        Timber.tag(TAG).d("sent key index=$index to ${targets.size} devices")
    }
}
