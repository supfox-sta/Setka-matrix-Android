/*
 * Copyright (c) 2026 Setka Matrix
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 */

package io.element.android.features.messages.impl.messagecomposer.setka

import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import io.element.android.libraries.matrix.api.media.MediaSource
import io.element.android.libraries.matrix.ui.media.MediaRequestData
import io.element.android.libraries.textcomposer.components.markdown.ComposerEmojiRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Lets the composer show ":custom_emoji:" tokens as real pictures. */
@Composable
fun rememberComposerEmojiRenderer(packs: List<SetkaStickerPack>): ComposerEmojiRenderer {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val byToken = remember(packs) { packs.flatMap { it.stickers }.associateBy { it.inlineEmojiToken() } }
    return remember(byToken) {
        object : ComposerEmojiRenderer {
            override val tokens: Set<String> = byToken.keys

            override fun load(token: String, sizePx: Int, onReady: (Drawable) -> Unit) {
                val sticker = byToken[token] ?: return
                scope.launch {
                    val bitmap = withContext(Dispatchers.IO) {
                        runCatching {
                            val request = ImageRequest.Builder(context)
                                .data(MediaRequestData(MediaSource(sticker.mxcUrl), MediaRequestData.Kind.Content))
                                .allowHardware(false)
                                .build()
                            (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
                        }.getOrNull()
                    }
                    if (bitmap != null) onReady(BitmapDrawable(context.resources, bitmap))
                }
            }
        }
    }
}
