/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.topbars

import androidx.compose.foundation.clickable
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.messages.impl.SharedHistoryIcon
import io.element.android.features.messages.impl.timeline.components.AudioCallMenuItem
import io.element.android.features.messages.impl.timeline.components.CallMenuItem
import io.element.android.features.roomcall.api.RoomCallState
import io.element.android.features.roomcall.api.aStandByCallState
import io.element.android.features.roomcall.api.anOngoingCallState
import io.element.android.libraries.designsystem.components.avatar.Avatar
import io.element.android.libraries.designsystem.components.avatar.AvatarData
import io.element.android.libraries.designsystem.components.avatar.AvatarSize
import io.element.android.libraries.designsystem.components.avatar.AvatarType
import io.element.android.libraries.designsystem.components.avatar.anAvatarData
import io.element.android.libraries.designsystem.components.button.BackButton
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.HorizontalDivider
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.theme.components.TopAppBar
import io.element.android.libraries.matrix.api.encryption.identity.IdentityState
import io.element.android.libraries.matrix.ui.components.aMatrixUserList
import io.element.android.libraries.matrix.ui.model.getAvatarData
import io.element.android.libraries.matrix.ui.setka.SetkaStatusEmojiInline
import io.element.android.libraries.ui.strings.CommonStrings
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MessagesViewTopBar(
    roomName: String?,
    roomAvatar: AvatarData,
    isTombstoned: Boolean,
    heroes: ImmutableList<AvatarData>,
    roomCallState: RoomCallState,
    dmUserIdentityState: IdentityState?,
    headerSubtitle: String?,
    dmUserStatusEmojiMxc: String? = null,
    sharedHistoryIcon: SharedHistoryIcon,
    onRoomDetailsClick: () -> Unit,
    onJoinCallClick: () -> Unit,
    onJoinAudioCallClick: () -> Unit = {},
    onBackClick: () -> Unit,
    backgroundColorOverride: Color? = null,
    contentColorOverride: Color? = null,
    modifier: Modifier = Modifier,
) {
    val containerColor = backgroundColorOverride ?: ElementTheme.colors.bgCanvasDefault
    val contentColor = contentColorOverride ?: ElementTheme.colors.textPrimary
    val glass = ElementTheme.colors.bgSubtleSecondary.copy(alpha = 0.94f)
    // Telegram-like header: round back button, centered name pill, round avatar (+ call buttons).
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(glass),
            contentAlignment = Alignment.Center,
        ) {
            BackButton(onClick = onBackClick)
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(glass)
                .clickable { onRoomDetailsClick() }
                .padding(start = 6.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Avatar(
                avatarData = roomAvatar,
                avatarType = AvatarType.Room(
                    heroes = heroes,
                    isTombstoned = isTombstoned,
                ),
            )
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.Start,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Text(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .semantics { heading() },
                        text = roomName ?: stringResource(CommonStrings.common_no_room_name),
                        color = contentColor,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontStyle = FontStyle.Italic.takeIf { roomName == null },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    SetkaStatusEmojiInline(mxcUrl = dmUserStatusEmojiMxc)
                    when (dmUserIdentityState) {
                        IdentityState.Verified -> Icon(
                            imageVector = CompoundIcons.Verified(),
                            tint = ElementTheme.colors.iconSuccessPrimary,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp).padding(start = 2.dp),
                        )
                        IdentityState.VerificationViolation -> Icon(
                            imageVector = CompoundIcons.ErrorSolid(),
                            tint = ElementTheme.colors.iconCriticalPrimary,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp).padding(start = 2.dp),
                        )
                        else -> Unit
                    }
                    when (sharedHistoryIcon) {
                        SharedHistoryIcon.NONE -> Unit
                        SharedHistoryIcon.SHARED -> Icon(
                            imageVector = CompoundIcons.History(),
                            tint = ElementTheme.colors.iconInfoPrimary,
                            contentDescription = stringResource(CommonStrings.common_shared_history),
                            modifier = Modifier.size(16.dp).padding(start = 2.dp),
                        )
                        SharedHistoryIcon.WORLD_READABLE -> Icon(
                            imageVector = CompoundIcons.UserProfileSolid(),
                            tint = ElementTheme.colors.iconInfoPrimary,
                            contentDescription = stringResource(CommonStrings.common_world_readable_history),
                            modifier = Modifier.size(16.dp).padding(start = 2.dp),
                        )
                    }
                }
                headerSubtitle?.takeIf { it.isNotBlank() }?.let { value ->
                    androidx.compose.material3.Text(
                        text = value,
                        color = ElementTheme.colors.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .height(48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(glass),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AudioCallMenuItem(
                roomCallState = roomCallState,
                onJoinAudioCallClick = onJoinAudioCallClick,
            )
            CallMenuItem(
                roomCallState = roomCallState,
                onJoinCallClick = onJoinCallClick,
            )
        }
    }
}

