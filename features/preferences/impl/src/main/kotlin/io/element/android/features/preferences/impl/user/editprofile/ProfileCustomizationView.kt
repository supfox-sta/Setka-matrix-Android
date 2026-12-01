package io.element.android.features.preferences.impl.user.editprofile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton as MaterialTextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.element.android.compound.theme.ElementTheme
import io.element.android.features.preferences.impl.R
import io.element.android.libraries.architecture.AsyncAction
import io.element.android.libraries.designsystem.components.async.AsyncActionView
import io.element.android.libraries.designsystem.components.async.AsyncActionViewDefaults
import io.element.android.libraries.designsystem.components.button.BackButton
import io.element.android.libraries.designsystem.components.dialogs.SaveChangesDialog
import io.element.android.libraries.designsystem.modifiers.clearFocusOnTap
import io.element.android.libraries.designsystem.theme.components.ModalBottomSheet
import io.element.android.libraries.designsystem.theme.components.Scaffold
import io.element.android.libraries.designsystem.theme.components.Surface
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.theme.components.TextButton
import io.element.android.libraries.designsystem.theme.components.TextField
import io.element.android.libraries.designsystem.theme.components.TopAppBar
import io.element.android.libraries.designsystem.theme.parseSetkaColorOrNull
import io.element.android.libraries.matrix.api.media.MediaSource
import io.element.android.libraries.matrix.ui.media.MediaRequestData
import io.element.android.libraries.ui.strings.CommonStrings
import kotlinx.coroutines.launch

private val setkaProfileColorPresets = listOf(
    "#E53935", "#F4511E", "#F3B53F", "#43A047", "#00ACC1", "#1E88E5",
    "#5E35B1", "#8E24AA", "#D81B60", "#F08AC3", "#5B6475", "#111827",
)

