/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.element.android.compound.theme.ElementTheme
import io.element.android.features.messages.api.timeline.videonotes.composer.VideoNoteComposerEvent
import io.element.android.features.messages.api.timeline.voicemessages.composer.VoiceMessageComposerEvent
import io.element.android.features.messages.impl.actionlist.ActionListEvent
import io.element.android.features.messages.impl.actionlist.ActionListView
import io.element.android.features.messages.impl.actionlist.model.TimelineItemAction
import io.element.android.features.messages.impl.crypto.identity.IdentityChangeStateView
import io.element.android.features.messages.impl.link.LinkEvent
import io.element.android.features.messages.impl.link.LinkView
import io.element.android.features.messages.impl.messagecomposer.AttachmentsBottomSheet
import io.element.android.features.messages.impl.channel.ChannelSubscriberBottomBar
import io.element.android.features.messages.impl.messagecomposer.DisabledComposerView
import io.element.android.libraries.matrix.api.timeline.Timeline
import io.element.android.features.messages.impl.messagecomposer.MessageComposerEvent
import io.element.android.features.messages.impl.messagecomposer.MessageComposerView
import io.element.android.features.messages.impl.messagecomposer.legacygallery.LegacyGalleryPickerView
import io.element.android.features.messages.impl.messagecomposer.setka.SetkaInlinePickerPanel
import io.element.android.features.messages.impl.messagecomposer.setka.SetkaPackEditorDialog
import io.element.android.features.messages.impl.messagecomposer.setka.SetkaPlusDialog
import io.element.android.features.messages.impl.messagecomposer.setka.SetkaSharedPackPreviewSheet
import io.element.android.features.messages.impl.setka.LocalSetkaSharedPackImporter
import io.element.android.features.messages.impl.messagecomposer.suggestions.SuggestionsPickerView
import io.element.android.features.messages.impl.mediaplayback.RoomMediaPlaybackCoordinator
import io.element.android.features.messages.impl.mediaplayback.LocalRoomMediaPlaybackCoordinator
import io.element.android.features.messages.impl.mediaplayback.LocalRoomId
import io.element.android.features.messages.impl.setka.LocalSetkaEmojiPackPreviewHandler
import io.element.android.features.messages.impl.pinned.banner.PinnedMessagesBannerState
import io.element.android.features.messages.impl.pinned.banner.PinnedMessagesBannerView
import io.element.android.features.messages.impl.pinned.banner.PinnedMessagesBannerViewDefaults
import io.element.android.features.messages.impl.timeline.FOCUS_ON_PINNED_EVENT_DEBOUNCE_DURATION_IN_MILLIS
import io.element.android.features.messages.impl.timeline.TimelineEvent
import io.element.android.features.messages.impl.timeline.TimelineView
import io.element.android.features.messages.impl.timeline.aGroupedEvents
import io.element.android.features.messages.impl.timeline.aTimelineItemDaySeparator
import io.element.android.features.messages.impl.timeline.aTimelineItemEvent
import io.element.android.features.messages.impl.timeline.aTimelineState
import io.element.android.features.messages.impl.timeline.components.customreaction.CustomReactionBottomSheet
import io.element.android.features.messages.impl.timeline.components.customreaction.CustomReactionEvent
import io.element.android.features.messages.impl.timeline.components.reactionsummary.ReactionSummaryEvent
import io.element.android.features.messages.impl.timeline.components.reactionsummary.ReactionSummaryView
import io.element.android.features.messages.impl.timeline.components.receipt.bottomsheet.ReadReceiptBottomSheet
import io.element.android.features.messages.impl.timeline.components.receipt.bottomsheet.ReadReceiptBottomSheetEvent
import io.element.android.features.messages.impl.timeline.model.TimelineItem
import io.element.android.features.messages.impl.timeline.model.TimelineItemGroupPosition
import io.element.android.features.messages.impl.timeline.model.event.TimelineItemStickerContent
import io.element.android.features.messages.impl.timeline.model.event.aTimelineItemStateEventContent
import io.element.android.features.messages.impl.timeline.model.event.aTimelineItemTextContent
import io.element.android.features.messages.impl.topbars.MessagesViewTopBar
import io.element.android.features.messages.impl.topbars.ThreadTopBar
import io.element.android.features.messages.impl.videonotes.composer.VideoNoteComposerOverlay
import io.element.android.features.messages.impl.voicemessages.composer.VoiceMessagePermissionRationaleDialog
import io.element.android.features.messages.impl.voicemessages.composer.VoiceMessageSendingFailedDialog
import io.element.android.libraries.androidutils.ui.hideKeyboard
import io.element.android.libraries.designsystem.atomic.molecules.ComposerAlertMolecule
import io.element.android.libraries.designsystem.components.ExpandableBottomSheetLayout
import io.element.android.libraries.designsystem.components.ExpandableBottomSheetLayoutState
import io.element.android.libraries.designsystem.components.dialogs.ConfirmationDialog
import io.element.android.libraries.designsystem.components.rememberExpandableBottomSheetLayoutState
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.text.toAnnotatedString
import io.element.android.libraries.designsystem.text.toDp
import io.element.android.libraries.designsystem.theme.components.BottomSheetDragHandle
import io.element.android.libraries.designsystem.theme.components.Scaffold
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.IconButton
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.libraries.designsystem.theme.LocalSetkaCustomization
import io.element.android.libraries.designsystem.theme.parseSetkaColorOrNull
import io.element.android.libraries.designsystem.utils.HideKeyboardWhenDisposed
import io.element.android.libraries.designsystem.utils.KeepScreenOn
import io.element.android.libraries.designsystem.utils.OnLifecycleEvent
import io.element.android.libraries.designsystem.utils.snackbar.SnackbarHost
import io.element.android.libraries.designsystem.utils.snackbar.rememberSnackbarHostState
import io.element.android.libraries.matrix.api.core.EventId
import io.element.android.libraries.preferences.api.store.RoomWallpaperStyles
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.api.encryption.identity.IdentityState
import io.element.android.libraries.matrix.api.room.tombstone.SuccessorRoom
import io.element.android.libraries.matrix.api.timeline.item.event.LocalEventSendState
import io.element.android.libraries.matrix.api.user.MatrixUser
import io.element.android.libraries.textcomposer.model.TextEditorState
import io.element.android.libraries.textcomposer.model.VideoNoteState
import io.element.android.libraries.ui.strings.CommonStrings
import io.element.android.wysiwyg.link.Link
import coil3.compose.AsyncImage
import kotlinx.collections.immutable.persistentListOf
import timber.log.Timber
import kotlin.time.Duration.Companion.milliseconds

