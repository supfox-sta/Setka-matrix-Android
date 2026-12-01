/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.messagecomposer.legacygallery

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import kotlinx.coroutines.launch
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.messages.impl.R
import io.element.android.libraries.designsystem.components.button.BackButton
import io.element.android.libraries.designsystem.theme.components.Button
import io.element.android.libraries.designsystem.theme.components.Scaffold
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.theme.components.TopAppBar
import io.element.android.libraries.permissions.api.PermissionsView
import io.element.android.libraries.ui.strings.CommonStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegacyGalleryPickerView(
    state: LegacyGalleryPickerState,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = { state.eventSink(LegacyGalleryPickerEvent.Dismiss) })
    var editingItem by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<LegacyGalleryItem?>(null) }
    editingItem?.let { item ->
        SetkaPhotoEditor(
            source = item.uri,
            stickerPacks = state.stickerPacks,
            onDismiss = { editingItem = null },
            onDone = { newUri ->
                state.eventSink(LegacyGalleryPickerEvent.ReplaceSelectedUri(item, newUri))
                editingItem = null
            },
        )
    }
    val selectedMediaIds = state.selectedMediaIds.toList()
    var selectedAlbum by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var albumMenu by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val albums = androidx.compose.runtime.remember(state.mediaItems) {
        state.mediaItems.mapNotNull { it.bucket }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
    }
    val visibleItems = androidx.compose.runtime.remember(state.mediaItems, selectedAlbum) {
        selectedAlbum?.let { album -> state.mediaItems.filter { it.bucket == album } } ?: state.mediaItems.toList()
    }
    var previewIndex by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Int?>(null) }
    var pendingConfirm by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(pendingConfirm, state.selectedCount) {
        if (pendingConfirm && state.selectedCount > 0) {
            pendingConfirm = false
            previewIndex = null
            state.eventSink(LegacyGalleryPickerEvent.ConfirmSelection)
        }
    }
    previewIndex?.let { startIndex ->
        if (visibleItems.isEmpty()) {
            previewIndex = null
        } else {
            LegacyGalleryPreview(
                items = visibleItems,
                startIndex = startIndex.coerceIn(0, visibleItems.lastIndex),
                selectedItems = state.mediaItems.filter { selectedMediaIds.contains(it.id) }
                    .sortedBy { selectedMediaIds.indexOf(it.id) },
                selectedIds = selectedMediaIds,
                onToggle = { item -> state.eventSink(LegacyGalleryPickerEvent.ToggleMediaSelection(item)) },
                onEdit = { item ->
                    if (!selectedMediaIds.contains(item.id)) state.eventSink(LegacyGalleryPickerEvent.ToggleMediaSelection(item))
                    editingItem = item
                },
                onContinue = { item ->
                    if (!selectedMediaIds.contains(item.id) && state.selectedCount == 0) {
                        state.eventSink(LegacyGalleryPickerEvent.ToggleMediaSelection(item))
                    }
                    pendingConfirm = true
                },
                onDismiss = { previewIndex = null },
            )
        }
    }

    Column(
        modifier = modifier
            .background(ElementTheme.colors.bgCanvasDefault),
    ) {
        // Drag handle + header
        Box(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(ElementTheme.colors.borderInteractiveSecondary),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BackButton(onClick = { state.eventSink(LegacyGalleryPickerEvent.Dismiss) })
            Box(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = albums.isNotEmpty()) { albumMenu = true }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = selectedAlbum ?: stringResource(R.string.screen_room_legacy_gallery_picker_title),
                        style = ElementTheme.typography.fontHeadingSmMedium,
                        maxLines = 1,
                    )
                    if (albums.isNotEmpty()) Text(text = " ▾", style = ElementTheme.typography.fontHeadingSmMedium)
                }
                androidx.compose.material3.DropdownMenu(expanded = albumMenu, onDismissRequest = { albumMenu = false }) {
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text(stringResource(R.string.screen_room_legacy_gallery_picker_title)) },
                        onClick = { selectedAlbum = null; albumMenu = false },
                    )
                    albums.forEach { album ->
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(album) },
                            onClick = { selectedAlbum = album; albumMenu = false },
                        )
                    }
                }
            }
        }
        LegacyGalleryFilterRow(
            selectedFilter = state.selectedFilter,
            onSelect = { state.eventSink(LegacyGalleryPickerEvent.SelectFilter(it)) },
        )

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                !state.permissionState.permissionGranted -> {
                    PermissionRequiredContent(
                        onRequestPermissions = { state.eventSink(LegacyGalleryPickerEvent.RequestPermissions) },
                    )
                }
                state.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                state.mediaItems.isEmpty() -> EmptyContent()
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        itemsIndexed(
                            items = visibleItems,
                            key = { _, item -> item.id },
                        ) { index, item ->
                            LegacyGalleryItemView(
                                item = item,
                                isSelected = selectedMediaIds.contains(item.id),
                                selectionIndex = selectedMediaIds.indexOf(item.id).takeIf { it >= 0 }?.plus(1),
                                onClick = {
                                    // Telegram-like: with nothing selected a tap opens the preview at once;
                                    // once multi-select has started a tap toggles the selection.
                                    if (state.selectedCount > 0) {
                                        state.eventSink(LegacyGalleryPickerEvent.ToggleMediaSelection(item))
                                    } else {
                                        previewIndex = index
                                    }
                                },
                                onToggle = { state.eventSink(LegacyGalleryPickerEvent.ToggleMediaSelection(item)) },
                            )
                        }
                    }
                }
            }
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = state.selectedCount > 0,
            enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut(),
        ) {
            SelectionBar(
                count = state.selectedCount,
                canEdit = state.selectedCount == 1 &&
                    state.mediaItems.any { selectedMediaIds.contains(it.id) && !it.isVideo },
                onEdit = {
                    editingItem = state.mediaItems.firstOrNull { selectedMediaIds.contains(it.id) && !it.isVideo }
                },
                onSend = { state.eventSink(LegacyGalleryPickerEvent.ConfirmSelection) },
            )
        }
    }

    PermissionsView(
        state = state.permissionState,
        content = stringResource(R.string.screen_room_legacy_gallery_picker_permission_message),
    )
}