private enum class EmojiPickerTarget {
    Badge,
    Status,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileCustomizationView(
    state: ProfileCustomizationState,
    onSaveSuccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()
    val emojiSheetState = rememberModalBottomSheetState()
    val colorSheetState = rememberModalBottomSheetState()
    var selectedEmojiPackId by rememberSaveable { mutableStateOf<String?>(null) }
    var showProfileColorPicker by rememberSaveable { mutableStateOf(false) }
    var emojiPickerTarget by rememberSaveable { mutableStateOf<EmojiPickerTarget?>(null) }

    fun onBackClick() {
        focusManager.clearFocus()
        state.eventSink(ProfileCustomizationEvent.Exit)
    }

    BackHandler(enabled = true, onBack = ::onBackClick)

    Scaffold(
        modifier = modifier.clearFocusOnTap(focusManager),
        topBar = {
            TopAppBar(
                titleStr = stringResource(R.string.screen_profile_customization_title),
                navigationIcon = { BackButton(::onBackClick) },
                actions = {
                    TextButton(
                        text = stringResource(CommonStrings.action_save),
                        enabled = state.saveButtonEnabled,
                        onClick = {
                            focusManager.clearFocus()
                            state.eventSink(ProfileCustomizationEvent.Save)
                        },
                    )
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState()),
        ) {
            ProfilePreviewHeader(state)

            SectionLabel("Цвет профиля")
            ProfileColorGrid(
                state = state,
                onOpenColorPicker = { if (!state.profileBackgroundIsVideo) showProfileColorPicker = true },
            )
            Text(
                text = if (state.profileBackgroundIsVideo) {
                    "С видео-фоном цвет профиля не используется."
                } else {
                    "Цвет окрашивает шапку вашего профиля и подсветку имени."
                },
                style = ElementTheme.typography.fontBodySmRegular,
                color = ElementTheme.colors.textSecondary,
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp),
            )

            SectionLabel("Оформление")
            GroupedSurface {
                CustomizationRow(
                    iconColor = Color(0xFFF3B53F),
                    placeholder = "☺",
                    emojiUrl = state.statusEmojiMxcUrl,
                    title = "Эмодзи рядом с именем",
                    subtitle = rowSubtitle(state, state.statusEmojiMxcUrl, stringResource(R.string.screen_profile_customization_status_subtitle)),
                    enabled = state.isSetkaPlusActive,
                    onClick = {
                        selectedEmojiPackId = selectedEmojiPackId ?: state.badgeEmojiPacks.firstOrNull()?.id
                        emojiPickerTarget = EmojiPickerTarget.Status
                    },
                    onClear = { state.eventSink(ProfileCustomizationEvent.SetStatusEmoji(null)) },
                )
                RowDivider()
                CustomizationRow(
                    iconColor = Color(0xFFE53935),
                    placeholder = "★",
                    emojiUrl = state.badgeEmojiMxcUrl,
                    title = "Значок профиля",
                    subtitle = rowSubtitle(state, state.badgeEmojiMxcUrl, stringResource(R.string.screen_profile_customization_badge_subtitle)),
                    enabled = state.isSetkaPlusActive,
                    onClick = {
                        selectedEmojiPackId = selectedEmojiPackId ?: state.badgeEmojiPacks.firstOrNull()?.id
                        emojiPickerTarget = EmojiPickerTarget.Badge
                    },
                    onClear = { state.eventSink(ProfileCustomizationEvent.SetBadgeEmoji(null)) },
                )
                RowDivider()
                CustomizationRow(
                    iconColor = Color(0xFF1E88E5),
                    placeholder = "▣",
                    emojiUrl = state.profileBackgroundUrl.takeIf { !state.profileBackgroundIsVideo },
                    title = "Фон профиля",
                    subtitle = when {
                        !state.isSetkaPlusActive -> stringResource(R.string.screen_edit_profile_badge_plus_required)
                        state.profileBackgroundIsVideo -> "Видео-фон"
                        state.profileBackgroundUrl.isNullOrBlank() -> stringResource(R.string.screen_profile_customization_background_empty)
                        else -> "Изображение"
                    },
                    enabled = state.isSetkaPlusActive,
                    onClick = { state.eventSink(ProfileCustomizationEvent.PickProfileBackground) },
                    onClear = { state.eventSink(ProfileCustomizationEvent.RemoveProfileBackground) },
                    hasValue = !state.profileBackgroundUrl.isNullOrBlank(),
                    imageFill = true,
                )
            }
            if (!state.isSetkaPlusActive) {
                Text(
                    text = stringResource(R.string.screen_edit_profile_badge_plus_required),
                    style = ElementTheme.typography.fontBodySmRegular,
                    color = ElementTheme.colors.textSecondary,
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp),
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }

        if (emojiPickerTarget != null) {
            val packs = state.badgeEmojiPacks
            val selectedPack = packs.firstOrNull { it.id == selectedEmojiPackId } ?: packs.firstOrNull()
            ModalBottomSheet(
                onDismissRequest = { emojiPickerTarget = null },
                sheetState = emojiSheetState,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = when (emojiPickerTarget) {
                            EmojiPickerTarget.Badge -> stringResource(R.string.screen_profile_customization_badge_picker)
                            EmojiPickerTarget.Status -> stringResource(R.string.screen_profile_customization_status_picker)
                            null -> ""
                        },
                        style = ElementTheme.typography.fontHeadingMdBold,
                    )
                    if (packs.isEmpty()) {
                        Text(
                            text = stringResource(R.string.screen_profile_customization_no_packs),
                            style = ElementTheme.typography.fontBodyMdRegular,
                            color = ElementTheme.colors.textSecondary,
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            packs.forEach { pack ->
                                FilterChip(
                                    selected = selectedPack?.id == pack.id,
                                    onClick = { selectedEmojiPackId = pack.id },
                                    label = { Text(pack.name) },
                                )
                            }
                        }
                        selectedPack?.let { pack ->
                            LazyVerticalGrid(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 320.dp),
                                columns = GridCells.Adaptive(minSize = 56.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(pack.stickers, key = { it.id }) { sticker ->
                                    Surface(
                                        modifier = Modifier
                                            .clip(MaterialTheme.shapes.large)
                                            .clickable {
                                                coroutineScope.launch {
                                                    emojiSheetState.hide()
                                                    when (emojiPickerTarget) {
                                                        EmojiPickerTarget.Badge ->
                                                            state.eventSink(ProfileCustomizationEvent.SetBadgeEmoji(sticker.mxcUrl))
                                                        EmojiPickerTarget.Status ->
                                                            state.eventSink(ProfileCustomizationEvent.SetStatusEmoji(sticker.mxcUrl))
                                                        null -> Unit
                                                    }
                                                    emojiPickerTarget = null
                                                }
                                            },
                                        color = ElementTheme.colors.bgSubtleSecondary,
                                        shape = MaterialTheme.shapes.large,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(1f)
                                                .padding(10.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            AsyncImage(
                                                model = MediaRequestData(MediaSource(sticker.mxcUrl), MediaRequestData.Kind.Content),
                                                contentDescription = sticker.name,
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Fit,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }

        AsyncActionView(
            async = state.saveAction,
            progressDialog = {
                AsyncActionViewDefaults.ProgressDialog(
                    progressText = stringResource(R.string.screen_edit_profile_updating_details),
                )
            },
            confirmationDialog = { confirming ->
                when (confirming) {
                    is AsyncAction.ConfirmingCancellation -> {
                        SaveChangesDialog(
                            onSaveClick = { state.eventSink(ProfileCustomizationEvent.Save) },
                            onDiscardClick = { state.eventSink(ProfileCustomizationEvent.DiscardChanges) },
                            onDismiss = { state.eventSink(ProfileCustomizationEvent.CloseDialog) },
                        )
                    }
                }
            },
            onSuccess = { onSaveSuccess() },
            errorTitle = { stringResource(R.string.screen_edit_profile_error_title) },
            errorMessage = { stringResource(R.string.screen_edit_profile_error) },
            onErrorDismiss = { state.eventSink(ProfileCustomizationEvent.CloseDialog) },
        )

        if (showProfileColorPicker) {
            ModalBottomSheet(
                onDismissRequest = { showProfileColorPicker = false },
                sheetState = colorSheetState,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.screen_profile_customization_color_picker_title),
                        style = ElementTheme.typography.fontHeadingMdBold,
                    )
                    TextField(
                        modifier = Modifier.fillMaxWidth(),
                        label = stringResource(R.string.screen_edit_profile_profile_color_label),
                        value = state.profileColorHex,
                        placeholder = stringResource(R.string.screen_edit_profile_profile_color_placeholder),
                        singleLine = true,
                        onValueChange = { state.eventSink(ProfileCustomizationEvent.UpdateProfileColorHex(it)) },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        MaterialTextButton(onClick = { showProfileColorPicker = false }) {
                            Text(text = stringResource(CommonStrings.action_close))
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun rowSubtitle(state: ProfileCustomizationState, value: String?, hint: String): String = when {
    !state.isSetkaPlusActive -> stringResource(R.string.screen_edit_profile_badge_plus_required)
    state.badgeEmojiPacks.isEmpty() -> stringResource(R.string.screen_profile_customization_no_packs)
    value != null -> "Выбрано"
    else -> hint
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = ElementTheme.typography.fontBodyMdMedium,
        color = ElementTheme.colors.textActionAccent,
        modifier = Modifier.padding(start = 32.dp, end = 32.dp, top = 20.dp, bottom = 8.dp),
    )
}

@Composable
private fun GroupedSurface(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        color = ElementTheme.colors.bgSubtleSecondary,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) { content() }
    }
}

@Composable
private fun RowDivider() {
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 62.dp)
            .height(1.dp)
            .background(ElementTheme.colors.borderDisabled)
    )
}

/** Live preview of the profile header: colour, background and the chosen emoji / badge. */
@Composable
private fun ProfilePreviewHeader(state: ProfileCustomizationState) {
    val base = if (state.profileBackgroundIsVideo) null else parseSetkaColorOrNull(state.profileColorHex)
    val color = base ?: ElementTheme.colors.iconAccentPrimary
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp)
            .background(Brush.verticalGradient(listOf(color.copy(alpha = 0.95f), color.copy(alpha = 0.55f)))),
        contentAlignment = Alignment.Center,
    ) {
        if (!state.profileBackgroundUrl.isNullOrBlank() && !state.profileBackgroundIsVideo) {
            AsyncImage(
                model = MediaRequestData(MediaSource(state.profileBackgroundUrl), MediaRequestData.Kind.Content),
                contentDescription = null,
                modifier = Modifier.fillMaxSize().alpha(0.55f),
                contentScale = ContentScale.Crop,
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier.size(72.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.28f)),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.material3.Text(text = "Вы", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            }
            Row(
                modifier = Modifier.padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                androidx.compose.material3.Text(text = "Ваше имя", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                state.statusEmojiMxcUrl?.let { PreviewEmoji(it) }
                state.badgeEmojiMxcUrl?.let { PreviewEmoji(it) }
            }
            if (state.profileBackgroundIsVideo) {
                androidx.compose.material3.Text(
                    text = "▶ Видео-фон",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun PreviewEmoji(mxc: String) {
    AsyncImage(
        model = MediaRequestData(MediaSource(mxc), MediaRequestData.Kind.Content),
        contentDescription = null,
        modifier = Modifier.size(22.dp),
        contentScale = ContentScale.Fit,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileColorGrid(
    state: ProfileCustomizationState,
    onOpenColorPicker: () -> Unit,
) {
    val locked = state.profileBackgroundIsVideo
    val selected = parseSetkaColorOrNull(state.profileColorHex)
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .alpha(if (locked) 0.4f else 1f),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        setkaProfileColorPresets.forEach { hex ->
            val swatch = parseSetkaColorOrNull(hex) ?: return@forEach
            val isSelected = selected == swatch
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(swatch)
                    .then(if (isSelected) Modifier.border(3.dp, ElementTheme.colors.textPrimary, CircleShape) else Modifier)
                    .clickable(enabled = !locked) { state.eventSink(ProfileCustomizationEvent.UpdateProfileColorHex(hex)) },
                contentAlignment = Alignment.Center,
            ) {
                if (isSelected) androidx.compose.material3.Text(text = "✓", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(ElementTheme.colors.bgSubtleSecondary)
                .clickable(enabled = !locked, onClick = onOpenColorPicker),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.material3.Text(text = "+", color = ElementTheme.colors.textPrimary, fontSize = 22.sp)
        }
    }
}

@Composable
private fun CustomizationRow(
    iconColor: Color,
    placeholder: String,
    emojiUrl: String?,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit,
    onClear: () -> Unit,
    hasValue: Boolean = emojiUrl != null,
    imageFill: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.5f)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(iconColor),
            contentAlignment = Alignment.Center,
        ) {
            if (!emojiUrl.isNullOrBlank()) {
                AsyncImage(
                    model = MediaRequestData(MediaSource(emojiUrl), MediaRequestData.Kind.Content),
                    contentDescription = null,
                    modifier = if (imageFill) Modifier.fillMaxSize() else Modifier.size(22.dp),
                    contentScale = if (imageFill) ContentScale.Crop else ContentScale.Fit,
                )
            } else {
                androidx.compose.material3.Text(text = placeholder, color = Color.White, fontSize = 16.sp)
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = ElementTheme.typography.fontBodyLgRegular, color = ElementTheme.colors.textPrimary)
            Text(text = subtitle, style = ElementTheme.typography.fontBodySmRegular, color = ElementTheme.colors.textSecondary)
        }
        if (hasValue) {
            androidx.compose.material3.Text(
                text = "Сбросить",
                color = Color(0xFFFF3B30),
                fontSize = 14.sp,
                modifier = Modifier.clickable(onClick = onClear).padding(8.dp),
            )
        } else {
            androidx.compose.material3.Text(text = "›", color = ElementTheme.colors.textSecondary, fontSize = 22.sp)
        }
    }
}