private const val LIGHT_WALLPAPER_URL = "https://web.setka-matrix.ru/themes/element/img/backgrounds/light_bg.png"
private const val DARK_WALLPAPER_URL = "https://web.setka-matrix.ru/themes/element/img/backgrounds/dark_bg.png"

@Composable
fun MessagesView(
    state: MessagesState,
    onBackClick: () -> Unit,
    onRoomDetailsClick: () -> Unit,
    onEventContentClick: (isLive: Boolean, event: TimelineItem.Event) -> Boolean,
    onUserDataClick: (UserId) -> Unit,
    onLinkClick: (String, Boolean) -> Unit,
    onSendLocationClick: () -> Unit,
    onCreatePollClick: () -> Unit,
    onJoinCallClick: () -> Unit,
    onJoinAudioCallClick: () -> Unit = {},
    onViewAllPinnedMessagesClick: () -> Unit,
    modifier: Modifier = Modifier,
    forceJumpToBottomVisibility: Boolean = false,
    knockRequestsBannerView: @Composable () -> Unit,
) {
    androidx.compose.runtime.DisposableEffect(Unit) {
        io.element.android.libraries.designsystem.SetkaChatPresence.enter()
        onDispose { io.element.android.libraries.designsystem.SetkaChatPresence.leave() }
    }
    OnLifecycleEvent { _, event ->
        state.voiceMessageComposerState.eventSink(VoiceMessageComposerEvent.LifecycleEvent(event))
        state.videoNoteComposerState.eventSink(VideoNoteComposerEvent.LifecycleEvent(event))
    }

    KeepScreenOn(state.voiceMessageComposerState.keepScreenOn || state.videoNoteComposerState.keepScreenOn)

    HideKeyboardWhenDisposed()

    val snackbarHostState = rememberSnackbarHostState(snackbarMessage = state.snackbarMessage)

    var maxComposerHeightPx by remember { mutableIntStateOf(120) }

    // This is needed because the composer is inside an AndroidView that can't be affected by the FocusManager in Compose
    val localView = LocalView.current

    fun hidingKeyboard(block: () -> Unit) {
        localView.hideKeyboard()
        block()
    }

    fun onContentClick(event: TimelineItem.Event) {
        Timber.v("onMessageClick= ${event.id}")
        val stickerContent = event.content as? TimelineItemStickerContent
        if (stickerContent != null) {
            val mxcUrl = (stickerContent.preferredMediaSource?.url ?: stickerContent.mediaSource.url)
                .takeIf { !it.isNullOrBlank() }
            if (mxcUrl != null) {
                state.composerState.eventSink(MessageComposerEvent.PreviewSetkaStickerPack(mxcUrl, event.senderId.value))
                localView.hideKeyboard()
                return
            }
        }
        val hideKeyboard = onEventContentClick(state.timelineState.isLive, event)
        if (hideKeyboard) {
            localView.hideKeyboard()
        }
    }

    fun onMessageLongClick(event: TimelineItem.Event) {
        Timber.v("OnMessageLongClicked= ${event.id}")
        hidingKeyboard {
            state.actionListState.eventSink(
                ActionListEvent.ComputeForMessage(
                    event = event,
                    userEventPermissions = state.userEventPermissions,
                )
            )
        }
    }

    fun onActionSelected(action: TimelineItemAction, event: TimelineItem.Event) {
        state.eventSink(MessagesEvent.HandleAction(action, event))
    }

    fun onEmojiReactionClick(emoji: String, event: TimelineItem.Event) {
        state.eventSink(MessagesEvent.ToggleReaction(emoji, event.eventOrTransactionId))
    }

    fun onEmojiReactionLongClick(emoji: String, event: TimelineItem.Event) {
        if (event.eventId == null) return
        state.reactionSummaryState.eventSink(ReactionSummaryEvent.ShowReactionSummary(event.eventId, event.reactionsState.reactions, emoji))
    }

    fun onMoreReactionsClick(event: TimelineItem.Event) {
        state.customReactionState.eventSink(CustomReactionEvent.ShowCustomReactionSheet(event))
    }

    val expandableState = rememberExpandableBottomSheetLayoutState()
    val showVideoNoteOverlay = state.videoNoteComposerState.videoNoteState !is VideoNoteState.Idle
    val legacyGalleryPickerState = state.composerState.legacyGalleryPickerState

    LaunchedEffect(legacyGalleryPickerState) {
        if (legacyGalleryPickerState != null) {
            localView.hideKeyboard()
        }
    }

    val useLightWallpaper = when (state.roomWallpaperStyle) {
        RoomWallpaperStyles.LIGHT -> true
        RoomWallpaperStyles.DARK -> false
        else -> ElementTheme.isLightTheme
    }
    val customWallpaperUri = RoomWallpaperStyles.customUri(state.roomWallpaperStyle)
    val customWallpaperColor = parseSetkaColorOrNull(RoomWallpaperStyles.customColor(state.roomWallpaperStyle))
    val customization = LocalSetkaCustomization.current
    val animationsEnabled = customization.enableChatAnimations
    val topBarBackgroundColor = parseSetkaColorOrNull(customization.topBarBackgroundColorHex)
    val topBarTextColor = parseSetkaColorOrNull(customization.topBarTextColorHex)
    val composerContainerBase = parseSetkaColorOrNull(customization.composerBackgroundColorHex)
        ?: ElementTheme.colors.bgSubtleSecondary
    val composerContainerColor = composerContainerBase.copy(
        alpha = (customization.composerBackgroundOpacityPercent / 100f).coerceIn(0f, 1f)
    )
    val safeWallpaperBlurDp = customization.wallpaperBlurDp.coerceIn(0, 4)
    val wallpaperBlurModifier = if (customization.enableBlurEffects && safeWallpaperBlurDp > 0) {
        Modifier.blur(safeWallpaperBlurDp.dp)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .systemBarsPadding()
            .onSizeChanged { size ->
                // Let the composer takes at max half of the available height.
                // The value will be different if the soft keyboard is displayed
                // or not.
                maxComposerHeightPx = (size.height * 0.5f).toInt()
            },
    ) {
        if (customWallpaperColor != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(customWallpaperColor)
            )
        } else if (customWallpaperUri != null) {
            AsyncImage(
                model = customWallpaperUri,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .then(wallpaperBlurModifier),
                contentScale = ContentScale.Crop,
            )
        } else {
            AsyncImage(
                // Setka: branded local wallpaper (logo pattern), no web download.
                model = if (useLightWallpaper) R.drawable.light_bg else R.drawable.dark_bg,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .then(wallpaperBlurModifier),
                contentScale = ContentScale.Crop,
                error = painterResource(
                    id = if (useLightWallpaper) R.drawable.light_bg else R.drawable.dark_bg
                ),
                placeholder = painterResource(
                    id = if (useLightWallpaper) R.drawable.light_bg else R.drawable.dark_bg
                ),
            )
        }
        val messageSelection = remember { io.element.android.features.messages.impl.timeline.components.SetkaMessageSelection() }
        androidx.activity.compose.BackHandler(enabled = messageSelection.active) { messageSelection.clear() }
        CompositionLocalProvider(
            io.element.android.features.messages.impl.timeline.components.LocalSetkaMessageSelection provides messageSelection,
            LocalSetkaSharedPackImporter provides { token ->
                state.composerState.eventSink(MessageComposerEvent.PreviewSetkaSharedPack(token))
            }
        ) {
            ExpandableBottomSheetLayout(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (showVideoNoteOverlay) Modifier.blur(16.dp) else Modifier),
                backgroundColor = composerContainerColor,
                content = {
                    Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.statusBars,
                topBar = {
                    if (state.timelineState.timelineMode is Timeline.Mode.Thread) {
                        ThreadTopBar(
                            roomName = state.roomName,
                            roomAvatarData = state.roomAvatar,
                            heroes = state.heroes,
                            isTombstoned = state.isTombstoned,
                            onBackClick = onBackClick,
                            backgroundColorOverride = topBarBackgroundColor,
                            contentColorOverride = topBarTextColor,
                        )
                    } else {
                        MessagesViewTopBar(
                            roomName = io.element.android.libraries.matrix.api.setka.SetkaContactNames.forRoom(state.roomId.value) ?: state.roomName,
                            roomAvatar = state.roomAvatar,
                            isTombstoned = state.isTombstoned,
                            heroes = state.heroes,
                            roomCallState = state.roomCallState,
                            dmUserIdentityState = state.dmUserVerificationState,
                            headerSubtitle = state.roomHeaderSubtitle,
                            dmUserStatusEmojiMxc = state.dmUserStatusEmojiMxc,
                            sharedHistoryIcon = state.topBarSharedHistoryIcon,
                            onBackClick = { hidingKeyboard { onBackClick() } },
                            onRoomDetailsClick = { hidingKeyboard { onRoomDetailsClick() } },
                            onJoinCallClick = onJoinCallClick,
                            onJoinAudioCallClick = onJoinAudioCallClick,
                            backgroundColorOverride = topBarBackgroundColor,
                            contentColorOverride = topBarTextColor,
                        )
                    }
                },
                content = { padding ->
                    Box(
                        modifier = Modifier
                            .padding(padding)
                            .consumeWindowInsets(padding)
                    ) {
                        MessagesViewContent(
                            state = state,
                            onContentClick = ::onContentClick,
                            onMessageLongClick = ::onMessageLongClick,
                            onUserDataClick = {
                                hidingKeyboard {
                                    state.eventSink(MessagesEvent.OnUserClicked(it))
                                }
                            },
                            onLinkClick = { link, customTab ->
                                if (customTab) {
                                    onLinkClick(link.url, true)
                                    // Do not check those links, they are internal link only
                                } else {
                                    state.linkState.eventSink(LinkEvent.OnLinkClick(link))
                                }
                            },
                            onReactionClick = ::onEmojiReactionClick,
                            onReactionLongClick = ::onEmojiReactionLongClick,
                            onMoreReactionsClick = ::onMoreReactionsClick,
                            onReadReceiptClick = { event ->
                                state.readReceiptBottomSheetState.eventSink(ReadReceiptBottomSheetEvent.EventSelected(event))
                            },
                            onSendLocationClick = onSendLocationClick,
                            onCreatePollClick = onCreatePollClick,
                            onSwipeToReply = { targetEvent ->
                                state.eventSink(MessagesEvent.HandleAction(TimelineItemAction.Reply, targetEvent))
                            },
                            forceJumpToBottomVisibility = forceJumpToBottomVisibility,
                            animationsEnabled = animationsEnabled,
                            onJoinCallClick = onJoinCallClick,
                            onViewAllPinnedMessagesClick = onViewAllPinnedMessagesClick,
                            knockRequestsBannerView = knockRequestsBannerView,
                        )

                        SuggestionsPickerView(
                            modifier = Modifier
                                .shadow(10.dp)
                                .background(ElementTheme.colors.bgCanvasDefault)
                                .align(Alignment.BottomStart)
                                .heightIn(max = 230.dp),
                            roomId = state.roomId,
                            roomName = state.roomName,
                            roomAvatarData = state.roomAvatar,
                            suggestions = state.composerState.suggestions,
                            onSelectSuggestion = {
                                state.composerState.eventSink(MessageComposerEvent.InsertSuggestion(it))
                            }
                        )
                    }
                },
                snackbarHost = {
                    SnackbarHost(
                        snackbarHostState,
                        modifier = Modifier.navigationBarsPadding()
                    )
                },
            )
            },
            bottomSheetContent = {
                androidx.compose.animation.AnimatedContent(
                    targetState = messageSelection.active,
                    transitionSpec = {
                        (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180)) +
                            androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(220)) { it / 3 })
                            .togetherWith(androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)))
                    },
                    label = "composerOrSelection",
                ) { selecting ->
                    if (selecting) {
                        SetkaSelectionBar(
                            count = messageSelection.selected.size,
                            onCancel = { messageSelection.clear() },
                            onDelete = {
                                val events = messageSelection.selected.toList()
                                messageSelection.clear()
                                events.forEach { onActionSelected(TimelineItemAction.Redact, it) }
                            },
                            onForward = {
                                val ids = messageSelection.selected.mapNotNull { it.eventId }
                                val first = messageSelection.selected.firstOrNull { it.eventId == ids.firstOrNull() }
                                io.element.android.features.forward.api.SetkaForwardQueue.set(ids)
                                messageSelection.clear()
                                if (first != null) onActionSelected(TimelineItemAction.Forward, first)
                            },
                        )
                    } else {
                        MessagesViewComposerBottomSheetContents(
                            state = state,
                            onLinkClick = { url, customTab -> onLinkClick(url, customTab) },
                            onRoomSuccessorClick = { roomId ->
                                state.timelineState.eventSink(TimelineEvent.NavigateToPredecessorOrSuccessorRoom(roomId = roomId))
                            },
                        )
                    }
                }
            },
            sheetDragHandle = @Composable { toggleAction ->
                if (state.composerState.showTextFormatting) {
                    val expandA11yLabel = stringResource(CommonStrings.a11y_expand_message_text_field)
                    val collapseA11yLabel = stringResource(CommonStrings.a11y_collapse_message_text_field)
                    BottomSheetDragHandle(
                        modifier = Modifier.semantics {
                            role = Role.Button
                            // Accessibility action to toggle the bottom sheet state
                            val label = when (expandableState.position) {
                                ExpandableBottomSheetLayoutState.Position.COLLAPSED, ExpandableBottomSheetLayoutState.Position.DRAGGING -> expandA11yLabel
                                ExpandableBottomSheetLayoutState.Position.EXPANDED -> collapseA11yLabel
                            }
                            onClick(label) {
                                toggleAction()
                                true
                            }
                        }
                    )
                } else {
                    LaunchedEffect(Unit) {
                        // Ensure that the bottom sheet is collapsed
                        if (expandableState.position == ExpandableBottomSheetLayoutState.Position.EXPANDED) {
                            toggleAction()
                        }
                    }
                }
            },
            isSwipeGestureEnabled = state.composerState.showTextFormatting,
            state = expandableState,
            sheetShape = if (state.composerState.showTextFormatting || state.composerState.suggestions.isNotEmpty()) {
                MaterialTheme.shapes.large
            } else {
                RectangleShape
            },
                maxBottomSheetContentHeight = maxComposerHeightPx.toDp(),
            )
        }

        if (showVideoNoteOverlay) {
            VideoNoteComposerOverlay(
                state = state.videoNoteComposerState,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    var endPollConfirmingEvent: TimelineItem.Event? by remember { mutableStateOf(null) }

    if (endPollConfirmingEvent != null) {
        ConfirmationDialog(
            content = stringResource(id = CommonStrings.common_poll_end_confirmation),
            onSubmitClick = {
                endPollConfirmingEvent?.let { event ->
                    onActionSelected(TimelineItemAction.EndPoll, event)
                }
                endPollConfirmingEvent = null
            },
            onDismiss = { endPollConfirmingEvent = null },
        )
    }

    ActionListView(
        state = state.actionListState,
        onSelectAction = { action: TimelineItemAction, event: TimelineItem.Event ->
            if (action == TimelineItemAction.EndPoll) {
                endPollConfirmingEvent = event
            } else {
                onActionSelected(action, event)
            }
        },
        onCustomReactionClick = { event ->
            state.customReactionState.eventSink(CustomReactionEvent.ShowCustomReactionSheet(event))
        },
        onEmojiReactionClick = ::onEmojiReactionClick,
        onVerifiedUserSendFailureClick = { event ->
            state.timelineState.eventSink(TimelineEvent.ComputeVerifiedUserSendFailure(event))
        },
    )

    if (state.composerState.setkaState.isSubscriptionDialogVisible) {
        SetkaPlusDialog(
            state = state.composerState.setkaState,
            onDismiss = { state.composerState.eventSink(MessageComposerEvent.HideSetkaPlusDialog) },
            onBuyPlan = { plan -> state.composerState.eventSink(MessageComposerEvent.BuySetkaPlan(plan)) },
            onDismissPaymentResult = { state.composerState.eventSink(MessageComposerEvent.DismissSetkaPlusPaymentResult) },
            onVoucherCodeChange = { code ->
                state.composerState.eventSink(MessageComposerEvent.SetkaVoucherCodeChanged(code))
            },
            onRedeemVoucher = { state.composerState.eventSink(MessageComposerEvent.RedeemSetkaVoucher) },
            onClearVoucherNotice = { state.composerState.eventSink(MessageComposerEvent.ClearSetkaVoucherNotice) },
        )
    }

    state.composerState.setkaState.sharedPackPreview?.let { previewState ->
        SetkaSharedPackPreviewSheet(
            state = previewState,
            onDismiss = { state.composerState.eventSink(MessageComposerEvent.DismissSetkaSharedPackPreview) },
            onApply = { state.composerState.eventSink(MessageComposerEvent.ApplySetkaSharedPackPreview) },
        )
    }

    state.composerState.setkaState.packEditorState?.let { editorState ->
        SetkaPackEditorDialog(
            state = state.composerState.setkaState,
            editorState = editorState,
            onDismiss = { state.composerState.eventSink(MessageComposerEvent.CloseSetkaPackEditor) },
            onSave = { name ->
                state.composerState.eventSink(
                    MessageComposerEvent.SaveSetkaPack(
                        kind = editorState.kind,
                        packId = editorState.packId,
                        name = name,
                    )
                )
            },
            onUploadToPack = { packId, kind ->
                state.composerState.eventSink(MessageComposerEvent.UploadSetkaMedia(packId, kind))
            },
            onSharePack = { packId ->
                state.composerState.eventSink(MessageComposerEvent.ShareSetkaPack(packId))
            },
            onDeletePack = { packId, packName ->
                state.composerState.eventSink(MessageComposerEvent.ConfirmDeleteSetkaPack(packId, packName))
            },
            onDeleteSticker = { packId, stickerId ->
                state.composerState.eventSink(MessageComposerEvent.DeleteSetkaSticker(packId, stickerId))
            },
            onSetEmoji = { packId, stickerId, emoji ->
                state.composerState.eventSink(MessageComposerEvent.SetSetkaStickerEmoji(packId, stickerId, emoji))
            },
        )
    }

    androidx.compose.runtime.SideEffect {
        io.element.android.features.messages.impl.messagecomposer.setka.SetkaStickerPacksCache.packs =
            state.composerState.setkaState.stickerPacksOnly
    }

    state.composerState.setkaState.stickerCropUri?.let { cropUri ->
        // Same full editor as for photos, locked to a square frame that shows what the sticker will contain.
        io.element.android.features.messages.impl.messagecomposer.legacygallery.SetkaPhotoEditor(
            source = cropUri,
            onDismiss = { state.composerState.eventSink(MessageComposerEvent.ConfirmSetkaStickerCrop(null)) },
            onDone = { result -> state.composerState.eventSink(MessageComposerEvent.ConfirmSetkaStickerCrop(result)) },
            stickerPacks = state.composerState.setkaState.stickerPacks,
            initialTool = 3,
            squareOnly = true,
        )
    }

    state.composerState.setkaState.deleteConfirmation?.let { deleteState ->
        ConfirmationDialog(
            title = stringResource(R.string.screen_room_setka_delete_pack_title),
            content = stringResource(R.string.screen_room_setka_delete_pack_message, deleteState.packName),
            onSubmitClick = {
                state.composerState.eventSink(MessageComposerEvent.DeleteSetkaPack(deleteState.packId))
            },
            onDismiss = { state.composerState.eventSink(MessageComposerEvent.DismissDeleteSetkaPack) },
        )
    }

    CustomReactionBottomSheet(
        state = state.customReactionState,
        customEmojiPacks = state.composerState.setkaState.emojiPacksOnly,
        onSelectEmoji = { uniqueId, key ->
            state.eventSink(MessagesEvent.ToggleReaction(key, uniqueId))
        }
    )

    ReactionSummaryView(state = state.reactionSummaryState)
    ReadReceiptBottomSheet(
        state = state.readReceiptBottomSheetState,
        onUserDataClick = onUserDataClick,
    )
    ReinviteDialog(state = state)
    LinkView(
        onLinkValid = { link ->
            onLinkClick(link.url, false)
        },
        state = state.linkState,
    )

    legacyGalleryPickerState?.let { pickerState ->
        // Telegram-like attach sheet: slides up over a dimmed chat.
        val sheetVisible = remember {
            androidx.compose.animation.core.MutableTransitionState(false).apply { targetState = true }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    onClick = { pickerState.eventSink(io.element.android.features.messages.impl.messagecomposer.legacygallery.LegacyGalleryPickerEvent.Dismiss) },
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visibleState = sheetVisible,
                enter = androidx.compose.animation.slideInVertically(
                    animationSpec = androidx.compose.animation.core.tween(260),
                ) { it },
            ) {
                LegacyGalleryPickerView(
                    state = pickerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.88f)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                )
            }
        }
    }
}

