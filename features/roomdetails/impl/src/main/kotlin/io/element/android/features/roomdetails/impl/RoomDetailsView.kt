/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.roomdetails.impl

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import im.vector.app.features.analytics.plan.Interaction
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.roomcall.api.hasPermissionToJoin
import io.element.android.features.roomdetails.impl.channel.SetkaChannelAboutSection
import io.element.android.features.userprofile.api.UserProfileState
import io.element.android.features.userprofile.api.UserProfileVerificationState
import io.element.android.features.userprofile.shared.UserProfileHeaderSection
import io.element.android.features.userprofile.shared.blockuser.BlockUserDialogs
import io.element.android.features.userprofile.shared.blockuser.BlockUserSection
import io.element.android.libraries.androidutils.system.copyToClipboard
import io.element.android.libraries.architecture.coverage.ExcludeFromCoverage
import io.element.android.libraries.designsystem.atomic.atoms.MatrixBadgeAtom
import io.element.android.libraries.designsystem.atomic.molecules.MatrixBadgeRowMolecule
import io.element.android.libraries.designsystem.components.ClickableLinkText
import io.element.android.libraries.designsystem.components.avatar.Avatar
import io.element.android.libraries.designsystem.components.avatar.AvatarData
import io.element.android.libraries.designsystem.components.avatar.AvatarSize
import io.element.android.libraries.designsystem.components.avatar.AvatarType
import io.element.android.libraries.designsystem.components.avatar.DmAvatars
import io.element.android.libraries.designsystem.components.button.BackButton
import io.element.android.libraries.designsystem.components.button.MainActionButton
import io.element.android.libraries.designsystem.components.list.ListItemContent
import io.element.android.libraries.designsystem.components.preferences.PreferenceCategory
import io.element.android.libraries.designsystem.components.preferences.PreferenceSwitch
import io.element.android.libraries.designsystem.modifiers.niceClickable
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.ElementPreviewDark
import io.element.android.libraries.designsystem.preview.ElementPreviewLight
import io.element.android.libraries.designsystem.preview.PreviewWithLargeHeight
import io.element.android.libraries.designsystem.theme.components.CircularProgressIndicator
import io.element.android.libraries.designsystem.theme.components.DropdownMenu
import io.element.android.libraries.designsystem.theme.components.DropdownMenuItem
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.IconButton
import io.element.android.libraries.designsystem.theme.components.IconSource
import io.element.android.libraries.designsystem.theme.components.ListItem
import io.element.android.libraries.designsystem.theme.components.ListItemStyle
import io.element.android.libraries.designsystem.theme.components.Scaffold
import io.element.android.libraries.designsystem.theme.components.Surface
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.theme.components.TopAppBar
import io.element.android.libraries.designsystem.utils.snackbar.SnackbarHost
import io.element.android.libraries.designsystem.utils.snackbar.rememberSnackbarHostState
import io.element.android.libraries.matrix.api.core.RoomAlias
import io.element.android.libraries.preferences.api.store.RoomWallpaperStyles
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.api.room.RoomMember
import io.element.android.libraries.matrix.api.room.RoomNotificationMode
import io.element.android.libraries.matrix.api.room.getBestName
import io.element.android.libraries.matrix.api.user.MatrixUser
import io.element.android.libraries.matrix.ui.model.getAvatarData
import io.element.android.libraries.testtags.TestTags
import io.element.android.libraries.testtags.testTag
import io.element.android.libraries.ui.strings.CommonStrings
import io.element.android.services.analytics.compose.LocalAnalyticsService
import io.element.android.services.analyticsproviders.api.trackers.captureInteraction
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

