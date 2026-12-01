/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl

import android.app.Activity
import android.os.Parcelable
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.coroutineScope
import com.bumble.appyx.core.lifecycle.subscribe
import com.bumble.appyx.core.modality.BuildContext
import com.bumble.appyx.core.node.Node
import com.bumble.appyx.core.node.node
import com.bumble.appyx.core.plugin.Plugin
import com.bumble.appyx.navmodel.backstack.BackStack
import com.bumble.appyx.navmodel.backstack.operation.pop
import com.bumble.appyx.navmodel.backstack.operation.push
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedInject
import im.vector.app.features.analytics.plan.MobileScreen
import io.element.android.annotations.ContributesNode
import io.element.android.features.home.api.HomeEntryPoint
import io.element.android.features.home.impl.components.RoomListMenuAction
import io.element.android.features.home.impl.model.RoomListRoomSummary
import io.element.android.features.home.impl.recent.SetkaRecentRoomsStore
import io.element.android.features.home.impl.roomlist.RoomListEvent
import io.element.android.features.invite.api.InviteData
import io.element.android.features.invite.api.acceptdecline.AcceptDeclineInviteView
import io.element.android.features.invite.api.declineandblock.DeclineInviteAndBlockEntryPoint
import io.element.android.features.forward.api.ForwardEntryPoint
import io.element.android.features.leaveroom.api.LeaveRoomRenderer
import io.element.android.features.logout.api.direct.DirectLogoutView
import io.element.android.features.reportroom.api.ReportRoomEntryPoint
import io.element.android.features.rolesandpermissions.api.ChangeRoomMemberRolesEntryPoint
import io.element.android.features.rolesandpermissions.api.ChangeRoomMemberRolesListType
import io.element.android.libraries.architecture.AsyncData
import io.element.android.libraries.architecture.BackstackView
import io.element.android.libraries.architecture.BaseFlowNode
import io.element.android.libraries.architecture.appyx.launchMolecule
import io.element.android.libraries.architecture.callback
import io.element.android.libraries.core.extensions.runCatchingExceptions
import io.element.android.libraries.deeplink.api.usecase.InviteFriendsUseCase
import io.element.android.libraries.designsystem.components.ProgressDialog
import io.element.android.libraries.designsystem.utils.DelayedVisibility
import io.element.android.libraries.di.SessionScope
import io.element.android.libraries.di.annotations.SessionCoroutineScope
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.core.EventId
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.api.timeline.TimelineProvider
import io.element.android.services.analytics.api.AnalyticsService
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.parcelize.Parcelize
import timber.log.Timber
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.milliseconds
import io.element.android.libraries.matrix.api.room.StartDMResult
import io.element.android.libraries.matrix.api.room.startDM

