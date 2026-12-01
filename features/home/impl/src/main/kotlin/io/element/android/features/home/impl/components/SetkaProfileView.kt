package io.element.android.features.home.impl.components

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.home.impl.model.HomeMyProfile
import io.element.android.libraries.designsystem.components.avatar.Avatar
import io.element.android.libraries.designsystem.components.avatar.AvatarSize
import io.element.android.libraries.designsystem.components.avatar.AvatarType
import io.element.android.libraries.designsystem.theme.LocalSetkaCustomization
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.parseSetkaColorOrNull
import io.element.android.libraries.matrix.api.media.MediaSource
import io.element.android.libraries.matrix.api.user.MatrixUser
import io.element.android.libraries.matrix.ui.media.MediaRequestData
import io.element.android.libraries.matrix.ui.model.getAvatarData

private val ProfileColors = listOf(
    "#E53935", "#D81B60", "#8E24AA", "#5E35B1", "#3949AB", "#1E88E5",
    "#00ACC1", "#00897B", "#43A047", "#F4511E", "#6D4C41", "#455A64",
)

private fun readBytes(context: Context, uri: Uri): Pair<String, ByteArray>? = runCatching {
    val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
    mime to bytes
}.getOrNull()

/**
 * Profile tab: header with the account's background image (or its colour gradient), avatar, quick
 * actions and info cards (phone, email, username, about).
 */
@Composable
fun SetkaProfileView(
    user: MatrixUser?,
    profile: HomeMyProfile,
    onPickAvatar: (mime: String, data: ByteArray) -> Unit,
    onPickBackground: (mime: String, data: ByteArray) -> Unit,
    onSaveProfile: (bio: String?, colorHex: String?, backgroundMxc: String?) -> Unit,
    onSettings: () -> Unit,
    onEditProfile: () -> Unit = {},
    onOpenContacts: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val canvas = ElementTheme.colors.bgCanvasDefault
    val card = ElementTheme.colors.bgSubtleSecondary
    val customization = LocalSetkaCustomization.current
    val baseColor = (if (profile.backgroundIsVideo) null else parseSetkaColorOrNull(profile.colorHex)) ?: ElementTheme.colors.iconAccentPrimary
    val backdrop: Any? = profile.backgroundMxc.takeIf { it.isNotBlank() }?.let {
        MediaRequestData(MediaSource(it), MediaRequestData.Kind.Content)
    } ?: customization.homeBackgroundImageUri
    val headerBrush = Brush.verticalGradient(
        listOf(baseColor.copy(alpha = 0.95f), baseColor.copy(alpha = if (backdrop != null || profile.backgroundIsVideo) 0.2f else 0.6f), baseColor.copy(alpha = 0.15f)),
    )
    var showQr by remember { mutableStateOf(false) }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { readBytes(context, it) }?.let { (mime, data) -> onPickAvatar(mime, data) }
    }
    val backgroundPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { readBytes(context, it) }?.let { (mime, data) -> onPickBackground(mime, data) }
    }

    val appear = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        appear.animateTo(1f, androidx.compose.animation.core.tween(450, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }
    Box(modifier = modifier.fillMaxSize().background(canvas)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = appear.value; translationY = (1f - appear.value) * 48f }
                .verticalScroll(rememberScrollState())
                .padding(bottom = contentPadding.calculateBottomPadding() + 16.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(contentPadding.calculateTopPadding() + 300.dp),
            ) {
                Box(modifier = Modifier.fillMaxSize().background(baseColor.copy(alpha = 0.4f)))
                if (profile.backgroundIsVideo && profile.backgroundVideoPath != null) {
                    CenterCropVideo(source = profile.backgroundVideoPath, modifier = Modifier.fillMaxSize())

                } else if (backdrop != null && !profile.backgroundIsVideo) {
                    coil3.compose.AsyncImage(
                        model = backdrop,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().alpha(0.9f),
                    )
                }
                Box(modifier = Modifier.fillMaxSize().background(headerBrush))
                if (user != null) {
                    Text(
                        text = "QR",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = contentPadding.calculateTopPadding() + 8.dp, end = 16.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = 0.28f))
                            .clickable { showQr = true }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f)))),
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = contentPadding.calculateTopPadding() + 8.dp, start = 16.dp, end = 16.dp, bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (user != null) {
                        Avatar(
                            avatarData = user.getAvatarData(size = AvatarSize.UserHeader),
                            avatarType = AvatarType.User,
                        )
                    } else {
                        Box(Modifier.size(96.dp))
                    }
                    Text(
                        text = user?.displayName?.takeIf { it.isNotBlank() } ?: user?.userId?.value.orEmpty(),
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                    Text(
                        text = "в сети",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    Box(Modifier.weight(1f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ProfileAction(CompoundIcons.TakePhoto(), "Выбрать фото", onEditProfile, Modifier.weight(1f))
                        ProfileAction(CompoundIcons.Edit(), "Изменить", onEditProfile, Modifier.weight(1f))
                        ProfileAction(CompoundIcons.SettingsSolid(), "Настройки", onSettings, Modifier.weight(1f))
                    }
                }
            }
            Column(
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 12.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(card),
            ) {
                if (profile.phone.isNotBlank()) ProfileInfoRow(profile.phone, "Телефон")
                if (profile.email.isNotBlank()) ProfileInfoRow(profile.email, "Почта")
                if (profile.bio.isNotBlank()) ProfileInfoRow(profile.bio, "О себе")
                if (user != null) ProfileInfoRow(user.userId.value, "Имя пользователя")
                if (profile.phone.isBlank() && profile.email.isBlank() && profile.bio.isBlank()) {
                    ProfileLinkRow(CompoundIcons.Edit(), "Добавить данные о себе", onEditProfile)
                }
            }
            Column(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(card),
            ) {
                ProfileLinkRow(CompoundIcons.UserProfile(), "Контакты", onOpenContacts)
                ProfileLinkRow(CompoundIcons.SettingsSolid(), "Настройки", onSettings)
            }
        }
    }

    if (showQr && user != null) {
        SetkaProfileQrDialog(
            userId = user.userId.value,
            displayName = user.displayName.orEmpty(),
            link = "https://share.setka-matrix.ru/#/" + user.userId.value,
            onDismiss = { showQr = false },
        )
    }

}