@Composable
fun RoomDetailsView(
    state: RoomDetailsState,
    goBack: () -> Unit,
    onActionClick: (RoomDetailsAction) -> Unit,
    onShareRoom: () -> Unit,
    openRoomMemberList: () -> Unit,
    openRoomNotificationSettings: () -> Unit,
    invitePeople: () -> Unit,
    openAvatarPreview: (name: String, url: String) -> Unit,
    openPollHistory: () -> Unit,
    openMediaGallery: () -> Unit,
    openAdminSettings: () -> Unit,
    onJoinCallClick: () -> Unit,
    onJoinAudioCallClick: () -> Unit = {},
    onPinnedMessagesClick: () -> Unit,
    onKnockRequestsClick: () -> Unit,
    onSecurityAndPrivacyClick: () -> Unit,
    onEditChannelClick: () -> Unit,
    onProfileClick: (UserId) -> Unit,
    onReportRoomClick: () -> Unit,
    modifier: Modifier = Modifier,
    leaveRoomView: @Composable () -> Unit,
) {
    val snackbarHostState = rememberSnackbarHostState(snackbarMessage = state.snackbarMessage)
    var showWallpaperMenu by remember { mutableStateOf(false) }
    var showContactEditor by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val customWallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                state.eventSink(RoomDetailsEvent.SetWallpaper(RoomWallpaperStyles.toCustomStyle(uri.toString())))
            }
        }
    )
    if (showContactEditor) {
        RoomContactEditor(
            roomId = state.roomId.value,
            avatarUrl = state.roomAvatarUrl,
            initialName = state.roomName,
            initialPhone = state.contactPhone,
            initialEmail = state.contactEmail,
            isEdit = state.isInContacts,
            onSave = { name, email, phone -> state.eventSink(RoomDetailsEvent.SaveContact(name, email, phone)) },
            onDismiss = { showContactEditor = false },
        )
    }
    Scaffold(
        modifier = modifier,
        topBar = {
            RoomDetailsTopBar(
                goBack = goBack,
                showEdit = state.canEdit && !state.isSetkaChannel,
                showEditContact = state.canToggleContact && state.isInContacts && !state.isSetkaChannel,
                onEditContact = { showContactEditor = true },
                onActionClick = onActionClick
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .consumeWindowInsets(padding)
        ) {
            leaveRoomView()

            when (state.roomType) {
                RoomDetailsType.Room -> {
                    RoomHeaderSection(
                        avatarUrl = state.roomAvatarUrl,
                        roomId = state.roomId,
                        roomName = state.roomName,
                        roomAlias = state.roomAlias,
                        heroes = state.heroes,
                        isTombstoned = state.isTombstoned,
                        openAvatarPreview = { avatarUrl ->
                            openAvatarPreview(state.roomName, avatarUrl)
                        },
                        onSubtitleClick = { subtitle ->
                            state.eventSink(RoomDetailsEvent.CopyToClipboard(subtitle))
                        }
                    )
                }
                is RoomDetailsType.Dm -> {
                    state.roomMemberDetailsState?.let { dmMemberDetails ->
                        DmMergedProfileSection(
                            displayName = state.roomName,
                            state = dmMemberDetails,
                            openAvatarPreview = { name, avatarUrl ->
                                openAvatarPreview(name, avatarUrl)
                            },
                            onCopyValue = { value ->
                                state.eventSink(RoomDetailsEvent.CopyToClipboard(value))
                            }
                        )
                    } ?: DmHeaderSection(
                        me = state.roomType.me,
                        otherMember = state.roomType.otherMember,
                        roomName = state.roomName,
                        openAvatarPreview = { name, avatarUrl ->
                            openAvatarPreview(name, avatarUrl)
                        },
                        onSubtitleClick = { subtitle ->
                            state.eventSink(RoomDetailsEvent.CopyToClipboard(subtitle))
                        }
                    )
                }
            }
            BadgeList(
                roomBadge = state.roomBadges,
                verificationState = state.roomMemberDetailsState?.verificationState,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Spacer(Modifier.height(32.dp))
            MainActionsSection(
                state = state,
                onShareRoom = onShareRoom,
                onInvitePeople = invitePeople,
                onCall = onJoinCallClick,
                onAudioCall = onJoinAudioCallClick,
            )
            Spacer(Modifier.height(12.dp))

            if (state.isSetkaChannel && state.roomType is RoomDetailsType.Room) {
                if (state.roomTopic !is RoomTopicState.Hidden) {
                    SetkaChannelAboutSection(
                        roomTopic = state.roomTopic,
                        memberCount = state.memberCount,
                        onActionClick = onActionClick,
                    )
                }
            } else if (state.roomTopic !is RoomTopicState.Hidden) {
                TopicSection(
                    roomTopic = state.roomTopic,
                    onActionClick = onActionClick,
                )
            }

            PreferenceCategory {
                if (state.roomNotificationSettings != null) {
                    NotificationItem(
                        isDefaultMode = state.roomNotificationSettings.isDefault,
                        openRoomNotificationSettings = openRoomNotificationSettings
                    )
                }

                FavoriteItem(
                    isFavorite = state.isFavorite,
                    onFavoriteChanges = {
                        state.eventSink(RoomDetailsEvent.SetFavorite(it))
                    }
                )

                if (state.canToggleContact) {
                    ContactItem(
                        isInContacts = state.isInContacts,
                        onClick = {
                            if (state.isInContacts) state.eventSink(RoomDetailsEvent.ToggleContact) else showContactEditor = true
                        }
                    )
                }

                if (!state.isSetkaChannel) {
                    WallpaperItem(
                        wallpaperStyle = state.roomWallpaperStyle,
                        onClick = { showWallpaperMenu = true },
                    )
                    DropdownMenu(
                        expanded = showWallpaperMenu,
                        onDismissRequest = { showWallpaperMenu = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.screen_room_details_wallpaper_auto)) },
                            onClick = {
                                showWallpaperMenu = false
                                state.eventSink(RoomDetailsEvent.SetWallpaper(RoomWallpaperStyles.AUTO))
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.screen_room_details_wallpaper_light)) },
                            onClick = {
                                showWallpaperMenu = false
                                state.eventSink(RoomDetailsEvent.SetWallpaper(RoomWallpaperStyles.LIGHT))
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.screen_room_details_wallpaper_dark)) },
                            onClick = {
                                showWallpaperMenu = false
                                state.eventSink(RoomDetailsEvent.SetWallpaper(RoomWallpaperStyles.DARK))
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.screen_room_details_wallpaper_custom)) },
                            onClick = {
                                showWallpaperMenu = false
                                customWallpaperPicker.launch(arrayOf("image/*"))
                            },
                        )
                    }
                }

                if (state.canEdit && state.isSetkaChannel) {
                    EditChannelItem(
                        onClick = onEditChannelClick,
                    )
                }

                if (state.canShowSecurityAndPrivacy) {
                    SecurityAndPrivacyItem(
                        onClick = onSecurityAndPrivacyClick
                    )
                }

                if (state.roomType !is RoomDetailsType.Dm) {
                    state.roomMemberDetailsState?.let { dmMemberDetails ->
                    ProfileItem(
                        verificationState = dmMemberDetails.verificationState,
                        onClick = { onProfileClick(dmMemberDetails.userId) }
                    )
                    }
                }
            }

            if (state.roomType is RoomDetailsType.Room) {
                PreferenceCategory {
                    MembersItem(
                        memberCount = state.memberCount,
                        hasVerificationViolations = state.hasMemberVerificationViolations,
                        openRoomMemberList = openRoomMemberList,
                    )
                    if (state.canShowKnockRequests) {
                        KnockRequestsItem(
                            knockRequestsCount = state.knockRequestsCount,
                            onKnockRequestsClick = onKnockRequestsClick
                        )
                    }
                    if (state.displayRolesAndPermissionsSettings) {
                        ListItem(
                            headlineContent = { Text(stringResource(R.string.screen_room_details_roles_and_permissions)) },
                            leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Admin())),
                            onClick = openAdminSettings,
                        )
                    }
                }
            }

            PreferenceCategory {
                PinnedMessagesItem(
                    pinnedMessagesCount = state.pinnedMessagesCount,
                    onPinnedMessagesClick = onPinnedMessagesClick
                )
                if (!state.isSetkaChannel) {
                    PollsItem(
                        openPollHistory = openPollHistory
                    )
                }
            }
            // Telegram-like shared content tabs: both open the room media browser (media / files).
            androidx.compose.foundation.layout.Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    CompoundIcons.Image() to "Медиа",
                    CompoundIcons.Attachment() to "Файлы",
                ).forEach { (icon, label) ->
                    androidx.compose.foundation.layout.Column(
                        modifier = Modifier
                            .weight(1f)
                            .androidx_clipTile()
                            .androidx_clickableTile(openMediaGallery)
                            .padding(vertical = 14.dp),
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = ElementTheme.colors.iconAccentPrimary,
                        )
                        Text(
                            text = label,
                            color = ElementTheme.colors.textPrimary,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }

            if (state.roomType is RoomDetailsType.Dm && state.roomMemberDetailsState != null) {
                val roomMemberState = state.roomMemberDetailsState
                BlockUserSection(roomMemberState)
                BlockUserDialogs(roomMemberState)
            }

            OtherActionsSection(
                canReportRoom = state.canReportRoom,
                onReportRoomClick = onReportRoomClick,
                onLeaveRoomClick = { state.eventSink(RoomDetailsEvent.LeaveRoom(needsConfirmation = true)) }
            )

            if (state.showDebugInfo && !state.isSetkaChannel) {
                DebugInfoSection(
                    roomId = state.roomId,
                    roomVersion = state.roomVersion,
                )
            }
        }
    }
}

