/*
 * Copyright (c) 2026 Setka Matrix
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 */

package io.element.android.features.messages.impl.timeline.components.event

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.libraries.designsystem.theme.components.CircularProgressIndicator
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.matrix.api.timeline.item.event.LocalEventSendState
import io.element.android.libraries.ui.utils.formatter.rememberFileSizeFormatter

@Composable
fun MediaUploadProgressOverlay(
    localSendState: LocalEventSendState?,
    showProgressLabel: Boolean,
    modifier: Modifier = Modifier,
) {
    if (localSendState !is LocalEventSendState.Sending) return

    val fileSizeFormatter = rememberFileSizeFormatter()
    val progressState = localSendState as? LocalEventSendState.Sending.MediaWithProgress

    // The SDK sometimes reports a bogus total (e.g. 1 B / 1 B) before the real upload starts:
    // only trust progress once the total looks like a real file size.
    val hasRealProgress = progressState != null && progressState.total > 1024L
    val fraction = if (hasRealProgress) {
        (progressState!!.progress.toFloat() / progressState.total.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedFraction by androidx.compose.animation.core.animateFloatAsState(
        targetValue = fraction,
        animationSpec = androidx.compose.animation.core.tween(250),
        label = "uploadProgress",
    )

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        if (showProgressLabel) {
            val label = if (hasRealProgress) {
                val uploaded = fileSizeFormatter.format(progressState!!.progress.coerceAtLeast(0L))
                val total = fileSizeFormatter.format(progressState.total)
                "${(fraction * 100).toInt()}% · $uploaded / $total"
            } else {
                "Отправка…"
            }
            Text(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .background(
                        color = Color.Black.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(8.dp),
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .semantics { hideFromAccessibility() },
                text = label,
                style = ElementTheme.typography.fontBodyXsRegular,
                color = Color.White,
            )
        }
        if (hasRealProgress) {
            CircularProgressIndicator(
                progress = { animatedFraction.coerceAtLeast(0.04f) },
                modifier = Modifier.semantics { hideFromAccessibility() },
                color = Color.White,
                strokeWidth = 3.dp,
            )
        } else {
            CircularProgressIndicator(
                modifier = Modifier.semantics { hideFromAccessibility() },
                color = Color.White,
                strokeWidth = 3.dp,
            )
        }
    }
}
