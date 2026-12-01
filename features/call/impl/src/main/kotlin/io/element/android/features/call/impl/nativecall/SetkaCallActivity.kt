/*
 * Copyright (c) 2026 Setka Matrix
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 */

package io.element.android.features.call.impl.nativecall

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import io.element.android.libraries.architecture.bindings
import kotlinx.coroutines.flow.first
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import io.element.android.features.call.api.CallType
import io.element.android.features.call.impl.di.CallBindings
import io.element.android.features.call.impl.utils.IntentProvider
import io.element.android.libraries.architecture.bindings
import io.element.android.compound.tokens.generated.CompoundIcons
import io.livekit.android.renderer.TextureViewRenderer
import io.livekit.android.room.track.VideoTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Keeps the call alive when the activity is minimised (the "return to call" banner reopens it). */
internal object SetkaCallHolder {
    val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main.immediate +
            kotlinx.coroutines.CoroutineExceptionHandler { _, t -> timber.log.Timber.tag("SetkaCall").e(t, "Unhandled call error") }
    )
    var engine: SetkaCallEngine? = null
    var roomKey: String? = null
    var returnIntent: android.content.Intent? = null

    fun clearIfEnded() {
        val e = engine ?: return
        if (e.state.value.status == SetkaCallStatus.Ended || e.state.value.status == SetkaCallStatus.Failed) {
            engine = null
            roomKey = null
        }
    }
}

class SetkaCallActivity : ComponentActivity() {
    private var callType: CallType.RoomCall? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val type = intent.getParcelableExtraCompat()
        if (type == null) {
            finish()
            return
        }
        callType = type
        // Never let the screen time out during a call.
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        SetkaCallHolder.returnIntent = android.content.Intent(intent)
        setContent {
            io.element.android.compound.theme.ElementTheme(darkTheme = true) {
                SetkaCallRoot(
                    callType = type,
                    onMinimize = { finish() },
                    onClosed = { finish() },
                )
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun android.content.Intent.getParcelableExtraCompat(): CallType.RoomCall? {
        val extra = if (Build.VERSION.SDK_INT >= 33) {
            getParcelableExtra(io.element.android.features.call.impl.DefaultElementCallEntryPoint.EXTRA_CALL_TYPE, CallType::class.java)
        } else {
            getParcelableExtra(io.element.android.features.call.impl.DefaultElementCallEntryPoint.EXTRA_CALL_TYPE)
        }
        return extra as? CallType.RoomCall
    }
}

@Composable
private fun SetkaCallRoot(
    callType: CallType.RoomCall,
    onMinimize: () -> Unit,
    onClosed: () -> Unit,
) {
    val activity = androidx.compose.ui.platform.LocalContext.current as ComponentActivity
    var engine by remember { androidx.compose.runtime.mutableStateOf<SetkaCallEngine?>(null) }
    var permissionDenied by remember { androidx.compose.runtime.mutableStateOf(false) }

    fun startEngine() {
        val key = callType.roomId.value
        val existing = SetkaCallHolder.engine
        val existingStatus = existing?.state?.value?.status
        if (existing != null && SetkaCallHolder.roomKey == key &&
            existingStatus != SetkaCallStatus.Ended && existingStatus != SetkaCallStatus.Failed
        ) {
            engine = existing
            return
        }
        if (existing != null) {
            // A finished / failed call must never be reused.
            SetkaCallHolder.engine = null
            SetkaCallHolder.roomKey = null
        }
        SetkaCallHolder.scope.launch {
            val client = activity.bindings<CallBindings>().matrixClientProvider()
                .getOrRestore(callType.sessionId).getOrNull()
            if (client == null) {
                onClosed()
                return@launch
            }
            val created = SetkaCallEngine(
                appContext = activity.applicationContext,
                client = client,
                roomId = callType.roomId,
                withVideo = !callType.isAudioOnly,
                scope = SetkaCallHolder.scope,
            )
            SetkaCallHolder.engine = created
            SetkaCallHolder.roomKey = key
            engine = created
            created.start()
            runCatching {
                ContextCompat.startForegroundService(
                    activity,
                    android.content.Intent(activity, SetkaCallService::class.java),
                )
            }
        }
    }

    val permissions = remember {
        buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (!callType.isAudioOnly) add(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT >= 31) add(Manifest.permission.BLUETOOTH_CONNECT)
        }.toTypedArray()
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) SetkaCallHolder.engine?.toggleCamera()
    }
    val onToggleCamera: () -> Unit = {
        val engineNow = SetkaCallHolder.engine
        val state = engineNow?.state?.value
        if (state?.cameraOn == true ||
            ContextCompat.checkSelfPermission(activity, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        ) {
            engineNow?.toggleCamera()
        } else {
            cameraLauncher.launch(Manifest.permission.CAMERA)
        }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result[Manifest.permission.RECORD_AUDIO] == true || ContextCompat.checkSelfPermission(
                activity, Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            startEngine()
        } else {
            permissionDenied = true
        }
    }
    LaunchedEffect(Unit) {
        val granted = permissions.all { ContextCompat.checkSelfPermission(activity, it) == PackageManager.PERMISSION_GRANTED }
        if (granted) startEngine() else launcher.launch(permissions)
    }

    val current = engine
    if (permissionDenied) {
        CenterMessage("Нужен доступ к микрофону для звонка", onClosed)
    } else if (current == null) {
        CenterMessage("Подключение…", null)
    } else {
        SetkaCallScreen(
            engine = current,
            onToggleCamera = onToggleCamera,
            onMinimize = onMinimize,
            onHangUp = {
                runCatching { activity.stopService(android.content.Intent(activity, SetkaCallService::class.java)) }
                current.leave()
                SetkaCallHolder.engine = null
                SetkaCallHolder.roomKey = null
                onClosed()
            },
        )
    }
}

@Composable
private fun CenterMessage(text: String, onClick: (() -> Unit)?) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF2B1B5E), Color(0xFF15102E), Color(0xFF0B0A18))))
            .let { if (onClick != null) it.clickable(onClick = onClick) else it },
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, color = Color.White, fontSize = 18.sp)
    }
}