@Composable
private fun KnockRequestsItem(knockRequestsCount: Int?, onKnockRequestsClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.screen_room_details_requests_to_join_title)) },
        leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.AskToJoin())),
        trailingContent = if (knockRequestsCount == null || knockRequestsCount == 0) {
            null
        } else {
            ListItemContent.Counter(knockRequestsCount)
        },
        onClick = onKnockRequestsClick,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoomDetailsTopBar(
    goBack: () -> Unit,
    onActionClick: (RoomDetailsAction) -> Unit,
    showEdit: Boolean,
    showEditContact: Boolean = false,
    onEditContact: () -> Unit = {},
) {
    var showMenu by remember { mutableStateOf(false) }

    TopAppBar(
        title = { },
        navigationIcon = { BackButton(onClick = goBack) },
        actions = {
            if (showEdit || showEditContact) {
                IconButton(onClick = { showMenu = !showMenu }) {
                    Icon(CompoundIcons.OverflowVertical(), stringResource(id = CommonStrings.a11y_user_menu))
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                ) {
                    if (showEditContact) {
                        DropdownMenuItem(
                            text = { Text("Изменить контакт") },
                            onClick = {
                                showMenu = false
                                onEditContact()
                            },
                        )
                    }
                    if (showEdit) DropdownMenuItem(
                        text = { Text(stringResource(id = CommonStrings.action_edit)) },
                        onClick = {
                            // Explicitly close the menu before handling the action, as otherwise it stays open during the
                            // transition and renders really badly.
                            showMenu = false
                            onActionClick(RoomDetailsAction.Edit)
                        },
                    )
                }
            }
        },
    )
}

