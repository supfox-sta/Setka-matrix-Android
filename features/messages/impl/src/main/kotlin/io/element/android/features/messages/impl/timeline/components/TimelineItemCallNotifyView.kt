/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2024, 2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.timeline.components

import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.messages.impl.timeline.aTimelineItemEvent
import io.element.android.features.messages.impl.timeline.model.TimelineItem
import io.element.android.features.messages.impl.timeline.model.event.TimelineItemRtcNotificationContent
import io.element.android.features.roomcall.api.RoomCallState
import io.element.android.features.roomcall.api.RoomCallStateProvider
import io.element.android.libraries.designsystem.components.avatar.Avatar
import io.element.android.libraries.designsystem.components.avatar.AvatarType
import io.element.android.libraries.designsystem.modifiers.onKeyboardContextMenuAction
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.text.toDp
import io.element.android.libraries.designsystem.theme.LocalSetkaCustomization
import io.element.android.libraries.designsystem.theme.components.Surface
import io.element.android.libraries.ui.strings.CommonStrings

/** Only the most recent "call started" message in a room gets the join button. */
internal val LocalLatestCallNotifyEventId =
    androidx.compose.runtime.staticCompositionLocalOf<io.element.android.libraries.matrix.api.core.EventId?> { null }

@Composable
internal fun TimelineItemCallNotifyView(
    event: TimelineItem.Event,
    roomCallState: RoomCallState,
    onLongClick: (TimelineItem.Event) -> Unit,
    onJoinCallClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bubbleWidthRatio = (LocalSetkaCustomization.current.bubbleWidthPercent / 100f).coerceIn(0.55f, 0.95f)
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = if (event.isMine) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 420.dp * bubbleWidthRatio),
            shape = RoundedCornerShape(18.dp),
            color = MessageEventBubbleDefaults.backgroundBubbleColor(event.isMine),
        ) {
            Row(
                modifier = Modifier
                    .combinedClickable(
                        enabled = true,
                        onClick = {},
                        onLongClick = { onLongClick(event) },
                        onLongClickLabel = stringResource(CommonStrings.action_open_context_menu),
                    )
                    .onKeyboardContextMenuAction { onLongClick(event) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(ElementTheme.colors.iconAccentPrimary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        modifier = Modifier.size(22.dp),
                        imageVector = CompoundIcons.VideoCallSolid(),
                        contentDescription = null,
                        tint = Color.White,
                    )
                }
                Column {
                    Text(
                        text = stringResource(CommonStrings.common_call_started),
                        style = ElementTheme.typography.fontBodyMdMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${event.safeSenderName} · ${event.sentTime}",
                        style = ElementTheme.typography.fontBodySmRegular,
                        color = ElementTheme.colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val latestCallId = LocalLatestCallNotifyEventId.current
                if (roomCallState is RoomCallState.OnGoing && (latestCallId == null || latestCallId == event.eventId)) {
                    CallMenuItem(
                        roomCallState = roomCallState,
                        onJoinCallClick = onJoinCallClick,
                    )
                }
            }
        }
    }
}

@PreviewsDayNight
@Composable
internal fun TimelineItemCallNotifyViewPreview() = ElementPreview {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        RoomCallStateProvider()
            .values
            .filter { it !is RoomCallState.Unavailable }
            .forEach { roomCallState ->
                TimelineItemCallNotifyView(
                    event = aTimelineItemEvent(content = TimelineItemRtcNotificationContent()),
                    roomCallState = roomCallState,
                    onLongClick = {},
                    onJoinCallClick = {},
                )
            }
    }
}