@Composable
private fun ReinviteDialog(state: MessagesState) {
    if (state.showReinvitePrompt) {
        ConfirmationDialog(
            title = stringResource(id = R.string.screen_room_invite_again_alert_title),
            content = stringResource(id = R.string.screen_room_invite_again_alert_message),
            cancelText = stringResource(id = CommonStrings.action_cancel),
            submitText = stringResource(id = CommonStrings.action_invite),
            onSubmitClick = { state.eventSink(MessagesEvent.InviteDialogDismissed(InviteDialogAction.Invite)) },
            onDismiss = { state.eventSink(MessagesEvent.InviteDialogDismissed(InviteDialogAction.Cancel)) }
        )
    }
}

@Composable
private fun MessagesViewContent(
    state: MessagesState,
    onContentClick: (TimelineItem.Event) -> Unit,
    onUserDataClick: (MatrixUser) -> Unit,
    onLinkClick: (Link, Boolean) -> Unit,
    onReactionClick: (key: String, TimelineItem.Event) -> Unit,
    onReactionLongClick: (key: String, TimelineItem.Event) -> Unit,
    onMoreReactionsClick: (TimelineItem.Event) -> Unit,
    onReadReceiptClick: (TimelineItem.Event) -> Unit,
    onMessageLongClick: (TimelineItem.Event) -> Unit,
    onSendLocationClick: () -> Unit,
    onCreatePollClick: () -> Unit,
    onJoinCallClick: () -> Unit,
    onViewAllPinnedMessagesClick: () -> Unit,
    forceJumpToBottomVisibility: Boolean,
    animationsEnabled: Boolean,
    onSwipeToReply: (TimelineItem.Event) -> Unit,
    modifier: Modifier = Modifier,
    knockRequestsBannerView: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        AttachmentsBottomSheet(
            modifier = Modifier.zIndex(3f),
            state = state.composerState,
            onSendLocationClick = onSendLocationClick,
            onCreatePollClick = onCreatePollClick,
            enableTextFormatting = state.enableTextFormatting,
        )

        if (state.voiceMessageComposerState.showPermissionRationaleDialog) {
            VoiceMessagePermissionRationaleDialog(
                onContinue = {
                    state.voiceMessageComposerState.eventSink(VoiceMessageComposerEvent.AcceptPermissionRationale)
                },
                onDismiss = {
                    state.voiceMessageComposerState.eventSink(VoiceMessageComposerEvent.DismissPermissionsRationale)
                },
                appName = state.appName
            )
        }
        if (state.voiceMessageComposerState.showSendFailureDialog) {
            VoiceMessageSendingFailedDialog(
                onDismiss = { state.voiceMessageComposerState.eventSink(VoiceMessageComposerEvent.DismissSendFailureDialog) },
            )
        }
        if (state.videoNoteComposerState.showSendFailureDialog) {
            VoiceMessageSendingFailedDialog(
                onDismiss = { state.videoNoteComposerState.eventSink(VideoNoteComposerEvent.DismissSendFailureDialog) },
            )
        }

        Box {
            val scrollBehavior = PinnedMessagesBannerViewDefaults.rememberScrollBehavior(
                pinnedMessagesCount = (state.pinnedMessagesBannerState as? PinnedMessagesBannerState.Visible)?.pinnedMessagesCount() ?: 0,
            )
            CompositionLocalProvider(
                LocalRoomMediaPlaybackCoordinator provides state.roomMediaPlaybackCoordinator,
                LocalRoomId provides state.roomId,
                LocalSetkaEmojiPackPreviewHandler provides { mxcUrl ->
                    state.composerState.eventSink(MessageComposerEvent.PreviewSetkaEmojiPack(mxcUrl))
                },
            ) {
            TimelineView(
                state = state.timelineState,
                timelineProtectionState = state.timelineProtectionState,
                onUserDataClick = onUserDataClick,
                onLinkClick = { link -> onLinkClick(link, false) },
                onContentClick = onContentClick,
                onMessageLongClick = onMessageLongClick,
                onSwipeToReply = onSwipeToReply,
                onReactionClick = onReactionClick,
                onReactionLongClick = onReactionLongClick,
                onMoreReactionsClick = onMoreReactionsClick,
                onReadReceiptClick = onReadReceiptClick,
                forceJumpToBottomVisibility = forceJumpToBottomVisibility,
                onJoinCallClick = onJoinCallClick,
                nestedScrollConnection = scrollBehavior.nestedScrollConnection,
            )

            if (state.timelineState.timelineMode !is Timeline.Mode.Thread) {
                AnimatedVisibility(
                    visible = state.pinnedMessagesBannerState is PinnedMessagesBannerState.Visible && scrollBehavior.isVisible,
                    enter = if (animationsEnabled) expandVertically() else EnterTransition.None,
                    exit = if (animationsEnabled) shrinkVertically() else ExitTransition.None,
                ) {
                    fun focusOnPinnedEvent(eventId: EventId) {
                        state.timelineState.eventSink(
                            TimelineEvent.FocusOnEvent(eventId = eventId, debounce = FOCUS_ON_PINNED_EVENT_DEBOUNCE_DURATION_IN_MILLIS.milliseconds)
                        )
                    }
                    PinnedMessagesBannerView(
                        state = state.pinnedMessagesBannerState,
                        onClick = ::focusOnPinnedEvent,
                        onViewAllClick = onViewAllPinnedMessagesClick,
                    )
                }
                knockRequestsBannerView()
            }
            }
            val ongoingCall = state.roomCallState as? io.element.android.features.roomcall.api.RoomCallState.OnGoing
            val callBannerText = when {
                ongoingCall == null -> null
                ongoingCall.isUserLocallyInTheCall -> "Вернуться в звонок"
                ongoingCall.canJoinCall -> "Идёт звонок · Присоединиться"
                else -> null
            }
            var lastCallBannerText by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
            if (callBannerText != null) lastCallBannerText = callBannerText
            // Slides down from the top like the "No network" bar.
            androidx.compose.animation.AnimatedVisibility(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 64.dp),
                visible = callBannerText != null,
                enter = androidx.compose.animation.slideInVertically(
                    animationSpec = androidx.compose.animation.core.spring(stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow),
                ) { -it } + androidx.compose.animation.fadeIn(),
                exit = androidx.compose.animation.slideOutVertically { -it } + androidx.compose.animation.fadeOut(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                        .background(Color(0xFF2EAD5A))
                        .clickable(onClick = onJoinCallClick)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = CompoundIcons.VoiceCallSolid(),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = lastCallBannerText,
                        color = Color.White,
                        style = ElementTheme.typography.fontBodyMdMedium,
                    )
                }
            }
        }
    }
}

