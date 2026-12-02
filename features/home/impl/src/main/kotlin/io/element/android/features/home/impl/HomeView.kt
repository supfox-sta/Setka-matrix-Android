/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

@file:OptIn(ExperimentalHazeMaterialsApi::class)

package io.element.android.features.home.impl

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import io.element.android.libraries.ui.strings.CommonStrings
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import dev.chrisbanes.haze.rememberHazeState
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.home.impl.feed.SetkaFeedView
import io.element.android.features.home.impl.channels.SetkaChannelDiscoveryOverlay
import io.element.android.features.home.impl.components.ContactsContentView
import io.element.android.features.home.impl.components.SetkaProfileView
import io.element.android.features.home.impl.components.SetkaLiteSuggestionBanner
import io.element.android.features.home.impl.components.SetkaTransferQueueBottomSheet
import io.element.android.features.home.impl.components.HomeCreateActionsBottomSheet
import io.element.android.features.home.impl.components.HomeTopBar
import io.element.android.features.home.impl.components.RoomListContentView
import io.element.android.features.home.impl.components.RoomListMenuAction
import io.element.android.features.home.impl.model.HomeContact
import io.element.android.features.home.impl.model.RoomListRoomSummary
import io.element.android.libraries.designsystem.theme.components.Surface
import io.element.android.features.home.impl.roomlist.RoomListContextMenu
import io.element.android.features.home.impl.roomlist.RoomListDeclineInviteMenu
import io.element.android.features.home.impl.roomlist.RoomListContentState
import io.element.android.features.home.impl.roomlist.RoomListEvent
import io.element.android.features.home.impl.roomlist.RoomListState
import io.element.android.features.home.impl.search.RoomListSearchView
import io.element.android.features.home.impl.spacefilters.SpaceFiltersEvent
import io.element.android.features.home.impl.spacefilters.SpaceFiltersState
import io.element.android.features.home.impl.spacefilters.SpaceFiltersView
import io.element.android.features.home.impl.spaces.HomeSpacesView
import io.element.android.features.logout.api.direct.DirectLogoutEvents
import io.element.android.libraries.androidutils.throttler.FirstThrottler
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.components.avatar.Avatar
import io.element.android.libraries.designsystem.components.avatar.AvatarSize
import io.element.android.libraries.designsystem.components.avatar.AvatarType
import io.element.android.libraries.designsystem.theme.components.CircularProgressIndicator
import io.element.android.libraries.designsystem.theme.components.FloatingActionButton
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.IconButton
import io.element.android.libraries.designsystem.theme.components.NavigationBar
import io.element.android.libraries.designsystem.theme.components.NavigationBarIcon
import io.element.android.libraries.designsystem.theme.components.NavigationBarItem
import io.element.android.libraries.designsystem.theme.components.NavigationBarText
import io.element.android.libraries.designsystem.theme.components.Scaffold
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.theme.LocalSetkaCustomization
import io.element.android.libraries.designsystem.theme.parseSetkaColorOrNull
import io.element.android.libraries.designsystem.utils.snackbar.SnackbarHost
import io.element.android.libraries.designsystem.utils.snackbar.rememberSnackbarHostState
import io.element.android.libraries.matrix.api.core.EventId
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.api.setka.formatSetkaPlusStatus
import io.element.android.libraries.matrix.ui.setka.SetkaPlusPaymentFlowBanner
import io.element.android.libraries.matrix.ui.setka.SetkaPlusVoucherCard
import io.element.android.libraries.matrix.ui.setka.SetkaPlusVoucherResultBannerHost
import io.element.android.libraries.matrix.api.user.MatrixUser
import io.element.android.libraries.matrix.ui.model.getAvatarData
import androidx.core.content.ContextCompat
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun HomeView(
    homeState: HomeState,
    onRoomClick: (RoomId) -> Unit,
    onUserProfileClick: (UserId) -> Unit,
    onSettingsClick: () -> Unit,
    onEditProfileClick: () -> Unit = {},
    onSetUpRecoveryClick: () -> Unit,
    onConfirmRecoveryKeyClick: () -> Unit,
    onStartChatClick: () -> Unit,
    onCreateChannelClick: () -> Unit,
    onSearchUserClick: (UserId) -> Unit,
    onSearchUsers: suspend (String) -> List<MatrixUser>,
    onAddContact: suspend (MatrixUser, String, String?, String?) -> Boolean,
    onUpdateContact: suspend (HomeContact, String, String?, String?) -> Boolean,
    onCreateSpaceClick: () -> Unit,
    onJoinPublicChannelClick: (RoomId) -> Unit = {},
    onOpenRoomEvent: (RoomId, EventId) -> Unit = { roomId, _ -> onRoomClick(roomId) },
    onSharePost: (RoomId, EventId) -> Unit = { _, _ -> },
    onRoomSettingsClick: (roomId: RoomId) -> Unit,
    onMenuActionClick: (RoomListMenuAction) -> Unit,
    onReportRoomClick: (roomId: RoomId) -> Unit,
    onDeclineInviteAndBlockUser: (roomSummary: RoomListRoomSummary) -> Unit,
    acceptDeclineInviteView: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    leaveRoomView: @Composable () -> Unit,
) {
    val state: RoomListState = homeState.roomListState
    val coroutineScope = rememberCoroutineScope()
    val firstThrottler = remember { FirstThrottler(300, coroutineScope) }
    val customization = LocalSetkaCustomization.current
    val homeBackgroundColor = parseSetkaColorOrNull(customization.homeBackgroundColorHex)
        ?: ElementTheme.colors.bgCanvasDefault
    val homeBackgroundImageUri = customization.homeBackgroundImageUri
    val context = LocalContext.current
    var homeBackgroundBitmap by remember(homeBackgroundImageUri) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(homeBackgroundImageUri) {
        if (homeBackgroundImageUri.isNullOrBlank()) {
            homeBackgroundBitmap = null
            return@LaunchedEffect
        }
        homeBackgroundBitmap = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(homeBackgroundImageUri))?.use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    val contactNameMap = remember(homeState.contacts) {
        homeState.contacts.associateBy({ it.roomId.value }, { it.displayName })
    }
    val recentRoomSummaries = remember(homeState.recentRoomSummaries, contactNameMap) {
        homeState.recentRoomSummaries.map { summary ->
            summary.withContactName(contactNameMap[summary.roomId.value])
        }.toImmutableList()
    }
    Box(modifier) {
        if (state.contextMenu is RoomListState.ContextMenu.Shown) {
            RoomListContextMenu(
                contextMenu = state.contextMenu,
                canReportRoom = state.canReportRoom,
                eventSink = state.eventSink,
                onRoomSettingsClick = onRoomSettingsClick,
                onReportRoomClick = onReportRoomClick,
            )
        }
        if (state.declineInviteMenu is RoomListState.DeclineInviteMenu.Shown) {
            RoomListDeclineInviteMenu(
                menu = state.declineInviteMenu,
                canReportRoom = state.canReportRoom,
                eventSink = state.eventSink,
                onDeclineAndBlockClick = onDeclineInviteAndBlockUser,
            )
        }

        leaveRoomView()

            HomeScaffold(
                state = homeState,
                onSetUpRecoveryClick = onSetUpRecoveryClick,
                onConfirmRecoveryKeyClick = onConfirmRecoveryKeyClick,
                onRoomClick = { if (firstThrottler.canHandle()) onRoomClick(it) },
                onUserProfileClick = { if (firstThrottler.canHandle()) onUserProfileClick(it) },
                onOpenSettings = { if (firstThrottler.canHandle()) onSettingsClick() },
                onEditProfileClick = { if (firstThrottler.canHandle()) onEditProfileClick() },
                onStartChatClick = {
                    if (homeState.roomListState.searchState.isSearchActive) {
                        homeState.roomListState.eventSink(RoomListEvent.ToggleSearchResults)
                    }
                    if (firstThrottler.canHandle()) onStartChatClick()
                },
                onCreateChannelClick = {
                    if (homeState.roomListState.searchState.isSearchActive) {
                        homeState.roomListState.eventSink(RoomListEvent.ToggleSearchResults)
                    }
                    if (firstThrottler.canHandle()) onCreateChannelClick()
                },
                onSearchUsers = onSearchUsers,
                onAddContact = onAddContact,
                onUpdateContact = onUpdateContact,
                onCreateSpaceClick = { if (firstThrottler.canHandle()) onCreateSpaceClick() },
                onJoinPublicChannelClick = { if (firstThrottler.canHandle()) onJoinPublicChannelClick(it) },
                onOpenRoomEvent = { roomId, eventId -> if (firstThrottler.canHandle()) onOpenRoomEvent(roomId, eventId) },
                onSharePost = { roomId, eventId -> if (firstThrottler.canHandle()) onSharePost(roomId, eventId) },
                onMenuActionClick = onMenuActionClick,
                homeBackgroundColor = homeBackgroundColor,
                homeBackgroundBitmap = homeBackgroundBitmap,
            )
        // This overlaid view will only be visible when state.displaySearchResults is true
        if (state.searchState.isSearchActive) {
            io.element.android.features.home.impl.components.SetkaFullScreenDialog(
                onDismiss = { state.searchState.eventSink(io.element.android.features.home.impl.search.RoomListSearchEvent.ToggleSearchVisibility) },
            ) {
            RoomListSearchView(
                state = state.searchState,
                eventSink = state.eventSink,
                hideInvitesAvatars = state.hideInvitesAvatars,
                onRoomClick = { if (firstThrottler.canHandle()) onRoomClick(it) },
                onUserClick = { if (firstThrottler.canHandle()) onSearchUserClick(it) },
                recentRoomSummaries = recentRoomSummaries,
                backgroundColor = homeBackgroundColor.copy(alpha = if (homeBackgroundBitmap != null) 0.90f else 1f),
                transparentBackground = false,
                modifier = Modifier
                    .fillMaxSize()
                    .background(homeBackgroundColor)
                    .imePadding()
            )
            }
        }
        acceptDeclineInviteView()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScaffold(
    state: HomeState,
    onSetUpRecoveryClick: () -> Unit,
    onConfirmRecoveryKeyClick: () -> Unit,
    onRoomClick: (RoomId) -> Unit,
    onUserProfileClick: (UserId) -> Unit,
    onOpenSettings: () -> Unit,
    onEditProfileClick: () -> Unit,
    onStartChatClick: () -> Unit,
    onCreateChannelClick: () -> Unit,
    onSearchUsers: suspend (String) -> List<MatrixUser>,
    onAddContact: suspend (MatrixUser, String, String?, String?) -> Boolean,
    onUpdateContact: suspend (HomeContact, String, String?, String?) -> Boolean,
    onCreateSpaceClick: () -> Unit,
    onJoinPublicChannelClick: (RoomId) -> Unit,
    onOpenRoomEvent: (RoomId, EventId) -> Unit,
    onSharePost: (RoomId, EventId) -> Unit,
    onMenuActionClick: (RoomListMenuAction) -> Unit,
    homeBackgroundColor: Color,
    homeBackgroundBitmap: ImageBitmap?,
    modifier: Modifier = Modifier,
) {
    fun onRoomClick(room: RoomListRoomSummary) {
        onRoomClick(room.roomId)
    }

    val appBarState = rememberTopAppBarState()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(appBarState)
    val snackbarHostState = rememberSnackbarHostState(snackbarMessage = state.snackbarMessage)
    val roomListState: RoomListState = state.roomListState

    BackHandler(enabled = state.isBackHandlerEnabled) {
        if (state.currentHomeNavigationBarItem != HomeNavigationBarItem.Chats) {
            state.eventSink(HomeEvent.SelectHomeNavigationBarItem(HomeNavigationBarItem.Chats))
        } else {
            val spaceFiltersState = state.roomListState.spaceFiltersState
            if (spaceFiltersState is SpaceFiltersState.Selected) {
                spaceFiltersState.eventSink(SpaceFiltersEvent.Selected.ClearSelection)
            }
        }
    }

    val hazeState = rememberHazeState()
    val roomsLazyListState = rememberLazyListState()
    val spacesLazyListState = rememberLazyListState()
    val contactsLazyListState = rememberLazyListState()
    val channelsLazyListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    var phonebookNamesByUserId by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var suggestedUsers by remember { mutableStateOf<ImmutableList<MatrixUser>>(persistentListOf()) }
    var phoneInvites by remember { mutableStateOf<ImmutableList<io.element.android.features.home.impl.components.PhoneInvite>>(persistentListOf()) }
    val isInspectionMode = LocalInspectionMode.current
    var didSyncPhonebook by remember { mutableStateOf(false) }
    var hasContactsPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        )
    }
    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasContactsPermission = granted
        askFullScreenIntentPermissionOnce(context)
    }
    var showCreateContactDialog by remember { mutableStateOf(false) }
    var editingContact by remember { mutableStateOf<HomeContact?>(null) }
    var editingName by remember { mutableStateOf("") }
    var editingEmail by remember { mutableStateOf("") }
    var editingPhone by remember { mutableStateOf("") }
    var showSetkaPlusDialog by remember { mutableStateOf(false) }
    var showContactsOverlay by remember { mutableStateOf(false) }
    var showChannelDiscovery by remember { mutableStateOf(false) }
    var showCreateActionsSheet by remember { mutableStateOf(false) }
    val customization = LocalSetkaCustomization.current
    val bottomBarColor = parseSetkaColorOrNull(customization.topBarBackgroundColorHex)
        ?: ElementTheme.colors.bgSubtlePrimary
    val bottomBarContentColor = parseSetkaColorOrNull(customization.topBarTextColorHex)
        ?: ElementTheme.colors.textPrimary
    val fabContainerColor = parseSetkaColorOrNull(customization.accentColorHex)
        ?: ElementTheme.colors.bgActionPrimaryRest
    val fabIconColor = parseSetkaColorOrNull(customization.topBarTextColorHex)
        ?: ElementTheme.colors.iconOnSolidPrimary
    val enableAnimations = customization.enableChatAnimations
    val contactNameMap = remember(state.contacts) {
        state.contacts.associateBy({ it.roomId.value }, { it.displayName })
    }
    // Names by DM counterpart: server contact names win over phonebook names.
    val userNameMap = remember(state.contacts, phonebookNamesByUserId) {
        buildMap<String, String> {
            putAll(phonebookNamesByUserId)
            state.contacts.forEach { c ->
                val uid = c.userId?.value ?: return@forEach
                if (c.displayName.isNotBlank() && c.displayName != uid) put(uid, c.displayName)
            }
        }
    }
    val currentUser = remember(state.currentUserAndNeighbors) {
        state.currentUserAndNeighbors.getOrNull(state.currentUserAndNeighbors.size / 2)
            ?: state.currentUserAndNeighbors.firstOrNull()
    }
    val decoratedRoomListState = remember(state.roomListState, contactNameMap, userNameMap) {
        decorateRoomListStateWithContacts(state.roomListState, contactNameMap, userNameMap)
    }
    fun dismissSearchIfActive() {
        if (roomListState.searchState.isSearchActive) {
            roomListState.eventSink(RoomListEvent.ToggleSearchResults)
        }
    }
    val recentRoomSummaries = remember(state.recentRoomSummaries, contactNameMap) {
        state.recentRoomSummaries.map { summary ->
            summary.withContactName(contactNameMap[summary.roomId.value])
        }.toImmutableList()
    }

    LaunchedEffect(Unit) {
        if (isInspectionMode) return@LaunchedEffect
        val prefs = context.getSharedPreferences("setka_prefs", Context.MODE_PRIVATE)
        val alreadyAskedContacts = prefs.getBoolean("asked_contacts", false)
        // Offer to sync phone contacts after login; ask full-screen call intent only once contacts prompt finishes.
        if (!hasContactsPermission && !alreadyAskedContacts) {
            prefs.edit().putBoolean("asked_contacts", true).apply()
            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        } else {
            askFullScreenIntentPermissionOnce(context)
        }
    }

    LaunchedEffect(hasContactsPermission, didSyncPhonebook) {
        if (!hasContactsPermission || didSyncPhonebook) return@LaunchedEffect
        didSyncPhonebook = true
        val phonebookNames = java.util.concurrent.ConcurrentHashMap<String, String>()
        val (matched, invites) = loadPhonebookSuggestions(
            context = context,
            onSearchUsers = onSearchUsers,
            nameSink = phonebookNames,
        )
        phonebookNamesByUserId = phonebookNames.toMap()
        suggestedUsers = matched
        phoneInvites = invites
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(homeBackgroundColor),
    ) {
        if (homeBackgroundBitmap != null) {
            androidx.compose.foundation.Image(
                bitmap = homeBackgroundBitmap,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = {
            HomeTopBar(
                selectedNavigationItem = state.currentHomeNavigationBarItem,
                currentUserAndNeighbors = state.currentUserAndNeighbors,
                showAvatarIndicator = state.showAvatarIndicator,
                areSearchResultsDisplayed = roomListState.searchState.isSearchActive,
                onToggleSearch = { roomListState.eventSink(RoomListEvent.ToggleSearchResults) },
                onMenuActionClick = onMenuActionClick,
                onOpenMyProfile = {
                    currentUser?.userId?.let(onUserProfileClick)
                },
                onOpenSetkaPlus = {
                    showSetkaPlusDialog = true
                    state.eventSink(HomeEvent.RefreshSetkaPlus)
                },
                onOpenContacts = { showContactsOverlay = true },
                onOpenSettings = onOpenSettings,
                onLogout = { state.directLogoutState.eventSink(DirectLogoutEvents.Logout(ignoreSdkError = false)) },
                onAccountSwitch = {
                    state.eventSink(HomeEvent.SwitchToAccount(it))
                },
                onCreateSpace = onCreateSpaceClick,
                statusEmojiState = state.statusEmojiState,
                onOpenStatusEmojiPicker = {
                    if (state.setkaPlusState.subscription?.isActive == true) {
                        state.eventSink(HomeEvent.OpenStatusEmojiPicker)
                    } else {
                        showSetkaPlusDialog = true
                        state.eventSink(HomeEvent.RefreshSetkaPlus)
                    }
                },
                onCloseStatusEmojiPicker = { state.eventSink(HomeEvent.CloseStatusEmojiPicker) },
                onSelectStatusEmoji = { mxcUrl -> state.eventSink(HomeEvent.SelectStatusEmoji(mxcUrl)) },
                scrollBehavior = scrollBehavior,
                displayFilters = state.displayRoomListFilters,
                filtersState = roomListState.filtersState,
                spaceFiltersState = roomListState.spaceFiltersState,
                hasNetworkConnection = state.hasNetworkConnection,
                isUpdating = roomListState.contentState is RoomListContentState.Skeleton,
                setkaSyncState = state.setkaSyncState,
                setkaLiteState = state.setkaLiteState,
                onOpenTransferQueue = { state.eventSink(HomeEvent.OpenTransferQueue) },
                onToggleSetkaLite = { state.eventSink(HomeEvent.ToggleSetkaLite) },
                canCreateSpaces = state.homeSpacesState.canCreateSpaces,
                canReportBug = state.canReportBug,
                searchEntryBackgroundColor = homeBackgroundColor.copy(alpha = if (homeBackgroundBitmap != null) 0.40f else 0.90f),
                modifier = Modifier.hazeEffect(
                    state = hazeState,
                    style = HazeMaterials.thick(),
                )
            )
        },
        bottomBar = {
            if (state.showNavigationBar) {
                val coroutineScope = rememberCoroutineScope()
                val unreadChatsCount = (roomListState.contentState as? RoomListContentState.Rooms)
                    ?.summaries
                    ?.count { r ->
                        !r.isSpace && r.userDefinedNotificationMode != io.element.android.libraries.matrix.api.room.RoomNotificationMode.MUTE &&
                            (r.numberOfUnreadMessages > 0 || r.numberOfUnreadNotifications > 0 || r.numberOfUnreadMentions > 0 || r.isMarkedUnread)
                    } ?: 0
                HomeBottomBar(
                    unreadChatsCount = unreadChatsCount,
                    currentHomeNavigationBarItem = state.currentHomeNavigationBarItem,
                    visibleItems = HomeNavigationBarItem.entries
                        .filter { it != HomeNavigationBarItem.Contacts }
                        .let { items ->
                            if (state.showSetkaChannelsTab) items else items.filter { it != HomeNavigationBarItem.Channels }
                        },
                    containerColor = bottomBarColor.copy(alpha = 0.6f),
                    contentColor = bottomBarContentColor,
                    hazeState = hazeState,
                    onOpenContacts = { showContactsOverlay = true },
                    onOpenSettings = onOpenSettings,
                    onSearch = { roomListState.eventSink(RoomListEvent.ToggleSearchResults) },
                    onItemClick = { item ->
                        // scroll to top if selecting the same item
                        if (item == state.currentHomeNavigationBarItem) {
                            val lazyListStateTarget = when (item) {
                                HomeNavigationBarItem.Chats -> roomsLazyListState
                                HomeNavigationBarItem.Spaces -> spacesLazyListState
                                HomeNavigationBarItem.Contacts -> contactsLazyListState
                                HomeNavigationBarItem.Channels -> channelsLazyListState
                                HomeNavigationBarItem.Profile -> channelsLazyListState
                            }
                            coroutineScope.launch {
                                if (lazyListStateTarget.firstVisibleItemIndex > 10) {
                                    lazyListStateTarget.scrollToItem(10)
                                }
                                // Also reset the scrollBehavior height offset as it's not triggered by programmatic scrolls
                                scrollBehavior.state.heightOffset = 0f
                                lazyListStateTarget.animateScrollToItem(0)
                            }
                        } else {
                            state.eventSink(HomeEvent.SelectHomeNavigationBarItem(item))
                        }
                    },
                )
            }
        },
        content = { padding ->
            val contentRenderer: @Composable (HomeNavigationBarItem) -> Unit = { selectedTab ->
                when (selectedTab) {
                    HomeNavigationBarItem.Chats -> {
                        RoomListContentView(
                            contentState = decoratedRoomListState.contentState,
                            filtersState = decoratedRoomListState.filtersState,
                            spaceFiltersState = decoratedRoomListState.spaceFiltersState,
                            lazyListState = roomsLazyListState,
                            hideInvitesAvatars = decoratedRoomListState.hideInvitesAvatars,
                            eventSink = decoratedRoomListState.eventSink,
                            onSetUpRecoveryClick = onSetUpRecoveryClick,
                            onConfirmRecoveryKeyClick = onConfirmRecoveryKeyClick,
                            onRoomClick = ::onRoomClick,
                            onCreateRoomClick = onStartChatClick,
                            statusEmojiByUserId = state.statusEmojiByUserId,
                            contentPadding = PaddingValues(
                                bottom = 80.dp,
                            ),
                            modifier = Modifier
                                .padding(
                                    PaddingValues(
                                        start = padding.calculateStartPadding(LocalLayoutDirection.current),
                                        end = padding.calculateEndPadding(LocalLayoutDirection.current),
                                        bottom = padding.calculateBottomPadding(),
                                        top = padding.calculateTopPadding()
                                    )
                                )
                                .consumeWindowInsets(padding)
                                .hazeSource(state = hazeState)
                        )
                        SpaceFiltersView(roomListState.spaceFiltersState)
                    }
                    HomeNavigationBarItem.Spaces -> {
                        HomeSpacesView(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(padding)
                                .consumeWindowInsets(padding)
                                .hazeSource(state = hazeState),
                            state = state.homeSpacesState,
                            lazyListState = spacesLazyListState,
                            onSpaceClick = { spaceId ->
                                onRoomClick(spaceId)
                            },
                            onCreateSpaceClick = onCreateSpaceClick,
                            onExploreClick = {},
                        )
                    }
                    HomeNavigationBarItem.Contacts -> {
                        ContactsContentView(
                            contacts = state.contacts,
                            suggestedUsers = suggestedUsers,
                            phoneInvites = phoneInvites,
                            onInvitePhone = { invite -> invitePhoneViaSms(context, invite.phone) },
                            onSuggestedUserClick = { user -> onUserProfileClick(user.userId) },
                            onSuggestedUserAdd = { user ->
                                coroutineScope.launch {
                                    val name = user.displayName?.takeIf { it.isNotBlank() } ?: user.userId.value
                                    val success = onAddContact(user, name, null, null)
                                    if (success) {
                                        state.eventSink(HomeEvent.RefreshContacts)
                                    }
                                }
                            },
                            onContactClick = { contact ->
                                contact.userId?.let(onUserProfileClick) ?: onRoomClick(contact.roomId)
                            },
                            onContactLongClick = { contact ->
                                editingContact = contact
                                editingName = contact.displayName
                                editingEmail = contact.email.orEmpty()
                                editingPhone = contact.phone.orEmpty()
                            },
                            lazyListState = contactsLazyListState,
                            contentPadding = PaddingValues(
                                bottom = 80.dp,
                            ),
                            modifier = Modifier
                                .padding(
                                    PaddingValues(
                                        start = padding.calculateStartPadding(LocalLayoutDirection.current),
                                        end = padding.calculateEndPadding(LocalLayoutDirection.current),
                                        bottom = padding.calculateBottomPadding(),
                                        top = padding.calculateTopPadding(),
                                    )
                                )
                                .consumeWindowInsets(padding)
                                .hazeSource(state = hazeState),
                        )
                    }
                    HomeNavigationBarItem.Profile -> {
                        SetkaProfileView(
                            user = currentUser,
                            profile = state.myProfile,
                            onPickAvatar = { mime, data -> state.eventSink(HomeEvent.UploadProfileAvatar(mime, data)) },
                            onPickBackground = { mime, data -> state.eventSink(HomeEvent.UploadProfileBackground(mime, data)) },
                            onSaveProfile = { bio, color, bg -> state.eventSink(HomeEvent.SaveMyProfile(bio, color, bg)) },
                            onSettings = onOpenSettings,
                            onEditProfile = onEditProfileClick,
                            onOpenContacts = { showContactsOverlay = true },
                            contentPadding = padding,
                            modifier = Modifier.hazeSource(state = hazeState),
                        )
                    }
                    HomeNavigationBarItem.Channels -> {
                        val feedState = state.setkaFeedState
                        if (feedState != null) {
                            SetkaFeedView(
                                state = feedState,
                                channelsState = feedState.publicChannelsState,
                                onOpenPostComments = onOpenRoomEvent,
                                onSharePost = onSharePost,
                                onOpenChannel = onJoinPublicChannelClick,
                                contentPadding = PaddingValues(
                                    start = padding.calculateStartPadding(LocalLayoutDirection.current),
                                    end = padding.calculateEndPadding(LocalLayoutDirection.current),
                                    bottom = padding.calculateBottomPadding(),
                                    top = padding.calculateTopPadding(),
                                ),
                                modifier = Modifier
                                    .consumeWindowInsets(padding)
                                    .hazeSource(state = hazeState),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(padding)
                                    .consumeWindowInsets(padding),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                }
            }

            if (state.setkaLiteState.showLiteSuggestion) {
                SetkaLiteSuggestionBanner(
                    onEnable = { state.eventSink(HomeEvent.ToggleSetkaLite) },
                    onDismiss = { state.eventSink(HomeEvent.DismissSetkaLiteSuggestion) },
                    modifier = Modifier.padding(
                        top = padding.calculateTopPadding(),
                        start = padding.calculateStartPadding(LocalLayoutDirection.current),
                        end = padding.calculateEndPadding(LocalLayoutDirection.current),
                    ),
                )
            }

            if (enableAnimations) {
                Crossfade(targetState = state.currentHomeNavigationBarItem, label = "homeTabSwitch") { tab ->
                    contentRenderer(tab)
                }
            } else {
                contentRenderer(state.currentHomeNavigationBarItem)
            }
        },
        floatingActionButton = {
            when (state.currentHomeNavigationBarItem) {
                HomeNavigationBarItem.Channels -> Unit
                HomeNavigationBarItem.Profile -> Unit
                else -> if (state.displayActions) {
                val isContactsTab = false
                FloatingActionButton(
                    onClick = {
                        dismissSearchIfActive()
                        if (isContactsTab) {
                            showCreateContactDialog = true
                        } else if (state.canCreateSetkaChannel) {
                            showCreateActionsSheet = true
                        } else {
                            onStartChatClick()
                        }
                    },
                    shape = if (isContactsTab) RoundedCornerShape(12.dp) else androidx.compose.material3.FloatingActionButtonDefaults.shape,
                    containerColor = fabContainerColor,
                    contentColor = fabIconColor,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp),
                ) {
                    Icon(
                        imageVector = CompoundIcons.Plus(),
                        contentDescription = stringResource(id = R.string.screen_roomlist_a11y_create_message),
                    )
                }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    )
    HomeCreateActionsBottomSheet(
        visible = showCreateActionsSheet,
        onDismiss = { showCreateActionsSheet = false },
        onNewChatClick = onStartChatClick,
        onCreateChannelClick = onCreateChannelClick,
    )
    }

    SetkaChannelDiscoveryOverlay(
        visible = showChannelDiscovery,
        onDismiss = { showChannelDiscovery = false },
        onChannelClick = onJoinPublicChannelClick,
        loadChannels = state.loadPublicChannelsForDiscovery,
    )

    BackHandler(enabled = showContactsOverlay) {
        showContactsOverlay = false
    }
    if (showContactsOverlay) io.element.android.features.home.impl.components.SetkaFullScreenDialog(onDismiss = { showContactsOverlay = false }) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(homeBackgroundColor)
                .safeDrawingPadding(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.screen_home_contacts_title),
                        style = ElementTheme.typography.fontHeadingMdBold,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 8.dp),
                    )
                    IconButton(onClick = { showContactsOverlay = false }) {
                        Icon(
                            imageVector = CompoundIcons.Close(),
                            contentDescription = stringResource(CommonStrings.action_close),
                        )
                    }
                }
                ContactsContentView(
                    contacts = state.contacts,
                    suggestedUsers = suggestedUsers,
                    phoneInvites = phoneInvites,
                    onInvitePhone = { invite -> invitePhoneViaSms(context, invite.phone) },
                    onSuggestedUserClick = { user -> onUserProfileClick(user.userId) },
                    onSuggestedUserAdd = { user ->
                        coroutineScope.launch {
                            val name = user.displayName?.takeIf { it.isNotBlank() } ?: user.userId.value
                            val success = onAddContact(user, name, null, null)
                            if (success) {
                                state.eventSink(HomeEvent.RefreshContacts)
                            }
                        }
                    },
                    onContactClick = { contact ->
                        contact.userId?.let(onUserProfileClick) ?: onRoomClick(contact.roomId)
                    },
                    onContactLongClick = { contact ->
                        editingContact = contact
                        editingName = contact.displayName
                        editingEmail = contact.email.orEmpty()
                        editingPhone = contact.phone.orEmpty()
                    },
                    lazyListState = contactsLazyListState,
                    contentPadding = PaddingValues(bottom = 88.dp),
                    modifier = Modifier.fillMaxSize(),
                )
            }
            FloatingActionButton(
                onClick = { showCreateContactDialog = true },
                shape = RoundedCornerShape(12.dp),
                containerColor = fabContainerColor,
                contentColor = fabIconColor,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp),
            ) {
                Icon(
                    imageVector = CompoundIcons.Plus(),
                    contentDescription = stringResource(R.string.screen_home_contacts_title),
                )
            }
        }
    }

    BackHandler(enabled = showCreateContactDialog) {
        showCreateContactDialog = false
    }
    if (showCreateContactDialog) io.element.android.features.home.impl.components.SetkaFullScreenDialog(onDismiss = { showCreateContactDialog = false }) {
        AddContactFullScreen(
            onDismiss = { showCreateContactDialog = false },
            onSearchUsers = onSearchUsers,
            onAddContact = { user, displayName, email, phone ->
                coroutineScope.launch {
                    val success = onAddContact(user, displayName, email, phone)
                    if (success) {
                        showCreateContactDialog = false
                        state.eventSink(HomeEvent.RefreshContacts)
                    }
                }
            },
        )
    }

    BackHandler(enabled = showSetkaPlusDialog) {
        showSetkaPlusDialog = false
    }
    if (state.showTransferQueueSheet) {
        SetkaTransferQueueBottomSheet(
            setkaLiteState = state.setkaLiteState,
            onDismiss = { state.eventSink(HomeEvent.DismissTransferQueue) },
            onClearCompleted = { state.eventSink(HomeEvent.ClearTransferQueueCompleted) },
            onRefreshSync = { state.eventSink(HomeEvent.RefreshSetkaLiteSync) },
        )
    }
    AnimatedVisibility(
        visible = showSetkaPlusDialog,
        enter = if (enableAnimations) {
            slideInVertically(initialOffsetY = { it }) + fadeIn()
        } else {
            fadeIn(animationSpec = tween(durationMillis = 120))
        },
        exit = if (enableAnimations) {
            slideOutVertically(targetOffsetY = { it }) + fadeOut()
        } else {
            fadeOut(animationSpec = tween(durationMillis = 120))
        },
        label = "setkaPlusOverlay",
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ElementTheme.colors.bgCanvasDefault)
                    .safeDrawingPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.screen_home_setka_plus_title),
                    style = ElementTheme.typography.fontHeadingMdBold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { showSetkaPlusDialog = false }) {
                    Icon(
                        imageVector = CompoundIcons.Close(),
                        contentDescription = stringResource(CommonStrings.action_close),
                    )
                }
            }

            if (state.setkaPlusState.isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "setka-plus-promo") {
                    if (state.setkaPlusState.checkoutEnabled) {
                        HomeSetkaPlusPromoCard()
                    }
                }

                if (state.setkaPlusState.checkoutEnabled) {
                    item(key = "setka-plus-status") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ElementTheme.colors.bgSubtleSecondary, RoundedCornerShape(20.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.screen_home_setka_plus_subscription_status),
                                style = ElementTheme.typography.fontBodyLgMedium,
                            )
                            Text(formatSetkaPlusStatus(state.setkaPlusState.subscription?.status))
                            Text(
                                text = state.setkaPlusState.subscription?.planName ?: stringResource(R.string.screen_home_setka_plus_title),
                                color = ElementTheme.colors.textSecondary,
                            )
                        }
                    }
                }

                if (state.setkaPlusState.paymentFlowState !is io.element.android.libraries.matrix.api.setka.SetkaPlusPaymentFlowState.Idle) {
                    item(key = "setka-plus-payment-flow") {
                        SetkaPlusPaymentFlowBanner(
                            paymentFlowState = state.setkaPlusState.paymentFlowState,
                            onDismiss = { state.eventSink(HomeEvent.DismissSetkaPlusPaymentResult) },
                        )
                    }
                }

                state.setkaPlusState.errorMessage?.let { errorMessage ->
                    item(key = "setka-plus-error") {
                        Text(
                            text = errorMessage,
                            color = ElementTheme.colors.textCriticalPrimary,
                        )
                    }
                }

                if (state.setkaPlusState.vouchersEnabled) {
                    item(key = "setka-plus-voucher") {
                        SetkaPlusVoucherCard(
                            title = stringResource(R.string.screen_home_setka_plus_voucher_title),
                            voucherCode = state.setkaPlusState.voucherCode,
                            onVoucherCodeChange = { code ->
                                state.eventSink(HomeEvent.SetkaPlusVoucherCodeChanged(code))
                            },
                            hintText = stringResource(R.string.screen_home_setka_plus_voucher_hint),
                            footerText = state.setkaPlusState.voucherFooterText,
                            defaultFooterText = stringResource(R.string.screen_home_setka_plus_voucher_description),
                            redeemButtonText = stringResource(R.string.screen_home_setka_plus_voucher_redeem),
                            processingText = stringResource(R.string.screen_home_setka_plus_voucher_processing),
                            isRedeeming = state.setkaPlusState.isRedeemingVoucher,
                            onRedeem = { state.eventSink(HomeEvent.RedeemSetkaPlusVoucher) },
                            subscriptionStatusLine = if (!state.setkaPlusState.checkoutEnabled) {
                                "${stringResource(R.string.screen_home_setka_plus_subscription_status)}: ${formatSetkaPlusStatus(state.setkaPlusState.subscription?.status)}"
                            } else {
                                null
                            },
                        )
                    }
                }

                if (state.setkaPlusState.checkoutEnabled) {
                    if (state.setkaPlusState.plans.isEmpty() && !state.setkaPlusState.isLoading) {
                        item(key = "setka-plus-no-plans") {
                            Text(
                                text = stringResource(R.string.screen_home_setka_plus_no_plans),
                                color = ElementTheme.colors.textSecondary,
                            )
                        }
                    }

                    items(state.setkaPlusState.plans.filter { it.active }, key = { it.id }) { plan ->
                        val isOwned = state.setkaPlusState.subscription?.isActive == true &&
                            state.setkaPlusState.subscription?.tier == plan.id
                        val hasActiveSubscription = state.setkaPlusState.subscription?.isActive == true
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ElementTheme.colors.bgSubtleSecondary, RoundedCornerShape(20.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(plan.name, style = ElementTheme.typography.fontBodyLgMedium)
                            Text(
                                text = stringResource(
                                    R.string.screen_home_setka_plus_plan_price,
                                    plan.priceRub,
                                    plan.durationDays,
                                ),
                                color = ElementTheme.colors.textSecondary,
                            )
                            plan.features.forEach { feature ->
                                Text(
                                    text = "- $feature",
                                    color = ElementTheme.colors.textSecondary,
                                )
                            }
                            FilledTonalButton(
                                onClick = { state.eventSink(HomeEvent.BuySetkaPlusPlan(plan.id)) },
                                enabled = !hasActiveSubscription && !isOwned && state.setkaPlusState.busyPlanId == null,
                            ) {
                                Text(
                                    if (isOwned) {
                                        stringResource(R.string.screen_home_setka_plus_plan_current)
                                    } else if (state.setkaPlusState.busyPlanId == plan.id) {
                                        stringResource(R.string.screen_home_setka_plus_processing)
                                    } else {
                                        stringResource(R.string.screen_home_setka_plus_plan_buy)
                                    }
                                )
                            }
                        }
                    }
                }

                item(key = "setka-plus-actions") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                    ) {
                        TextButton(onClick = { state.eventSink(HomeEvent.RefreshSetkaPlus) }) {
                            Text(stringResource(R.string.screen_home_setka_plus_refresh))
                        }
                    }
                }
            }
            }

            SetkaPlusVoucherResultBannerHost(
                message = state.setkaPlusState.voucherNotice,
                isSuccess = state.setkaPlusState.voucherNoticeIsSuccess,
                onDismiss = { state.eventSink(HomeEvent.ClearSetkaPlusVoucherNotice) },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 72.dp, start = 16.dp, end = 16.dp),
            )
        }
    }

    BackHandler(enabled = editingContact != null) {
        editingContact = null
    }
    AnimatedVisibility(
        visible = editingContact != null,
        enter = if (enableAnimations) {
            slideInVertically(initialOffsetY = { it }) + fadeIn()
        } else {
            fadeIn(animationSpec = tween(durationMillis = 120))
        },
        exit = if (enableAnimations) {
            slideOutVertically(targetOffsetY = { it }) + fadeOut()
        } else {
            fadeOut(animationSpec = tween(durationMillis = 120))
        },
        label = "setkaEditContactOverlay",
    ) {
        val contact = editingContact
        if (contact != null) {
            EditContactFullScreen(
                initialDisplayName = editingName,
                initialEmail = editingEmail,
                initialPhone = editingPhone,
                onDismiss = { editingContact = null },
                onSave = { newName, newEmail, newPhone ->
                    coroutineScope.launch {
                        val success = onUpdateContact(contact, newName, newEmail, newPhone)
                        if (success) {
                            editingContact = null
                            state.eventSink(HomeEvent.RefreshContacts)
                        }
                    }
                },
            )
        }
    }

}

