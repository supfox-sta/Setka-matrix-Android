/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.root

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.preferences.impl.R
import io.element.android.features.preferences.impl.user.UserPreferences
import io.element.android.libraries.architecture.coverage.ExcludeFromCoverage
import io.element.android.libraries.designsystem.components.avatar.AvatarSize
import io.element.android.libraries.designsystem.components.list.ListItemContent
import io.element.android.libraries.designsystem.components.preferences.PreferenceCategory
import io.element.android.libraries.designsystem.components.preferences.PreferencePage
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.ElementPreviewDark
import io.element.android.libraries.designsystem.preview.ElementPreviewLight
import io.element.android.libraries.designsystem.preview.PreviewWithLargeHeight
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.HorizontalDivider
import io.element.android.libraries.designsystem.theme.components.IconSource
import io.element.android.libraries.designsystem.theme.components.ListItem
import io.element.android.libraries.designsystem.theme.components.ListItemStyle
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.utils.snackbar.SnackbarHost
import io.element.android.libraries.designsystem.utils.snackbar.rememberSnackbarHostState
import io.element.android.libraries.matrix.api.core.DeviceId
import io.element.android.libraries.matrix.api.user.MatrixUser
import io.element.android.libraries.matrix.ui.components.MatrixUserProvider
import io.element.android.libraries.matrix.ui.components.MatrixUserRow
import io.element.android.libraries.matrix.ui.components.aMatrixUserList
import io.element.android.libraries.ui.strings.CommonStrings

@Composable
fun PreferencesRootView(
    state: PreferencesRootState,
    onBackClick: () -> Unit,
    onAddAccountClick: () -> Unit,
    onSecureBackupClick: () -> Unit,
    onManageAccountClick: (url: String) -> Unit,
    onLinkNewDeviceClick: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenRageShake: () -> Unit,
    onOpenLockScreenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenCustomization: () -> Unit,
    onOpenCallSettings: () -> Unit,
    onOpenDeveloperSettings: () -> Unit,
    onOpenAdvancedSettings: () -> Unit,
    onOpenStorageSettings: () -> Unit,
    onOpenContactsAndPrivacy: () -> Unit,
    onOpenLabs: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenUserProfile: (MatrixUser) -> Unit,
    onOpenBlockedUsers: () -> Unit,
    onSignOutClick: () -> Unit,
    onDeactivateClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = rememberSnackbarHostState(snackbarMessage = state.snackbarMessage)

    // Include pref from other modules
    PreferencePage(
        modifier = modifier,
        onBackClick = onBackClick,
        title = stringResource(id = CommonStrings.common_settings),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) {
        UserPreferences(
            modifier = Modifier.clickable {
                onOpenUserProfile(state.myUser)
            },
            user = state.myUser,
            backgroundMxc = state.myBackgroundMxc,
        )
        if (state.isMultiAccountEnabled) {
            MultiAccountSection(
                state = state,
                onAddAccountClick = onAddAccountClick,
            )
        }
        PreferenceCategory(title = "Приложение") {
            ManageAppSection(
                state = state,
                onOpenNotificationSettings = onOpenNotificationSettings,
                onOpenLockScreenSettings = onOpenLockScreenSettings,
                onSecureBackupClick = onSecureBackupClick,
                onOpenStorageSettings = onOpenStorageSettings,
            )
        }

        PreferenceCategory(title = "Аккаунт") {
            ManageAccountSection(
                state = state,
                onManageAccountClick = onManageAccountClick,
                onLinkNewDeviceClick = onLinkNewDeviceClick,
                onOpenContactsAndPrivacy = onOpenContactsAndPrivacy,
                onOpenBlockedUsers = onOpenBlockedUsers
            )
        }

        PreferenceCategory(title = "Внешний вид и функции") {
            GeneralSection(
                state = state,
                onOpenAbout = onOpenAbout,
                onOpenCustomization = onOpenCustomization,
                onOpenCallSettings = onOpenCallSettings,
                onOpenAnalytics = onOpenAnalytics,
                onOpenRageShake = onOpenRageShake,
                onOpenAdvancedSettings = onOpenAdvancedSettings,
                onOpenDeveloperSettings = onOpenDeveloperSettings,
                onOpenLabs = onOpenLabs,
                onSignOutClick = onSignOutClick,
                onDeactivateClick = onDeactivateClick,
            )
        }

        Footer(
            version = state.version,
            deviceId = state.deviceId,
            onClick = if (!state.showDeveloperSettings) {
                { state.eventSink(PreferencesRootEvents.OnVersionInfoClick) }
            } else {
                null
            }
        )
    }
}