private fun composerVisibleForRoom(state: MessagesState): Boolean {
    if (state.isSetkaChannel) {
        return when (state.timelineState.timelineMode) {
            is Timeline.Mode.Thread -> true
            else -> state.canPostToSetkaChannelFeed
        }
    }
    return state.userEventPermissions.canSendMessage
}

@Composable
private fun MessagesViewComposerBottomSheetContents(
    state: MessagesState,
    onRoomSuccessorClick: (RoomId) -> Unit,
    onLinkClick: (String, Boolean) -> Unit,
) {
    when {
        state.successorRoom != null -> {
            Column(modifier = Modifier.fillMaxWidth()) {
                SuccessorRoomBanner(roomSuccessor = state.successorRoom, onRoomSuccessorClick = onRoomSuccessorClick)
            }
        }
        composerVisibleForRoom(state) -> {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Do not show the identity change if user is composing a Rich message or is seeing suggestion(s).
                if (state.composerState.suggestions.isEmpty() &&
                    state.composerState.textEditorState is TextEditorState.Markdown) {
                    IdentityChangeStateView(
                        state = state.identityChangeState,
                        onLinkClick = onLinkClick,
                    )
                }
                val verificationViolation = state.identityChangeState.roomMemberIdentityStateChanges.firstOrNull {
                    it.identityState == IdentityState.VerificationViolation
                }
                if (verificationViolation != null) {
                    DisabledComposerView(modifier = Modifier.fillMaxWidth())
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        val composerEmojiRenderer = io.element.android.features.messages.impl.messagecomposer.setka.rememberComposerEmojiRenderer(
                            state.composerState.setkaState.emojiPacksOnly
                        )
                        androidx.compose.runtime.CompositionLocalProvider(
                            io.element.android.libraries.textcomposer.components.markdown.LocalComposerEmoji provides composerEmojiRenderer
                        ) {
                            MessageComposerView(
                                state = state.composerState,
                                voiceMessageState = state.voiceMessageComposerState,
                                videoNoteState = state.videoNoteComposerState,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        var pickerSearchFocused by remember { mutableStateOf(false) }
                        SetkaPickerKeyboardSync(
                            pickerVisible = state.composerState.setkaState.isStickerPickerVisible,
                            searchFocused = pickerSearchFocused,
                            onHidePicker = { state.composerState.eventSink(MessageComposerEvent.HideSetkaStickerPicker) },
                        )
                        AnimatedVisibility(
                            visible = state.composerState.setkaState.isStickerPickerVisible,
                            enter = expandVertically(
                                animationSpec = androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                                expandFrom = androidx.compose.ui.Alignment.Top,
                            ) + androidx.compose.animation.slideInVertically(
                                animationSpec = androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                                initialOffsetY = { it },
                            ),
                            exit = shrinkVertically(
                                animationSpec = androidx.compose.animation.core.tween(220, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                                shrinkTowards = androidx.compose.ui.Alignment.Top,
                            ) + androidx.compose.animation.slideOutVertically(
                                animationSpec = androidx.compose.animation.core.tween(220, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                                targetOffsetY = { it },
                            ),
                        ) {
                            SetkaInlinePickerPanel(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 292.dp, max = 340.dp),
                                state = state.composerState.setkaState,
                                onSearchFocusChanged = { pickerSearchFocused = it },
                                onDismiss = { state.composerState.eventSink(MessageComposerEvent.HideSetkaStickerPicker) },
                                onSendSticker = { sticker ->
                                    state.composerState.eventSink(MessageComposerEvent.SendSetkaSticker(sticker))
                                },
                                onInsertEmoji = { text ->
                                    state.composerState.eventSink(MessageComposerEvent.InsertInlineText(text))
                                },
                                onOpenPackEditor = { kind, packId ->
                                    state.composerState.eventSink(MessageComposerEvent.OpenSetkaPackEditor(kind, packId))
                                },
                                onOpenSubscription = {
                                    state.composerState.eventSink(MessageComposerEvent.ShowSetkaPlusDialog)
                                },
                                onSharePack = { packId ->
                                    state.composerState.eventSink(MessageComposerEvent.ShareSetkaPack(packId))
                                },
                            )
                        }
                    }
                }
            }
        }
        state.isSetkaChannel && state.timelineState.timelineMode !is Timeline.Mode.Thread -> {
            ChannelSubscriberBottomBar(
                isJoined = state.isSetkaChannelJoined,
                notificationsMuted = state.channelNotificationsMuted,
                enabled = !state.channelNotificationToggleInProgress && !state.channelJoinInProgress,
                onJoin = { state.eventSink(MessagesEvent.JoinSetkaChannel) },
                onToggleNotifications = { state.eventSink(MessagesEvent.ToggleChannelNotifications) },
            )
        }
        else -> {
            Column(modifier = Modifier.fillMaxWidth()) {
                CantSendMessageBanner()
            }
        }
    }
}

@Composable
private fun SetkaSelectionBar(
    count: Int,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onForward: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onCancel) {
            Icon(imageVector = CompoundIcons.Close(), contentDescription = stringResource(CommonStrings.action_cancel))
        }
        Text(
            text = count.toString(),
            style = ElementTheme.typography.fontBodyLgMedium,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        androidx.compose.foundation.layout.Spacer(modifier = Modifier.weight(1f))
        androidx.compose.material3.TextButton(onClick = onDelete) {
            Icon(imageVector = CompoundIcons.Delete(), contentDescription = null, tint = ElementTheme.colors.textCriticalPrimary)
            Text(
                text = stringResource(CommonStrings.action_remove),
                color = ElementTheme.colors.textCriticalPrimary,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
        androidx.compose.material3.TextButton(onClick = onForward) {
            Icon(imageVector = CompoundIcons.Forward(), contentDescription = null)
            Text(
                text = stringResource(CommonStrings.action_forward),
                modifier = Modifier.padding(start = 6.dp),
            )
        }
    }
}

@Composable
private fun CantSendMessageBanner() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ElementTheme.colors.bgSubtleSecondary)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(id = R.string.screen_room_timeline_no_permission_to_post),
            color = ElementTheme.colors.textSecondary,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            fontStyle = FontStyle.Italic,
        )
    }
}

