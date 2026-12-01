package io.element.android.features.userprofile.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.ui.strings.CommonStrings

/** Setka: row of rounded action tiles (chat / audio / video / share) with the accent colour on the icons. */
@Composable
fun UserProfileMainActionsSection(
    isCurrentUser: Boolean,
    canCall: Boolean,
    onShareUser: () -> Unit,
    onStartDM: () -> Unit,
    onAudioCall: () -> Unit,
    onVideoCall: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!isCurrentUser) {
            ActionTile(stringResource(CommonStrings.action_message), CompoundIcons.Chat(), onStartDM, Modifier.weight(1f))
        }
        if (canCall) {
            ActionTile(stringResource(CommonStrings.action_audio_call), CompoundIcons.VoiceCallSolid(), onAudioCall, Modifier.weight(1f))
            ActionTile(stringResource(CommonStrings.action_video_call), CompoundIcons.VideoCall(), onVideoCall, Modifier.weight(1f))
        }
        ActionTile(stringResource(CommonStrings.action_share), CompoundIcons.ShareAndroid(), onShareUser, Modifier.weight(1f))
    }
}

@Composable
private fun ActionTile(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(ElementTheme.colors.bgSubtleSecondary)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ElementTheme.colors.iconAccentPrimary,
            modifier = Modifier.size(24.dp),
        )
        Text(
            text = title,
            color = ElementTheme.colors.textPrimary,
            maxLines = 1,
            style = ElementTheme.typography.fontBodySmRegular,
        )
    }
}