@Composable
private fun ColumnScope.MultiAccountSection(
    state: PreferencesRootState,
    onAddAccountClick: () -> Unit,
) {
    HorizontalDivider(
        thickness = 8.dp,
        color = ElementTheme.colors.bgSubtleSecondary,
    )
    state.otherSessions.forEach { matrixUser ->
        MatrixUserRow(
            modifier = Modifier.clickable {
                state.eventSink(PreferencesRootEvents.SwitchToSession(matrixUser.userId))
            },
            matrixUser = matrixUser,
            avatarSize = AvatarSize.AccountItem,
        )
        HorizontalDivider()
    }
    ListItem(
        leadingContent = setkaColoredIcon(CompoundIcons.Plus(), androidx.compose.ui.graphics.Color(0xFF3B9CFF)),
        headlineContent = {
            Text(stringResource(CommonStrings.common_add_another_account))
        },
        onClick = onAddAccountClick,
    )
    HorizontalDivider(
        thickness = 8.dp,
        color = ElementTheme.colors.bgSubtleSecondary,
    )
}

@Composable
private fun ColumnScope.ManageAppSection(
    state: PreferencesRootState,
    onOpenNotificationSettings: () -> Unit,
    onOpenLockScreenSettings: () -> Unit,
    onSecureBackupClick: () -> Unit,
    onOpenStorageSettings: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(stringResource(id = R.string.screen_notification_settings_title)) },
        supportingContent = { Text("Звуки, звонки, счётчик сообщений") },
        leadingContent = setkaColoredIcon(CompoundIcons.Notifications(), androidx.compose.ui.graphics.Color(0xFFFF8A3D)),
        onClick = onOpenNotificationSettings,
    )
    ListItem(
        headlineContent = { Text(stringResource(id = CommonStrings.common_screen_lock)) },
        supportingContent = { Text("Код-пароль и биометрия") },
        leadingContent = setkaColoredIcon(CompoundIcons.Lock(), androidx.compose.ui.graphics.Color(0xFF34C759)),
        onClick = onOpenLockScreenSettings,
    )
    if (state.showSecureBackup) {
        ListItem(
            headlineContent = { Text(stringResource(id = CommonStrings.common_encryption)) },
            supportingContent = { Text("Ключи и резервная копия") },
            leadingContent = setkaColoredIcon(CompoundIcons.Key(), androidx.compose.ui.graphics.Color(0xFFE5282E)),
            trailingContent = ListItemContent.Badge.takeIf { state.showSecureBackupBadge },
            onClick = onSecureBackupClick,
        )
    }
    ListItem(
        headlineContent = { Text(stringResource(id = R.string.screen_storage_settings_title)) },
        supportingContent = { Text("Кэш и загрузка медиафайлов") },
        leadingContent = setkaColoredIcon(CompoundIcons.Chart(), androidx.compose.ui.graphics.Color(0xFFAF52DE)),
        onClick = onOpenStorageSettings,
    )
}