@Composable
private fun HomeSetkaPlusPromoCard(
    modifier: Modifier = Modifier,
) {
    val gradient = Brush.linearGradient(
        colors = listOf(
            ElementTheme.colors.bgSubtlePrimary,
            ElementTheme.colors.bgSubtleSecondary,
        )
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(gradient, RoundedCornerShape(24.dp))
            .border(1.dp, ElementTheme.colors.borderDisabled, RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(R.string.screen_home_setka_plus_promo_title),
            style = ElementTheme.typography.fontHeadingMdBold,
        )
        Text(
            text = stringResource(R.string.screen_home_setka_plus_promo_subtitle),
            style = ElementTheme.typography.fontBodyMdRegular,
            color = ElementTheme.colors.textSecondary,
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "- " + stringResource(R.string.screen_home_setka_plus_promo_feature_1),
                style = ElementTheme.typography.fontBodySmRegular,
            )
            Text(
                text = "- " + stringResource(R.string.screen_home_setka_plus_promo_feature_2),
                style = ElementTheme.typography.fontBodySmRegular,
            )
            Text(
                text = "- " + stringResource(R.string.screen_home_setka_plus_promo_feature_3),
                style = ElementTheme.typography.fontBodySmRegular,
            )
        }
    }
}

@Composable
private fun HomeBottomBar(
    unreadChatsCount: Int,
    currentHomeNavigationBarItem: HomeNavigationBarItem,
    visibleItems: List<HomeNavigationBarItem>,
    containerColor: Color,
    contentColor: Color,
    hazeState: dev.chrisbanes.haze.HazeState,
    onItemClick: (HomeNavigationBarItem) -> Unit,
    onOpenContacts: () -> Unit,
    onOpenSettings: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Setka floating glass bar: a pill with the tabs and a separate round search button.
    val accent = ElementTheme.colors.iconAccentPrimary
    val inactive = contentColor.copy(alpha = 0.72f)
    val glass = Modifier.hazeEffect(state = hazeState, style = HazeMaterials.thick())
    // With the round search button next to the pill the tabs don't fit: let them scroll sideways.
    val scrollableTabs = currentHomeNavigationBarItem != HomeNavigationBarItem.Chats
    val tabsScroll = androidx.compose.foundation.rememberScrollState()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(32.dp))
                .then(glass)
                .background(containerColor)
                .then(if (scrollableTabs) Modifier.horizontalScroll(tabsScroll) else Modifier)
                .padding(4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HomeBarPillItem(
                icon = CompoundIcons.UserProfile(),
                label = stringResource(R.string.screen_home_tab_contacts),
                selected = false,
                accent = accent,
                inactive = inactive,
                onClick = onOpenContacts,
                modifier = if (scrollableTabs) Modifier.width(76.dp) else Modifier.weight(1f),
            )
            visibleItems.forEach { item ->
                val isSelected = currentHomeNavigationBarItem == item
                HomeBarPillItem(
                    icon = item.icon(isSelected),
                    label = stringResource(item.labelRes),
                    selected = isSelected,
                    accent = accent,
                    inactive = inactive,
                    onClick = { onItemClick(item) },
                    modifier = if (scrollableTabs) Modifier.width(76.dp) else Modifier.weight(1f),
                    badgeCount = if (item == HomeNavigationBarItem.Chats) unreadChatsCount else 0,
                )
            }
        }
        // On the main chats screen search lives in the top bar; the round button is for the other tabs.
        if (currentHomeNavigationBarItem != HomeNavigationBarItem.Chats) Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .then(glass)
                .background(containerColor)
                .clickable(onClick = onSearch),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = CompoundIcons.Search(),
                contentDescription = stringResource(CommonStrings.action_search),
                tint = contentColor,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun HomeBarPillItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    accent: Color,
    inactive: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeCount: Int = 0,
) {
    val background by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.16f) else Color.Transparent,
        label = "barItemBg",
    )
    val tint by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) accent else inactive,
        label = "barItemTint",
    )
    val iconScale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (selected) 1.18f else 1f,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
            stiffness = androidx.compose.animation.core.Spring.StiffnessMedium,
        ),
        label = "barItemScale",
    )
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(24.dp).graphicsLayer { scaleX = iconScale; scaleY = iconScale },
            )
            if (badgeCount > 0) {
                androidx.compose.material3.Text(
                    text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 10.dp, y = (-5).dp)
                        .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE5282E))
                        .padding(horizontal = 4.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
        androidx.compose.material3.Text(
            text = label,
            color = tint,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AddContactFullScreen(
    onDismiss: () -> Unit,
    onSearchUsers: suspend (String) -> List<MatrixUser>,
    onAddContact: (MatrixUser, String, String?, String?) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var contactName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<MatrixUser>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var selectedUser by remember { mutableStateOf<MatrixUser?>(null) }

    LaunchedEffect(query) {
        selectedUser = null
        if (query.length < 2) {
            results = emptyList()
            return@LaunchedEffect
        }
        delay(250)
        isSearching = true
        results = runCatching { onSearchUsers(query) }.getOrDefault(emptyList())
        isSearching = false
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = ElementTheme.colors.bgCanvasDefault,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = CompoundIcons.Close(),
                        contentDescription = stringResource(CommonStrings.action_close),
                    )
                }
                Text(
                    text = stringResource(R.string.screen_home_add_contact_title),
                    style = ElementTheme.typography.fontHeadingMdBold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = {
                        val user = selectedUser ?: return@TextButton
                        val name = contactName.trim()
                        if (name.isBlank()) return@TextButton
                        onAddContact(
                            user,
                            name,
                            email.trim().takeIf { it.isNotBlank() },
                            phone.trim().takeIf { it.isNotBlank() },
                        )
                    },
                    enabled = selectedUser != null && contactName.trim().isNotEmpty(),
                ) {
                    Text(text = stringResource(R.string.screen_home_add_contact_add))
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { newValue ->
                    query = newValue
                    val trimmed = newValue.trim()
                    if (trimmed.contains("@") && email.isBlank()) email = trimmed
                    if (trimmed.startsWith("+") && trimmed.drop(1).all { it.isDigit() } && phone.isBlank()) phone = trimmed
                },
                label = { Text(stringResource(R.string.screen_home_add_contact_query_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            if (isSearching) {
                Text(
                    text = stringResource(R.string.screen_home_add_contact_searching),
                    color = ElementTheme.colors.textSecondary,
                    style = ElementTheme.typography.fontBodySmRegular,
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = true)
                    .background(ElementTheme.colors.bgSubtleSecondary, RoundedCornerShape(18.dp))
                    .padding(vertical = 6.dp),
            ) {
                items(results, key = { it.userId.value }) { user ->
                    TextButton(
                        onClick = {
                            selectedUser = user
                            if (contactName.isBlank()) {
                                contactName = user.displayName?.takeIf { it.isNotBlank() } ?: user.userId.value
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        val label = user.displayName?.takeIf { it.isNotBlank() } ?: user.userId.value
                        Text(text = label)
                    }
                }
            }

            selectedUser?.let { user ->
                Text(
                    text = stringResource(
                        R.string.screen_home_add_contact_selected,
                        user.displayName?.takeIf { it.isNotBlank() } ?: user.userId.value
                    ),
                    color = ElementTheme.colors.textSecondary,
                    style = ElementTheme.typography.fontBodySmRegular,
                )
            }

            OutlinedTextField(
                value = contactName,
                onValueChange = { contactName = it },
                label = { Text(stringResource(R.string.screen_home_add_contact_name_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text(stringResource(R.string.screen_home_contact_field_email)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text(stringResource(R.string.screen_home_contact_field_phone)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun EditContactFullScreen(
    initialDisplayName: String,
    initialEmail: String,
    initialPhone: String,
    onDismiss: () -> Unit,
    onSave: (String, String?, String?) -> Unit,
) {
    var name by remember(initialDisplayName) { mutableStateOf(initialDisplayName) }
    var email by remember(initialEmail) { mutableStateOf(initialEmail) }
    var phone by remember(initialPhone) { mutableStateOf(initialPhone) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = ElementTheme.colors.bgCanvasDefault,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = CompoundIcons.Close(),
                        contentDescription = stringResource(CommonStrings.action_close),
                    )
                }
                Text(
                    text = stringResource(R.string.screen_home_edit_contact_title_full),
                    style = ElementTheme.typography.fontHeadingMdBold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = {
                        val trimmed = name.trim()
                        if (trimmed.isBlank()) return@TextButton
                        onSave(
                            trimmed,
                            email.trim().takeIf { it.isNotBlank() },
                            phone.trim().takeIf { it.isNotBlank() },
                        )
                    },
                    enabled = name.trim().isNotEmpty(),
                ) {
                    Text(text = stringResource(R.string.screen_home_edit_contact_save))
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.screen_home_edit_contact_name_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text(stringResource(R.string.screen_home_contact_field_email)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text(stringResource(R.string.screen_home_contact_field_phone)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.weight(1f))
            FilledTonalButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = stringResource(R.string.screen_home_edit_contact_cancel))
            }
        }
    }
}

private suspend fun loadPhonebookSuggestions(
    context: Context,
    onSearchUsers: suspend (String) -> List<MatrixUser>,
    nameSink: MutableMap<String, String> = HashMap(),
): Pair<ImmutableList<MatrixUser>, ImmutableList<io.element.android.features.home.impl.components.PhoneInvite>> = withContext(Dispatchers.IO) {
    val named = readPhonebookNamedPhones(context = context, limit = 80)
    val (phones, emails) = readPhonebookPhonesAndEmails(context = context, limit = 160)
    val queries = (phones.take(40) + emails.take(30))
        .map { it.trim() }
        .filter { it.length >= 3 }
        .distinct()
        .take(60)

    val results = buildList {
        for (query in queries) {
            val users = runCatching { onSearchUsers(query) }.getOrDefault(emptyList())
            users.firstOrNull()?.let { add(it) }
        }
    }

    val matchedAll = LinkedHashMap<String, MatrixUser>()
    results.forEach { matchedAll.putIfAbsent(it.userId.value, it) }
    val invites = ArrayList<io.element.android.features.home.impl.components.PhoneInvite>()
    for (entry in named.take(150)) {
        val found = runCatching { onSearchUsers(entry.phone) }.getOrDefault(emptyList())
        val user = found.firstOrNull()
        if (user != null) {
            matchedAll.putIfAbsent(user.userId.value, user)
            if (entry.name.isNotBlank() && entry.name != entry.phone) nameSink.putIfAbsent(user.userId.value, entry.name)
        } else invites.add(entry)
    }
    val matched = matchedAll.values.toList()
    matched.toImmutableList() to invites.take(50).toImmutableList()
}

private fun readPhonebookNamedPhones(
    context: Context,
    limit: Int,
): List<io.element.android.features.home.impl.components.PhoneInvite> {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
        return emptyList()
    }
    val result = LinkedHashMap<String, io.element.android.features.home.impl.components.PhoneInvite>()
    runCatching {
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
            ),
            null,
            null,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " COLLATE NOCASE ASC",
        )?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (cursor.moveToNext() && result.size < limit) {
                val phone = normalizePhone(cursor.getString(numIdx) ?: continue) ?: continue
                val name = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: phone
                result.putIfAbsent(phone, io.element.android.features.home.impl.components.PhoneInvite(name, phone))
            }
        }
    }
    return result.values.toList()
}

private fun readPhonebookPhonesAndEmails(
    context: Context,
    limit: Int,
): Pair<List<String>, List<String>> {
    val phones = LinkedHashSet<String>()
    val emails = LinkedHashSet<String>()

    if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
        return emptyList<String>() to emptyList<String>()
    }

    runCatching {
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
            null,
            null,
            null,
        )?.use { cursor ->
            val index = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (cursor.moveToNext() && phones.size < limit) {
                val raw = cursor.getString(index) ?: continue
                normalizePhone(raw)?.let(phones::add)
            }
        }
    }

    runCatching {
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Email.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Email.ADDRESS),
            null,
            null,
            null,
        )?.use { cursor ->
            val index = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Email.ADDRESS)
            while (cursor.moveToNext() && emails.size < limit) {
                val raw = cursor.getString(index) ?: continue
                val value = raw.trim()
                if (value.contains("@") && value.contains(".")) {
                    emails.add(value)
                }
            }
        }
    }

    return phones.toList() to emails.toList()
}

private fun normalizePhone(raw: String): String? {
    val digits = raw.filter { it.isDigit() || it == '+' }
        .replace(" ", "")
        .replace("-", "")
        .replace("(", "")
        .replace(")", "")
    if (digits.isBlank()) return null

    val cleaned = digits.filter { it.isDigit() || it == '+' }
    if (cleaned.startsWith("+")) {
        val rest = cleaned.drop(1)
        if (rest.isNotBlank() && rest.all { it.isDigit() } && rest.length >= 8) return "+$rest"
        return null
    }

    val justDigits = cleaned.filter { it.isDigit() }
    if (justDigits.length < 8) return null

    // RU-friendly best effort (8XXXXXXXXXX -> +7XXXXXXXXXX).
    return when {
        justDigits.length == 11 && justDigits.startsWith("8") -> "+7" + justDigits.drop(1)
        justDigits.length == 11 && justDigits.startsWith("7") -> "+$justDigits"
        else -> null
    }
}

private fun decorateRoomListStateWithContacts(
    source: RoomListState,
    contactNamesByRoomId: Map<String, String>,
    contactNamesByUserId: Map<String, String> = emptyMap(),
): RoomListState {
    val decoratedContentState = when (val content = source.contentState) {
        is RoomListContentState.Rooms -> {
            content.copy(
                summaries = content.summaries.map { summary ->
                    summary.withContactName(
                        contactNamesByRoomId[summary.roomId.value]
                            ?: summary.heroes.firstOrNull()?.id?.let { contactNamesByUserId[it] }
                    )
                }.toImmutableList()
            )
        }
        else -> content
    }
    val decoratedContextMenu = when (val menu = source.contextMenu) {
        is RoomListState.ContextMenu.Shown -> {
            menu.copy(roomName = contactNamesByRoomId[menu.roomId.value] ?: menu.roomName)
        }
        RoomListState.ContextMenu.Hidden -> menu
    }
    return source.copy(
        contentState = decoratedContentState,
        contextMenu = decoratedContextMenu,
    )
}

private fun RoomListRoomSummary.withContactName(contactName: String?): RoomListRoomSummary {
    if (!isDm || contactName.isNullOrBlank()) return this
    return copy(
        name = contactName,
        avatarData = avatarData.copy(name = contactName),
    )
}


internal fun RoomListRoomSummary.contentType() = displayType.ordinal

@PreviewsDayNight
@Composable
internal fun HomeViewPreview(@PreviewParameter(HomeStateProvider::class) state: HomeState) = ElementPreview {
    HomeView(
        homeState = state,
        onRoomClick = {},
        onUserProfileClick = {},
        onSettingsClick = {},
        onSetUpRecoveryClick = {},
        onConfirmRecoveryKeyClick = {},
        onStartChatClick = {},
        onCreateChannelClick = {},
        onSearchUserClick = {},
        onSearchUsers = { emptyList() },
        onAddContact = { _, _, _, _ -> false },
        onUpdateContact = { _, _, _, _ -> false },
        onCreateSpaceClick = {},
        onRoomSettingsClick = {},
        onReportRoomClick = {},
        onMenuActionClick = {},
        onDeclineInviteAndBlockUser = {},
        acceptDeclineInviteView = {},
        leaveRoomView = {}
    )
}

@Preview
@Composable
internal fun HomeViewA11yPreview() = ElementPreview {
    HomeView(
        homeState = aHomeState(),
        onRoomClick = {},
        onUserProfileClick = {},
        onSettingsClick = {},
        onSetUpRecoveryClick = {},
        onConfirmRecoveryKeyClick = {},
        onStartChatClick = {},
        onCreateChannelClick = {},
        onSearchUserClick = {},
        onSearchUsers = { emptyList() },
        onAddContact = { _, _, _, _ -> false },
        onUpdateContact = { _, _, _, _ -> false },
        onCreateSpaceClick = {},
        onRoomSettingsClick = {},
        onReportRoomClick = {},
        onMenuActionClick = {},
        onDeclineInviteAndBlockUser = {},
        acceptDeclineInviteView = {},
        leaveRoomView = {}
    )
}

private fun invitePhoneViaSms(context: Context, phone: String) {
    val intent = android.content.Intent(
        android.content.Intent.ACTION_SENDTO,
        android.net.Uri.parse("smsto:" + android.net.Uri.encode(phone)),
    ).apply {
        putExtra("sms_body", "Привет! Я в Сетке — присоединяйся: https://setka-matrix.ru")
        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

private fun askFullScreenIntentPermissionOnce(context: Context) {
    if (android.os.Build.VERSION.SDK_INT < 34) return
    val activity = context as? android.app.Activity ?: return
    runCatching {
        val manager = activity.getSystemService(android.app.NotificationManager::class.java) ?: return
        if (manager.canUseFullScreenIntent()) return
        val prefs = activity.getSharedPreferences("setka_prefs", Context.MODE_PRIVATE)
        if (prefs.getBoolean("asked_full_screen_intent", false)) return
        prefs.edit().putBoolean("asked_full_screen_intent", true).apply()
        activity.startActivity(
            android.content.Intent(
                android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                android.net.Uri.parse("package:${activity.packageName}"),
            )
        )
    }
}
