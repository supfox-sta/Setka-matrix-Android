/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.user.editprofile

import io.element.android.libraries.architecture.AsyncAction
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.ui.media.AvatarAction
import io.element.android.libraries.permissions.api.PermissionsState

data class EditUserProfileState(
    val userId: UserId,
    val displayName: String,
    val userAvatarUrl: String?,
    val bio: String,
    val profileColorHex: String,
    val profileBackgroundUrl: String?,
    val isSetkaPlusActive: Boolean,
    val emailAddress: String?,
    val hasVerifiedEmail: Boolean,
    val phoneNumber: String?,
    val avatarActions: kotlinx.collections.immutable.ImmutableList<AvatarAction>,
    val saveButtonEnabled: Boolean,
    val saveAction: AsyncAction<Unit>,
    val cameraPermissionState: PermissionsState,
    val eventSink: (EditUserProfileEvent) -> Unit,
    val profileBackgroundIsVideo: Boolean = false,
    /** Server-side status of a just-picked video background (uploading / received / error). */
    val profileBackgroundStatus: String? = null,
    /** Local file with the downloaded video background (when the saved background is a video). */
    val profileBackgroundVideoPath: String? = null,
)