@Composable
private fun MainActionsSection(
    state: RoomDetailsState,
    onShareRoom: () -> Unit,
    onInvitePeople: () -> Unit,
    onCall: () -> Unit,
    onAudioCall: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        state.roomNotificationSettings?.let { roomNotificationSettings ->
            if (roomNotificationSettings.mode == RoomNotificationMode.MUTE) {
                MainActionButton(
                modifier = Modifier.weight(1f),
                    title = stringResource(CommonStrings.common_unmute),
                    imageVector = CompoundIcons.NotificationsOff(),
                    onClick = {
                        state.eventSink(RoomDetailsEvent.UnmuteNotification)
                    },
                )
            } else {
                MainActionButton(
                modifier = Modifier.weight(1f),
                    title = stringResource(CommonStrings.common_mute),
                    imageVector = CompoundIcons.Notifications(),
                    onClick = {
                        state.eventSink(RoomDetailsEvent.MuteNotification)
                    },
                )
            }
        }
        if (state.roomCallState.hasPermissionToJoin()) {
            if (!state.isSetkaChannel) {
                MainActionButton(
                modifier = Modifier.weight(1f),
                    title = stringResource(CommonStrings.action_audio_call),
                    imageVector = CompoundIcons.VoiceCallSolid(),
                    onClick = onAudioCall,
                )
            }
            MainActionButton(
                modifier = Modifier.weight(1f),
                title = stringResource(CommonStrings.action_call),
                imageVector = CompoundIcons.VideoCall(),
                onClick = onCall,
            )
        }
        if (state.roomType is RoomDetailsType.Room) {
            if (state.canInvite) {
                MainActionButton(
                modifier = Modifier.weight(1f),
                    title = stringResource(CommonStrings.action_invite),
                    imageVector = CompoundIcons.UserAdd(),
                    onClick = onInvitePeople,
                )
            }
            // Share CTA should be hidden for DMs
            MainActionButton(
                modifier = Modifier.weight(1f),
                title = stringResource(CommonStrings.action_share),
                imageVector = CompoundIcons.ShareAndroid(),
                onClick = onShareRoom
            )
        }
    }
}