@Composable
private fun SelectionBar(
    count: Int,
    canEdit: Boolean,
    onEdit: () -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Fixed-height bar: never grows with its content.
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(ElementTheme.colors.bgCanvasDefault)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (canEdit) {
            Row(
                modifier = Modifier
                    .height(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(ElementTheme.colors.bgSubtleSecondary)
                    .clickable(onClick = onEdit)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = CompoundIcons.Edit(),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = ElementTheme.colors.iconPrimary,
                )
                Text(text = stringResource(CommonStrings.action_edit), style = ElementTheme.typography.fontBodyMdMedium)
            }
        }
        Box(modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .height(44.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(ElementTheme.colors.bgActionPrimaryRest)
                .clickable(onClick = onSend)
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(CommonStrings.action_continue) + if (count > 1) " ($count)" else "",
                color = ElementTheme.colors.textOnSolidPrimary,
                style = ElementTheme.typography.fontBodyMdMedium,
            )
        }
    }
}

@Composable
private fun LegacyGalleryFilterRow(
    selectedFilter: LegacyGalleryFilter,
    onSelect: (LegacyGalleryFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LegacyGalleryFilter.entries.forEach { filter ->
            FilterChip(
                selected = filter == selectedFilter,
                onClick = { onSelect(filter) },
                label = {
                    Text(
                        when (filter) {
                            LegacyGalleryFilter.All -> stringResource(R.string.screen_room_legacy_gallery_picker_filter_all)
                            LegacyGalleryFilter.Photos -> stringResource(R.string.screen_room_legacy_gallery_picker_filter_photos)
                            LegacyGalleryFilter.Videos -> stringResource(R.string.screen_room_legacy_gallery_picker_filter_videos)
                        }
                    )
                },
            )
        }
    }
}