@Composable
private fun ColumnScope.ManageAccountSection(
    state: PreferencesRootState,
    onManageAccountClick: (url: String) -> Unit,
    onLinkNewDeviceClick: () -> Unit,
    onOpenContactsAndPrivacy: () -> Unit,
    onOpenBlockedUsers: () -> Unit,
) {
    if (state.showLinkNewDevice) {
        ListItem(
            headlineContent = { Text(stringResource(id = CommonStrings.common_link_new_device)) },
            leadingContent = setkaColoredIcon(CompoundIcons.Devices(), androidx.compose.ui.graphics.Color(0xFF00B3A4)),
            onClick = onLinkNewDeviceClick,
        )
    }
    state.accountManagementUrl?.let { url ->
        ListItem(
            headlineContent = { Text(stringResource(id = CommonStrings.action_manage_account)) },
            supportingContent = { Text("Имя, почта, пароль") },
            leadingContent = setkaColoredIcon(CompoundIcons.UserProfile(), androidx.compose.ui.graphics.Color(0xFFFFB300)),
            trailingContent = setkaColoredIcon(CompoundIcons.PopOut(), androidx.compose.ui.graphics.Color(0xFF5E5CE6)),
            onClick = { onManageAccountClick(url) },
        )
    }

    state.devicesManagementUrl?.let { url ->
        ListItem(
            headlineContent = { Text(stringResource(id = CommonStrings.action_manage_devices)) },
            supportingContent = { Text("Активные сеансы") },
            leadingContent = setkaColoredIcon(CompoundIcons.Devices(), androidx.compose.ui.graphics.Color(0xFF3B9CFF)),
            trailingContent = setkaColoredIcon(CompoundIcons.PopOut(), androidx.compose.ui.graphics.Color(0xFFFF8A3D)),
            onClick = { onManageAccountClick(url) },
        )
    }

    if (state.showBlockedUsersItem) {
        ListItem(
            headlineContent = { Text(stringResource(id = CommonStrings.common_blocked_users)) },
            supportingContent = { Text("Список заблокированных") },
            leadingContent = setkaColoredIcon(CompoundIcons.Block(), androidx.compose.ui.graphics.Color(0xFFE5282E)),
            onClick = onOpenBlockedUsers,
        )
    }

    ListItem(
        headlineContent = { Text(text = stringResource(R.string.screen_preferences_contacts_privacy_title)) },
        supportingContent = { Text(text = stringResource(R.string.screen_preferences_contacts_privacy_subtitle)) },
        leadingContent = setkaColoredIcon(CompoundIcons.UserProfile(), androidx.compose.ui.graphics.Color(0xFFE5282E)),
        onClick = onOpenContactsAndPrivacy,
    )

}

@Composable
private fun ColumnScope.GeneralSection(
    state: PreferencesRootState,
    onOpenAbout: () -> Unit,
    onOpenCustomization: () -> Unit,
    onOpenCallSettings: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenRageShake: () -> Unit,
    onOpenAdvancedSettings: () -> Unit,
    onOpenLabs: () -> Unit,
    onOpenDeveloperSettings: () -> Unit,
    onSignOutClick: () -> Unit,
    onDeactivateClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(stringResource(id = CommonStrings.common_about)) },
        supportingContent = { Text("Версия и лицензии") },
        leadingContent = setkaColoredIcon(CompoundIcons.Info(), androidx.compose.ui.graphics.Color(0xFFAF52DE)),
        onClick = onOpenAbout,
    )
    if (state.canReportBug) {
        ListItem(
            headlineContent = { Text(stringResource(id = CommonStrings.common_report_a_problem)) },
            leadingContent = setkaColoredIcon(CompoundIcons.ChatProblem(), androidx.compose.ui.graphics.Color(0xFF00B3A4)),
            onClick = onOpenRageShake
        )
    }
    if (state.showAnalyticsSettings) {
        ListItem(
            headlineContent = { Text(stringResource(id = CommonStrings.common_analytics)) },
            leadingContent = setkaColoredIcon(CompoundIcons.Chart(), androidx.compose.ui.graphics.Color(0xFFFFB300)),
            onClick = onOpenAnalytics,
        )
    }
    ListItem(
        headlineContent = { Text(stringResource(id = CommonStrings.common_advanced_settings)) },
        supportingContent = { Text("Дополнительные параметры") },
        leadingContent = setkaColoredIcon(CompoundIcons.Settings(), androidx.compose.ui.graphics.Color(0xFF5E5CE6)),
        onClick = onOpenAdvancedSettings,
    )
    ListItem(
        headlineContent = { Text(stringResource(id = R.string.screen_preferences_customization_title)) },
        supportingContent = { Text(stringResource(id = R.string.screen_preferences_customization_description)) },
        leadingContent = setkaColoredIcon(CompoundIcons.Settings(), androidx.compose.ui.graphics.Color(0xFF3B9CFF)),
        onClick = onOpenCustomization,
    )
    ListItem(
        headlineContent = { Text(stringResource(id = R.string.screen_preferences_call_settings_title)) },
        supportingContent = { Text(stringResource(id = R.string.screen_preferences_call_settings_description)) },
        leadingContent = setkaColoredIcon(CompoundIcons.VideoCall(), androidx.compose.ui.graphics.Color(0xFFFF8A3D)),
        onClick = onOpenCallSettings,
    )

    if (state.showLabsItem) {
        ListItem(
            headlineContent = { Text(stringResource(id = R.string.screen_labs_title)) },
            leadingContent = setkaColoredIcon(CompoundIcons.Labs(), androidx.compose.ui.graphics.Color(0xFF34C759)),
            onClick = onOpenLabs,
        )
    }

    ListItem(
        headlineContent = { Text(stringResource(id = CommonStrings.action_signout)) },
        leadingContent = setkaColoredIcon(CompoundIcons.SignOut(), androidx.compose.ui.graphics.Color(0xFFE5282E)),
        style = ListItemStyle.Destructive,
        onClick = onSignOutClick,
    )
    if (state.canDeactivateAccount) {
        ListItem(
            headlineContent = { Text(stringResource(id = CommonStrings.action_deactivate_account)) },
            leadingContent = setkaColoredIcon(CompoundIcons.Warning(), androidx.compose.ui.graphics.Color(0xFFE5282E)),
            style = ListItemStyle.Destructive,
            onClick = onDeactivateClick,
        )
    }
    // Put developer settings at the end, so nothing bad happens if the user clicks 8 times to enable the entry
    if (state.showDeveloperSettings) {
        DeveloperPreferencesView(onOpenDeveloperSettings)
    }
}