@Composable
private fun EditCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ElementTheme.colors.bgSubtleSecondary),
        content = content,
    )
}

@Composable
private fun EditSectionLabel(text: String) {
    Text(
        text = text,
        color = ElementTheme.colors.textSecondary,
        fontSize = 13.sp,
        modifier = Modifier.padding(start = 28.dp, top = 16.dp, bottom = 6.dp),
    )
}

@Composable
private fun EditActionRow(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        Text(text = label, color = tint, fontSize = 16.sp)
    }
}

private fun Modifier.androidx_statusBars(): Modifier = this.then(Modifier.statusBarsPadding())

@Composable
private fun ProfileAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black.copy(alpha = 0.28f))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
        Text(text = label, color = Color.White, fontSize = 12.sp, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun ProfileInfoRow(value: String, caption: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(text = value, color = ElementTheme.colors.textPrimary, fontSize = 16.sp)
        Text(text = caption, color = ElementTheme.colors.textSecondary, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun ProfileLinkRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = ElementTheme.colors.iconAccentPrimary, modifier = Modifier.size(24.dp))
        Text(text = label, color = ElementTheme.colors.textPrimary, fontSize = 16.sp)
    }
}

/** Looping muted video that fills the box (centre-crop, never stretched). [source] is a file path or a uri. */
@Composable
private fun CenterCropVideo(source: String, modifier: Modifier = Modifier) {
    androidx.compose.runtime.key(source) {
        androidx.compose.ui.viewinterop.AndroidView(
            modifier = modifier,
            factory = { ctx ->
                val container = android.widget.FrameLayout(ctx)
                container.clipChildren = true
                val v = android.widget.VideoView(ctx)
                container.addView(
                    v,
                    android.widget.FrameLayout.LayoutParams(
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                        android.view.Gravity.CENTER,
                    ),
                )
                if (source.startsWith("/")) v.setVideoPath(source) else v.setVideoURI(android.net.Uri.parse(source))
                v.setOnPreparedListener { mp ->
                    mp.isLooping = true
                    mp.setVolume(0f, 0f)
                    fun fit() {
                        val vw = mp.videoWidth
                        val vh = mp.videoHeight
                        val cw = container.width
                        val ch = container.height
                        if (vw > 0 && vh > 0 && cw > 0 && ch > 0) {
                            val scale = kotlin.math.max(cw / vw.toFloat(), ch / vh.toFloat())
                            val lp = v.layoutParams as android.widget.FrameLayout.LayoutParams
                            lp.width = (vw * scale).toInt()
                            lp.height = (vh * scale).toInt()
                            lp.gravity = android.view.Gravity.CENTER
                            v.layoutParams = lp
                        }
                    }
                    if (container.width > 0) fit() else container.post { fit() }
                    v.start()
                }
                container
            },
            onRelease = { (it.getChildAt(0) as? android.widget.VideoView)?.stopPlayback() },
        )
    }
}