@Composable
private fun SetkaCallScreen(
    engine: SetkaCallEngine,
    onToggleCamera: () -> Unit,
    onMinimize: () -> Unit,
    onHangUp: () -> Unit,
) {
    val state by engine.state.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val audioManager = remember { context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager }
    val prefs = remember {
        runCatching { context.bindings<io.element.android.features.call.impl.di.CallBindings>().appPreferencesStore() }.getOrNull()
    }
    val prefAccent by (prefs?.getCustomizationAccentColorHexFlow() ?: kotlinx.coroutines.flow.flowOf(null)).collectAsState(initial = null)
    val proximityEnabled by (prefs?.getCallEnableProximitySensorFlow() ?: kotlinx.coroutines.flow.flowOf(true)).collectAsState(initial = true)
    var speakerOn by remember { androidx.compose.runtime.mutableStateOf(state.cameraOn) }
    var pinnedId by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var selectedId by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var fullscreen by remember { androidx.compose.runtime.mutableStateOf(false) }
    LaunchedEffect(Unit) {
        audioManager.mode = android.media.AudioManager.MODE_IN_COMMUNICATION
        val earpieceDefault = runCatching { prefs?.getCallPreferEarpieceByDefaultFlow()?.first() }.getOrNull() ?: true
        speakerOn = state.cameraOn || !earpieceDefault
        engine.setSpeaker(speakerOn)
    }
    // The audio handler starts only once connected; re-apply the chosen route then.
    LaunchedEffect(state.status) {
        if (state.status == SetkaCallStatus.Connected) {
            kotlinx.coroutines.delay(400)
            engine.setSpeaker(speakerOn)
        }
    }
    // Proximity sensor: when the call is on the earpiece (no speaker, no video) the screen turns off near the ear.
    val powerManager = remember { context.getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager }
    val proximityLock = remember {
        if (powerManager.isWakeLockLevelSupported(android.os.PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
            powerManager.newWakeLock(android.os.PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "setka:call-proximity")
        } else {
            null
        }
    }
    val anyVideo = state.cameraOn || state.participants.any { it.videoTrack != null || it.screenTrack != null }
    val wantProximity = proximityEnabled && !speakerOn && !anyVideo
    androidx.compose.runtime.DisposableEffect(wantProximity) {
        if (wantProximity) {
            @Suppress("WakelockTimeout")
            if (proximityLock?.isHeld == false) proximityLock.acquire()
        } else {
            if (proximityLock?.isHeld == true) proximityLock.release()
        }
        onDispose {
            if (proximityLock?.isHeld == true) proximityLock.release()
        }
    }
    val activity = context as? ComponentActivity
    // Belt and braces: keep the display on while the call screen is visible (also covers the "return to call" reopen).
    DisposableEffect(Unit) {
        activity?.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { }
    }
    // The call background follows the user's accent colour (red by default).
    val accentHex = prefAccent ?: io.element.android.libraries.designsystem.theme.LocalSetkaCustomization.current.accentColorHex
    val callAccent = remember(accentHex) {
        runCatching { Color(android.graphics.Color.parseColor(accentHex)) }.getOrDefault(Color(0xFFE53935))
    }
    val callGradient = listOf(callAccent.copy(alpha = 0.55f).compositeOver(Color(0xFF15101A)), Color(0xFF15101A), Color(0xFF0B0A12))
    BackHandler(onBack = onMinimize)
    LaunchedEffect(state.status) {
        if (state.status == SetkaCallStatus.Ended) {
            SetkaCallHolder.clearIfEnded()
            onHangUp()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(callGradient)),
    ) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            if (state.isDm && state.status != SetkaCallStatus.Failed) {
                DmCallContent(engine = engine, state = state, onMinimize = onMinimize, modifier = Modifier.weight(1f))
            } else {
                GroupCallContent(
                    engine = engine,
                    state = state,
                    pinnedId = pinnedId,
                    onMinimize = onMinimize,
                    onParticipantClick = { selectedId = it.id },
                    onFullscreen = { fullscreen = true },
                    modifier = Modifier.weight(1f),
                )
            }

            // Bottom bubble of buttons
            Row(
                modifier = Modifier
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .clip(RoundedCornerShape(36.dp))
                    .background(Color.White.copy(alpha = 0.12f))
                    .padding(horizontal = 18.dp, vertical = 12.dp)
                    .align(Alignment.CenterHorizontally),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundButton(
                    icon = if (state.micOn) CompoundIcons.MicOnSolid() else CompoundIcons.MicOffSolid(),
                    active = state.micOn,
                    onClick = engine::toggleMic,
                )
                RoundButton(
                    icon = if (state.cameraOn) CompoundIcons.VideoCallSolid() else CompoundIcons.VideoCallOffSolid(),
                    active = state.cameraOn,
                    onClick = onToggleCamera,
                )
                if (state.cameraOn) {
                    RoundButton(icon = CompoundIcons.SwitchCameraSolid(), active = true, onClick = engine::flipCamera)
                }
                RoundButton(
                    icon = CompoundIcons.Audio(),
                    active = speakerOn,
                    onClick = {
                        speakerOn = !speakerOn
                        engine.setSpeaker(speakerOn)
                    },
                )
                RoundButton(icon = CompoundIcons.EndCall(), active = false, danger = true, onClick = onHangUp)
            }
            Text(
                text = if (speakerOn) "Громкая связь" else "Разговорный динамик",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 12.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp),
            )
        }
        val sharer = state.participants.firstOrNull { it.screenTrack != null }
        androidx.compose.runtime.LaunchedEffect(sharer == null) { if (sharer == null) fullscreen = false }
        androidx.compose.runtime.DisposableEffect(fullscreen) {
            val window = activity?.window
            val controller = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, it.decorView) }
            if (fullscreen) {
                controller?.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller?.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            }
            onDispose { controller?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars()) }
        }
        if (fullscreen && sharer != null) {
            BackHandler { fullscreen = false }
            Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                ScreenShareStage(
                    engine = engine,
                    participant = sharer,
                    modifier = Modifier.fillMaxSize(),
                    onFullscreen = { fullscreen = false },
                    fullscreen = true,
                )
            }
        }
        ParticipantSheet(
            participant = state.participants.firstOrNull { it.id == selectedId },
            pinned = selectedId != null && selectedId == pinnedId,
            onDismiss = { selectedId = null },
            onVolume = { id, v -> engine.setVolume(id, v) },
            onTogglePin = { id ->
                pinnedId = if (pinnedId == id) null else id
                selectedId = null
            },
        )
    }
}

