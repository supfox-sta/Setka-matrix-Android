/*
 * Copyright (c) 2026 Element Creations Ltd.
 * Copyright 2026 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.components

import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.element.android.features.home.impl.model.HomeContact
import io.element.android.features.home.impl.R
import io.element.android.libraries.designsystem.components.avatar.Avatar
import io.element.android.libraries.designsystem.components.avatar.AvatarData
import io.element.android.libraries.designsystem.components.avatar.AvatarSize
import io.element.android.libraries.designsystem.components.avatar.AvatarType
import io.element.android.libraries.designsystem.components.avatar.getBestName
import io.element.android.libraries.designsystem.theme.components.HorizontalDivider
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.matrix.ui.setka.SetkaStatusEmojiInline
import io.element.android.libraries.matrix.api.user.MatrixUser
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

data class PhoneInvite(val name: String, val phone: String)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ContactsContentView(
    contacts: ImmutableList<HomeContact>,
    suggestedUsers: ImmutableList<MatrixUser> = persistentListOf(),
    onSuggestedUserClick: (MatrixUser) -> Unit = {},
    onSuggestedUserAdd: (MatrixUser) -> Unit = {},
    phoneInvites: ImmutableList<PhoneInvite> = persistentListOf(),
    onInvitePhone: (PhoneInvite) -> Unit = {},
    onContactClick: (HomeContact) -> Unit,
    onContactLongClick: (HomeContact) -> Unit,
    lazyListState: LazyListState,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val accent = io.element.android.compound.theme.ElementTheme.colors.iconAccentPrimary
    val textPrimary = io.element.android.compound.theme.ElementTheme.colors.textPrimary
    val textSecondary = io.element.android.compound.theme.ElementTheme.colors.textSecondary
    val queryState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    val query = queryState.value
    // Telegram-like: online contacts first ("sorted by last seen"), then the rest alphabetically.
    val sorted = androidx.compose.runtime.remember(contacts, query) {
        contacts
            .filter { query.isBlank() || it.displayName.contains(query, ignoreCase = true) }
            .sortedWith(
                compareByDescending<HomeContact> { it.presenceText?.contains("в сети", ignoreCase = true) == true }
                    .thenBy { it.displayName.lowercase() }
            )
    }

    if (contacts.isEmpty() && suggestedUsers.isEmpty() && phoneInvites.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = stringResource(id = R.string.screen_home_contacts_empty))
        }
        return
    }

    LazyColumn(
        state = lazyListState,
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        item(key = "contacts-search") {
            androidx.compose.foundation.layout.Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .fillMaxWidth()
                    .androidx_clip(24)
                    .background(io.element.android.compound.theme.ElementTheme.colors.bgSubtleSecondary)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                androidx.compose.material3.Icon(
                    imageVector = io.element.android.compound.tokens.generated.CompoundIcons.Search(),
                    contentDescription = null,
                    tint = textSecondary,
                )
                androidx.compose.foundation.text.BasicTextField(
                    value = query,
                    onValueChange = { queryState.value = it },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(color = textPrimary, fontSize = androidx.compose.ui.unit.TextUnit(16f, androidx.compose.ui.unit.TextUnitType.Sp)),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(accent),
                    modifier = Modifier.weight(1f).padding(start = 10.dp),
                    decorationBox = { inner: @Composable () -> Unit ->
                        if (query.isEmpty()) Text(text = "Поиск контактов", color = textSecondary)
                        inner()
                    },
                )
            }
        }
        if (suggestedUsers.isNotEmpty()) {
            item(key = "phonebook-header") {
                ContactsSectionTitle(stringResource(id = R.string.screen_home_contacts_phonebook_header))
            }
            items(items = suggestedUsers, key = { it.userId.value }) { user ->
                val avatarData = AvatarData(
                    id = user.userId.value,
                    name = user.displayName?.takeIf { it.isNotBlank() } ?: user.userId.value,
                    url = user.avatarUrl,
                    size = AvatarSize.RoomListItem,
                )
                androidx.compose.foundation.layout.Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = { onSuggestedUserClick(user) },
                            onLongClick = { },
                        )
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Avatar(avatarData = avatarData, avatarType = AvatarType.User)
                    Column(modifier = Modifier.padding(start = 12.dp).weight(1f)) {
                        Text(text = avatarData.getBestName(), color = textPrimary)
                        Text(text = user.userId.value, color = textSecondary)
                    }
                    androidx.compose.material3.TextButton(onClick = { onSuggestedUserAdd(user) }) {
                        Text(text = stringResource(id = R.string.screen_home_add_contact_add), color = accent)
                    }
                }
            }
        }
        item(key = "contacts-sort-title") {
            ContactsSectionTitle("Сортировка по времени захода")
        }
        itemsIndexed(items = sorted, key = { _, contact -> contact.roomId.value }) { _, contact ->
            val avatarData = AvatarData(
                id = contact.userId?.value ?: contact.roomId.value,
                name = contact.displayName,
                url = contact.avatarUrl,
                size = AvatarSize.RoomListItem,
            )
            val isOnline = contact.presenceText?.contains("в сети", ignoreCase = true) == true
            androidx.compose.foundation.layout.Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = { onContactClick(contact) },
                        onLongClick = { onContactLongClick(contact) },
                    )
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Avatar(avatarData = avatarData, avatarType = AvatarType.User)
                Column(modifier = Modifier.padding(start = 12.dp)) {
                    androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = contact.displayName, color = textPrimary)
                        SetkaStatusEmojiInline(mxcUrl = contact.statusEmojiMxcUrl)
                    }
                    val subtitle = contact.presenceText?.takeIf { it.isNotBlank() } ?: contact.userId?.value
                    subtitle?.let { Text(text = it, color = if (isOnline) accent else textSecondary) }
                }
            }
        }
        if (phoneInvites.isNotEmpty()) {
            item(key = "invite-header") {
                ContactsSectionTitle("Пригласить в Сетку")
            }
            items(items = phoneInvites, key = { "invite-" + it.phone }) { invite ->
                val avatarData = AvatarData(
                    id = invite.phone,
                    name = invite.name,
                    url = null,
                    size = AvatarSize.RoomListItem,
                )
                androidx.compose.foundation.layout.Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Avatar(avatarData = avatarData, avatarType = AvatarType.User)
                    Column(modifier = Modifier.padding(start = 12.dp).weight(1f)) {
                        Text(text = invite.name, color = textPrimary)
                        Text(text = invite.phone, color = textSecondary)
                    }
                    androidx.compose.material3.TextButton(onClick = { onInvitePhone(invite) }) {
                        Text(text = "Пригласить", color = accent)
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactsSectionTitle(text: String) {
    Text(
        text = text,
        color = io.element.android.compound.theme.ElementTheme.colors.iconAccentPrimary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
    )
}

private fun Modifier.androidx_clip(radiusDp: Int): Modifier =
    this.then(Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(radiusDp.dp)))
