/*
 * Copyright (c) 2026 Element Creations Ltd.
 * Copyright 2026 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.messagecomposer.setka

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.remember
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.messages.impl.R
import io.element.android.libraries.designsystem.theme.components.FilledTextField
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.Surface
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.matrix.api.media.MediaSource
import io.element.android.libraries.matrix.ui.media.MediaRequestData
import io.element.android.libraries.ui.strings.CommonStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetkaPackEditorDialog(
    state: SetkaComposerState,
    editorState: SetkaPackEditorState,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onUploadToPack: (String, SetkaPackKind) -> Unit,
    onSharePack: (String) -> Unit,
    onDeletePack: (String, String) -> Unit,
    onDeleteSticker: (String, String) -> Unit,
    onSetEmoji: (String, String, String) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier,
) {
    val currentPack = state.stickerPacks.firstOrNull { it.id == editorState.packId }
    val isBusy = state.uploadingPackId != null || state.deletingPackId != null || state.deletingStickerKey != null
    var packName by rememberSaveable(editorState.packId, editorState.initialName) {
        mutableStateOf(editorState.initialName)
    }
    var didAttemptSave by rememberSaveable(editorState.packId) { mutableStateOf(false) }
    var renaming by rememberSaveable(editorState.packId) { mutableStateOf(currentPack == null) }
    var menuOpen by rememberSaveable(editorState.packId) { mutableStateOf(false) }
    val accent = ElementTheme.colors.iconAccentPrimary

    // Telegram-like full-screen pack editor: title + menu, square sticker grid with a "..." badge, big "Готово".
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(ElementTheme.colors.bgCanvasDefault)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(imageVector = CompoundIcons.Close(), contentDescription = stringResource(CommonStrings.action_close))
                }
                if (renaming) {
                    androidx.compose.material3.TextField(
                        value = packName,
                        onValueChange = { packName = it },
                        singleLine = true,
                        isError = didAttemptSave && packName.isBlank(),
                        placeholder = { Text(stringResource(R.string.screen_room_setka_pack_name_placeholder)) },
                        modifier = Modifier.weight(1f),
                        colors = androidx.compose.material3.TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = accent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                    )
                } else {
                    Text(
                        text = packName,
                        style = ElementTheme.typography.fontHeadingMdBold,
                        maxLines = 1,
                        modifier = Modifier.weight(1f).padding(start = 4.dp),
                    )
                }
                if (currentPack != null) {
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(imageVector = CompoundIcons.OverflowVertical(), contentDescription = null)
                        }
                        androidx.compose.material3.DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(stringResource(CommonStrings.action_share)) },
                                leadingIcon = { Icon(CompoundIcons.ShareAndroid(), null, tint = ElementTheme.colors.iconSecondary) },
                                onClick = { menuOpen = false; onSharePack(currentPack.id) },
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Изменить имя") },
                                leadingIcon = { Icon(CompoundIcons.Edit(), null, tint = ElementTheme.colors.iconSecondary) },
                                onClick = { menuOpen = false; renaming = true },
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Удалить", color = ElementTheme.colors.textCriticalPrimary) },
                                leadingIcon = { Icon(CompoundIcons.Delete(), null, tint = ElementTheme.colors.iconCriticalPrimary) },
                                onClick = { menuOpen = false; onDeletePack(currentPack.id, currentPack.name) },
                            )
                        }
                    }
                }
            }

            state.errorMessage?.let { errorMessage ->
                Text(
                    text = errorMessage,
                    style = ElementTheme.typography.fontBodyMdRegular,
                    color = ElementTheme.colors.textCriticalPrimary,
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(ElementTheme.colors.bgCriticalSubtle)
                        .padding(12.dp),
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (currentPack == null) {
                    EmptyPackEditorState(text = stringResource(R.string.screen_room_setka_pack_editor_empty_new))
                } else {
                    LazyVerticalGrid(
                        modifier = Modifier.fillMaxSize(),
                        columns = GridCells.Fixed(5),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(currentPack.stickers, key = { it.id }) { sticker ->
                            EditablePackItem(
                                sticker = sticker,
                                isDeleting = state.deletingStickerKey == "${currentPack.id}:${sticker.id}",
                                onDelete = { onDeleteSticker(currentPack.id, sticker.id) },
                                onSetEmoji = { emoji -> onSetEmoji(currentPack.id, sticker.id, emoji) },
                            )
                        }
                        item(key = "add-pack-media") {
                            AddPackMediaTile(
                                enabled = !isBusy,
                                onClick = { onUploadToPack(currentPack.id, editorState.kind) },
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(if (!isBusy && packName.isNotBlank()) accent else accent.copy(alpha = 0.4f))
                    .clickable(enabled = !isBusy) {
                        didAttemptSave = true
                        if (packName.isNotBlank()) onSave(packName)
                    }
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (currentPack == null) "Создать" else "Готово",
                    color = Color.White,
                    style = ElementTheme.typography.fontBodyLgMedium,
                )
            }
        }
    }
}

@Composable
private fun EmptyPackEditorState(
    text: String,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(ElementTheme.colors.bgSubtleSecondary)
            .padding(horizontal = 16.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = ElementTheme.typography.fontBodyMdRegular,
            color = ElementTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun EditablePackItem(
    sticker: SetkaSticker,
    isDeleting: Boolean,
    onDelete: () -> Unit,
    onSetEmoji: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var menu by remember { mutableStateOf(false) }
    var emojiDialog by remember { mutableStateOf(false) }
    var emojiText by remember(sticker.emoji) { mutableStateOf(sticker.emoji.orEmpty()) }
    if (emojiDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { emojiDialog = false },
            title = { Text("Смайлик стикера") },
            text = {
                androidx.compose.material3.TextField(
                    value = emojiText,
                    onValueChange = { emojiText = it.take(16) },
                    singleLine = true,
                    placeholder = { Text("😀") },
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { emojiDialog = false; onSetEmoji(emojiText) }) {
                    Text("Сохранить")
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { emojiDialog = false }) { Text("Отмена") }
            },
        )
    }
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(ElementTheme.colors.bgSubtleSecondary)
    ) {
        AsyncImage(
            model = MediaRequestData(MediaSource(sticker.mxcUrl), MediaRequestData.Kind.Content),
            contentDescription = sticker.name,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(24.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = if (isDeleting) 0.25f else 0.5f))
                .clickable { menu = true },
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "•••", color = Color.White, style = ElementTheme.typography.fontBodyXsMedium)
        }
        if (!sticker.emoji.isNullOrBlank()) {
            Text(
                text = sticker.emoji,
                style = ElementTheme.typography.fontBodyMdRegular,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 4.dp),
            )
        }
        androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            androidx.compose.material3.DropdownMenuItem(
                text = { Text("Привязать смайлик") },
                leadingIcon = { Icon(CompoundIcons.ReactionAdd(), null, tint = ElementTheme.colors.iconSecondary) },
                onClick = { menu = false; emojiDialog = true },
            )
            androidx.compose.material3.DropdownMenuItem(
                text = { Text("Удалить", color = ElementTheme.colors.textCriticalPrimary) },
                leadingIcon = { Icon(CompoundIcons.Delete(), null, tint = ElementTheme.colors.iconCriticalPrimary) },
                onClick = { menu = false; onDelete() },
            )
        }
    }
}

@Composable
private fun AddPackMediaTile(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(CircleShape)
            .background(ElementTheme.colors.bgSubtleSecondary.copy(alpha = 0.56f))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = CompoundIcons.Plus(),
            contentDescription = null,
        )
    }
}