@Composable
private fun PermissionRequiredContent(
    onRequestPermissions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.screen_room_legacy_gallery_picker_permission_message),
            textAlign = TextAlign.Center,
            color = ElementTheme.colors.textSecondary,
        )
        Button(
            text = stringResource(R.string.screen_room_legacy_gallery_picker_permission_action),
            onClick = onRequestPermissions,
            modifier = Modifier.padding(top = 16.dp),
        )
    }
}

@Composable
private fun EmptyContent(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.screen_room_legacy_gallery_picker_empty),
            color = ElementTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
    }
}

@Composable
private fun LegacyGalleryItemView(
    item: LegacyGalleryItem,
    isSelected: Boolean,
    selectionIndex: Int?,
    onClick: () -> Unit,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .background(ElementTheme.colors.bgSubtleSecondary)
            .clickable(onClick = onClick),
    ) {
        val thumbModifier = Modifier
            .fillMaxSize()
            .padding(if (isSelected) 8.dp else 0.dp)
            .clip(RoundedCornerShape(if (isSelected) 6.dp else 0.dp))
        if (item.isVideo) {
            val context = androidx.compose.ui.platform.LocalContext.current
            val thumb by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(null, item.id) {
                value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching {
                        val videoUri = android.content.ContentUris.withAppendedId(
                            android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                            item.id,
                        )
                        if (android.os.Build.VERSION.SDK_INT >= 29) {
                            context.contentResolver.loadThumbnail(videoUri, android.util.Size(360, 360), null)
                        } else {
                            val retriever = android.media.MediaMetadataRetriever()
                            try {
                                retriever.setDataSource(context, videoUri)
                                retriever.getFrameAtTime(0)
                            } finally {
                                retriever.release()
                            }
                        }
                    }.getOrNull()
                }
            }
            thumb?.let {
                androidx.compose.foundation.Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = thumbModifier,
                )
            }
        } else {
            AsyncImage(
                model = item.uri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = thumbModifier,
            )
        }
        // Selection circle (Telegram style)
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .clickable(onClick = onToggle)
                .padding(4.dp)
                .size(28.dp)
                .padding(2.dp)
                .clip(CircleShape)
                .background(if (isSelected) ElementTheme.colors.bgActionPrimaryRest else Color.Black.copy(alpha = 0.25f))
                .border(1.5.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (isSelected) {
                Text(
                    text = selectionIndex?.toString().orEmpty(),
                    color = ElementTheme.colors.textOnSolidPrimary,
                    style = ElementTheme.typography.fontBodySmMedium,
                )
            }
        }
        if (item.isVideo) {
            val seconds = ((item.durationMillis ?: 0L) / 1000L).toInt()
            Text(
                text = "%d:%02d".format(seconds / 60, seconds % 60),
                color = Color.White,
                style = ElementTheme.typography.fontBodyXsMedium,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.5f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun LegacyGalleryPreview(
    items: List<LegacyGalleryItem>,
    startIndex: Int,
    selectedItems: List<LegacyGalleryItem>,
    selectedIds: List<Long>,
    onToggle: (LegacyGalleryItem) -> Unit,
    onEdit: (LegacyGalleryItem) -> Unit,
    onContinue: (LegacyGalleryItem) -> Unit,
    onDismiss: () -> Unit,
) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val pagerState = androidx.compose.foundation.pager.rememberPagerState(initialPage = startIndex) { items.size }
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        val current = items.getOrNull(pagerState.currentPage) ?: return@Dialog
        val isSelected = selectedIds.contains(current.id)
        val selectionIndex = selectedIds.indexOf(current.id).takeIf { it >= 0 }?.plus(1)
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            androidx.compose.foundation.pager.HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
                key = { items[it].id },
            ) { page ->
                val item = items[page]
                if (item.isVideo) {
                    VideoPreviewPage(item = item, active = page == pagerState.settledPage)
                } else {
                    AsyncImage(
                        model = item.uri,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.35f))
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BackButton(onClick = onDismiss)
                Text(
                    text = "${pagerState.currentPage + 1} из ${items.size}",
                    color = Color.White,
                    style = ElementTheme.typography.fontBodyLgMedium,
                    modifier = Modifier.weight(1f).padding(start = 4.dp),
                )
                Box(
                    modifier = Modifier
                        .clickable { onToggle(current) }
                        .padding(8.dp)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) ElementTheme.colors.bgActionPrimaryRest else Color.Black.copy(alpha = 0.35f))
                        .border(1.5.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Text(
                            text = selectionIndex?.toString().orEmpty(),
                            color = ElementTheme.colors.textOnSolidPrimary,
                            style = ElementTheme.typography.fontBodySmMedium,
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .navigationBarsPadding(),
            ) {
                if (selectedItems.isNotEmpty()) {
                    androidx.compose.foundation.lazy.LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(selectedItems.size, key = { selectedItems[it].id }) { i ->
                            val sel = selectedItems[i]
                            val isCurrent = sel.id == current.id
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(
                                        if (isCurrent) 2.dp else 0.dp,
                                        if (isCurrent) Color.White else Color.Transparent,
                                        RoundedCornerShape(8.dp),
                                    )
                                    .clickable {
                                        val target = items.indexOfFirst { it.id == sel.id }
                                        if (target >= 0) scope.launch { pagerState.animateScrollToPage(target) }
                                    },
                            ) {
                                if (sel.isVideo) {
                                    VideoThumb(sel, Modifier.fillMaxSize())
                                } else {
                                    AsyncImage(
                                        model = sel.uri,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!current.isVideo) {
                        Row(
                            modifier = Modifier
                                .height(44.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color.White.copy(alpha = 0.16f))
                                .clickable { onEdit(current) }
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = CompoundIcons.Edit(),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = Color.White,
                            )
                            Text(text = stringResource(CommonStrings.action_edit), color = Color.White, style = ElementTheme.typography.fontBodyMdMedium)
                        }
                    }
                    Box(modifier = Modifier.weight(1f))
                    val total = if (isSelected) selectedIds.size else selectedIds.size + 1
                    Box(
                        modifier = Modifier
                            .height(44.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(ElementTheme.colors.bgActionPrimaryRest)
                            .clickable { onContinue(current) }
                            .padding(horizontal = 28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(CommonStrings.action_continue) + if (total > 1) " ($total)" else "",
                            color = ElementTheme.colors.textOnSolidPrimary,
                            style = ElementTheme.typography.fontBodyMdMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoThumb(item: LegacyGalleryItem, modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val thumb by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(null, item.id) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                if (android.os.Build.VERSION.SDK_INT >= 29) {
                    context.contentResolver.loadThumbnail(item.uri, android.util.Size(480, 480), null)
                } else {
                    val retriever = android.media.MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, item.uri)
                        retriever.getFrameAtTime(0)
                    } finally {
                        retriever.release()
                    }
                }
            }.getOrNull()
        }
    }
    thumb?.let {
        androidx.compose.foundation.Image(
            bitmap = it.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    }
}

/** Only the settled page plays; neighbours show a still frame so swiping stays smooth. */
@Composable
private fun VideoPreviewPage(item: LegacyGalleryItem, active: Boolean) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (!active) {
            VideoThumb(item, Modifier.fillMaxSize().then(Modifier))
        } else {
            androidx.compose.ui.viewinterop.AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val container = android.widget.FrameLayout(ctx)
                    val video = android.widget.VideoView(ctx)
                    container.addView(
                        video,
                        android.widget.FrameLayout.LayoutParams(
                            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                            android.view.Gravity.CENTER,
                        ),
                    )
                    val controller = android.widget.MediaController(ctx)
                    controller.setAnchorView(container)
                    video.setMediaController(controller)
                    video.setVideoURI(item.uri)
                    video.setOnPreparedListener { player ->
                        player.isLooping = true
                        video.start()
                    }
                    container
                },
                onRelease = { view -> (view.getChildAt(0) as? android.widget.VideoView)?.stopPlayback() },
            )
        }
    }
}
