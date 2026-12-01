/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl

import android.os.Build
import android.net.Uri
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import im.vector.app.features.analytics.plan.PinUnpinAction
import io.element.android.appconfig.SetkaChannelConfig
import io.element.android.appconfig.MessageComposerConfig
import io.element.android.features.messages.api.timeline.HtmlConverterProvider
import io.element.android.features.messages.impl.actionlist.ActionListState
import io.element.android.features.messages.impl.actionlist.model.TimelineItemAction
import io.element.android.features.messages.impl.crypto.identity.IdentityChangeState
import io.element.android.features.messages.impl.link.LinkState
import io.element.android.features.messages.impl.messagecomposer.MessageComposerEvent
import io.element.android.features.messages.impl.messagecomposer.MessageComposerState
import io.element.android.features.messages.impl.mediaplayback.RoomMediaPlaybackCoordinator
import io.element.android.features.messages.impl.typing.typingNotificationPlainText
import io.element.android.libraries.matrix.api.setka.fetchSetkaStatusEmojiMxc
import io.element.android.features.messages.impl.R
import io.element.android.features.messages.impl.pinned.banner.PinnedMessagesBannerState
import io.element.android.features.messages.impl.timeline.MarkAsFullyRead
import io.element.android.features.messages.impl.timeline.TimelineController
import io.element.android.features.messages.impl.timeline.TimelineEvent
import io.element.android.features.messages.impl.timeline.TimelineState
import io.element.android.features.messages.impl.timeline.components.customreaction.CustomReactionState
import io.element.android.features.messages.impl.timeline.components.reactionsummary.ReactionSummaryState
import io.element.android.features.messages.impl.timeline.components.receipt.bottomsheet.ReadReceiptBottomSheetState
import io.element.android.features.messages.impl.timeline.model.TimelineItem
import io.element.android.features.messages.impl.timeline.model.TimelineItemThreadInfo
import io.element.android.features.messages.impl.timeline.model.event.TimelineItemEventContentWithAttachment
import io.element.android.features.messages.impl.timeline.model.event.TimelineItemPollContent
import io.element.android.features.messages.impl.timeline.model.event.TimelineItemStateContent
import io.element.android.features.messages.impl.timeline.model.event.TimelineItemTextBasedContent
import io.element.android.features.messages.impl.timeline.protection.TimelineProtectionState
import io.element.android.features.messages.impl.videonotes.composer.DefaultVideoNoteComposerPresenter
import io.element.android.features.messages.impl.voicemessages.composer.DefaultVoiceMessageComposerPresenter
import io.element.android.features.roomcall.api.RoomCallState
import io.element.android.features.roommembermoderation.api.RoomMemberModerationEvents
import io.element.android.features.roommembermoderation.api.RoomMemberModerationState
import io.element.android.libraries.androidutils.clipboard.ClipboardHelper
import io.element.android.libraries.architecture.AsyncData
import io.element.android.libraries.architecture.Presenter
import io.element.android.libraries.core.coroutine.CoroutineDispatchers
import io.element.android.libraries.core.extensions.flatMap
import io.element.android.libraries.core.extensions.runCatchingExceptions
import io.element.android.libraries.core.meta.BuildMeta
import io.element.android.libraries.designsystem.components.avatar.AvatarData
import io.element.android.libraries.designsystem.components.avatar.AvatarSize
import io.element.android.libraries.designsystem.utils.snackbar.SnackbarDispatcher
import io.element.android.libraries.designsystem.utils.snackbar.SnackbarMessage
import io.element.android.libraries.designsystem.utils.snackbar.collectSnackbarMessageAsState
import io.element.android.libraries.di.annotations.SessionCoroutineScope
import io.element.android.libraries.featureflag.api.FeatureFlagService
import io.element.android.libraries.featureflag.api.FeatureFlags
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.core.toThreadId
import io.element.android.libraries.matrix.api.encryption.EncryptionService
import io.element.android.libraries.matrix.api.encryption.identity.IdentityState
import io.element.android.libraries.matrix.api.permalink.PermalinkParser
import io.element.android.libraries.matrix.api.room.CurrentUserMembership
import io.element.android.libraries.matrix.api.room.JoinedRoom
import io.element.android.libraries.matrix.api.room.RoomNotificationMode
import io.element.android.libraries.matrix.api.room.roomNotificationSettings
import io.element.android.libraries.mediaplayer.api.MediaPlayer
import io.element.android.libraries.matrix.api.room.RoomInfo
import io.element.android.libraries.matrix.api.room.RoomMembersState
import io.element.android.libraries.matrix.api.room.history.RoomHistoryVisibility
import io.element.android.libraries.matrix.api.room.isDm
import io.element.android.libraries.matrix.api.room.powerlevels.permissionsAsState
import io.element.android.libraries.matrix.ui.model.powerLevelOf
import io.element.android.libraries.matrix.ui.model.roleOf
import io.element.android.libraries.matrix.api.timeline.item.event.EventOrTransactionId
import io.element.android.libraries.matrix.ui.messages.reply.map
import io.element.android.libraries.matrix.ui.model.getAvatarData
import io.element.android.libraries.preferences.api.store.AppPreferencesStore
import io.element.android.libraries.matrix.ui.room.getDirectRoomMember
import io.element.android.libraries.recentemojis.api.AddRecentEmoji
import io.element.android.libraries.textcomposer.model.MessageComposerMode
import io.element.android.libraries.ui.strings.CommonStrings
import io.element.android.services.analytics.api.AnalyticsService
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean

