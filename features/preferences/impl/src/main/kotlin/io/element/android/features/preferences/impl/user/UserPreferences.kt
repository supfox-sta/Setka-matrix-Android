/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2022-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.user

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.element.android.compound.theme.ElementTheme
import io.element.android.libraries.designsystem.components.avatar.Avatar
import io.element.android.libraries.designsystem.components.avatar.AvatarSize
import io.element.android.libraries.designsystem.components.avatar.AvatarType
import io.element.android.libraries.matrix.ui.model.getAvatarData
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.matrix.api.user.MatrixUser
import io.element.android.libraries.matrix.ui.components.MatrixUserHeader
import io.element.android.libraries.matrix.ui.components.MatrixUserWithNullProvider

@Composable
fun UserPreferences(
    user: MatrixUser?,
    modifier: Modifier = Modifier,
    backgroundMxc: String? = null,
) {
    // Setka: Telegram-like account header — profile backdrop (or blurred avatar) under an accent gradient.
    val accent = ElementTheme.colors.iconAccentPrimary
    val backdrop: Any? = backgroundMxc?.let {
        io.element.android.libraries.matrix.ui.media.MediaRequestData(
            io.element.android.libraries.matrix.api.media.MediaSource(it),
            io.element.android.libraries.matrix.ui.media.MediaRequestData.Kind.Content,
        )
    } ?: user?.avatarUrl?.let {
        io.element.android.libraries.matrix.ui.media.MediaRequestData(
            io.element.android.libraries.matrix.api.media.MediaSource(it),
            io.element.android.libraries.matrix.ui.media.MediaRequestData.Kind.Content,
        )
    }
    androidx.compose.foundation.layout.Box(
        modifier = modifier
            .fillMaxWidth()
            .androidx_clipRounded()
    ) {
        if (backdrop != null) {
            coil3.compose.AsyncImage(
                model = backdrop,
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .then(if (backgroundMxc == null) Modifier.androidx_blur() else Modifier),
            )
        }
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .matchParentSize()
                .androidx_background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(accent.copy(alpha = 0.55f), accent.copy(alpha = 0.78f))
                    )
                ),
        )
        androidx.compose.foundation.layout.Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp, bottom = 20.dp),
            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
        ) {
            if (user != null) {
                Avatar(
                    avatarData = user.getAvatarData(size = AvatarSize.UserHeader),
                    avatarType = AvatarType.User,
                )
                androidx.compose.material3.Text(
                    text = user.displayName?.takeIf { it.isNotBlank() } ?: user.userId.value,
                    color = androidx.compose.ui.graphics.Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.padding(top = 12.dp),
                )
                androidx.compose.material3.Text(
                    text = "в сети",
                    color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.78f),
                    fontSize = 14.sp,
                    maxLines = 1,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

private fun Modifier.androidx_clipRounded(): Modifier =
    this.then(Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp)))

private fun Modifier.androidx_blur(): Modifier = this.then(Modifier.blur(24.dp))

private fun Modifier.androidx_background(brush: androidx.compose.ui.graphics.Brush): Modifier =
    this.then(Modifier.background(brush))

@PreviewsDayNight
@Composable
internal fun UserPreferencesPreview(@PreviewParameter(MatrixUserWithNullProvider::class) matrixUser: MatrixUser?) = ElementPreview {
    UserPreferences(matrixUser)
}