@Composable
private fun DmCallContent(
    engine: SetkaCallEngine,
    state: SetkaCallState,
    onMinimize: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val remote = state.participants.firstOrNull { !it.isLocal }
    val local = state.participants.firstOrNull { it.isLocal }
    val remoteScreen = remote?.screenTrack
    val remoteVideo = remoteScreen ?: remote?.videoTrack
    val statusText = when {
        state.status == SetkaCallStatus.Ended -> "Звонок завершён"
        state.status != SetkaCallStatus.Connected -> "Установка соединения…"
        state.reconnecting -> "Переподключение…"
        remote == null -> "Вызов…"
        else -> (if (state.encrypted) "🔒 " else "") + formatDuration(state.durationSeconds)
    }
    Box(modifier = modifier.fillMaxWidth()) {
        val localVideo = local?.videoTrack
        if (remoteVideo != null || localVideo != null) {
            // Full screen: peer video, or (until the peer has video) our own picture, so we always see what we send.
            VideoView(engine = engine, track = (remoteVideo ?: localVideo)!!, fit = remoteScreen != null)
            if (remoteVideo != null && localVideo != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 64.dp, end = 16.dp)
                        .size(width = 104.dp, height = 148.dp)
                        .clip(RoundedCornerShape(16.dp)),
                ) {
                    VideoView(engine = engine, track = localVideo)
                }
            }
            Column(
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = state.title,
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.4f)).padding(horizontal = 12.dp, vertical = 4.dp),
                )
                SignalBars(state, Modifier.padding(top = 4.dp))
                Text(text = statusText, color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
            }
        } else {
            val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "pulse")
            val pulse by transition.animateFloat(
                initialValue = 1f,
                targetValue = 1.22f,
                animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                    animation = androidx.compose.animation.core.tween(1300, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                    repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
                ),
                label = "pulseScale",
            )
            val ringing = remote == null && state.status != SetkaCallStatus.Ended
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (ringing) {
                        Box(
                            modifier = Modifier
                                .size(140.dp)
                                .graphicsLayer { scaleX = pulse; scaleY = pulse; alpha = 0.18f }
                                .clip(CircleShape)
                                .background(Color.White),
                        )
                    }
                    io.element.android.libraries.designsystem.components.avatar.Avatar(
                        avatarData = io.element.android.libraries.designsystem.components.avatar.AvatarData(
                            id = state.avatarId.ifBlank { state.title },
                            name = state.title,
                            url = state.avatarUrl,
                            size = io.element.android.libraries.designsystem.components.avatar.AvatarSize.IncomingCall,
                        ),
                        avatarType = io.element.android.libraries.designsystem.components.avatar.AvatarType.User,
                    )
                }
                Text(
                    text = state.title,
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 24.dp),
                )
                SignalBars(state, Modifier.padding(top = 8.dp))
                Text(
                    text = statusText,
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 16.sp,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .padding(12.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f))
                .clickable(onClick = onMinimize),
            contentAlignment = Alignment.Center,
        ) {
            io.element.android.libraries.designsystem.theme.components.Icon(
                imageVector = io.element.android.compound.tokens.generated.CompoundIcons.ArrowLeft(),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun RoundButton(icon: androidx.compose.ui.graphics.vector.ImageVector, active: Boolean, onClick: () -> Unit, danger: Boolean = false) {
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(
                when {
                    danger -> Color(0xFFE5484D)
                    active -> Color.White.copy(alpha = 0.22f)
                    else -> Color.White.copy(alpha = 0.08f)
                }
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        io.element.android.libraries.designsystem.theme.components.Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(26.dp),
        )
    }
}

@Composable
private fun ParticipantTile(engine: SetkaCallEngine, participant: SetkaCallParticipant, big: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .let { if (big) it.height(420.dp) else it.aspectRatio(0.75f) }
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = if (participant.isSpeaking) 0.2f else 0.1f)),
        contentAlignment = Alignment.Center,
    ) {
        val track = participant.videoTrack
        if (track != null) {
            VideoView(engine = engine, track = track)
        } else {
            Box(
                modifier = Modifier.size(84.dp).clip(CircleShape).background(Color(0xFF6B4FD8)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = participant.name.removePrefix("@").take(1).uppercase().ifBlank { "?" },
                    color = Color.White,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Text(
            text = if (participant.isLocal) "Вы" else participant.name.removePrefix("@").substringBefore(':'),
            color = Color.White,
            fontSize = 13.sp,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black.copy(alpha = 0.4f))
                .padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
internal fun VideoView(engine: SetkaCallEngine, track: VideoTrack, fit: Boolean = false) {
    val renderer = remember { arrayOfNulls<TextureViewRenderer>(1) }
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            TextureViewRenderer(ctx).also {
                engine.room.initVideoRenderer(it)
                if (fit) it.setScalingType(livekit.org.webrtc.RendererCommon.ScalingType.SCALE_ASPECT_FIT)
                renderer[0] = it
            }
        },
        update = { view -> track.addRenderer(view) },
    )
    DisposableEffect(track) {
        onDispose { renderer[0]?.let { track.removeRenderer(it) } }
    }
}

@Composable
internal fun SignalBars(state: SetkaCallState, modifier: Modifier = Modifier) {
    if (state.status != SetkaCallStatus.Connected) return
    val bars = if (state.reconnecting) 0 else state.quality.coerceIn(0, 3)
    val color = when {
        state.reconnecting || bars == 0 -> Color(0xFFFF5A5A)
        bars == 1 -> Color(0xFFFFB74D)
        else -> Color(0xFF66D17A)
    }
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
        for (i in 1..3) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height((4 + i * 3).dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(if (i <= bars) color else Color.White.copy(alpha = 0.25f)),
            )
        }
    }
}

internal fun formatDuration(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