@AssistedInject
class MessagesPresenter(
    @Assisted private val navigator: MessagesNavigator,
    private val room: JoinedRoom,
    @Assisted private val composerPresenter: Presenter<MessageComposerState>,
    voiceMessageComposerPresenterFactory: DefaultVoiceMessageComposerPresenter.Factory,
    videoNoteComposerPresenterFactory: DefaultVideoNoteComposerPresenter.Factory,
    @Assisted private val timelinePresenter: Presenter<TimelineState>,
    private val timelineProtectionPresenter: Presenter<TimelineProtectionState>,
    private val identityChangeStatePresenter: Presenter<IdentityChangeState>,
    private val linkPresenter: Presenter<LinkState>,
    @Assisted private val actionListPresenter: Presenter<ActionListState>,
    private val customReactionPresenter: Presenter<CustomReactionState>,
    private val reactionSummaryPresenter: Presenter<ReactionSummaryState>,
    private val readReceiptBottomSheetPresenter: Presenter<ReadReceiptBottomSheetState>,
    private val pinnedMessagesBannerPresenter: Presenter<PinnedMessagesBannerState>,
    private val roomMediaPlaybackCoordinator: RoomMediaPlaybackCoordinator,
    private val mediaPlayer: MediaPlayer,
    private val roomCallStatePresenter: Presenter<RoomCallState>,
    private val roomMemberModerationPresenter: Presenter<RoomMemberModerationState>,
    private val snackbarDispatcher: SnackbarDispatcher,
    private val dispatchers: CoroutineDispatchers,
    private val matrixClient: MatrixClient,
    private val clipboardHelper: ClipboardHelper,
    private val htmlConverterProvider: HtmlConverterProvider,
    private val buildMeta: BuildMeta,
    @Assisted private val timelineController: TimelineController,
    private val permalinkParser: PermalinkParser,
    private val analyticsService: AnalyticsService,
    private val encryptionService: EncryptionService,
    private val featureFlagService: FeatureFlagService,
    private val addRecentEmoji: AddRecentEmoji,
    private val markAsFullyRead: MarkAsFullyRead,
    private val appPreferencesStore: AppPreferencesStore,
    @SessionCoroutineScope private val sessionCoroutineScope: CoroutineScope,
) : Presenter<MessagesState> {
    @AssistedFactory
    interface Factory {
        fun create(
            navigator: MessagesNavigator,
            composerPresenter: Presenter<MessageComposerState>,
            timelinePresenter: Presenter<TimelineState>,
            actionListPresenter: Presenter<ActionListState>,
            timelineController: TimelineController,
        ): MessagesPresenter
    }

    private val voiceMessageComposerPresenter = voiceMessageComposerPresenterFactory.create(
        timelineMode = timelineController.mainTimelineMode()
    )
    private val videoNoteComposerPresenter = videoNoteComposerPresenterFactory.create(
        timelineMode = timelineController.mainTimelineMode()
    )

    private val markingAsReadAndExiting = AtomicBoolean(false)

    @Composable
    override fun present(): MessagesState {
        htmlConverterProvider.Update()

        val coroutineScope = rememberCoroutineScope()
        val roomInfo by room.roomInfoFlow.collectAsState()
        val localCoroutineScope = rememberCoroutineScope()
        val composerState = composerPresenter.present()
        val voiceMessageComposerState = voiceMessageComposerPresenter.present()
        val videoNoteComposerState = videoNoteComposerPresenter.present()
        val timelineState = timelinePresenter.present()
        val timelineProtectionState = timelineProtectionPresenter.present()
        val identityChangeState = identityChangeStatePresenter.present()
        val actionListState = actionListPresenter.present()
        val linkState = linkPresenter.present()
        val customReactionState = customReactionPresenter.present()
        val reactionSummaryState = reactionSummaryPresenter.present()
        val readReceiptBottomSheetState = readReceiptBottomSheetPresenter.present()
        val pinnedMessagesBannerState = pinnedMessagesBannerPresenter.present()
        DisposableEffect(roomMediaPlaybackCoordinator) {
            roomMediaPlaybackCoordinator.registerVoiceMediaPlayer(mediaPlayer)
            onDispose {
                roomMediaPlaybackCoordinator.unregisterVoiceMediaPlayer()
            }
        }
        val roomCallState = roomCallStatePresenter.present()
        val roomMemberModerationState = roomMemberModerationPresenter.present()

        val userEventPermissions by room.permissionsAsState(UserEventPermissions.DEFAULT) { perms ->
            perms.userEventPermissions()
        }

        var contactDisplayName by remember(room.roomId.value) { mutableStateOf<String?>(null) }
        LaunchedEffect(room.roomId.value, roomInfo.isDm) {
            contactDisplayName = withContext(dispatchers.io) {
                if (!roomInfo.isDm) return@withContext null
                runCatching { matrixClient.getContactList().getOrNull() }
                    .getOrNull()
                    ?.firstOrNull { it.roomId == room.roomId }
                    ?.displayName
                    ?.takeIf { it.isNotBlank() }
            }
        }

        val effectiveRoomName by remember(roomInfo.name, roomInfo.isDm, contactDisplayName) {
            derivedStateOf {
                if (roomInfo.isDm) contactDisplayName ?: roomInfo.name else roomInfo.name
            }
        }

        val roomAvatar by remember {
            derivedStateOf { roomInfo.avatarData(overrideName = effectiveRoomName) }
        }
        val roomWallpaperStyleOverride by appPreferencesStore.getRoomWallpaperFlow(room.roomId.value).collectAsState(initial = null)
        val defaultRoomWallpaperStyle by appPreferencesStore.getCustomizationDefaultRoomWallpaperStyleFlow().collectAsState(initial = null)
        val roomWallpaperStyle by remember(roomWallpaperStyleOverride, defaultRoomWallpaperStyle) {
            derivedStateOf { roomWallpaperStyleOverride ?: defaultRoomWallpaperStyle }
        }
        val heroes by remember {
            derivedStateOf { roomInfo.heroes().toImmutableList() }
        }

        val homeserver = remember(matrixClient.sessionId) {
            matrixClient.sessionId.value.substringAfter(':', "")
        }
        val isSetkaChannel by remember(roomInfo.topic, homeserver) {
            derivedStateOf { SetkaChannelConfig.isSetkaChannelRoom(roomInfo.topic, homeserver) }
        }
        val canPostToSetkaChannelFeed by remember(isSetkaChannel, roomInfo.roomPowerLevels, matrixClient.sessionId) {
            derivedStateOf {
                if (!isSetkaChannel) return@derivedStateOf false
                SetkaChannelConfig.canPostToChannelMainFeed(roomInfo.roleOf(matrixClient.sessionId))
            }
        }

        /** PL `events_default` may be 50 in channels; subscribers may still comment in threads once the server allows it. */
        val userEventPermissionsForUi by remember(
            userEventPermissions,
            isSetkaChannel,
            timelineState.timelineMode,
        ) {
            derivedStateOf {
                val inChannelComments = isSetkaChannel &&
                    timelineState.timelineMode is io.element.android.libraries.matrix.api.timeline.Timeline.Mode.Thread
                if (inChannelComments) {
                    userEventPermissions.copy(canSendMessage = true)
                } else {
                    userEventPermissions
                }
            }
        }

        LaunchedEffect(isSetkaChannel) {
            if (isSetkaChannel) {
                withContext(dispatchers.io) {
                    room.updateRoomNotificationSettings()
                }
            }
        }

        val roomNotificationSettingsState by room.roomNotificationSettingsStateFlow.collectAsState()
        val channelNotificationsMuted by remember(roomNotificationSettingsState) {
            derivedStateOf {
                roomNotificationSettingsState.roomNotificationSettings()?.mode == RoomNotificationMode.MUTE
            }
        }
        var channelNotificationToggleInProgress by remember { mutableStateOf(false) }
        var channelJoinInProgress by remember { mutableStateOf(false) }

        val isSetkaChannelJoined by remember(isSetkaChannel, roomInfo.currentUserMembership) {
            derivedStateOf {
                !isSetkaChannel || roomInfo.currentUserMembership == CurrentUserMembership.JOINED
            }
        }

        var hasDismissedInviteDialog by rememberSaveable {
            mutableStateOf(false)
        }
        LaunchedEffect(Unit) {
            // Remove the unread flag on entering but don't send read receipts
            // as those will be handled by the timeline.
            withContext(dispatchers.io) {
                room.setUnreadFlag(isUnread = false)

                // If for some reason the encryption state is unknown, fetch it
                if (roomInfo.isEncrypted == null) {
                    room.getUpdatedIsEncrypted()
                }
            }
        }

        val inviteProgress = remember { mutableStateOf<AsyncData<Unit>>(AsyncData.Uninitialized) }
        var showReinvitePrompt by remember { mutableStateOf(false) }
        val composerHasFocus by remember { derivedStateOf { composerState.textEditorState.hasFocus() } }
        LaunchedEffect(hasDismissedInviteDialog, composerHasFocus, roomInfo) {
            withContext(dispatchers.io) {
                showReinvitePrompt = !hasDismissedInviteDialog && composerHasFocus && roomInfo.isDm && roomInfo.activeMembersCount == 1L
            }
        }

        val snackbarMessage by snackbarDispatcher.collectSnackbarMessageAsState()

        var dmUserVerificationState by remember { mutableStateOf<IdentityState?>(null) }
        var dmUserPresenceText by remember { mutableStateOf<String?>(null) }
        var dmUserStatusEmojiMxc by remember { mutableStateOf<String?>(null) }
        val context = LocalContext.current
        val typingNotificationState = timelineState.timelineRoomInfo.typingNotificationState
        val dmHeaderSubtitle by remember(
            roomInfo.isDm,
            dmUserPresenceText,
            typingNotificationState.typingMembers,
            typingNotificationState.renderTypingNotifications,
        ) {
            derivedStateOf {
                if (typingNotificationState.renderTypingNotifications &&
                    typingNotificationState.typingMembers.isNotEmpty()
                ) {
                    typingNotificationPlainText(context, typingNotificationState.typingMembers, roomInfo.isDm)
                } else if (roomInfo.isDm) {
                    dmUserPresenceText
                } else {
                    null
                }
            }
        }

        val roomHeaderSubtitle by remember(
            isSetkaChannel,
            roomInfo.isDm,
            roomInfo.joinedMembersCount,
            dmHeaderSubtitle,
        ) {
            derivedStateOf {
                when {
                    isSetkaChannel -> {
                        val count = roomInfo.joinedMembersCount.coerceAtLeast(0).toInt()
                        context.resources.getQuantityString(
                            R.plurals.screen_setka_channel_subscribers,
                            count,
                            count,
                        )
                    }
                    else -> dmHeaderSubtitle
                }
            }
        }

        val membersState by room.membersStateFlow.collectAsState()
        val dmRoomMember by room.getDirectRoomMember(membersState)
        val roomMemberIdentityStateChanges = identityChangeState.roomMemberIdentityStateChanges

        val isKeyShareOnInviteEnabled by featureFlagService.isFeatureEnabledFlow(FeatureFlags.EnableKeyShareOnInvite).collectAsState(initial = false)
        // The top bar should show a "history" icon if:
        //   * History sharing is enabled,
        //   * The room is encrypted, and:
        //   * The room's history_visibility allows future users to see content.
        val topBarSharedHistoryIcon = if (isKeyShareOnInviteEnabled) roomInfo.sharedHistoryIcon() else SharedHistoryIcon.NONE

        LifecycleResumeEffect(dmRoomMember, roomInfo.isEncrypted) {
            if (roomInfo.isEncrypted == true) {
                val dmRoomMemberId = dmRoomMember?.userId
                localCoroutineScope.launch {
                    dmRoomMemberId?.let { userId ->
                        dmUserVerificationState = roomMemberIdentityStateChanges.find { it.identityRoomMember.userId == userId }?.identityState
                            ?: encryptionService.getUserIdentity(userId).getOrNull()
                    }
                }
            }
            onPauseOrDispose {}
        }

        LaunchedEffect(dmRoomMember?.userId, roomInfo.isDm) {
            if (!roomInfo.isDm) {
                dmUserPresenceText = null
                dmUserStatusEmojiMxc = null
                return@LaunchedEffect
            }
            val userId = dmRoomMember?.userId
            if (userId == null) {
                dmUserPresenceText = null
                dmUserStatusEmojiMxc = null
                return@LaunchedEffect
            }
            dmUserStatusEmojiMxc = withContext(dispatchers.io) {
                matrixClient.fetchSetkaStatusEmojiMxc(userId)
            }
            while (true) {
                dmUserPresenceText = withContext(dispatchers.io) {
                    fetchPresenceText(matrixClient, userId.value)
                }
                kotlinx.coroutines.delay(30_000)
            }
        }

        fun handleEvent(event: MessagesEvent) {
            when (event) {
                is MessagesEvent.HandleAction -> {
                    localCoroutineScope.handleTimelineAction(
                        action = event.action,
                        targetEvent = event.event,
                        composerState = composerState,
                        enableTextFormatting = composerState.showTextFormatting,
                        timelineState = timelineState,
                        timelineProtectionState = timelineProtectionState,
                    )
                }
                is MessagesEvent.ToggleReaction -> {
                    localCoroutineScope.toggleReaction(event.emoji, event.eventOrTransactionId)
                }
                is MessagesEvent.InviteDialogDismissed -> {
                    hasDismissedInviteDialog = true

                    if (event.action == InviteDialogAction.Invite) {
                        localCoroutineScope.reinviteOtherUser(inviteProgress)
                    }
                }
                is MessagesEvent.OnUserClicked -> {
                    roomMemberModerationState.eventSink(RoomMemberModerationEvents.ShowActionsForUser(event.user))
                }
                is MessagesEvent.MarkAsFullyReadAndExit -> coroutineScope.launch {
                    if (!markingAsReadAndExiting.getAndSet(true)) {
                        val latestEventId = room.liveTimeline.getLatestEventId().getOrElse {
                            Timber.w(it, "Failed to get latest event id to mark as fully read")
                            navigator.close()
                            return@launch
                        }
                        latestEventId?.let { eventId ->
                            sessionCoroutineScope.launch {
                                markAsFullyRead(room.roomId, eventId)
                            }
                        }
                        navigator.close()
                        markingAsReadAndExiting.set(false)
                    }
                }
                MessagesEvent.ToggleChannelNotifications -> localCoroutineScope.launch {
                    if (!isSetkaChannel || !isSetkaChannelJoined || channelNotificationToggleInProgress) return@launch
                    channelNotificationToggleInProgress = true
                    val isEncrypted = roomInfo.isEncrypted ?: room.getUpdatedIsEncrypted().getOrNull() ?: false
                    val result = if (channelNotificationsMuted) {
                        matrixClient.notificationSettingsService.unmuteRoom(
                            roomId = room.roomId,
                            isEncrypted = isEncrypted,
                            isOneToOne = room.isOneToOne,
                        )
                    } else {
                        matrixClient.notificationSettingsService.muteRoom(room.roomId)
                    }
                    result.onSuccess {
                        withContext(dispatchers.io) {
                            room.updateRoomNotificationSettings()
                        }
                    }.onFailure { Timber.w(it, "Failed to toggle channel notifications") }
                    channelNotificationToggleInProgress = false
                }
                MessagesEvent.JoinSetkaChannel -> localCoroutineScope.launch {
                    if (!isSetkaChannel || isSetkaChannelJoined || channelJoinInProgress) return@launch
                    channelJoinInProgress = true
                    matrixClient.joinRoom(room.roomId)
                        .onSuccess {
                            withContext(dispatchers.io) {
                                room.updateRoomNotificationSettings()
                            }
                        }
                        .onFailure { Timber.w(it, "Failed to join Setka channel") }
                    channelJoinInProgress = false
                }
            }
        }

        return MessagesState(
            roomId = room.roomId,
            roomName = effectiveRoomName,
            roomAvatar = roomAvatar,
            heroes = heroes,
            userEventPermissions = userEventPermissionsForUi,
            composerState = composerState,
            voiceMessageComposerState = voiceMessageComposerState,
            videoNoteComposerState = videoNoteComposerState,
            timelineState = timelineState,
            timelineProtectionState = timelineProtectionState,
            identityChangeState = identityChangeState,
            linkState = linkState,
            actionListState = actionListState,
            customReactionState = customReactionState,
            reactionSummaryState = reactionSummaryState,
            readReceiptBottomSheetState = readReceiptBottomSheetState,
            snackbarMessage = snackbarMessage,
            inviteProgress = inviteProgress.value,
            showReinvitePrompt = showReinvitePrompt,
            enableTextFormatting = MessageComposerConfig.ENABLE_RICH_TEXT_EDITING,
            roomCallState = roomCallState,
            appName = buildMeta.applicationName,
            roomWallpaperStyle = roomWallpaperStyle,
            pinnedMessagesBannerState = pinnedMessagesBannerState,
            roomMediaPlaybackCoordinator = roomMediaPlaybackCoordinator,
            dmUserVerificationState = dmUserVerificationState,
            roomHeaderSubtitle = roomHeaderSubtitle,
            dmUserStatusEmojiMxc = dmUserStatusEmojiMxc,
            isSetkaChannel = isSetkaChannel,
            canPostToSetkaChannelFeed = canPostToSetkaChannelFeed,
            isSetkaChannelJoined = isSetkaChannelJoined,
            channelNotificationsMuted = channelNotificationsMuted,
            channelNotificationToggleInProgress = channelNotificationToggleInProgress,
            channelJoinInProgress = channelJoinInProgress,
            roomMemberModerationState = roomMemberModerationState,
            topBarSharedHistoryIcon = topBarSharedHistoryIcon,
            successorRoom = roomInfo.successorRoom,
            eventSink = ::handleEvent,
        )
    }

    private fun RoomInfo.sharedHistoryIcon(): SharedHistoryIcon {
        if (isEncrypted == true) {
            if (historyVisibility == RoomHistoryVisibility.Shared) {
                return SharedHistoryIcon.SHARED
            } else if (historyVisibility == RoomHistoryVisibility.WorldReadable) {
                return SharedHistoryIcon.WORLD_READABLE
            }
        }

        return SharedHistoryIcon.NONE
    }

    private fun RoomInfo.avatarData(overrideName: String?): AvatarData {
        return AvatarData(
            id = id.value,
            name = overrideName ?: name,
            url = avatarUrl,
            size = AvatarSize.TimelineRoom
        )
    }

    private fun RoomInfo.heroes(): List<AvatarData> {
        return heroes.map { user ->
            user.getAvatarData(size = AvatarSize.TimelineRoom)
        }
    }

    private fun CoroutineScope.handleTimelineAction(
        action: TimelineItemAction,
        targetEvent: TimelineItem.Event,
        composerState: MessageComposerState,
        timelineProtectionState: TimelineProtectionState,
        enableTextFormatting: Boolean,
        timelineState: TimelineState,
    ) = launch {
        when (action) {
            TimelineItemAction.CopyText -> handleCopyContents(targetEvent)
            TimelineItemAction.CopyCaption -> handleCopyCaption(targetEvent)
            TimelineItemAction.CopyLink -> handleCopyLink(targetEvent)
            TimelineItemAction.Redact -> handleActionRedact(targetEvent)
            TimelineItemAction.Edit,
            TimelineItemAction.EditPoll -> handleActionEdit(targetEvent, composerState, enableTextFormatting)
            TimelineItemAction.AddCaption -> handleActionAddCaption(targetEvent, composerState)
            TimelineItemAction.EditCaption -> handleActionEditCaption(targetEvent, composerState)
            TimelineItemAction.RemoveCaption -> handleRemoveCaption(targetEvent)
            TimelineItemAction.Reply -> handleActionReply(targetEvent, composerState, timelineProtectionState)
            TimelineItemAction.ReplyInThread -> {
                val displayThreads = featureFlagService.isFeatureEnabled(FeatureFlags.Threads) ||
                    timelineState.isSetkaChannel
                if (displayThreads) {
                    // Get either the thread id this event is in, or the event id if it's not in a thread so we can start one
                    val threadId = when (targetEvent.threadInfo) {
                        is TimelineItemThreadInfo.ThreadResponse -> targetEvent.threadInfo.threadRootId
                        is TimelineItemThreadInfo.ThreadRoot, null -> targetEvent.eventId?.toThreadId()
                    } ?: return@launch
                    navigator.navigateToThread(threadId, null)
                } else {
                    handleActionReply(targetEvent, composerState, timelineProtectionState)
                }
            }
            TimelineItemAction.ViewSource -> handleShowDebugInfoAction(targetEvent)
            TimelineItemAction.Forward -> handleForwardAction(targetEvent)
            TimelineItemAction.ReportContent -> handleReportAction(targetEvent)
            TimelineItemAction.EndPoll -> handleEndPollAction(targetEvent, timelineState)
            TimelineItemAction.Pin -> handlePinAction(targetEvent)
            TimelineItemAction.Unpin -> handleUnpinAction(targetEvent)
            TimelineItemAction.ViewInTimeline -> Unit
        }
    }

    private suspend fun handleRemoveCaption(targetEvent: TimelineItem.Event) {
        timelineController.invokeOnCurrentTimeline {
            editCaption(
                eventOrTransactionId = targetEvent.eventOrTransactionId,
                caption = null,
                formattedCaption = null,
            )
        }
    }

    private suspend fun handlePinAction(targetEvent: TimelineItem.Event) {
        if (targetEvent.eventId == null) return
        analyticsService.capture(
            PinUnpinAction(
                from = PinUnpinAction.From.Timeline,
                kind = PinUnpinAction.Kind.Pin,
            )
        )
        timelineController.invokeOnCurrentTimeline {
            pinEvent(targetEvent.eventId)
                .onFailure {
                    Timber.e(it, "Failed to pin event ${targetEvent.eventId}")
                    snackbarDispatcher.post(SnackbarMessage(CommonStrings.common_error))
                }
        }
    }

    private suspend fun handleUnpinAction(targetEvent: TimelineItem.Event) {
        if (targetEvent.eventId == null) return
        analyticsService.capture(
            PinUnpinAction(
                from = PinUnpinAction.From.Timeline,
                kind = PinUnpinAction.Kind.Unpin,
            )
        )
        timelineController.invokeOnCurrentTimeline {
            unpinEvent(targetEvent.eventId)
                .onFailure {
                    Timber.e(it, "Failed to unpin event ${targetEvent.eventId}")
                    snackbarDispatcher.post(SnackbarMessage(CommonStrings.common_error))
                }
        }
    }

    private fun CoroutineScope.toggleReaction(
        emoji: String,
        eventOrTransactionId: EventOrTransactionId,
    ) = launch(dispatchers.io) {
        timelineController.invokeOnCurrentTimeline {
            toggleReaction(emoji, eventOrTransactionId)
                .flatMap { added ->
                    when {
                        !added -> Result.success(Unit)
                        emoji.startsWith("mxc://") -> Result.success(Unit)
                        else -> addRecentEmoji(emoji)
                    }
                }
                .onFailure { Timber.e(it) }
        }
    }

    private fun CoroutineScope.reinviteOtherUser(inviteProgress: MutableState<AsyncData<Unit>>) = launch(dispatchers.io) {
        inviteProgress.value = AsyncData.Loading()
        runCatchingExceptions {
            val memberList = when (val memberState = room.membersStateFlow.value) {
                is RoomMembersState.Ready -> memberState.roomMembers
                is RoomMembersState.Error -> memberState.prevRoomMembers.orEmpty()
                else -> emptyList()
            }

            val member = memberList.first { it.userId != room.sessionId }
            room.inviteUserById(member.userId).onFailure { t ->
                Timber.e(t, "Failed to reinvite DM partner")
            }.getOrThrow()
        }.fold(
            onSuccess = {
                inviteProgress.value = AsyncData.Success(Unit)
            },
            onFailure = {
                inviteProgress.value = AsyncData.Failure(it)
            }
        )
    }

    private suspend fun handleActionRedact(event: TimelineItem.Event) {
        timelineController.invokeOnCurrentTimeline {
            redactEvent(eventOrTransactionId = event.eventOrTransactionId, reason = null)
                .onFailure { Timber.e(it) }
        }
    }

    private fun handleActionEdit(
        targetEvent: TimelineItem.Event,
        composerState: MessageComposerState,
        enableTextFormatting: Boolean,
    ) {
        when (targetEvent.content) {
            is TimelineItemPollContent -> {
                if (targetEvent.eventId == null) return
                navigator.navigateToEditPoll(targetEvent.eventId)
            }
            else -> {
                val composerMode = MessageComposerMode.Edit(
                    targetEvent.eventOrTransactionId,
                    (targetEvent.content as? TimelineItemTextBasedContent)?.let {
                        if (enableTextFormatting) {
                            it.htmlBody ?: it.body
                        } else {
                            it.body
                        }
                    }.orEmpty(),
                )
                composerState.eventSink(
                    MessageComposerEvent.SetMode(composerMode)
                )
            }
        }
    }

    private suspend fun handleActionAddCaption(
        targetEvent: TimelineItem.Event,
        composerState: MessageComposerState,
    ) {
        val composerMode = MessageComposerMode.EditCaption(
            eventOrTransactionId = targetEvent.eventOrTransactionId,
            content = "",
        )
        composerState.eventSink(
            MessageComposerEvent.SetMode(composerMode)
        )
    }

    private suspend fun handleActionEditCaption(
        targetEvent: TimelineItem.Event,
        composerState: MessageComposerState,
    ) {
        val composerMode = MessageComposerMode.EditCaption(
            eventOrTransactionId = targetEvent.eventOrTransactionId,
            content = (targetEvent.content as? TimelineItemEventContentWithAttachment)?.caption.orEmpty(),
        )
        composerState.eventSink(
            MessageComposerEvent.SetMode(composerMode)
        )
    }

    private suspend fun handleActionReply(
        targetEvent: TimelineItem.Event,
        composerState: MessageComposerState,
        timelineProtectionState: TimelineProtectionState,
    ) {
        if (targetEvent.eventId == null) return
        timelineController.invokeOnCurrentTimeline {
            val replyToDetails = loadReplyDetails(targetEvent.eventId).map(permalinkParser)
            val composerMode = MessageComposerMode.Reply(
                replyToDetails = replyToDetails,
                hideImage = timelineProtectionState.hideMediaContent(targetEvent.eventId),
            )
            composerState.eventSink(
                MessageComposerEvent.SetMode(composerMode)
            )
        }
    }

    private fun handleShowDebugInfoAction(event: TimelineItem.Event) {
        navigator.navigateToEventDebugInfo(event.eventId, event.debugInfo)
    }

    private fun handleForwardAction(event: TimelineItem.Event) {
        if (event.eventId == null) return
        navigator.forwardEvent(event.eventId)
    }

    private fun handleReportAction(event: TimelineItem.Event) {
        if (event.eventId == null) return
        navigator.navigateToReportMessage(event.eventId, event.senderId)
    }

    private fun handleEndPollAction(
        event: TimelineItem.Event,
        timelineState: TimelineState,
    ) {
        event.eventId?.let { timelineState.eventSink(TimelineEvent.EndPoll(it)) }
    }

    private suspend fun handleCopyLink(event: TimelineItem.Event) {
        event.eventId ?: return
        room.getPermalinkFor(event.eventId).fold(
            onSuccess = { permalink ->
                clipboardHelper.copyPlainText(permalink)
                snackbarDispatcher.post(SnackbarMessage(CommonStrings.common_link_copied_to_clipboard))
            },
            onFailure = {
                Timber.e(it, "Failed to get permalink for event ${event.eventId}")
                snackbarDispatcher.post(SnackbarMessage(CommonStrings.common_error))
            }
        )
    }

    private fun handleCopyContents(event: TimelineItem.Event) {
        val content = when (event.content) {
            is TimelineItemTextBasedContent -> event.content.body
            is TimelineItemStateContent -> event.content.body
            else -> return
        }
        clipboardHelper.copyPlainText(content)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            snackbarDispatcher.post(SnackbarMessage(R.string.screen_room_timeline_message_copied))
        }
    }

    private fun handleCopyCaption(event: TimelineItem.Event) {
        val content = (event.content as? TimelineItemEventContentWithAttachment)?.caption ?: return
        clipboardHelper.copyPlainText(content)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            snackbarDispatcher.post(SnackbarMessage(CommonStrings.common_copied_to_clipboard))
        }
    }
}

