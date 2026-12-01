/*
 * Copyright (c) 2026 Setka Matrix
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 */

package io.element.android.features.call.impl.nativecall

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.libraries.designsystem.components.avatar.Avatar
import io.element.android.libraries.designsystem.components.avatar.AvatarData
import io.element.android.libraries.designsystem.components.avatar.AvatarSize
import io.element.android.libraries.designsystem.components.avatar.AvatarType
import io.element.android.libraries.designsystem.theme.components.Icon
import kotlin.math.roundToInt

private val SpeakingGreen = Color(0xFF34C759)

/**
 * Group call layout built for a phone in portrait:
 *  - 1..4 people: tiles fill the screen (1 full, 2 stacked, 3-4 as 2x2);
 *  - more: a scrolling 2-column grid;
 *  - when somebody shares the screen (or a tile is pinned) it becomes the big stage with a strip of people below;
 *  - tap a tile for volume / pin, pinch on a screen share to zoom.
 */
@Composable
internal fun GroupCallContent(
    engine: SetkaCallEngine,
    state: SetkaCallState,
    pinnedId: String?,
    onMinimize: () -> Unit,
    onParticipantClick: (SetkaCallParticipant) -> Unit,
    onFullscreen: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val landscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
        android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val people = state.participants
    val sharer = people.firstOrNull { it.screenTrack != null }
    val pinned = people.firstOrNull { it.id == pinnedId }
    val stage = pinned ?: sharer

    Column(modifier = modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable(onClick = onMinimize),
                contentAlignment = Alignment.Center,
            ) {
                Icon(imageVector = CompoundIcons.ArrowLeft(), contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    text = state.title.ifBlank { "Звонок" },
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                val status = when (state.status) {
                    SetkaCallStatus.Connected -> (if (state.encrypted) "🔒 " else "") + formatDuration(state.durationSeconds) +
                        " · " + people.size.participantsLabel()
                    SetkaCallStatus.Connecting, SetkaCallStatus.Idle -> "Подключение…"
                    SetkaCallStatus.Failed -> "Ошибка"
                    SetkaCallStatus.Ended -> "Завершён"
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SignalBars(state)
                    Text(
                        text = if (state.reconnecting && state.status == SetkaCallStatus.Connected) "Переподключение…" else status,
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 13.sp,
                        maxLines = 1,
                    )
                }
            }
        }

        if (state.status == SetkaCallStatus.Failed) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(text = state.error ?: "Не удалось подключиться", color = Color(0xFFFF8A8A), fontSize = 15.sp)
            }
            return@Column
        }

        if (stage != null) {
            val others = people.filter { it.id != stage.id }
            val stageContent: @Composable (Modifier) -> Unit = { m ->
                if (stage.screenTrack != null) {
                    ScreenShareStage(engine = engine, participant = stage, modifier = m, onFullscreen = onFullscreen)
                } else {
                    CallTile(engine = engine, participant = stage, modifier = m, onClick = { onParticipantClick(stage) })
                }
            }
            if (landscape) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    stageContent(Modifier.weight(1f).fillMaxSize())
                    if (others.isNotEmpty()) {
                        androidx.compose.foundation.lazy.LazyColumn(
                            modifier = Modifier.width(96.dp).fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(others, key = { it.id }) { p ->
                                CallTile(engine, p, compact = true, modifier = Modifier.fillMaxWidth().height(110.dp), onClick = { onParticipantClick(p) })
                            }
                        }
                    }
                }
            } else {
                Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp)) {
                    stageContent(Modifier.fillMaxSize())
                }
                if (others.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(others, key = { it.id }) { p ->
                            CallTile(
                                engine = engine,
                                participant = p,
                                compact = true,
                                modifier = Modifier.width(84.dp).height(108.dp),
                                onClick = { onParticipantClick(p) },
                            )
                        }
                    }
                }
            }
            return@Column
        }

        val tileSpacing = 8.dp
        val sidePadding = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp)
        when {
            people.size <= 1 -> Box(sidePadding) {
                people.firstOrNull()?.let { p -> CallTile(engine, p, Modifier.fillMaxSize(), onClick = { onParticipantClick(p) }) }
            }
            people.size == 2 -> Column(sidePadding, verticalArrangement = Arrangement.spacedBy(tileSpacing)) {
                people.forEach { p -> CallTile(engine, p, Modifier.weight(1f).fillMaxWidth(), onClick = { onParticipantClick(p) }) }
            }
            people.size <= 4 -> Column(sidePadding, verticalArrangement = Arrangement.spacedBy(tileSpacing)) {
                people.chunked(2).forEach { row ->
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(tileSpacing)) {
                        row.forEach { p -> CallTile(engine, p, Modifier.weight(1f).fillMaxSize(), onClick = { onParticipantClick(p) }) }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = sidePadding,
                verticalArrangement = Arrangement.spacedBy(tileSpacing),
                horizontalArrangement = Arrangement.spacedBy(tileSpacing),
            ) {
                items(people, key = { it.id }) { p ->
                    CallTile(engine, p, Modifier.fillMaxWidth().aspectRatio(0.85f), onClick = { onParticipantClick(p) })
                }
            }
        }
    }
}