@ContributesNode(SessionScope::class)
@AssistedInject
class HomeFlowNode(
    @Assisted buildContext: BuildContext,
    @Assisted plugins: List<Plugin>,
    private val matrixClient: MatrixClient,
    private val presenter: HomePresenter,
    private val inviteFriendsUseCase: InviteFriendsUseCase,
    private val analyticsService: AnalyticsService,
    private val acceptDeclineInviteView: AcceptDeclineInviteView,
    private val directLogoutView: DirectLogoutView,
    private val reportRoomEntryPoint: ReportRoomEntryPoint,
    private val declineInviteAndBlockUserEntryPoint: DeclineInviteAndBlockEntryPoint,
    private val changeRoomMemberRolesEntryPoint: ChangeRoomMemberRolesEntryPoint,
    private val forwardEntryPoint: ForwardEntryPoint,
    private val leaveRoomRenderer: LeaveRoomRenderer,
    private val setkaRecentRoomsStore: SetkaRecentRoomsStore,
    @SessionCoroutineScope private val sessionCoroutineScope: CoroutineScope,
) : BaseFlowNode<HomeFlowNode.NavTarget>(
    backstack = BackStack(
        initialElement = NavTarget.Root,
        savedStateMap = buildContext.savedStateMap,
    ),
    buildContext = buildContext,
    plugins = plugins
) {
    private val callback: HomeEntryPoint.Callback = callback()
    private val stateFlow = launchMolecule { presenter.present() }

    override fun onBuilt() {
        super.onBuilt()
        lifecycle.subscribe(
            onResume = {
                analyticsService.screen(MobileScreen(screenName = MobileScreen.ScreenName.Home))
            }
        )
        whenChildAttached {
            commonLifecycle: Lifecycle,
            changeRoomMemberRolesNode: ChangeRoomMemberRolesEntryPoint.NodeProxy,
            ->
            commonLifecycle.coroutineScope.launch {
                val isNewOwnerSelected = changeRoomMemberRolesNode.waitForCompletion()
                withContext(NonCancellable) {
                    backstack.pop()
                    if (isNewOwnerSelected) {
                        onNewOwnersSelected(changeRoomMemberRolesNode.roomId)
                    }
                }
            }
        }
    }

    sealed interface NavTarget : Parcelable {
        @Parcelize
        data object Root : NavTarget

        @Parcelize
        data class ReportRoom(val roomId: RoomId) : NavTarget

        @Parcelize
        data class DeclineInviteAndBlockUser(val inviteData: InviteData) : NavTarget

        @Parcelize
        data class SelectNewOwnersWhenLeavingRoom(val roomId: RoomId) : NavTarget

        @Parcelize
        data class ForwardFeedPost(val roomId: RoomId, val eventId: EventId) : NavTarget
    }

    private fun navigateToReportRoom(roomId: RoomId) {
        backstack.push(NavTarget.ReportRoom(roomId))
    }

    private fun navigateToDeclineInviteAndBlockUser(roomSummary: RoomListRoomSummary) {
        backstack.push(NavTarget.DeclineInviteAndBlockUser(roomSummary.toInviteData()))
    }

    private fun onMenuActionClick(activity: Activity, roomListMenuAction: RoomListMenuAction) {
        when (roomListMenuAction) {
            RoomListMenuAction.InviteFriends -> {
                inviteFriendsUseCase.execute(activity)
            }
            RoomListMenuAction.ReportBug -> {
                callback.navigateToBugReport()
            }
        }
    }

    private fun navigateToSelectNewOwnersWhenLeavingRoom(roomId: RoomId) {
        backstack.push(NavTarget.SelectNewOwnersWhenLeavingRoom(roomId))
    }

    private fun onNewOwnersSelected(roomId: RoomId) {
        stateFlow.value.roomListState.eventSink(RoomListEvent.LeaveRoom(roomId, needsConfirmation = false))
    }

    private fun navigateToForwardFeedPost(roomId: RoomId, eventId: EventId) {
        sessionCoroutineScope.launch {
            runCatchingExceptions {
                matrixClient.getJoinedRoom(roomId) ?: matrixClient.joinRoom(roomId).getOrThrow()
            }.onSuccess {
                backstack.push(NavTarget.ForwardFeedPost(roomId, eventId))
            }.onFailure { error ->
                if (error !is CancellationException) {
                    Timber.w(error, "Failed to join channel $roomId for forward")
                }
            }
        }
    }

    private fun rootNode(buildContext: BuildContext): Node {
        return node(buildContext) { modifier ->
            val state by stateFlow.collectAsState()
            val activity = requireNotNull(LocalActivity.current)

            val loadingJoinedRoomJob = remember { mutableStateOf<AsyncData<Job>>(AsyncData.Uninitialized) }
            if (loadingJoinedRoomJob.value.isLoading()) {
                DelayedVisibility(duration = 400.milliseconds) {
                    ProgressDialog(
                        onDismissRequest = {
                            loadingJoinedRoomJob.value.dataOrNull()?.cancel()
                            loadingJoinedRoomJob.value = AsyncData.Uninitialized
                        }
                    )
                }
            }

            fun navigateToRoom(
                roomId: RoomId,
                focusedEventId: EventId? = null,
                threadRootId: EventId? = null,
            ) {
                if (!loadingJoinedRoomJob.value.isUninitialized()) {
                    Timber.w("Already loading a room, ignoring navigateToRoom for $roomId")
                    return
                }

                sessionCoroutineScope.launch {
                    setkaRecentRoomsStore.recordRoom(roomId)
                }

                val job = sessionCoroutineScope.launch {
                    runCatchingExceptions {
                        matrixClient.getJoinedRoom(roomId)
                    }.fold(
                        onSuccess = { joinedRoom ->
                            if (isActive) {
                                callback.navigateToRoom(roomId, joinedRoom, focusedEventId, threadRootId)
                                loadingJoinedRoomJob.value = AsyncData.Success(coroutineContext.job)
                                // Wait a bit before resetting the state to avoid allowing to open several rooms
                                delay(200.milliseconds)
                                loadingJoinedRoomJob.value = AsyncData.Uninitialized
                            }
                        },
                        onFailure = {
                            // If the operation wasn't cancelled, navigate without the room, using the room id
                            if (it !is CancellationException) {
                                callback.navigateToRoom(roomId, null)
                            }
                            loadingJoinedRoomJob.value = AsyncData.Failure(error = it, prevData = coroutineContext.job)
                            // Wait a bit before resetting the state to avoid allowing to open several rooms
                            delay(200.milliseconds)
                            loadingJoinedRoomJob.value = AsyncData.Uninitialized
                        }
                    )
                }
                loadingJoinedRoomJob.value = AsyncData.Loading(job)
            }

            fun navigateToUserFromSearch(userId: UserId) {
                sessionCoroutineScope.launch {
                    when (val dmResult = matrixClient.startDM(userId, createIfDmDoesNotExist = true)) {
                        is StartDMResult.Success -> navigateToRoom(dmResult.roomId)
                        else -> callback.navigateToUserProfile(userId)
                    }
                }
            }

            fun navigateToPublicChannel(roomId: RoomId) {
                sessionCoroutineScope.launch {
                    runCatchingExceptions {
                        matrixClient.getJoinedRoom(roomId) ?: matrixClient.joinRoom(roomId).getOrThrow()
                    }.onSuccess {
                        navigateToRoom(roomId)
                    }.onFailure { error ->
                        if (error !is CancellationException) {
                            Timber.w(error, "Failed to join public channel $roomId")
                        }
                    }
                }
            }

            HomeView(
                homeState = state,
                onRoomClick = ::navigateToRoom,
                onUserProfileClick = callback::navigateToUserProfile,
                onSettingsClick = callback::navigateToSettings,
                onEditProfileClick = callback::navigateToEditProfile,
                onStartChatClick = callback::navigateToCreateRoom,
                onCreateChannelClick = callback::navigateToCreateChannel,
                onJoinPublicChannelClick = ::navigateToPublicChannel,
                onOpenRoomEvent = { roomId, eventId ->
                    sessionCoroutineScope.launch {
                        runCatchingExceptions {
                            matrixClient.getJoinedRoom(roomId) ?: matrixClient.joinRoom(roomId).getOrThrow()
                        }.onSuccess {
                            navigateToRoom(roomId, focusedEventId = eventId, threadRootId = eventId)
                        }.onFailure { error ->
                            if (error !is CancellationException) {
                                Timber.w(error, "Failed to open feed post $eventId in $roomId")
                            }
                        }
                    }
                },
                onSharePost = ::navigateToForwardFeedPost,
                onSearchUserClick = ::navigateToUserFromSearch,
                onSearchUsers = { query ->
                    val trimmed = query.trim()
                    val isEmail = !trimmed.startsWith("@") && trimmed.contains("@") && trimmed.contains(".")
                    val isE164Phone = trimmed.startsWith("+") && trimmed.drop(1).all { it.isDigit() } && trimmed.length >= 8

                    val mxid = if (isEmail || isE164Phone) {
                        val medium = if (isEmail) "email" else "msisdn"
                        val lookupBody = JSONObject()
                            .put("medium", medium)
                            .put("address", trimmed)
                            .toString()
                            .encodeToByteArray()
                        matrixClient.executeAuthenticatedRequest(
                            method = "POST",
                            path = "/_matrix/client/v3/setka/3pid/lookup",
                            body = lookupBody,
                        )
                            .mapCatching { bytes -> JSONObject(bytes.decodeToString()).optString("mxid").trim() }
                            .getOrNull()
                            ?.takeIf { it.isNotBlank() }
                    } else {
                        null
                    }

                    if (mxid != null) {
                        matrixClient.getProfile(UserId(mxid)).getOrNull()?.let(::listOf).orEmpty()
                    } else {
                        matrixClient.searchUsers(trimmed, 20)
                            .getOrNull()
                            ?.results
                            ?.toList()
                            .orEmpty()
                    }
                },
                onAddContact = { user, displayName, email, phone ->
                    when (val dmResult = matrixClient.startDM(user.userId, createIfDmDoesNotExist = true)) {
                        is StartDMResult.Success -> {
                            matrixClient.putContact(
                                roomId = dmResult.roomId,
                                displayName = displayName,
                                email = email,
                                phone = phone,
                            ).isSuccess
                        }
                        else -> false
                    }
                },
                onUpdateContact = { contact, displayName, email, phone ->
                    matrixClient.putContact(
                        roomId = contact.roomId,
                        displayName = displayName,
                        email = email,
                        phone = phone,
                    ).isSuccess
                },
                onCreateSpaceClick = callback::navigateToCreateSpace,
                onSetUpRecoveryClick = callback::navigateToSetUpRecovery,
                onConfirmRecoveryKeyClick = callback::navigateToEnterRecoveryKey,
                onRoomSettingsClick = callback::navigateToRoomSettings,
                onMenuActionClick = { onMenuActionClick(activity, it) },
                onReportRoomClick = ::navigateToReportRoom,
                onDeclineInviteAndBlockUser = ::navigateToDeclineInviteAndBlockUser,
                modifier = modifier,
                acceptDeclineInviteView = {
                    acceptDeclineInviteView.Render(
                        state = state.roomListState.acceptDeclineInviteState,
                        onAcceptInviteSuccess = ::navigateToRoom,
                        onDeclineInviteSuccess = { },
                        modifier = Modifier
                    )
                },
                leaveRoomView = {
                    leaveRoomRenderer.Render(
                        state = state.roomListState.leaveRoomState,
                        onSelectNewOwners = ::navigateToSelectNewOwnersWhenLeavingRoom,
                        modifier = Modifier
                    )
                }
            )
            directLogoutView.Render(state.directLogoutState)
        }
    }

    @Composable
    override fun View(modifier: Modifier) {
        BackstackView()
    }

    override fun resolve(navTarget: NavTarget, buildContext: BuildContext): Node {
        return when (navTarget) {
            is NavTarget.ReportRoom -> {
                reportRoomEntryPoint.createNode(
                    parentNode = this,
                    buildContext = buildContext,
                    roomId = navTarget.roomId,
                )
            }
            is NavTarget.DeclineInviteAndBlockUser -> {
                declineInviteAndBlockUserEntryPoint.createNode(
                    parentNode = this,
                    buildContext = buildContext,
                    inviteData = navTarget.inviteData,
                )
            }
            is NavTarget.SelectNewOwnersWhenLeavingRoom -> {
                val room = runBlocking { matrixClient.getJoinedRoom(navTarget.roomId) } ?: error("Room ${navTarget.roomId} not found")
                changeRoomMemberRolesEntryPoint.createNode(
                    parentNode = this,
                    buildContext = buildContext,
                    room = room,
                    listType = ChangeRoomMemberRolesListType.SelectNewOwnersWhenLeaving,
                )
            }
            NavTarget.Root -> rootNode(buildContext)
            is NavTarget.ForwardFeedPost -> {
                val room = runBlocking { matrixClient.getJoinedRoom(navTarget.roomId) }
                    ?: error("Room ${navTarget.roomId} not found")
                val timelineProvider = TimelineProvider { MutableStateFlow(room.liveTimeline) }
                val params = ForwardEntryPoint.Params(navTarget.eventId, timelineProvider)
                val forwardCallback = object : ForwardEntryPoint.Callback {
                    override fun onDone(roomIds: List<RoomId>) {
                        backstack.pop()
                        roomIds.singleOrNull()?.let { targetRoomId ->
                            sessionCoroutineScope.launch {
                                runCatchingExceptions {
                                    matrixClient.getJoinedRoom(targetRoomId)
                                }.fold(
                                    onSuccess = { joinedRoom ->
                                        this@HomeFlowNode.callback.navigateToRoom(targetRoomId, joinedRoom)
                                    },
                                    onFailure = {
                                        if (it !is CancellationException) {
                                            this@HomeFlowNode.callback.navigateToRoom(targetRoomId, null)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
                forwardEntryPoint.createNode(
                    parentNode = this,
                    buildContext = buildContext,
                    params = params,
                    callback = forwardCallback,
                )
            }
        }
    }
}