private suspend fun fetchPresenceText(client: MatrixClient, userId: String): String? {
    val raw = client.executeAuthenticatedRequest(
        method = "GET",
        path = "/_matrix/client/v3/presence/${Uri.encode(userId)}/status",
    ).getOrNull()?.decodeToString() ?: return null

    val json = runCatching { JSONObject(raw) }.getOrNull() ?: return null
    val presence = json.optString("presence").lowercase()
    val currentlyActive = json.optBoolean("currently_active", false)
    val lastActiveAgoMs = json.optLong("last_active_ago", -1L)

    if (presence == "online" || currentlyActive) return "В сети"
    if (lastActiveAgoMs < 0) return "Был(-а) давно"
    val lastActive = java.util.Calendar.getInstance().apply { timeInMillis = System.currentTimeMillis() - lastActiveAgoMs }
    val now = java.util.Calendar.getInstance()
    val sameDay = now.get(java.util.Calendar.YEAR) == lastActive.get(java.util.Calendar.YEAR) &&
        now.get(java.util.Calendar.DAY_OF_YEAR) == lastActive.get(java.util.Calendar.DAY_OF_YEAR)
    val pattern = if (sameDay) "'был(-а) в' HH:mm" else "'был(-а)' dd.MM.yyyy"
    return java.text.SimpleDateFormat(pattern, java.util.Locale.getDefault()).format(lastActive.time)
}