@Composable
private fun RoomHeaderSection(
    avatarUrl: String?,
    roomId: RoomId,
    roomName: String,
    roomAlias: RoomAlias?,
    heroes: ImmutableList<MatrixUser>,
    isTombstoned: Boolean,
    openAvatarPreview: (url: String) -> Unit,
    onSubtitleClick: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Avatar(
            avatarData = AvatarData(roomId.value, roomName, avatarUrl, AvatarSize.RoomDetailsHeader),
            avatarType = AvatarType.Room(
                heroes = heroes.map { user ->
                    user.getAvatarData(size = AvatarSize.RoomDetailsHeader)
                }.toImmutableList(),
                isTombstoned = isTombstoned,
            ),
            contentDescription = stringResource(CommonStrings.a11y_room_avatar),
            modifier = Modifier
                .clickable(
                    enabled = avatarUrl != null,
                    onClickLabel = stringResource(CommonStrings.action_view),
                ) {
                    openAvatarPreview(avatarUrl!!)
                }
                .testTag(TestTags.roomDetailAvatar)
        )
        TitleAndSubtitle(
            title = roomName,
            subtitle = roomAlias?.value,
            onSubtitleClick = onSubtitleClick,
        )
    }
}

@Composable
private fun DmHeaderSection(
    me: RoomMember,
    otherMember: RoomMember,
    roomName: String,
    openAvatarPreview: (name: String, url: String) -> Unit,
    onSubtitleClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DmAvatars(
            userAvatarData = me.getAvatarData(size = AvatarSize.DmCluster),
            otherUserAvatarData = otherMember.getAvatarData(size = AvatarSize.DmCluster),
            openAvatarPreview = { url -> openAvatarPreview(me.getBestName(), url) },
            openOtherAvatarPreview = { url -> openAvatarPreview(roomName, url) },
        )
        TitleAndSubtitle(
            title = roomName,
            subtitle = otherMember.userId.value,
            onSubtitleClick = onSubtitleClick,
        )
    }
}