@Composable
private fun SuccessorRoomBanner(
    roomSuccessor: SuccessorRoom,
    onRoomSuccessorClick: (RoomId) -> Unit,
    modifier: Modifier = Modifier,
) {
    ComposerAlertMolecule(
        avatar = null,
        content = stringResource(R.string.screen_room_timeline_tombstoned_room_message).toAnnotatedString(),
        onSubmitClick = { onRoomSuccessorClick(roomSuccessor.roomId) },
        modifier = modifier,
        submitText = stringResource(R.string.screen_room_timeline_tombstoned_room_action)
    )
}

@PreviewsDayNight
@Composable
internal fun MessagesViewPreview(@PreviewParameter(MessagesStateProvider::class) state: MessagesState) = ElementPreview {
    MessagesView(
        state = state,
        onBackClick = {},
        onRoomDetailsClick = {},
        onEventContentClick = { _, _ -> false },
        onUserDataClick = {},
        onLinkClick = { _, _ -> },
        onSendLocationClick = {},
        onCreatePollClick = {},
        onJoinCallClick = {},
        onViewAllPinnedMessagesClick = { },
        forceJumpToBottomVisibility = true,
        knockRequestsBannerView = {},
    )
}

@Preview
@Composable
internal fun MessagesViewA11yPreview() = ElementPreview {
    val content = aTimelineItemTextContent(
        body = "A message content"
    )
    MessagesView(
        state = aMessagesState(
            roomName = "A DM with a very looong name",
            dmUserVerificationState = IdentityState.VerificationViolation,
            timelineState = aTimelineState(
                timelineItems = persistentListOf(
                    // 1 items with isMine = false
                    aTimelineItemEvent(
                        isMine = false,
                        content = content,
                        groupPosition = TimelineItemGroupPosition.None,
                        sendState = LocalEventSendState.Failed.Unknown("Message failed to send"),
                    ),
                    // A state event on top of it
                    aTimelineItemEvent(
                        isMine = false,
                        content = aTimelineItemStateEventContent(),
                        groupPosition = TimelineItemGroupPosition.None
                    ),
                    // 1 item with isMine = true
                    aTimelineItemEvent(
                        isMine = true,
                        content = content,
                        groupPosition = TimelineItemGroupPosition.None
                    ),
                    // A grouped event on top of it
                    aGroupedEvents(),
                    // A day separator
                    aTimelineItemDaySeparator(),
                ),
                // Render a focused event for an event with sender information displayed
                focusedEventIndex = 2,
            )
        ),
        onBackClick = {},
        onRoomDetailsClick = {},
        onEventContentClick = { _, _ -> false },
        onUserDataClick = {},
        onLinkClick = { _, _ -> },
        onSendLocationClick = {},
        onCreatePollClick = {},
        onJoinCallClick = {},
        onViewAllPinnedMessagesClick = { },
        forceJumpToBottomVisibility = true,
        knockRequestsBannerView = {},
    )
}

/** Picker and keyboard are mutually exclusive: opening the picker hides the keyboard, showing the keyboard closes the picker. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun SetkaPickerKeyboardSync(
    pickerVisible: Boolean,
    searchFocused: Boolean,
    onHidePicker: () -> Unit,
) {
    val imeVisible = androidx.compose.foundation.layout.WindowInsets.isImeVisible
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val currentHide by androidx.compose.runtime.rememberUpdatedState(onHidePicker)
    val currentPickerVisible by androidx.compose.runtime.rememberUpdatedState(pickerVisible)
    val currentSearchFocused by androidx.compose.runtime.rememberUpdatedState(searchFocused)
    LaunchedEffect(imeVisible) {
        if (imeVisible && currentPickerVisible && !currentSearchFocused) currentHide()
    }
    LaunchedEffect(pickerVisible) {
        if (pickerVisible && !currentSearchFocused) keyboard?.hide()
    }
}