@Composable
private fun RoomAvatarAndNameRow(
    roomName: String?,
    subtitle: String?,
    statusEmojiMxc: String?,
    roomAvatar: AvatarData,
    heroes: ImmutableList<AvatarData>,
    isTombstoned: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(
            avatarData = roomAvatar,
            avatarType = AvatarType.Room(
                heroes = heroes,
                isTombstoned = isTombstoned,
            ),
        )
        Column(modifier = Modifier.padding(horizontal = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .semantics { heading() },
                    text = roomName ?: stringResource(CommonStrings.common_no_room_name),
                    style = ElementTheme.typography.fontBodyLgMedium,
                    fontStyle = FontStyle.Italic.takeIf { roomName == null },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                SetkaStatusEmojiInline(mxcUrl = statusEmojiMxc)
            }
            subtitle?.takeIf { it.isNotBlank() }?.let { value ->
                Text(
                    text = value,
                    style = ElementTheme.typography.fontBodySmRegular,
                    color = ElementTheme.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@PreviewsDayNight
@Composable
internal fun MessagesViewTopBarPreview() = ElementPreview {
    @Composable
    fun AMessagesViewTopBar(
        roomName: String? = "Room name",
        roomAvatar: AvatarData = anAvatarData(
            name = "Room name",
            size = AvatarSize.TimelineRoom,
        ),
        isTombstoned: Boolean = false,
        heroes: ImmutableList<AvatarData> = persistentListOf(),
        roomCallState: RoomCallState = RoomCallState.Unavailable,
        dmUserIdentityState: IdentityState? = null,
        headerSubtitle: String? = "В сети",
        dmUserStatusEmojiMxc: String? = null,
        sharedHistoryIcon: SharedHistoryIcon = SharedHistoryIcon.NONE,
    ) = MessagesViewTopBar(
        roomName = roomName,
        roomAvatar = roomAvatar,
        isTombstoned = isTombstoned,
        heroes = heroes,
        roomCallState = roomCallState,
        dmUserIdentityState = dmUserIdentityState,
        headerSubtitle = headerSubtitle,
        dmUserStatusEmojiMxc = dmUserStatusEmojiMxc,
        sharedHistoryIcon = sharedHistoryIcon,
        onRoomDetailsClick = {},
        onJoinCallClick = {},
        onJoinAudioCallClick = {},
        onBackClick = {},
    )
    Column {
        AMessagesViewTopBar()
        HorizontalDivider()
        AMessagesViewTopBar(
            heroes = aMatrixUserList().map { it.getAvatarData(AvatarSize.TimelineRoom) }.toImmutableList(),
            roomCallState = anOngoingCallState(),
        )
        HorizontalDivider()
        AMessagesViewTopBar(
            roomName = null,
            roomCallState = anOngoingCallState(canJoinCall = false),
        )
        HorizontalDivider()
        AMessagesViewTopBar(
            roomName = "A DM with a very very very long name",
            roomAvatar = anAvatarData(
                size = AvatarSize.TimelineRoom,
                url = "https://some-avatar.jpg"
            ),
            roomCallState = aStandByCallState(canStartCall = false),
            dmUserIdentityState = IdentityState.Verified
        )
        HorizontalDivider()
        AMessagesViewTopBar(
            roomName = "A DM with a very very very long name",
            isTombstoned = true,
            dmUserIdentityState = IdentityState.VerificationViolation
        )
        HorizontalDivider()
        AMessagesViewTopBar(
            roomName = "A DM with shared history",
            dmUserIdentityState = IdentityState.Verified,
            sharedHistoryIcon = SharedHistoryIcon.SHARED,
        )
        HorizontalDivider()
        AMessagesViewTopBar(
            roomName = "A room with world_readable history",
            sharedHistoryIcon = SharedHistoryIcon.WORLD_READABLE,
        )
    }
}
