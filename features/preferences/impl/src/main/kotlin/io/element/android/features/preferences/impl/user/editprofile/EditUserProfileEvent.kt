/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.user.editprofile

import io.element.android.libraries.matrix.ui.media.AvatarAction

sealed interface EditUserProfileEvent {
    data class HandleAvatarAction(val action: AvatarAction) : EditUserProfileEvent
    data class UpdateDisplayName(val name: String) : EditUserProfileEvent
    data class UpdateBio(val bio: String) : EditUserProfileEvent
    data object OpenChangePhone : EditUserProfileEvent
    data object OpenChangeEmail : EditUserProfileEvent
    data object OpenProfileCustomization : EditUserProfileEvent
    data object PickProfileBackground : EditUserProfileEvent
    data class SetAvatarUri(val uri: String) : EditUserProfileEvent
    data class SetBackgroundUri(val uri: String) : EditUserProfileEvent
    data object RemoveProfileBackground : EditUserProfileEvent
    data object SignOut : EditUserProfileEvent
    data object Exit : EditUserProfileEvent
    data object DiscardChanges : EditUserProfileEvent
    data object Save : EditUserProfileEvent
    data object CloseDialog : EditUserProfileEvent
}