@Composable
private fun ColumnScope.Footer(
    version: String,
    deviceId: DeviceId?,
    onClick: (() -> Unit)?,
) {
    val text = remember(version, deviceId) {
        buildString {
            append(version)
            if (deviceId != null) {
                append("\n")
                append(deviceId)
            }
        }
    }
    Text(
        modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .padding(top = 16.dp)
            .clickable(enabled = onClick != null, onClick = onClick ?: {})
            .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 24.dp),
        textAlign = TextAlign.Center,
        text = text,
        style = ElementTheme.typography.fontBodySmRegular,
        color = ElementTheme.colors.textSecondary,
    )
}

@Composable
private fun DeveloperPreferencesView(onOpenDeveloperSettings: () -> Unit) {
    ListItem(
        headlineContent = { Text(stringResource(id = CommonStrings.common_developer_options)) },
        leadingContent = setkaColoredIcon(CompoundIcons.Code(), androidx.compose.ui.graphics.Color(0xFF00B3A4)),
        onClick = onOpenDeveloperSettings
    )
}

@PreviewWithLargeHeight
@Composable
internal fun PreferencesRootViewLightPreview(@PreviewParameter(MatrixUserProvider::class) matrixUser: MatrixUser) =
    ElementPreviewLight { ContentToPreview(matrixUser) }

@PreviewWithLargeHeight
@Composable
internal fun PreferencesRootViewDarkPreview(@PreviewParameter(MatrixUserProvider::class) matrixUser: MatrixUser) =
    ElementPreviewDark { ContentToPreview(matrixUser) }

@ExcludeFromCoverage
@Composable
private fun ContentToPreview(matrixUser: MatrixUser) {
    PreferencesRootView(
        state = aPreferencesRootState(myUser = matrixUser),
        onBackClick = {},
        onAddAccountClick = {},
        onOpenAnalytics = {},
        onOpenRageShake = {},
        onOpenDeveloperSettings = {},
        onOpenAdvancedSettings = {},
        onOpenStorageSettings = {},
        onOpenContactsAndPrivacy = {},
        onOpenLabs = {},
        onOpenAbout = {},
        onOpenCustomization = {},
        onOpenCallSettings = {},
        onSecureBackupClick = {},
        onManageAccountClick = {},
        onLinkNewDeviceClick = {},
        onOpenNotificationSettings = {},
        onOpenLockScreenSettings = {},
        onOpenUserProfile = {},
        onOpenBlockedUsers = {},
        onSignOutClick = {},
        onDeactivateClick = {},
    )
}

@PreviewsDayNight
@Composable
internal fun MultiAccountSectionPreview() = ElementPreview {
    Column {
        MultiAccountSection(
            state = aPreferencesRootState(
                otherSessions = aMatrixUserList(),
            ),
            onAddAccountClick = {},
        )
    }
}


/** Coloured rounded-square settings icon: white glyph on a colour tile. */
private fun setkaColoredIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: androidx.compose.ui.graphics.Color,
): ListItemContent = ListItemContent.Custom {
    androidx.compose.foundation.layout.Box(
        modifier = androidx.compose.ui.Modifier
            .size(34.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(9.dp))
            .background(color),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        androidx.compose.material3.Icon(
            imageVector = icon,
            contentDescription = null,
            tint = androidx.compose.ui.graphics.Color.White,
            modifier = androidx.compose.ui.Modifier.size(20.dp),
        )
    }
}