@Composable
internal fun CallTile(
    engine: SetkaCallEngine,
    participant: SetkaCallParticipant,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onClick: () -> Unit,
) {
    val ring by animateFloatAsState(targetValue = if (participant.isSpeaking) 1f else 0f, label = "speakingRing")
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 14.dp else 20.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .border(
                width = 2.5.dp,
                color = SpeakingGreen.copy(alpha = ring),
                shape = RoundedCornerShape(if (compact) 14.dp else 20.dp),
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val track = participant.videoTrack
        if (track != null) {
            VideoView(engine = engine, track = track)
        } else {
            Avatar(
                avatarData = AvatarData(
                    id = participant.userId.ifBlank { participant.name },
                    name = participant.name,
                    url = participant.avatarUrl,
                    size = if (compact) AvatarSize.UserListItem else AvatarSize.UserHeader,
                ),
                avatarType = AvatarType.User,
            )
        }
        NameLabel(participant = participant, compact = compact)
    }
}

@Composable
private fun BoxScope.NameLabel(participant: SetkaCallParticipant, compact: Boolean) {
    Row(
        modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(if (compact) 5.dp else 10.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black.copy(alpha = 0.45f))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (!participant.micOn) {
            Icon(
                imageVector = CompoundIcons.MicOffSolid(),
                contentDescription = null,
                tint = Color(0xFFFF6B6B),
                modifier = Modifier.size(if (compact) 11.dp else 14.dp),
            )
        }
        Text(
            text = if (participant.isLocal) "Вы" else participant.name,
            color = Color.White,
            fontSize = if (compact) 10.sp else 13.sp,
            maxLines = 1,
        )
        if (!participant.isLocal && participant.volume != 1f) {
            Text(text = "${(participant.volume * 100).roundToInt()}%", color = Color.White.copy(alpha = 0.75f), fontSize = if (compact) 9.sp else 11.sp)
        }
    }
}

@Composable
internal fun ScreenShareStage(
    engine: SetkaCallEngine,
    participant: SetkaCallParticipant,
    modifier: Modifier = Modifier,
    onFullscreen: (() -> Unit)? = null,
    fullscreen: Boolean = false,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 5f)
                    offset = if (scale <= 1.01f) Offset.Zero else offset + pan
                }
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        ) {
            VideoView(engine = engine, track = participant.screenTrack!!, fit = true)
        }
        Text(
            text = "Демонстрация · " + if (participant.isLocal) "Вы" else participant.name,
            color = Color.White,
            fontSize = 12.sp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black.copy(alpha = 0.5f))
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
        if (onFullscreen != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(onClick = onFullscreen),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = if (fullscreen) "⤡" else "⤢", color = Color.White, fontSize = 20.sp)
            }
        }
        if (scale > 1.05f) {
            Text(
                text = "Сбросить",
                color = Color.White,
                fontSize = 12.sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.5f))
                    .clickable {
                        scale = 1f
                        offset = Offset.Zero
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

/** Bottom sheet with the controls for one participant: volume (remote) and pin to the stage. */
@Composable
internal fun BoxScope.ParticipantSheet(
    participant: SetkaCallParticipant?,
    pinned: Boolean,
    onDismiss: () -> Unit,
    onVolume: (String, Float) -> Unit,
    onTogglePin: (String) -> Unit,
) {
    var last by remember { mutableStateOf(participant) }
    if (participant != null) last = participant
    val shown = last
    AnimatedVisibility(
        visible = participant != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.matchParentSizeSafe(),
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).clickable(onClick = onDismiss))
    }
    AnimatedVisibility(
        visible = participant != null,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = Modifier.align(Alignment.BottomCenter),
    ) {
        if (shown == null) return@AnimatedVisibility
        var volume by remember(shown.id) { mutableFloatStateOf(shown.volume) }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(Color(0xFF1E1A24))
                .clickable(enabled = false) {}
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.25f)),
            )
            Row(
                modifier = Modifier.padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Avatar(
                    avatarData = AvatarData(
                        id = shown.userId.ifBlank { shown.name },
                        name = shown.name,
                        url = shown.avatarUrl,
                        size = AvatarSize.UserPreference,
                    ),
                    avatarType = AvatarType.User,
                )
                Column {
                    Text(text = if (shown.isLocal) "Вы" else shown.name, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (shown.micOn) "Микрофон включён" else "Микрофон выключен",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 13.sp,
                    )
                }
            }
            if (!shown.isLocal) {
                Row(modifier = Modifier.padding(top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "Громкость", color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text(text = "${(volume * 100).roundToInt()}%", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SheetRoundButton("−") {
                        volume = (volume - 0.1f).coerceAtLeast(0f)
                        onVolume(shown.id, volume)
                    }
                    Slider(
                        value = volume,
                        onValueChange = {
                            volume = it
                            onVolume(shown.id, it)
                        },
                        valueRange = 0f..2f,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = SpeakingGreen,
                            inactiveTrackColor = Color.White.copy(alpha = 0.2f),
                        ),
                    )
                    SheetRoundButton("+") {
                        volume = (volume + 0.1f).coerceAtMost(2f)
                        onVolume(shown.id, volume)
                    }
                }
                SheetAction(text = if (volume == 0f) "Включить звук" else "Выключить для меня") {
                    volume = if (volume == 0f) 1f else 0f
                    onVolume(shown.id, volume)
                }
            }
            SheetAction(text = if (pinned) "Открепить" else "Показать крупно") { onTogglePin(shown.id) }
        }
    }
}

private fun Modifier.matchParentSizeSafe(): Modifier = this.fillMaxSize()

@Composable
private fun SheetRoundButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = label, color = Color.White, fontSize = 20.sp)
    }
}

@Composable
private fun SheetAction(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

private fun Int.participantsLabel(): String {
    val mod10 = this % 10
    val mod100 = this % 100
    val word = when {
        mod100 in 11..14 -> "участников"
        mod10 == 1 -> "участник"
        mod10 in 2..4 -> "участника"
        else -> "участников"
    }
    return "$this $word"
}