@Composable
private fun DmMergedProfileSection(
    displayName: String,
    state: UserProfileState,
    openAvatarPreview: (name: String, url: String) -> Unit,
    onCopyValue: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resolvedName = displayName.ifBlank { state.userName ?: state.userId.value }
    Column(modifier = modifier.fillMaxWidth()) {
        UserProfileHeaderSection(
            avatarUrl = state.avatarUrl,
            userId = state.userId,
            userName = resolvedName,
            bio = state.bio,
            profileColorHex = state.profileColorHex,
            badgeEmojiMxcUrl = state.badgeEmojiMxcUrl,
            statusEmojiMxcUrl = state.statusEmojiMxcUrl,
            profileBackgroundMxcUrl = state.profileBackgroundMxcUrl,
            lastSeenText = state.lastSeenText,
            verificationState = UserProfileVerificationState.UNKNOWN,
            openAvatarPreview = { avatarUrl ->
                openAvatarPreview(resolvedName, avatarUrl)
            },
            onUserIdClick = { onCopyValue(state.userId.value) },
            withdrawVerificationClick = {},
        )
        PreferenceCategory(title = "Информация", showTopDivider = false) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
                color = ElementTheme.colors.bgSubtleSecondary,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    DmProfileInfoRow(
                        label = "Имя пользователя",
                        value = state.userId.value,
                        onClick = { onCopyValue(state.userId.value) },
                    )
                    state.phone?.takeIf { it.isNotBlank() }?.let { phone ->
                        ProfileInfoDivider()
                        DmProfileInfoRow(
                            label = "Телефон",
                            value = phone,
                            onClick = { onCopyValue(phone) },
                        )
                    }
                    state.email?.takeIf { it.isNotBlank() }?.let { email ->
                        ProfileInfoDivider()
                        DmProfileInfoRow(
                            label = "Почта",
                            value = email,
                            onClick = { onCopyValue(email) },
                        )
                    }
                    state.lastSeenText?.takeIf { it.isNotBlank() }?.let { lastSeen ->
                        ProfileInfoDivider()
                        DmProfileInfoRow(
                            label = "Статус",
                            value = lastSeen,
                            onClick = { onCopyValue(lastSeen) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TitleAndSubtitle(
    title: String,
    subtitle: String?,
    onSubtitleClick: (String) -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = title,
            style = ElementTheme.typography.fontHeadingLgBold,
            textAlign = TextAlign.Center,
        )
        if (subtitle != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                modifier = Modifier.niceClickable { onSubtitleClick(subtitle) },
                text = subtitle,
                style = ElementTheme.typography.fontBodyLgRegular,
                color = ElementTheme.colors.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun DmProfileInfoRow(
    label: String,
    value: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = value,
            style = ElementTheme.typography.fontBodyLgMedium,
            color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.96f),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = ElementTheme.typography.fontBodySmRegular,
            color = ElementTheme.colors.textSecondary,
        )
    }
}

@Composable
private fun ProfileInfoDivider() {
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(ElementTheme.colors.borderDisabled)
    )
}

@Composable
private fun BadgeList(
    roomBadge: ImmutableList<RoomBadge>,
    verificationState: UserProfileVerificationState? = null,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        val badges = buildList {
            roomBadge.forEach { badge ->
                add(badge.toMatrixBadgeData())
                if (badge == RoomBadge.ENCRYPTED && verificationState == UserProfileVerificationState.VERIFIED) {
                    add(
                        MatrixBadgeAtom.MatrixBadgeData(
                            text = stringResource(CommonStrings.common_verified),
                            icon = CompoundIcons.Verified(),
                            type = MatrixBadgeAtom.Type.Positive,
                        )
                    )
                }
            }
            if (roomBadge.none { it == RoomBadge.ENCRYPTED } && verificationState == UserProfileVerificationState.VERIFIED) {
                add(
                    MatrixBadgeAtom.MatrixBadgeData(
                        text = stringResource(CommonStrings.common_verified),
                        icon = CompoundIcons.Verified(),
                        type = MatrixBadgeAtom.Type.Positive,
                    )
                )
            }
        }
        if (badges.isNotEmpty()) {
            MatrixBadgeRowMolecule(
                data = badges.toImmutableList(),
            )
        }
    }
}

@Composable
private fun RoomBadge.toMatrixBadgeData(): MatrixBadgeAtom.MatrixBadgeData {
    return when (this) {
        RoomBadge.ENCRYPTED -> {
            MatrixBadgeAtom.MatrixBadgeData(
                text = stringResource(R.string.screen_room_details_badge_encrypted),
                icon = CompoundIcons.LockSolid(),
                type = MatrixBadgeAtom.Type.Positive,
            )
        }
        RoomBadge.NOT_ENCRYPTED -> {
            MatrixBadgeAtom.MatrixBadgeData(
                text = stringResource(R.string.screen_room_details_badge_not_encrypted),
                icon = CompoundIcons.LockOff(),
                type = MatrixBadgeAtom.Type.Info,
            )
        }
        RoomBadge.PUBLIC -> {
            MatrixBadgeAtom.MatrixBadgeData(
                text = stringResource(R.string.screen_room_details_badge_public),
                icon = CompoundIcons.Public(),
                type = MatrixBadgeAtom.Type.Info,
            )
        }
        RoomBadge.SHARED_HISTORY_HIDDEN -> {
            MatrixBadgeAtom.MatrixBadgeData(
                text = stringResource(R.string.crypto_history_sharing_room_info_hidden_badge_content),
                icon = CompoundIcons.VisibilityOff(),
                type = MatrixBadgeAtom.Type.Info
            )
        }
        RoomBadge.SHARED_HISTORY_SHARED -> {
            MatrixBadgeAtom.MatrixBadgeData(
                text = stringResource(R.string.crypto_history_sharing_room_info_shared_badge_content),
                icon = CompoundIcons.History(),
                type = MatrixBadgeAtom.Type.Info
            )
        }
        RoomBadge.SHARED_HISTORY_WORLD_READABLE -> {
            MatrixBadgeAtom.MatrixBadgeData(
                text = stringResource(R.string.crypto_history_sharing_room_info_world_readable_badge_content),
                icon = CompoundIcons.UserProfileSolid(),
                type = MatrixBadgeAtom.Type.Info
            )
        }
    }
}

@Composable
private fun TopicSection(
    roomTopic: RoomTopicState,
    onActionClick: (RoomDetailsAction) -> Unit,
) {
    PreferenceCategory(
        title = stringResource(CommonStrings.common_topic),
        showTopDivider = false,
    ) {
        if (roomTopic is RoomTopicState.CanAddTopic) {
            ListItem(
                leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Plus())),
                headlineContent = {
                    Text(stringResource(id = R.string.screen_room_details_add_topic_title))
                },
                onClick = {
                    onActionClick(RoomDetailsAction.AddTopic)
                },
            )
        } else if (roomTopic is RoomTopicState.ExistingTopic) {
            ClickableLinkText(
                text = roomTopic.topic,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
                interactionSource = remember { MutableInteractionSource() },
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.tertiary,
                ),
            )
        }
    }
}

