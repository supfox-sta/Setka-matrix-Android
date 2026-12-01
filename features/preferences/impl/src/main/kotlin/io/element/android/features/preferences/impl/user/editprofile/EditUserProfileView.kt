/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.user.editprofile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.preferences.impl.R
import io.element.android.libraries.architecture.AsyncAction
import io.element.android.libraries.designsystem.components.async.AsyncActionView
import io.element.android.libraries.designsystem.components.async.AsyncActionViewDefaults
import io.element.android.libraries.designsystem.components.avatar.AvatarData
import io.element.android.libraries.designsystem.components.avatar.AvatarSize
import io.element.android.libraries.designsystem.components.avatar.AvatarType
import io.element.android.libraries.designsystem.components.button.BackButton
import io.element.android.libraries.designsystem.components.dialogs.SaveChangesDialog
import io.element.android.libraries.designsystem.components.preferences.PreferenceCategory
import io.element.android.libraries.designsystem.modifiers.clearFocusOnTap
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.Button
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.IconButton
import io.element.android.libraries.designsystem.theme.components.OutlinedButton
import io.element.android.libraries.designsystem.theme.components.Scaffold
import io.element.android.libraries.designsystem.theme.components.Surface
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.theme.components.TextButton
import io.element.android.libraries.designsystem.theme.components.TextField
import io.element.android.libraries.designsystem.theme.components.TopAppBar
import io.element.android.libraries.designsystem.theme.parseSetkaColorOrNull
import io.element.android.libraries.matrix.api.media.MediaSource
import io.element.android.libraries.matrix.ui.components.AvatarActionBottomSheet
import io.element.android.libraries.matrix.ui.components.AvatarPickerState
import io.element.android.libraries.matrix.ui.components.AvatarPickerView
import io.element.android.libraries.matrix.ui.media.MediaRequestData
import io.element.android.libraries.permissions.api.PermissionsView
import io.element.android.libraries.ui.strings.CommonStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditUserProfileView(
    state: EditUserProfileState,
    onEditProfileSuccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val isAvatarActionsSheetVisible = remember { mutableStateOf(false) }
    var showAvatarPicker by remember { mutableStateOf(false) }
    var showBackgroundPicker by remember { mutableStateOf(false) }

    fun onBackClick() {
        focusManager.clearFocus()
        state.eventSink(EditUserProfileEvent.Exit)
    }

    BackHandler(enabled = true, onBack = ::onBackClick)

    Scaffold(
        modifier = modifier.clearFocusOnTap(focusManager),
        topBar = {
            TopAppBar(
                title = { },
                navigationIcon = { BackButton(::onBackClick) },
                actions = {
                    TextButton(
                        text = stringResource(R.string.screen_edit_profile_done),
                        enabled = state.saveButtonEnabled,
                        onClick = {
                            focusManager.clearFocus()
                            state.eventSink(EditUserProfileEvent.Save)
                        },
                    )
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .consumeWindowInsets(padding)
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState()),
        ) {
            EditProfileHeaderSection(
                state = state,
                onPickBackground = { focusManager.clearFocus(); showBackgroundPicker = true },
                onAvatarClick = {
                    focusManager.clearFocus()
                    isAvatarActionsSheetVisible.value = true
                },
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Аккаунт",
                style = ElementTheme.typography.fontBodyMdMedium,
                color = ElementTheme.colors.textActionAccent,
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 4.dp),
            )
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(20.dp),
                color = ElementTheme.colors.bgSubtleSecondary,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    EditProfileInfoRow(
                        label = stringResource(R.string.screen_edit_profile_phone_label) + " · нажмите, чтобы изменить",
                        value = state.phoneNumber ?: stringResource(R.string.screen_edit_profile_phone_empty),
                        onClick = { state.eventSink(EditUserProfileEvent.OpenChangePhone) },
                    )
                    EditProfileInfoDivider()
                    EditProfileInfoRow(
                        label = stringResource(R.string.screen_edit_profile_email_label) + " · нажмите, чтобы " +
                            if (state.hasVerifiedEmail) "изменить" else "добавить",
                        value = state.emailAddress ?: stringResource(R.string.screen_edit_profile_email_empty),
                        onClick = { state.eventSink(EditUserProfileEvent.OpenChangeEmail) },
                    )
                    EditProfileInfoDivider()
                    EditProfileInfoRow(
                        label = stringResource(R.string.screen_edit_profile_username_label),
                        value = state.userId.value,
                        onClick = null,
                    )
                }
            }
            if (!state.hasVerifiedEmail) {
                Text(
                    text = stringResource(R.string.screen_edit_profile_email_required_for_phone),
                    style = ElementTheme.typography.fontBodySmRegular,
                    color = ElementTheme.colors.textSecondary,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 8.dp),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(20.dp),
                color = ElementTheme.colors.bgSubtleSecondary,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    EditProfileActionRow(
                        icon = CompoundIcons.Edit(),
                        iconColor = Color(0xFFE53935),
                        text = stringResource(R.string.screen_edit_profile_customization_button),
                        onClick = { state.eventSink(EditUserProfileEvent.OpenProfileCustomization) },
                    )
                    EditProfileInfoDivider()
                    EditProfileActionRow(
                        icon = CompoundIcons.SignOut(),
                        iconColor = Color(0xFFFF3B30),
                        text = stringResource(CommonStrings.action_signout),
                        textColor = Color(0xFFFF3B30),
                        onClick = { state.eventSink(EditUserProfileEvent.SignOut) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        AvatarActionBottomSheet(
            actions = state.avatarActions,
            isVisible = isAvatarActionsSheetVisible.value,
            onDismiss = { isAvatarActionsSheetVisible.value = false },
            onSelectAction = {
                if (it == io.element.android.libraries.matrix.ui.media.AvatarAction.ChoosePhoto) {
                    showAvatarPicker = true
                } else {
                    state.eventSink(EditUserProfileEvent.HandleAvatarAction(it))
                }
            },
        )
        if (showAvatarPicker) {
            SetkaImagePickFlow(
                circle = true,
                aspect = 1f,
                title = "Фото профиля",
                onDismiss = { showAvatarPicker = false },
                onResult = {
                    showAvatarPicker = false
                    state.eventSink(EditUserProfileEvent.SetAvatarUri(it.toString()))
                },
            )
        }
        if (showBackgroundPicker) {
            SetkaImagePickFlow(
                circle = false,
                aspect = 1.125f,
                allowVideo = true,
                title = "Фон профиля",
                onDismiss = { showBackgroundPicker = false },
                onResult = {
                    showBackgroundPicker = false
                    state.eventSink(EditUserProfileEvent.SetBackgroundUri(it.toString()))
                },
            )
        }

        AsyncActionView(
            async = state.saveAction,
            progressDialog = {
                AsyncActionViewDefaults.ProgressDialog(
                    progressText = if (state.profileBackgroundIsVideo && state.profileBackgroundUrl?.startsWith("mxc://") == false) {
                        "Загружаем видео-фон на сервер…"
                    } else {
                        stringResource(R.string.screen_edit_profile_updating_details)
                    },
                )
            },
            confirmationDialog = { confirming ->
                when (confirming) {
                    is AsyncAction.ConfirmingCancellation -> {
                        SaveChangesDialog(
                            onSaveClick = { state.eventSink(EditUserProfileEvent.Save) },
                            onDiscardClick = { state.eventSink(EditUserProfileEvent.DiscardChanges) },
                            onDismiss = { state.eventSink(EditUserProfileEvent.CloseDialog) },
                        )
                    }
                }
            },
            onSuccess = { onEditProfileSuccess() },
            errorTitle = { stringResource(R.string.screen_edit_profile_error_title) },
            errorMessage = { stringResource(R.string.screen_edit_profile_error) },
            onErrorDismiss = { state.eventSink(EditUserProfileEvent.CloseDialog) },
        )
    }

    PermissionsView(state = state.cameraPermissionState)
}

@Composable
private fun EditProfileHeaderSection(
    state: EditUserProfileState,
    onAvatarClick: () -> Unit,
    onPickBackground: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val baseColor = parseSetkaColorOrNull(state.profileColorHex) ?: ElementTheme.colors.bgSubtlePrimary
    val gradient = Brush.verticalGradient(
        listOf(
            baseColor.copy(alpha = 0.44f),
            baseColor.copy(alpha = 0.24f),
            baseColor.copy(alpha = 0.16f),
        )
    )
    val useDarkText = baseColor.luminance() > 0.52f
    val headerTextColor = if (useDarkText) {
        Color.Black.copy(alpha = 0.9f)
    } else {
        Color.White.copy(alpha = 0.96f)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .clipToBounds()
                .background(baseColor),
            contentAlignment = Alignment.Center,
        ) {
            val backgroundModel = state.profileBackgroundUrl?.takeIf { it.isNotBlank() }
            if (backgroundModel != null) {
                val imageModel = if (backgroundModel.startsWith("mxc://")) {
                    MediaRequestData(MediaSource(backgroundModel), MediaRequestData.Kind.Content)
                } else {
                    backgroundModel
                }
                if (state.profileBackgroundIsVideo && !backgroundModel.startsWith("mxc://")) {
                    // Just-picked (trimmed) video: looping muted preview.
                    CenterCropVideo(source = backgroundModel, modifier = Modifier.fillMaxSize())

                } else if (state.profileBackgroundIsVideo && state.profileBackgroundVideoPath != null) {
                    // Video already saved on the server: downloaded by the presenter, played here.
                    CenterCropVideo(source = state.profileBackgroundVideoPath, modifier = Modifier.fillMaxSize())
                } else if (!state.profileBackgroundIsVideo) {
                    AsyncImage(
                        model = imageModel,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        alpha = 0.76f,
                    )
                }
                if (state.profileBackgroundIsVideo) {
                    androidx.compose.material3.Text(
                        text = if (backgroundModel.startsWith("mxc://")) {
                            "▶ Видео-фон сохранён на сервере"
                        } else {
                            state.profileBackgroundStatus ?: "▶ Видео-фон выбран · загрузится при сохранении"
                        },
                        color = androidx.compose.ui.graphics.Color.White,
                        fontSize = androidx.compose.ui.unit.TextUnit(12f, androidx.compose.ui.unit.TextUnitType.Sp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                            .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(gradient)
            )
            if (state.isSetkaPlusActive) {
                IconButton(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    onClick = onPickBackground,
                ) {
                    Icon(
                        imageVector = CompoundIcons.Image(),
                        contentDescription = stringResource(R.string.screen_profile_customization_background_title),
                        tint = headerTextColor,
                    )
                }
                if (!state.profileBackgroundUrl.isNullOrBlank()) {
                    IconButton(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                        onClick = { state.eventSink(EditUserProfileEvent.RemoveProfileBackground) },
                    ) {
                        Icon(
                            imageVector = CompoundIcons.Delete(),
                            contentDescription = stringResource(CommonStrings.action_remove),
                            tint = headerTextColor,
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                AvatarPickerView(
                    state = remember(state.userAvatarUrl, state.displayName, state.userId) {
                        AvatarPickerState.Selected(
                            avatarData = AvatarData(
                                id = state.userId.value,
                                name = state.displayName,
                                size = AvatarSize.UserHeader,
                                url = state.userAvatarUrl,
                            ),
                            type = AvatarType.User,
                        )
                    },
                    onClick = onAvatarClick,
                )
                Spacer(modifier = Modifier.height(12.dp))
                BasicTextField(
                    value = state.displayName,
                    onValueChange = { state.eventSink(EditUserProfileEvent.UpdateDisplayName(it)) },
                    singleLine = true,
                    textStyle = ElementTheme.typography.fontHeadingLgBold.copy(
                        color = headerTextColor,
                        textAlign = TextAlign.Center,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { innerTextField ->
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (state.displayName.isBlank()) {
                                Text(
                                    text = stringResource(R.string.screen_edit_profile_display_name_placeholder),
                                    style = ElementTheme.typography.fontHeadingLgBold,
                                    color = headerTextColor.copy(alpha = 0.55f),
                                    textAlign = TextAlign.Center,
                                )
                            }
                            innerTextField()
                        }
                    },
                )
                Text(
                    text = state.userId.value,
                    style = ElementTheme.typography.fontBodyLgRegular,
                    color = if (useDarkText) Color.Black.copy(alpha = 0.68f) else Color.White.copy(alpha = 0.82f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            shape = RoundedCornerShape(18.dp),
            color = ElementTheme.colors.bgSubtleSecondary,
        ) {
            TextField(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                label = stringResource(R.string.screen_edit_profile_bio_label),
                value = state.bio,
                placeholder = stringResource(R.string.screen_edit_profile_bio_placeholder),
                singleLine = false,
                maxLines = 4,
                onValueChange = { state.eventSink(EditUserProfileEvent.UpdateBio(it)) },
            )
        }
    }
}

@Composable
private fun EditProfileInfoRow(
    label: String,
    value: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = value,
                style = ElementTheme.typography.fontBodyLgMedium,
                color = ElementTheme.colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = ElementTheme.typography.fontBodySmRegular,
                color = ElementTheme.colors.textSecondary,
            )
        }
        if (onClick != null) {
            Icon(
                imageVector = CompoundIcons.ChevronRight(),
                contentDescription = null,
                tint = ElementTheme.colors.iconSecondary,
            )
        }
    }
}

@Composable
private fun EditProfileActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconColor: Color,
    text: String,
    onClick: () -> Unit,
    textColor: Color = ElementTheme.colors.textPrimary,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(iconColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Text(text = text, style = ElementTheme.typography.fontBodyLgRegular, color = textColor, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun EditProfileInfoDivider() {
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(ElementTheme.colors.borderDisabled)
    )
}

/** Looping muted video that fills the box (centre-crop, never stretched). [source] is a file path or a uri. */
@Composable
private fun CenterCropVideo(source: String, modifier: Modifier = Modifier) {
    androidx.compose.runtime.key(source) {
        androidx.compose.ui.viewinterop.AndroidView(
            modifier = modifier,
            factory = { ctx ->
                val container = android.widget.FrameLayout(ctx)
                container.clipChildren = true
                val v = android.widget.VideoView(ctx)
                container.addView(
                    v,
                    android.widget.FrameLayout.LayoutParams(
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                        android.view.Gravity.CENTER,
                    ),
                )
                if (source.startsWith("/")) v.setVideoPath(source) else v.setVideoURI(android.net.Uri.parse(source))
                v.setOnPreparedListener { mp ->
                    mp.isLooping = true
                    mp.setVolume(0f, 0f)
                    fun fit() {
                        val vw = mp.videoWidth
                        val vh = mp.videoHeight
                        val cw = container.width
                        val ch = container.height
                        if (vw > 0 && vh > 0 && cw > 0 && ch > 0) {
                            val scale = kotlin.math.max(cw / vw.toFloat(), ch / vh.toFloat())
                            val lp = v.layoutParams as android.widget.FrameLayout.LayoutParams
                            lp.width = (vw * scale).toInt()
                            lp.height = (vh * scale).toInt()
                            lp.gravity = android.view.Gravity.CENTER
                            v.layoutParams = lp
                        }
                    }
                    if (container.width > 0) fit() else container.post { fit() }
                    v.start()
                }
                container
            },
            onRelease = { (it.getChildAt(0) as? android.widget.VideoView)?.stopPlayback() },
        )
    }
}

@PreviewsDayNight
@Composable
internal fun EditUserProfileViewPreview(@PreviewParameter(EditUserProfileStateProvider::class) state: EditUserProfileState) =
    ElementPreview {
        EditUserProfileView(
            onEditProfileSuccess = {},
            state = state,
        )
    }