@Composable
private fun NotificationItem(
    isDefaultMode: Boolean,
    openRoomNotificationSettings: () -> Unit,
) {
    val subtitle = if (isDefaultMode) {
        stringResource(R.string.screen_room_details_notification_mode_default)
    } else {
        stringResource(R.string.screen_room_details_notification_mode_custom)
    }
    ListItem(
        headlineContent = { Text(text = stringResource(R.string.screen_room_details_notification_title)) },
        supportingContent = { Text(text = subtitle) },
        leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Notifications())),
        onClick = openRoomNotificationSettings,
    )
}

@Composable
private fun EditChannelItem(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.screen_setka_channel_edit_action)) },
        leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Edit())),
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
private fun SecurityAndPrivacyItem(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.screen_room_details_security_and_privacy_title)) },
        leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Lock())),
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
private fun FavoriteItem(
    isFavorite: Boolean,
    onFavoriteChanges: (Boolean) -> Unit,
) {
    val (textResId, icon) = if (isFavorite) {
        CommonStrings.common_favourited to CompoundIcons.FavouriteSolid()
    } else {
        CommonStrings.common_favourite to CompoundIcons.Favourite()
    }
    PreferenceSwitch(
        icon = icon,
        title = stringResource(id = textResId),
        isChecked = isFavorite,
        onCheckedChange = onFavoriteChanges
    )
}

@Composable
private fun ContactItem(
    isInContacts: Boolean,
    onClick: () -> Unit,
) {
    val title = if (isInContacts) {
        stringResource(R.string.screen_room_details_remove_from_contacts)
    } else {
        stringResource(R.string.screen_room_details_add_to_contacts)
    }
    ListItem(
        headlineContent = { Text(title) },
        leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.UserProfile())),
        onClick = onClick,
    )
}

@Composable
private fun WallpaperItem(
    wallpaperStyle: String?,
    onClick: () -> Unit,
) {
    val subtitle = when (wallpaperStyle) {
        RoomWallpaperStyles.AUTO, null -> stringResource(R.string.screen_room_details_wallpaper_auto)
        RoomWallpaperStyles.LIGHT -> stringResource(R.string.screen_room_details_wallpaper_light)
        RoomWallpaperStyles.DARK -> stringResource(R.string.screen_room_details_wallpaper_dark)
        else -> {
            if (RoomWallpaperStyles.customUri(wallpaperStyle) != null) {
                stringResource(R.string.screen_room_details_wallpaper_custom)
            } else if (RoomWallpaperStyles.customColor(wallpaperStyle) != null) {
                "Цвет фона"
            } else {
                stringResource(R.string.screen_room_details_wallpaper_auto)
            }
        }
    }
    ListItem(
        headlineContent = { Text(stringResource(R.string.screen_room_details_wallpaper_title)) },
        supportingContent = { Text(subtitle) },
        leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Image())),
        onClick = onClick,
    )
}

@Composable
private fun ProfileItem(
    verificationState: UserProfileVerificationState,
    onClick: () -> Unit,
) {
    ListItem(
        leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.UserProfile())),
        headlineContent = { Text(stringResource(id = R.string.screen_room_details_profile_row_title)) },
        trailingContent = when (verificationState) {
            UserProfileVerificationState.VERIFIED -> ListItemContent.Icon(
                iconSource = IconSource.Vector(CompoundIcons.Verified()),
                tintColor = ElementTheme.colors.iconSuccessPrimary,
            )
            UserProfileVerificationState.VERIFICATION_VIOLATION -> ListItemContent.Icon(
                iconSource = IconSource.Vector(CompoundIcons.ErrorSolid()),
                tintColor = ElementTheme.colors.iconCriticalPrimary,
            )
            else -> null
        },
        onClick = onClick,
    )
}

@Composable
private fun MembersItem(
    memberCount: Long,
    hasVerificationViolations: Boolean,
    openRoomMemberList: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(stringResource(CommonStrings.common_people)) },
        leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.User())),
        trailingContent = if (hasVerificationViolations) {
            ListItemContent.Icon(
                iconSource = IconSource.Vector(CompoundIcons.ErrorSolid()),
                tintColor = ElementTheme.colors.textCriticalPrimary,
            )
        } else {
            ListItemContent.Text(memberCount.toString())
        },
        onClick = openRoomMemberList,
    )
}

@Composable
private fun PinnedMessagesItem(
    pinnedMessagesCount: Int?,
    onPinnedMessagesClick: () -> Unit,
) {
    val analyticsService = LocalAnalyticsService.current
    ListItem(
        headlineContent = { Text(stringResource(R.string.screen_room_details_pinned_events_row_title)) },
        leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Pin())),
        trailingContent =
            if (pinnedMessagesCount == null) {
                ListItemContent.Custom {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                }
            } else {
                ListItemContent.Text(pinnedMessagesCount.toString())
            },
        onClick = {
            analyticsService.captureInteraction(Interaction.Name.PinnedMessageRoomInfoButton)
            onPinnedMessagesClick()
        }
    )
}

@Composable
private fun PollsItem(
    openPollHistory: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.screen_polls_history_title)) },
        leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Polls())),
        onClick = openPollHistory,
    )
}

@Composable
private fun MediaGalleryItem(
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.screen_room_details_media_gallery_title)) },
        leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Image())),
        onClick = onClick,
    )
}

@Composable
private fun OtherActionsSection(
    canReportRoom: Boolean,
    onReportRoomClick: () -> Unit,
    onLeaveRoomClick: () -> Unit,
) {
    PreferenceCategory(showTopDivider = true) {
        if (canReportRoom) {
            ListItem(
                headlineContent = {
                    Text(stringResource(CommonStrings.action_report_room))
                },
                leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.ChatProblem())),
                style = ListItemStyle.Destructive,
                onClick = onReportRoomClick,
            )
        }
        ListItem(
            headlineContent = {
                Text(stringResource(CommonStrings.action_leave_room))
            },
            leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Leave())),
            style = ListItemStyle.Destructive,
            onClick = onLeaveRoomClick,
        )
    }
}

@Composable
private fun DebugInfoSection(
    roomId: RoomId,
    roomVersion: String?,
) {
    val context = LocalContext.current
    PreferenceCategory(showTopDivider = true) {
        val toastMessage = stringResource(CommonStrings.common_copied_to_clipboard)
        ListItem(
            headlineContent = {
                Text("Internal room ID")
            },
            supportingContent = {
                Text(
                    text = roomId.value,
                    style = ElementTheme.typography.fontBodySmRegular,
                    color = ElementTheme.colors.textSecondary,
                )
            },
            leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Code())),
            trailingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Copy())),
            onClick = {
                context.copyToClipboard(
                    text = roomId.value,
                    toastMessage = toastMessage,
                )
            },
        )
        ListItem(
            headlineContent = {
                Text("Room version")
            },
            supportingContent = {
                Text(
                    text = roomVersion ?: "Unknown",
                    style = ElementTheme.typography.fontBodySmRegular,
                    color = ElementTheme.colors.textSecondary,
                )
            },
            leadingContent = ListItemContent.Icon(IconSource.Vector(CompoundIcons.Info())),
        )
    }
}

@PreviewWithLargeHeight
@Composable
internal fun RoomDetailsPreview(@PreviewParameter(RoomDetailsStateProvider::class) state: RoomDetailsState) =
    ElementPreviewLight { ContentToPreview(state) }

@PreviewWithLargeHeight
@Composable
internal fun RoomDetailsDarkPreview(@PreviewParameter(RoomDetailsStateProvider::class) state: RoomDetailsState) =
    ElementPreviewDark { ContentToPreview(state) }

@PreviewWithLargeHeight
@Composable
internal fun RoomDetailsA11yPreview() = ElementPreview {
    ContentToPreview(
        state = aRoomDetailsState(displayAdminSettings = true)
    )
}

@ExcludeFromCoverage
@Composable
private fun ContentToPreview(state: RoomDetailsState) {
    RoomDetailsView(
        state = state,
        goBack = {},
        onActionClick = {},
        onShareRoom = {},
        openRoomMemberList = {},
        openRoomNotificationSettings = {},
        invitePeople = {},
        openAvatarPreview = { _, _ -> },
        openPollHistory = {},
        openMediaGallery = {},
        openAdminSettings = {},
        onJoinCallClick = {},
        onPinnedMessagesClick = {},
        onKnockRequestsClick = {},
        onSecurityAndPrivacyClick = {},
        onEditChannelClick = {},
        onProfileClick = {},
        onReportRoomClick = {},
        leaveRoomView = {},
    )
}

@Composable
private fun Modifier.androidx_clipTile(): Modifier =
    this
        .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
        .background(ElementTheme.colors.bgSubtleSecondary)

private fun Modifier.androidx_clickableTile(onClick: () -> Unit): Modifier =
    this.clickable(onClick = onClick)
