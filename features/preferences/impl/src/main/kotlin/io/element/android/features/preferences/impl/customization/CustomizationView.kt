/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.preferences.impl.customization

import android.content.Intent
import android.graphics.Color as AndroidColor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.preferences.impl.R
import io.element.android.libraries.designsystem.components.preferences.PreferenceCategory
import io.element.android.libraries.designsystem.components.preferences.PreferencePage
import io.element.android.libraries.designsystem.theme.components.Button
import io.element.android.libraries.designsystem.theme.components.ButtonSize
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.Slider
import io.element.android.libraries.designsystem.theme.components.Surface
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.theme.parseSetkaColorOrNull
import io.element.android.libraries.preferences.api.store.CallAudioBackgroundStyles
import io.element.android.libraries.preferences.api.store.RoomWallpaperStyles
import io.element.android.libraries.ui.strings.CommonStrings
import io.mhssn.colorpicker.ColorPickerDialog
import io.mhssn.colorpicker.ColorPickerType
import coil3.compose.AsyncImage
import org.json.JSONObject

private enum class CustomizationCategory(val title: String) {
    Themes("Темы чатов"),
    Chat("Дизайн чата"),
    Calls("Звонки"),
    Wallpapers("Обои чатов"),
    ImportExport("Импорт / Экспорт"),
}

private enum class PreviewColorTarget(val title: String) {
    TopBar("Шапка чата"),
    TopBarText("Текст шапки"),
    Accent("Акцент / ссылка"),
    Composer("Композер"),
    ServiceBubble("Сервисный bubble"),
    ServiceText("Текст сервисных событий"),
    IncomingBubble("Входящие bubbles"),
    OutgoingBubble("Исходящие bubbles"),
    IncomingGradient("Градиент входящих"),
    OutgoingGradient("Градиент исходящих"),
}

private enum class StudioCategory(val title: String, val targets: List<PreviewColorTarget>) {
    Chat(
        title = "Чат",
        targets = listOf(
            PreviewColorTarget.TopBar,
            PreviewColorTarget.TopBarText,
            PreviewColorTarget.Composer,
            PreviewColorTarget.ServiceBubble,
            PreviewColorTarget.ServiceText,
        ),
    ),
    Messages(
        title = "Сообщения",
        targets = listOf(
            PreviewColorTarget.IncomingBubble,
            PreviewColorTarget.IncomingGradient,
            PreviewColorTarget.OutgoingBubble,
            PreviewColorTarget.OutgoingGradient,
            PreviewColorTarget.Accent,
        ),
    ),
}

private enum class OptimizationPreset(
    val title: String,
    val enableAnimations: Boolean,
    val enableBlur: Boolean,
    val initialMessages: Int,
) {
    Maximum("Максимум", enableAnimations = true, enableBlur = true, initialMessages = 20),
    Optimized("Оптимизация", enableAnimations = true, enableBlur = false, initialMessages = 10),
    PowerSave("Энергосбережение", enableAnimations = false, enableBlur = false, initialMessages = 5),
}

private sealed interface ColorPickerTarget {
    data object PreviewElement : ColorPickerTarget
    data object HomeBackground : ColorPickerTarget
    data object ChatWallpaper : ColorPickerTarget
}

private data class ThemePreset(
    val title: String,
    val themeMode: String,
    val accent: String,
    val topBarBg: String,
    val topBarText: String,
    val composerBg: String,
    val serviceBubble: String,
    val serviceText: String,
    val incomingBubble: String,
    val outgoingBubble: String,
    val incomingGradient: String?,
    val outgoingGradient: String?,
    val homeBackground: String,
    val wallpaperStyle: String,
    val stock: Boolean = false,
    val resetFirst: Boolean = false,
)

private val themePresets = listOf(
    ThemePreset(
        title = "Стандартная",
        themeMode = "System",
        accent = "#E5282E",
        topBarBg = "#FFFFFF",
        topBarText = "#1A1A1A",
        composerBg = "#FFFFFF",
        serviceBubble = "#EEEEEE",
        serviceText = "#444444",
        incomingBubble = "#FFFFFF",
        outgoingBubble = "#FBD3D5",
        incomingGradient = null,
        outgoingGradient = null,
        homeBackground = "#F4F4F4",
        wallpaperStyle = RoomWallpaperStyles.LIGHT,
        stock = true,
    ),
    ThemePreset(
        title = "Сетка",
        themeMode = "Dark",
        accent = "#E5282E",
        topBarBg = "#1C1416",
        topBarText = "#FFFFFF",
        composerBg = "#1F171A",
        serviceBubble = "#3A2A2E",
        serviceText = "#F3D9DC",
        incomingBubble = "#2A1F22",
        outgoingBubble = "#8E1F27",
        incomingGradient = "#3A2A2E",
        outgoingGradient = "#C7343C",
        homeBackground = "#120D0F",
        wallpaperStyle = RoomWallpaperStyles.DARK,
        resetFirst = true,
    ),
    ThemePreset(
        title = "Сетка светлая",
        themeMode = "Light",
        accent = "#D6242B",
        topBarBg = "#FFFFFF",
        topBarText = "#1A1A1A",
        composerBg = "#FFFFFF",
        serviceBubble = "#F1E1E2",
        serviceText = "#3A1A1D",
        incomingBubble = "#FFFFFF",
        outgoingBubble = "#FBD3D5",
        incomingGradient = "#F5F5F5",
        outgoingGradient = "#F6B5B8",
        homeBackground = "#F4EFEF",
        wallpaperStyle = RoomWallpaperStyles.LIGHT,
    ),
    ThemePreset(
        title = "Мята",
        themeMode = "Light",
        accent = "#1FA67A",
        topBarBg = "#E9F8F1",
        topBarText = "#10372A",
        composerBg = "#F4FCF8",
        serviceBubble = "#CFEBDD",
        serviceText = "#14402F",
        incomingBubble = "#FFFFFF",
        outgoingBubble = "#C9F1DC",
        incomingGradient = "#F0FAF5",
        outgoingGradient = "#9FE3C2",
        homeBackground = "#EAF6F0",
        wallpaperStyle = RoomWallpaperStyles.LIGHT,
    ),
    ThemePreset(
        title = "Лаванда",
        themeMode = "Light",
        accent = "#7B61FF",
        topBarBg = "#F0ECFF",
        topBarText = "#2A2159",
        composerBg = "#F8F6FF",
        serviceBubble = "#DDD5FF",
        serviceText = "#2F2663",
        incomingBubble = "#FFFFFF",
        outgoingBubble = "#DCD3FF",
        incomingGradient = "#F4F1FF",
        outgoingGradient = "#BFB0FF",
        homeBackground = "#F2EFFF",
        wallpaperStyle = RoomWallpaperStyles.LIGHT,
    ),
    ThemePreset(
        title = "Мокко",
        themeMode = "Dark",
        accent = "#D2A679",
        topBarBg = "#2A211B",
        topBarText = "#F5EBDD",
        composerBg = "#30261F",
        serviceBubble = "#43352B",
        serviceText = "#EBDCC8",
        incomingBubble = "#3A2E25",
        outgoingBubble = "#6B4E37",
        incomingGradient = "#4A3A2E",
        outgoingGradient = "#8A6646",
        homeBackground = "#1B1511",
        wallpaperStyle = RoomWallpaperStyles.DARK,
    ),
    ThemePreset(
        title = "Сумерки",
        themeMode = "Dark",
        accent = "#A78BFA",
        topBarBg = "#1D1A2E",
        topBarText = "#EDE9FE",
        composerBg = "#221F36",
        serviceBubble = "#332E52",
        serviceText = "#DDD6FE",
        incomingBubble = "#2A2645",
        outgoingBubble = "#4C3F8F",
        incomingGradient = "#3A3563",
        outgoingGradient = "#6D5BD0",
        homeBackground = "#131122",
        wallpaperStyle = RoomWallpaperStyles.DARK,
    ),
    ThemePreset(
        title = "Арктика",
        themeMode = "Dark",
        accent = "#6EA7FF",
        topBarBg = "#1F2C3D",
        topBarText = "#FFFFFF",
        composerBg = "#1E2A39",
        serviceBubble = "#324357",
        serviceText = "#D7E3F3",
        incomingBubble = "#243447",
        outgoingBubble = "#305A83",
        incomingGradient = "#33506B",
        outgoingGradient = "#4A86BE",
        homeBackground = "#111A25",
        wallpaperStyle = RoomWallpaperStyles.DARK,
    ),
    ThemePreset(
        title = "Лайм",
        themeMode = "Light",
        accent = "#0A8F7A",
        topBarBg = "#F6F7F8",
        topBarText = "#111111",
        composerBg = "#FFFFFF",
        serviceBubble = "#DCE5EA",
        serviceText = "#2A2A2A",
        incomingBubble = "#FFFFFF",
        outgoingBubble = "#D9FDD3",
        incomingGradient = "#F1F6FB",
        outgoingGradient = "#BCEEB6",
        homeBackground = "#ECE5DD",
        wallpaperStyle = RoomWallpaperStyles.LIGHT,
    ),
    ThemePreset(
        title = "Полярная ночь",
        themeMode = "Dark",
        accent = "#88C0D0",
        topBarBg = "#2E3440",
        topBarText = "#ECEFF4",
        composerBg = "#3B4252",
        serviceBubble = "#434C5E",
        serviceText = "#E5E9F0",
        incomingBubble = "#3B4252",
        outgoingBubble = "#4C566A",
        incomingGradient = "#4B566A",
        outgoingGradient = "#6A7690",
        homeBackground = "#2B303B",
        wallpaperStyle = RoomWallpaperStyles.DARK,
    ),
    ThemePreset(
        title = "Закат",
        themeMode = "Light",
        accent = "#E65B4A",
        topBarBg = "#FFE6D8",
        topBarText = "#3F1C16",
        composerBg = "#FFF3EB",
        serviceBubble = "#FFD8C5",
        serviceText = "#4A261A",
        incomingBubble = "#FFFFFF",
        outgoingBubble = "#FFD1BA",
        incomingGradient = "#FFF0E6",
        outgoingGradient = "#FFB38F",
        homeBackground = "#FFF1E8",
        wallpaperStyle = RoomWallpaperStyles.LIGHT,
    ),
    ThemePreset(
        title = "Графит",
        themeMode = "Dark",
        accent = "#8FA3BF",
        topBarBg = "#202833",
        topBarText = "#F6F8FB",
        composerBg = "#1B222C",
        serviceBubble = "#2A3442",
        serviceText = "#D7DEE8",
        incomingBubble = "#273241",
        outgoingBubble = "#39506A",
        incomingGradient = "#38485C",
        outgoingGradient = "#56769A",
        homeBackground = "#11161D",
        wallpaperStyle = RoomWallpaperStyles.DARK,
    ),
    ThemePreset(
        title = "Лотос",
        themeMode = "Light",
        accent = "#C3478A",
        topBarBg = "#FFEAF4",
        topBarText = "#4E1836",
        composerBg = "#FFF7FB",
        serviceBubble = "#F9DDEB",
        serviceText = "#5B2140",
        incomingBubble = "#FFFFFF",
        outgoingBubble = "#FFD8EA",
        incomingGradient = "#FFEFF8",
        outgoingGradient = "#FFB7D9",
        homeBackground = "#FFF4FA",
        wallpaperStyle = RoomWallpaperStyles.LIGHT,
    ),
    ThemePreset(
        title = "Море",
        themeMode = "Dark",
        accent = "#3BC9DB",
        topBarBg = "#0F2A34",
        topBarText = "#E6FBFF",
        composerBg = "#12323E",
        serviceBubble = "#1A4453",
        serviceText = "#D6F4FA",
        incomingBubble = "#153946",
        outgoingBubble = "#1F5C70",
        incomingGradient = "#1F5364",
        outgoingGradient = "#3392B0",
        homeBackground = "#0B1D23",
        wallpaperStyle = RoomWallpaperStyles.DARK,
    ),
)

private val quickPalette = listOf(
    "#FFFFFF", "#000000", "#0A84FF", "#5E5CE6", "#30D158", "#FF9F0A", "#FF453A", "#64D2FF",
    "#BF5AF2", "#32D74B", "#FFD60A", "#FF375F", "#8E8E93", "#1C1C1E", "#E5E5EA", "#2C2C2E",
)

@OptIn(ExperimentalComposeUiApi::class, ExperimentalLayoutApi::class)
@Composable
fun CustomizationView(
    state: CustomizationState,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var selectedCategory by remember { mutableStateOf<CustomizationCategory?>(null) }
    var selectedPreviewTarget by remember { mutableStateOf(PreviewColorTarget.Accent) }
    var showColorPicker by remember { mutableStateOf(false) }
    var colorPickerTarget by remember { mutableStateOf<ColorPickerTarget>(ColorPickerTarget.PreviewElement) }

    val currentTheme = remember(state) {
        SetkaThemeFile(
            themeMode = state.themeMode,
            accentColorHex = state.accentColorHex,
            uiScale = state.uiScale,
            messageScale = state.messageScale,
            bubbleRadiusDp = state.bubbleRadiusDp,
            bubbleWidthPercent = state.bubbleWidthPercent,
            timelineOverlayOpacityPercent = state.timelineOverlayOpacityPercent,
            composerBackgroundOpacityPercent = state.composerBackgroundOpacityPercent,
            wallpaperBlurDp = state.wallpaperBlurDp,
            showEncryptionStatus = state.showEncryptionStatus,
            topBarBackgroundColorHex = state.topBarBackgroundColorHex,
            topBarTextColorHex = state.topBarTextColorHex,
            composerBackgroundColorHex = state.composerBackgroundColorHex,
            serviceBubbleColorHex = state.serviceBubbleColorHex,
            serviceTextColorHex = state.serviceTextColorHex,
            incomingBubbleColorHex = state.incomingBubbleColorHex,
            outgoingBubbleColorHex = state.outgoingBubbleColorHex,
            incomingBubbleGradientToColorHex = state.incomingBubbleGradientToColorHex,
            outgoingBubbleGradientToColorHex = state.outgoingBubbleGradientToColorHex,
            homeBackgroundColorHex = state.homeBackgroundColorHex,
            homeBackgroundImageUri = state.homeBackgroundImageUri,
            defaultRoomWallpaperStyle = state.defaultRoomWallpaperStyle,
            enableChatAnimations = state.enableChatAnimations,
            enableBlurEffects = state.enableBlurEffects,
            callAudioBackgroundStyle = state.callAudioBackgroundStyle,
            callPreferEarpieceByDefault = state.callPreferEarpieceByDefault,
            callProximitySensorEnabled = state.callProximitySensorEnabled,
            initialTimelineItemCount = state.initialTimelineItemCount,
        )
    }

    val exportLauncher = rememberLauncherForActivityResult(CreateDocument("application/octet-stream")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val payload = encodeThemeFile(currentTheme)
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(payload.toByteArray(Charsets.UTF_8))
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: return@runCatching
            decodeThemeFile(content)?.let { theme ->
                state.eventSink(CustomizationEvents.ImportTheme(theme))
            }
        }
    }

    val homeImageLauncher = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        state.eventSink(CustomizationEvents.SetHomeBackgroundImageUri(uri.toString()))
    }

    val customWallpaperLauncher = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        state.eventSink(CustomizationEvents.SetDefaultRoomWallpaperStyle(RoomWallpaperStyles.toCustomStyle(uri.toString())))
    }

    PreferencePage(
        modifier = modifier,
        onBackClick = onBackClick,
        title = stringResource(R.string.screen_preferences_customization_title),
    ) {
        ChatPreviewCard(
            state = state,
            selectedTarget = selectedPreviewTarget,
            onSelectTarget = { selectedPreviewTarget = it },
        )
        androidx.activity.compose.BackHandler(enabled = selectedCategory != null) { selectedCategory = null }
        if (selectedCategory == null) {
            QuickChatSettings(
                state = state,
                onOpenWallpapers = { selectedCategory = CustomizationCategory.Wallpapers },
                onOpenColors = { selectedCategory = CustomizationCategory.Themes },
            )
            CategoryMenu(onSelected = { selectedCategory = it })
        } else {
            CategoryBackRow(title = selectedCategory?.title.orEmpty(), onBack = { selectedCategory = null })
        }

        when (selectedCategory) {
            null -> Unit
            CustomizationCategory.Themes -> {
                ThemePresetsSection(state)
                ThemeModeSection(state)
                ColorTargetSection(
                    state = state,
                    selectedTarget = selectedPreviewTarget,
                    onTargetSelected = { selectedPreviewTarget = it },
                    onOpenPicker = {
                        colorPickerTarget = ColorPickerTarget.PreviewElement
                        showColorPicker = true
                    },
                    onResetTarget = { state.eventSink(selectedPreviewTarget.toResetEvent()) },
                )
            }

            CustomizationCategory.Chat -> {
                AdvancedChatAppearanceSection(state)
            }

            CustomizationCategory.Calls -> {
                CallsAppearanceSection(state)
            }

            CustomizationCategory.Wallpapers -> {
                WallpaperSection(
                    state = state,
                    onPickCustomWallpaper = { customWallpaperLauncher.launch(arrayOf("image/*")) },
                    onPickHomeBackground = { homeImageLauncher.launch(arrayOf("image/*")) },
                    onPickHomeBackgroundColor = {
                        colorPickerTarget = ColorPickerTarget.HomeBackground
                        showColorPicker = true
                    },
                    onPickChatWallpaperColor = {
                        colorPickerTarget = ColorPickerTarget.ChatWallpaper
                        showColorPicker = true
                    },
                )
            }

            CustomizationCategory.ImportExport -> {
                ImportExportSection(
                    onExport = { exportLauncher.launch("setka-theme-${System.currentTimeMillis()}.setkathemes") },
                    onImport = { importLauncher.launch(arrayOf("*/*")) },
                    onReset = { state.eventSink(CustomizationEvents.ResetToDefault) },
                )
            }
        }
    }

    ColorPickerDialog(
        show = showColorPicker,
        type = ColorPickerType.Classic(showAlphaBar = false),
        onDismissRequest = { showColorPicker = false },
        onPickedColor = { color ->
            when (colorPickerTarget) {
                ColorPickerTarget.PreviewElement -> state.eventSink(selectedPreviewTarget.toSetEvent(color.toHexColorString()))
                ColorPickerTarget.HomeBackground -> state.eventSink(CustomizationEvents.SetHomeBackgroundColorHex(color.toHexColorString()))
                ColorPickerTarget.ChatWallpaper -> state.eventSink(
                    CustomizationEvents.SetDefaultRoomWallpaperStyle(
                        RoomWallpaperStyles.toColorStyle(color.toHexColorString())
                    )
                )
            }
            showColorPicker = false
        },
    )
}

@Composable
private fun QuickChatSettings(
    state: CustomizationState,
    onOpenWallpapers: () -> Unit,
    onOpenColors: () -> Unit,
) {
    val isDark = state.themeMode == "Dark"
    PreferenceCategory(title = "Размер текста сообщений") {
        SliderPreference(
            title = "Размер текста",
            valueText = "${kotlin.math.round(16f * state.messageScale).toInt()}",
            value = state.messageScale,
            range = 0.85f..1.40f,
            onValueChange = { state.eventSink(CustomizationEvents.SetMessageScale(it)) },
        )
        QuickActionRow(CompoundIcons.Image(), "Изменить обои", onOpenWallpapers, androidx.compose.ui.graphics.Color(0xFF9B59F0))
        QuickActionRow(CompoundIcons.Edit(), "Настройки цветов темы", onOpenColors, androidx.compose.ui.graphics.Color(0xFFE53935))
        QuickActionRow(
            CompoundIcons.Settings(),
            if (isDark) "Переключить на дневную тему" else "Переключить на тёмную тему",
            { state.eventSink(CustomizationEvents.SetThemeMode(if (isDark) "Light" else "Dark")) },
            androidx.compose.ui.graphics.Color(0xFF5E5CE6),
        )
    }
    PreferenceCategory(title = "Углы блоков с сообщениями") {
        SliderPreference(
            title = "Скругление",
            valueText = "${state.bubbleRadiusDp}",
            value = state.bubbleRadiusDp.toFloat(),
            range = 4f..28f,
            onValueChange = { state.eventSink(CustomizationEvents.SetBubbleRadius(it.toInt())) },
        )
    }
}

@Composable
private fun SettingIconBadge(icon: androidx.compose.ui.graphics.vector.ImageVector, color: androidx.compose.ui.graphics.Color) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(color),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.material3.Icon(
            imageVector = icon,
            contentDescription = null,
            tint = androidx.compose.ui.graphics.Color.White,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun QuickActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    onClick: () -> Unit,
    color: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color(0xFFE53935),
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingIconBadge(icon, color)
        Text(
            text = text,
            color = ElementTheme.colors.textPrimary,
            style = ElementTheme.typography.fontBodyLgRegular,
            modifier = Modifier.weight(1f),
        )
        androidx.compose.material3.Icon(
            imageVector = CompoundIcons.ChevronRight(),
            contentDescription = null,
            tint = ElementTheme.colors.iconSecondary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun CategoryMenu(onSelected: (CustomizationCategory) -> Unit) {
    PreferenceCategory(title = "Разделы") {
        CustomizationCategory.entries.forEach { category ->
            val (icon, color) = when (category) {
                CustomizationCategory.Themes -> CompoundIcons.Edit() to androidx.compose.ui.graphics.Color(0xFFE53935)
                CustomizationCategory.Chat -> CompoundIcons.Chat() to androidx.compose.ui.graphics.Color(0xFF2F8CF4)
                CustomizationCategory.Calls -> CompoundIcons.VoiceCallSolid() to androidx.compose.ui.graphics.Color(0xFF34C759)
                CustomizationCategory.Wallpapers -> CompoundIcons.Image() to androidx.compose.ui.graphics.Color(0xFF9B59F0)
                CustomizationCategory.ImportExport -> CompoundIcons.ShareAndroid() to androidx.compose.ui.graphics.Color(0xFFFF9500)
            }
            QuickActionRow(icon = icon, text = category.title, color = color, onClick = { onSelected(category) })
        }
    }
}

@Composable
private fun CategoryBackRow(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onBack)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        androidx.compose.material3.Icon(
            imageVector = CompoundIcons.ChevronLeft(),
            contentDescription = null,
            tint = ElementTheme.colors.iconAccentPrimary,
            modifier = Modifier.size(22.dp),
        )
        Text(text = title, color = ElementTheme.colors.textPrimary, style = ElementTheme.typography.fontHeadingSmMedium)
    }
}

@Composable
private fun ThemeModeSection(state: CustomizationState) {
    PreferenceCategory(title = "Режим темы") {
        SectionHint("Авто — следует системной теме устройства.")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ThemeButton(title = "Авто", mode = "System", state = state, current = state.themeMode)
            ThemeButton(title = "Светлая", mode = "Light", state = state, current = state.themeMode)
            ThemeButton(title = "Тёмная", mode = "Dark", state = state, current = state.themeMode)
        }
        SwitchPreference(
            title = "Ночной режим",
            checked = state.themeMode == "Dark",
            onCheckedChange = { checked ->
                state.eventSink(CustomizationEvents.SetThemeMode(if (checked) "Dark" else "Light"))
            },
        )
    }
}

@Composable
private fun RowScope.ThemeButton(
    title: String,
    mode: String,
    state: CustomizationState,
    current: String?,
) {
    ChoiceTile(
        modifier = Modifier.weight(1f),
        text = title,
        selected = (current ?: "System") == mode,
        onClick = { state.eventSink(CustomizationEvents.SetThemeMode(mode)) },
    )
}

@Composable
private fun ThemePresetsSection(state: CustomizationState) {
    PreferenceCategory(title = "Цветовая тема") {
        SectionHint("Нажмите на тему — весь чат перекрасится сразу. Выбранная тема обведена.")
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(themePresets) { preset ->
                val selected = if (preset.stock) {
                    state.accentColorHex == null && state.outgoingBubbleColorHex == null
                } else {
                    state.accentColorHex.equals(preset.accent, ignoreCase = true) &&
                        (preset.resetFirst || state.outgoingBubbleColorHex.equals(preset.outgoingBubble, ignoreCase = true))
                }
                ThemePresetCard(preset = preset, selected = selected, onClick = { applyPreset(state, preset) })
            }
        }
    }
}

@Composable
private fun ThemePresetCard(preset: ThemePreset, selected: Boolean, onClick: () -> Unit) {
    fun c(hex: String?, fallback: Color) = parseSetkaColorOrNull(hex ?: "") ?: fallback
    val accent = c(preset.accent, Color(0xFFE5282E))
    Column(
        modifier = Modifier.width(104.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(c(preset.homeBackground, Color.DarkGray))
                .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) accent else Color.Gray.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(18.dp),
                )
                .clickable(onClick = onClick),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .background(c(preset.topBarBg, Color.Gray)),
            )
            Box(
                modifier = Modifier
                    .padding(start = 8.dp, top = 34.dp)
                    .size(width = 58.dp, height = 22.dp)
                    .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomEnd = 10.dp, bottomStart = 3.dp))
                    .background(c(preset.incomingBubble, Color.White)),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 8.dp, top = 62.dp)
                    .size(width = 66.dp, height = 22.dp)
                    .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 10.dp, bottomEnd = 3.dp))
                    .background(c(preset.outgoingBubble, accent)),
            )
            Box(
                modifier = Modifier
                    .padding(start = 8.dp, top = 90.dp)
                    .size(width = 46.dp, height = 18.dp)
                    .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomEnd = 10.dp, bottomStart = 3.dp))
                    .background(c(preset.incomingBubble, Color.White)),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(24.dp)
                    .background(c(preset.composerBg, Color.Gray)),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 8.dp, bottom = 5.dp)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
        }
        Text(
            modifier = Modifier.padding(top = 6.dp),
            text = preset.title,
        )
    }
}

private fun applyPreset(state: CustomizationState, preset: ThemePreset) {
    if (preset.stock) {
        state.eventSink(CustomizationEvents.ResetToDefault)
        return
    }
    if (preset.resetFirst) {
        // "Сетка" is the standard look with the red Setka accent.
        state.eventSink(CustomizationEvents.ResetToDefault)
        state.eventSink(CustomizationEvents.SetAccentColorHex(preset.accent))
        return
    }
    state.eventSink(CustomizationEvents.SetThemeMode(preset.themeMode))
    state.eventSink(CustomizationEvents.SetAccentColorHex(preset.accent))
    state.eventSink(CustomizationEvents.SetTopBarBackgroundColorHex(preset.topBarBg))
    state.eventSink(CustomizationEvents.SetTopBarTextColorHex(preset.topBarText))
    state.eventSink(CustomizationEvents.SetComposerBackgroundColorHex(preset.composerBg))
    state.eventSink(CustomizationEvents.SetServiceBubbleColorHex(preset.serviceBubble))
    state.eventSink(CustomizationEvents.SetServiceTextColorHex(preset.serviceText))
    state.eventSink(CustomizationEvents.SetIncomingBubbleColorHex(preset.incomingBubble))
    state.eventSink(CustomizationEvents.SetOutgoingBubbleColorHex(preset.outgoingBubble))
    state.eventSink(CustomizationEvents.SetIncomingBubbleGradientToColorHex(preset.incomingGradient))
    state.eventSink(CustomizationEvents.SetOutgoingBubbleGradientToColorHex(preset.outgoingGradient))
    state.eventSink(CustomizationEvents.SetHomeBackgroundColorHex(preset.homeBackground))
    state.eventSink(CustomizationEvents.SetDefaultRoomWallpaperStyle(preset.wallpaperStyle))
}

@Composable
private fun ColorTargetSection(
    state: CustomizationState,
    selectedTarget: PreviewColorTarget,
    onTargetSelected: (PreviewColorTarget) -> Unit,
    onOpenPicker: () -> Unit,
    onResetTarget: () -> Unit,
) {
    var showStudio by remember { mutableStateOf(false) }
    PreferenceCategory(title = "Редактор цветов") {
        SectionHint("Откройте отдельный экран, чтобы менять цвета по группам на большом превью.")
        Button(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth(),
            onClick = { showStudio = true },
            text = "Открыть студию цветов",
        )
    }

    if (showStudio) {
        ColorStudioView(
            state = state,
            selectedTarget = selectedTarget,
            onTargetSelected = onTargetSelected,
            onOpenPicker = onOpenPicker,
            onResetTarget = onResetTarget,
            onClose = { showStudio = false },
        )
    }
}

@Composable
private fun ColorStudioView(
    state: CustomizationState,
    selectedTarget: PreviewColorTarget,
    onTargetSelected: (PreviewColorTarget) -> Unit,
    onOpenPicker: () -> Unit,
    onResetTarget: () -> Unit,
    onClose: () -> Unit,
) {
    var selectedCategory by remember { mutableStateOf(StudioCategory.Chat) }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxSize()
                .padding(8.dp),
            shape = RoundedCornerShape(18.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxSize()
                    .background(ElementTheme.colors.bgCanvasDefault)
                    .padding(vertical = 8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Студия цветов",
                        style = ElementTheme.typography.fontHeadingSmMedium,
                    )
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = CompoundIcons.Close(),
                            contentDescription = stringResource(CommonStrings.action_close),
                        )
                    }
                }
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .background(
                                    brush = Brush.linearGradient(
                                        listOf(
                                            ElementTheme.colors.bgSubtleSecondary.copy(alpha = 0.35f),
                                            ElementTheme.colors.bgCanvasDefault.copy(alpha = 0.15f),
                                            ElementTheme.colors.bgSubtleSecondary.copy(alpha = 0.35f),
                                        )
                                    ),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .padding(8.dp),
                        ) {
                            ChatPreviewCard(
                                state = state,
                                selectedTarget = selectedTarget,
                                onSelectTarget = onTargetSelected,
                            )
                        }
                    }
                    item {
                        PreferenceCategory(title = "Категории") {
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(StudioCategory.entries) { category ->
                                    ChoiceTile(
                                        modifier = Modifier.widthIn(min = 120.dp),
                                        text = category.title,
                                        selected = category == selectedCategory,
                                        onClick = { selectedCategory = category },
                                    )
                                }
                            }
                        }
                    }
                    item {
                        TargetGroup(
                            title = selectedCategory.title,
                            targets = selectedCategory.targets,
                            state = state,
                            selectedTarget = selectedTarget,
                            onTargetSelected = onTargetSelected,
                            onOpenPicker = onOpenPicker,
                            onResetTarget = onResetTarget,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TargetGroup(
    title: String,
    targets: List<PreviewColorTarget>,
    state: CustomizationState,
    selectedTarget: PreviewColorTarget,
    onTargetSelected: (PreviewColorTarget) -> Unit,
    onOpenPicker: () -> Unit,
    onResetTarget: () -> Unit,
) {
    Text(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        text = title,
        style = ElementTheme.typography.fontBodyMdMedium,
    )
    targets.forEach { target ->
        val isSelected = target == selectedTarget
        val color = target.resolveColor(state) ?: ElementTheme.colors.bgSubtleSecondary
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .background(
                    color = if (isSelected) ElementTheme.colors.bgSubtlePrimary else Color.Transparent,
                    shape = RoundedCornerShape(12.dp),
                )
                .clickable { onTargetSelected(target) }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ColorSwatch(color = color)
            Text(
                modifier = Modifier
                    .padding(start = 10.dp)
                    .weight(1f)
                    .padding(end = 8.dp),
                text = target.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Button(
                modifier = Modifier.widthIn(min = 64.dp),
                onClick = {
                    onTargetSelected(target)
                    onOpenPicker()
                },
                text = "Цвет",
                size = ButtonSize.Small,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                modifier = Modifier.widthIn(min = 64.dp),
                onClick = {
                    onTargetSelected(target)
                    onResetTarget()
                },
                text = "Сброс",
                destructive = true,
                size = ButtonSize.Small,
            )
        }
    }
    SectionHint("Быстрые оттенки")
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        maxItemsInEachRow = 8,
    ) {
        quickPalette.forEach { hex ->
            val color = parseSetkaColorOrNull(hex) ?: return@forEach
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .background(color = color, shape = CircleShape)
                    .clickable { state.eventSink(selectedTarget.toSetEvent(hex)) },
            )
        }
    }
}

@Composable
private fun AdvancedChatAppearanceSection(state: CustomizationState) {
    PreferenceCategory(title = "Дополнительно") {
        SectionHint("Тонкая настройка параметров отображения чата.")
        SliderPreference(
            title = "Скругление сообщений",
            description = "Насколько круглые углы у сообщений. 4 — почти прямоугольник, 28 — «таблетка».",
            valueText = "${state.bubbleRadiusDp}dp",
            value = state.bubbleRadiusDp.toFloat(),
            range = 4f..28f,
            onValueChange = { state.eventSink(CustomizationEvents.SetBubbleRadius(it.toInt())) },
        )
        SliderPreference(
            title = "Ширина сообщений",
            description = "Максимальная ширина сообщения от ширины экрана. Меньше — больше места по бокам, больше — длинные строки.",
            valueText = "${state.bubbleWidthPercent}%",
            value = state.bubbleWidthPercent.toFloat(),
            range = 55f..95f,
            onValueChange = { state.eventSink(CustomizationEvents.SetBubbleWidthPercent(it.toInt())) },
        )
        SliderPreference(
            title = "Затемнение обоев",
            description = "Затемняет обои под сообщениями, чтобы текст лучше читался на ярких картинках. 0 — без затемнения.",
            valueText = "${state.timelineOverlayOpacityPercent}%",
            value = state.timelineOverlayOpacityPercent.toFloat(),
            range = 0f..80f,
            onValueChange = { state.eventSink(CustomizationEvents.SetTimelineOverlayOpacityPercent(it.toInt())) },
        )
        SliderPreference(
            title = "Фон поля ввода",
            description = "Насколько видны обои за полем ввода. 100 — сплошной фон, 0 — полностью прозрачный.",
            valueText = "${state.composerBackgroundOpacityPercent}%",
            value = state.composerBackgroundOpacityPercent.toFloat(),
            range = 0f..100f,
            onValueChange = { state.eventSink(CustomizationEvents.SetComposerBackgroundOpacityPercent(it.toInt())) },
        )
        SwitchPreference(
            title = "Прозрачное поле ввода",
            description = "Поле ввода без фона: видны только текст и кнопки.",
            checked = state.composerBackgroundOpacityPercent == 0,
            onCheckedChange = { isTransparent ->
                state.eventSink(
                    CustomizationEvents.SetComposerBackgroundOpacityPercent(
                        if (isTransparent) 0 else 92
                    )
                )
            },
        )
        SwitchPreference(
            title = "Показывать статус шифрования",
            description = "Значок замка у сообщений: зашифровано или нет.",
            checked = state.showEncryptionStatus,
            onCheckedChange = { state.eventSink(CustomizationEvents.SetShowEncryptionStatus(it)) },
        )
    }
}

@Composable
private fun WallpaperSection(
    state: CustomizationState,
    onPickCustomWallpaper: () -> Unit,
    onPickHomeBackground: () -> Unit,
    onPickHomeBackgroundColor: () -> Unit,
    onPickChatWallpaperColor: () -> Unit,
) {
    PreferenceCategory(title = "Обои чата") {
        SectionHint("Авто использует светлые/тёмные обои по текущей теме.")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ChoiceTile(
                modifier = Modifier.weight(1f),
                text = "Авто",
                selected = state.defaultRoomWallpaperStyle == null || state.defaultRoomWallpaperStyle == RoomWallpaperStyles.AUTO,
                onClick = { state.eventSink(CustomizationEvents.SetDefaultRoomWallpaperStyle(RoomWallpaperStyles.AUTO)) },
            )
            ChoiceTile(
                modifier = Modifier.weight(1f),
                text = "Светлые",
                selected = state.defaultRoomWallpaperStyle == RoomWallpaperStyles.LIGHT,
                onClick = { state.eventSink(CustomizationEvents.SetDefaultRoomWallpaperStyle(RoomWallpaperStyles.LIGHT)) },
            )
            ChoiceTile(
                modifier = Modifier.weight(1f),
                text = "Тёмные",
                selected = state.defaultRoomWallpaperStyle == RoomWallpaperStyles.DARK,
                onClick = { state.eventSink(CustomizationEvents.SetDefaultRoomWallpaperStyle(RoomWallpaperStyles.DARK)) },
            )
        }
        Button(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .fillMaxWidth(),
            onClick = onPickCustomWallpaper,
            text = "Загрузить кастомные обои",
        )
        ColorLine(
            title = "Или выбрать цвет фона чата",
            color = parseSetkaColorOrNull(RoomWallpaperStyles.customColor(state.defaultRoomWallpaperStyle)),
            onPick = onPickChatWallpaperColor,
            onReset = { state.eventSink(CustomizationEvents.SetDefaultRoomWallpaperStyle(RoomWallpaperStyles.AUTO)) },
        )
        if (RoomWallpaperStyles.customUri(state.defaultRoomWallpaperStyle) != null) {
            Button(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth(),
                onClick = { state.eventSink(CustomizationEvents.SetDefaultRoomWallpaperStyle(RoomWallpaperStyles.AUTO)) },
                text = "Убрать кастомные обои",
                destructive = true,
            )
        }
        SliderPreference(
            title = stringResource(R.string.screen_preferences_customization_wallpaper_blur),
            valueText = "${state.wallpaperBlurDp}dp",
            value = state.wallpaperBlurDp.toFloat(),
            range = 0f..20f,
            onValueChange = { state.eventSink(CustomizationEvents.SetWallpaperBlurDp(it.toInt())) },
        )
        SwitchPreference(
            title = "Включить blur-эффекты",
            checked = state.enableBlurEffects,
            onCheckedChange = { state.eventSink(CustomizationEvents.SetEnableBlurEffects(it)) },
        )
    }

    PreferenceCategory(title = "Фон главного экрана") {
        ColorLine(
            title = "Цвет фона",
            color = parseSetkaColorOrNull(state.homeBackgroundColorHex),
            onPick = onPickHomeBackgroundColor,
            onReset = { state.eventSink(CustomizationEvents.SetHomeBackgroundColorHex(null)) },
        )
        Button(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth(),
            onClick = onPickHomeBackground,
            text = if (state.homeBackgroundImageUri.isNullOrBlank()) "Выбрать картинку фона" else "Сменить картинку фона",
        )
        if (!state.homeBackgroundImageUri.isNullOrBlank()) {
            Button(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .fillMaxWidth(),
                onClick = { state.eventSink(CustomizationEvents.SetHomeBackgroundImageUri(null)) },
                text = "Удалить картинку",
                destructive = true,
            )
        }
    }
}

@Composable
private fun MessageSizeSection(state: CustomizationState) {
    PreferenceCategory(title = "Размер и масштаб") {
        SectionHint("Сначала настройте размер сообщений, затем общий масштаб UI.")
        SliderPreference(
            title = stringResource(R.string.screen_preferences_customization_message_size),
            valueText = "${(state.messageScale * 100).toInt()}%",
            value = state.messageScale,
            range = 0.85f..1.40f,
            onValueChange = { state.eventSink(CustomizationEvents.SetMessageScale(it)) },
        )
        Button(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth(),
            onClick = { state.eventSink(CustomizationEvents.SetMessageScale(1.0f)) },
            text = "Системный размер текста",
        )
        SliderPreference(
            title = stringResource(R.string.screen_preferences_customization_ui_scale),
            valueText = "${(state.uiScale * 100).toInt()}%",
            value = state.uiScale,
            range = 0.90f..1.15f,
            onValueChange = { state.eventSink(CustomizationEvents.SetUiScale(it)) },
        )
    }
}

@Composable
private fun OptimizationSection(state: CustomizationState) {
    PreferenceCategory(title = "Пресеты оптимизации") {
        SectionHint("Пресет меняет анимации, blur и количество сообщений при открытии.")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OptimizationPreset.entries.forEach { preset ->
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        state.eventSink(CustomizationEvents.SetEnableChatAnimations(preset.enableAnimations))
                        state.eventSink(CustomizationEvents.SetEnableBlurEffects(preset.enableBlur))
                        state.eventSink(CustomizationEvents.SetInitialTimelineItemCount(preset.initialMessages))
                    },
                    text = preset.title,
                )
            }
        }
        androidx.compose.foundation.layout.Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(text = "Быстрая реакция (двойной тап по сообщению)")
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
            ) {
                listOf("❤️", "👍", "😂", "🔥", "😮", "😢").forEach { emoji ->
                    val selected = state.fastReactionEmoji == emoji
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(
                                if (selected) ElementTheme.colors.bgActionPrimaryRest.copy(alpha = 0.35f)
                                else ElementTheme.colors.bgSubtleSecondary
                            )
                            .clickable { state.eventSink(CustomizationEvents.SetFastReactionEmoji(emoji)) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(text = emoji)
                    }
                }
            }
        }
        SwitchPreference(
            title = "Анимации в чате",
            description = "Плавное появление сообщений и переходы. Выключите, если приложение тормозит.",
            checked = state.enableChatAnimations,
            onCheckedChange = { state.eventSink(CustomizationEvents.SetEnableChatAnimations(it)) },
        )
        SwitchPreference(
            title = "Blur-эффекты",
            description = "Размытие за меню и панелями. Красиво, но нагружает слабые телефоны.",
            checked = state.enableBlurEffects,
            onCheckedChange = { state.eventSink(CustomizationEvents.SetEnableBlurEffects(it)) },
        )
        SliderPreference(
            title = "Сообщений при открытии",
            description = "Сколько сообщений грузится сразу при входе в чат. Меньше — быстрее открывается, больше — меньше подгрузок при прокрутке.",
            valueText = state.initialTimelineItemCount.toString(),
            value = state.initialTimelineItemCount.toFloat(),
            range = 5f..50f,
            onValueChange = { state.eventSink(CustomizationEvents.SetInitialTimelineItemCount(it.toInt())) },
        )
    }
}

@Composable
private fun ImportExportSection(
    onExport: () -> Unit,
    onImport: () -> Unit,
    onReset: () -> Unit,
) {
    PreferenceCategory(title = stringResource(R.string.screen_preferences_customization_import_export_category)) {
        SectionHint("Экспортирует/импортирует полный набор кастомных параметров.")
        Button(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth(),
            onClick = onExport,
            text = stringResource(R.string.screen_preferences_customization_export),
        )
        Button(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .fillMaxWidth(),
            onClick = onImport,
            text = stringResource(R.string.screen_preferences_customization_import),
        )
        Button(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth(),
            onClick = onReset,
            text = stringResource(CommonStrings.action_reset),
            destructive = true,
        )
    }
}

@Composable
private fun ChatPreviewCard(
    state: CustomizationState,
    selectedTarget: PreviewColorTarget,
    onSelectTarget: (PreviewColorTarget) -> Unit,
) {
    val topBarColor = parseSetkaColorOrNull(state.topBarBackgroundColorHex) ?: ElementTheme.colors.bgCanvasDefault
    val topBarTextColor = parseSetkaColorOrNull(state.topBarTextColorHex) ?: ElementTheme.colors.textPrimary
    val serviceBubbleColor = parseSetkaColorOrNull(state.serviceBubbleColorHex) ?: ElementTheme.colors.bgSubtleSecondary.copy(alpha = 0.42f)
    val serviceTextColor = parseSetkaColorOrNull(state.serviceTextColorHex) ?: ElementTheme.colors.textSecondary
    val incomingBubbleFrom = parseSetkaColorOrNull(state.incomingBubbleColorHex) ?: ElementTheme.colors.bgSubtleSecondary
    val outgoingBubbleFrom = parseSetkaColorOrNull(state.outgoingBubbleColorHex) ?: ElementTheme.colors.bgActionPrimaryRest
    val incomingBubbleTo = parseSetkaColorOrNull(state.incomingBubbleGradientToColorHex)
    val outgoingBubbleTo = parseSetkaColorOrNull(state.outgoingBubbleGradientToColorHex)
    val composerBase = parseSetkaColorOrNull(state.composerBackgroundColorHex) ?: ElementTheme.colors.bgSubtleSecondary
    val composerColor = composerBase.copy(alpha = (state.composerBackgroundOpacityPercent / 100f).coerceIn(0f, 1f))
    val accentColor = parseSetkaColorOrNull(state.accentColorHex) ?: ElementTheme.colors.textActionAccent
    val isLightWallpaper = when (state.defaultRoomWallpaperStyle) {
        RoomWallpaperStyles.LIGHT -> true
        RoomWallpaperStyles.DARK -> false
        else -> ElementTheme.isLightTheme
    }
    val chatWallpaperColor = parseSetkaColorOrNull(RoomWallpaperStyles.customColor(state.defaultRoomWallpaperStyle))
    val wallpaperGradient = if (isLightWallpaper) {
        Brush.verticalGradient(listOf(Color(0xFFF6F8FC), Color(0xFFE7ECF8)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFF161B25), Color(0xFF0E1219)))
    }
    val bubbleWidth = (state.bubbleWidthPercent / 100f).coerceIn(0.5f, 0.95f)
    val previewTextStyle = ElementTheme.typography.fontBodyMdRegular.copy(
        fontSize = ElementTheme.typography.fontBodyMdRegular.fontSize * state.messageScale
    )
    val customWallpaperUri = RoomWallpaperStyles.customUri(state.defaultRoomWallpaperStyle)

    val previewBackgroundModifier = if (chatWallpaperColor != null) {
        Modifier.background(chatWallpaperColor, RoundedCornerShape(16.dp))
    } else {
        Modifier.background(wallpaperGradient, RoundedCornerShape(16.dp))
    }

    val animSpec = androidx.compose.animation.core.tween<Color>(350)
    val topBarAnimated by androidx.compose.animation.animateColorAsState(topBarColor, animSpec, label = "pvTop")
    val incomingAnimated by androidx.compose.animation.animateColorAsState(incomingBubbleFrom, animSpec, label = "pvIn")
    val outgoingAnimated by androidx.compose.animation.animateColorAsState(outgoingBubbleFrom, animSpec, label = "pvOut")
    val composerAnimated by androidx.compose.animation.animateColorAsState(composerColor, animSpec, label = "pvComposer")
    val small = ElementTheme.typography.fontBodyXsRegular

    PreferenceCategory(title = "Превью") {
        Box(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .height(420.dp)
                .clip(RoundedCornerShape(18.dp))
                .then(previewBackgroundModifier),
        ) {
            if (customWallpaperUri != null) {
                AsyncImage(
                    model = customWallpaperUri,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(modifier = Modifier.fillMaxSize()) {
                // Top bar: avatar, name, status, call/menu glyphs
                Row(
                    modifier = Modifier
                        .padding(8.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .background(topBarAnimated)
                        .clickable { onSelectTarget(PreviewColorTarget.TopBar) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier.size(34.dp).clip(CircleShape).background(accentColor),
                        contentAlignment = Alignment.Center,
                    ) { Text(text = "К", color = Color.White) }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Kozlik",
                            color = topBarTextColor,
                            modifier = Modifier.clickable { onSelectTarget(PreviewColorTarget.TopBarText) },
                        )
                        PreviewStatusText(color = topBarTextColor.copy(alpha = 0.65f), style = small)
                    }
                    androidx.compose.material3.Icon(CompoundIcons.VoiceCall(), null, tint = topBarTextColor, modifier = Modifier.size(22.dp))
                    androidx.compose.material3.Icon(CompoundIcons.OverflowVertical(), null, tint = topBarTextColor, modifier = Modifier.size(22.dp))
                }
                Column(
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = serviceBubbleColor,
                        modifier = Modifier.align(Alignment.CenterHorizontally).clickable { onSelectTarget(PreviewColorTarget.ServiceBubble) },
                    ) {
                        Text(
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                                .clickable { onSelectTarget(PreviewColorTarget.ServiceText) },
                            text = "Сегодня",
                            style = small,
                            color = serviceTextColor,
                        )
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(bubbleWidth),
                        color = incomingAnimated,
                        shape = RoundedCornerShape(state.bubbleRadiusDp.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .background(incomingBubbleTo?.let { Brush.linearGradient(listOf(incomingAnimated, it)) }
                                    ?: Brush.verticalGradient(listOf(incomingAnimated, incomingAnimated)))
                                .clickable { onSelectTarget(PreviewColorTarget.IncomingBubble) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(text = "Привет! Как тебе новая тема?", style = previewTextStyle)
                            Text(
                                text = "12:41",
                                style = small,
                                color = ElementTheme.colors.textSecondary,
                                modifier = Modifier.align(Alignment.End),
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(bubbleWidth).align(Alignment.End),
                        color = outgoingAnimated,
                        shape = RoundedCornerShape(state.bubbleRadiusDp.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .background(outgoingBubbleTo?.let { Brush.linearGradient(listOf(outgoingAnimated, it)) }
                                    ?: Brush.verticalGradient(listOf(outgoingAnimated, outgoingAnimated)))
                                .clickable { onSelectTarget(PreviewColorTarget.OutgoingBubble) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .padding(bottom = 4.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(accentColor.copy(alpha = 0.15f))
                                    .padding(end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.width(3.dp).height(30.dp).background(accentColor))
                                Column(Modifier.padding(start = 6.dp, top = 2.dp, bottom = 2.dp)) {
                                    Text(text = "Kozlik", color = accentColor, style = small.copy(fontWeight = FontWeight.SemiBold))
                                    Text(text = "Привет! Как тебе новая тема?", style = small, maxLines = 1)
                                }
                            }
                            Text(text = "Выглядит отлично, ссылка: ", style = previewTextStyle)
                            Text(
                                text = "setka-matrix.ru",
                                color = accentColor,
                                style = previewTextStyle,
                                textDecoration = TextDecoration.Underline,
                                modifier = Modifier.clickable { onSelectTarget(PreviewColorTarget.Accent) },
                            )
                            Text(
                                text = "12:42 ✓✓",
                                style = small,
                                color = ElementTheme.colors.textSecondary,
                                modifier = Modifier.align(Alignment.End),
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(bubbleWidth * 0.8f),
                        color = incomingAnimated,
                        shape = RoundedCornerShape(state.bubbleRadiusDp.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .background(incomingBubbleTo?.let { Brush.linearGradient(listOf(incomingAnimated, it)) }
                                    ?: Brush.verticalGradient(listOf(incomingAnimated, incomingAnimated)))
                                .clickable { onSelectTarget(PreviewColorTarget.IncomingBubble) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier.size(30.dp).clip(CircleShape).background(accentColor),
                                contentAlignment = Alignment.Center,
                            ) { Text(text = "▶", color = Color.White, style = small) }
                            PreviewWaveform(color = accentColor, modifier = Modifier.weight(1f))
                            Text(text = "0:07", style = small, color = ElementTheme.colors.textSecondary)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(accentColor.copy(alpha = 0.18f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(text = "❤️", style = small)
                        Text(text = "2", style = small, color = accentColor)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(composerAnimated)
                        .clickable { onSelectTarget(PreviewColorTarget.Composer) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    androidx.compose.material3.Icon(CompoundIcons.Attachment(), null, tint = ElementTheme.colors.iconSecondary, modifier = Modifier.size(22.dp))
                    Text(
                        text = "Сообщение",
                        color = ElementTheme.colors.textSecondary,
                        style = previewTextStyle,
                        modifier = Modifier.weight(1f),
                    )
                    androidx.compose.material3.Icon(CompoundIcons.MicOnSolid(), null, tint = accentColor, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

@Composable
private fun CallsAppearanceSection(state: CustomizationState) {
    PreferenceCategory(title = "Звонки") {
        SectionHint("Настройки применяются к экрану звонка и embedded Element Call.")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ChoiceTile(
                modifier = Modifier.weight(1f),
                text = "Градиент",
                selected = state.callAudioBackgroundStyle == CallAudioBackgroundStyles.GRADIENT,
                onClick = { state.eventSink(CustomizationEvents.SetCallAudioBackgroundStyle(CallAudioBackgroundStyles.GRADIENT)) },
            )
            ChoiceTile(
                modifier = Modifier.weight(1f),
                text = "Обои чата",
                selected = state.callAudioBackgroundStyle == CallAudioBackgroundStyles.WALLPAPER,
                onClick = { state.eventSink(CustomizationEvents.SetCallAudioBackgroundStyle(CallAudioBackgroundStyles.WALLPAPER)) },
            )
        }
        SwitchPreference(
            title = "Размытие панелей звонка",
            description = "Полупрозрачные размытые кнопки на экране звонка.",
            checked = state.enableBlurEffects,
            onCheckedChange = { state.eventSink(CustomizationEvents.SetEnableBlurEffects(it)) },
        )
        SwitchPreference(
            title = "Анимации в звонке",
            description = "Пульсация аватара и плавные переходы на экране звонка.",
            checked = state.enableChatAnimations,
            onCheckedChange = { state.eventSink(CustomizationEvents.SetEnableChatAnimations(it)) },
        )
        SwitchPreference(
            title = "Тихая связь по умолчанию",
            description = "Звонок начинается через разговорный динамик (у уха), а не через громкую связь.",
            checked = state.callPreferEarpieceByDefault,
            onCheckedChange = { state.eventSink(CustomizationEvents.SetCallPreferEarpieceByDefault(it)) },
        )
        SwitchPreference(
            title = "Датчик приближения",
            description = "Экран гаснет, когда вы подносите телефон к уху во время звонка.",
            checked = state.callProximitySensorEnabled,
            onCheckedChange = { state.eventSink(CustomizationEvents.SetCallProximitySensorEnabled(it)) },
        )
        SectionHint("Кнопка громкой/тихой связи размещена в нижней панели управления звонком.")
    }
}

@Composable
private fun SectionHint(text: String) {
    Text(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        text = text,
        color = ElementTheme.colors.textSecondary,
        style = ElementTheme.typography.fontBodySmRegular,
    )
}

@Composable
private fun ChoiceTile(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
) {
    val background = if (selected) {
        ElementTheme.colors.bgSubtlePrimary
    } else {
        ElementTheme.colors.bgSubtleSecondary
    }
    val textColor = if (selected) {
        ElementTheme.colors.textPrimary
    } else {
        ElementTheme.colors.textSecondary
    }
    Surface(
        modifier = modifier.clickable { onClick() },
        shape = shape,
        color = background,
    ) {
        Text(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            text = if (selected) "• $text" else text,
            color = textColor,
            style = ElementTheme.typography.fontBodySmRegular,
        )
    }
}

@Composable
private fun SliderPreference(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    description: String? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = title)
            Text(
                text = valueText,
                style = ElementTheme.typography.fontBodyMdMedium,
                color = ElementTheme.colors.iconAccentPrimary,
            )
        }
        if (description != null) {
            Text(
                text = description,
                style = ElementTheme.typography.fontBodySmRegular,
                color = ElementTheme.colors.textSecondary,
            )
        }
        Slider(
            modifier = Modifier.padding(top = 8.dp),
            value = value,
            valueRange = range,
            onValueChange = onValueChange,
            colors = androidx.compose.material3.SliderDefaults.colors(
                thumbColor = ElementTheme.colors.iconAccentPrimary,
                activeTrackColor = ElementTheme.colors.iconAccentPrimary,
                inactiveTrackColor = ElementTheme.colors.iconAccentPrimary.copy(alpha = 0.2f),
            ),
        )
    }
}

@Composable
private fun SwitchPreference(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    description: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title)
            if (description != null) {
                Text(
                    text = description,
                    style = ElementTheme.typography.fontBodySmRegular,
                    color = ElementTheme.colors.textSecondary,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ColorLine(
    title: String,
    color: Color?,
    onPick: () -> Unit,
    onReset: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ColorSwatch(color = color ?: ElementTheme.colors.bgSubtleSecondary)
            Text(modifier = Modifier.padding(start = 10.dp), text = title)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onPick, text = "Set")
            Button(onClick = onReset, text = "Reset", destructive = true)
        }
    }
}

@Composable
private fun ColorSwatch(color: Color) {
    Box(
        modifier = Modifier
            .size(18.dp)
            .background(color = color, shape = CircleShape),
    )
}

private fun PreviewColorTarget.resolveColor(state: CustomizationState): Color? {
    return when (this) {
        PreviewColorTarget.TopBar -> parseSetkaColorOrNull(state.topBarBackgroundColorHex)
        PreviewColorTarget.TopBarText -> parseSetkaColorOrNull(state.topBarTextColorHex)
        PreviewColorTarget.Accent -> parseSetkaColorOrNull(state.accentColorHex)
        PreviewColorTarget.Composer -> parseSetkaColorOrNull(state.composerBackgroundColorHex)
        PreviewColorTarget.ServiceBubble -> parseSetkaColorOrNull(state.serviceBubbleColorHex)
        PreviewColorTarget.ServiceText -> parseSetkaColorOrNull(state.serviceTextColorHex)
        PreviewColorTarget.IncomingBubble -> parseSetkaColorOrNull(state.incomingBubbleColorHex)
        PreviewColorTarget.OutgoingBubble -> parseSetkaColorOrNull(state.outgoingBubbleColorHex)
        PreviewColorTarget.IncomingGradient -> parseSetkaColorOrNull(state.incomingBubbleGradientToColorHex)
        PreviewColorTarget.OutgoingGradient -> parseSetkaColorOrNull(state.outgoingBubbleGradientToColorHex)
    }
}

private fun PreviewColorTarget.toSetEvent(colorHex: String?): CustomizationEvents {
    return when (this) {
        PreviewColorTarget.TopBar -> CustomizationEvents.SetTopBarBackgroundColorHex(colorHex)
        PreviewColorTarget.TopBarText -> CustomizationEvents.SetTopBarTextColorHex(colorHex)
        PreviewColorTarget.Accent -> CustomizationEvents.SetAccentColorHex(colorHex)
        PreviewColorTarget.Composer -> CustomizationEvents.SetComposerBackgroundColorHex(colorHex)
        PreviewColorTarget.ServiceBubble -> CustomizationEvents.SetServiceBubbleColorHex(colorHex)
        PreviewColorTarget.ServiceText -> CustomizationEvents.SetServiceTextColorHex(colorHex)
        PreviewColorTarget.IncomingBubble -> CustomizationEvents.SetIncomingBubbleColorHex(colorHex)
        PreviewColorTarget.OutgoingBubble -> CustomizationEvents.SetOutgoingBubbleColorHex(colorHex)
        PreviewColorTarget.IncomingGradient -> CustomizationEvents.SetIncomingBubbleGradientToColorHex(colorHex)
        PreviewColorTarget.OutgoingGradient -> CustomizationEvents.SetOutgoingBubbleGradientToColorHex(colorHex)
    }
}

private fun PreviewColorTarget.toResetEvent(): CustomizationEvents = toSetEvent(null)

private fun Color.toHexColorString(): String {
    val argb = toArgb()
    return String.format("#%02X%02X%02X", AndroidColor.red(argb), AndroidColor.green(argb), AndroidColor.blue(argb))
}

private fun encodeThemeFile(theme: SetkaThemeFile): String {
    val json = JSONObject()
    json.put("version", theme.version)
    json.put("themeMode", theme.themeMode)
    json.put("accentColorHex", theme.accentColorHex)
    json.put("uiScale", theme.uiScale)
    json.put("messageScale", theme.messageScale)
    json.put("bubbleRadiusDp", theme.bubbleRadiusDp)
    json.put("bubbleWidthPercent", theme.bubbleWidthPercent)
    json.put("timelineOverlayOpacityPercent", theme.timelineOverlayOpacityPercent)
    json.put("composerBackgroundOpacityPercent", theme.composerBackgroundOpacityPercent)
    json.put("wallpaperBlurDp", theme.wallpaperBlurDp)
    json.put("showEncryptionStatus", theme.showEncryptionStatus)
    json.put("topBarBackgroundColorHex", theme.topBarBackgroundColorHex)
    json.put("topBarTextColorHex", theme.topBarTextColorHex)
    json.put("composerBackgroundColorHex", theme.composerBackgroundColorHex)
    json.put("serviceBubbleColorHex", theme.serviceBubbleColorHex)
    json.put("serviceTextColorHex", theme.serviceTextColorHex)
    json.put("incomingBubbleColorHex", theme.incomingBubbleColorHex)
    json.put("outgoingBubbleColorHex", theme.outgoingBubbleColorHex)
    json.put("incomingBubbleGradientToColorHex", theme.incomingBubbleGradientToColorHex)
    json.put("outgoingBubbleGradientToColorHex", theme.outgoingBubbleGradientToColorHex)
    json.put("homeBackgroundColorHex", theme.homeBackgroundColorHex)
    json.put("homeBackgroundImageUri", theme.homeBackgroundImageUri)
    json.put("defaultRoomWallpaperStyle", theme.defaultRoomWallpaperStyle)
    json.put("enableChatAnimations", theme.enableChatAnimations)
    json.put("enableBlurEffects", theme.enableBlurEffects)
    json.put("callAudioBackgroundStyle", theme.callAudioBackgroundStyle)
    json.put("callPreferEarpieceByDefault", theme.callPreferEarpieceByDefault)
    json.put("callProximitySensorEnabled", theme.callProximitySensorEnabled)
    json.put("initialTimelineItemCount", theme.initialTimelineItemCount)
    return json.toString(2)
}

private fun decodeThemeFile(content: String): SetkaThemeFile? {
    return runCatching {
        val json = JSONObject(content)
        SetkaThemeFile(
            version = json.optInt("version", 6),
            themeMode = json.optString("themeMode").takeIf { it.isNotBlank() && it != "null" },
            accentColorHex = json.optString("accentColorHex").takeIf { it.isNotBlank() && it != "null" },
            uiScale = json.optDouble("uiScale", 1.0).toFloat(),
            messageScale = json.optDouble("messageScale", 1.0).toFloat(),
            bubbleRadiusDp = json.optInt("bubbleRadiusDp", 12),
            bubbleWidthPercent = json.optInt("bubbleWidthPercent", 78),
            timelineOverlayOpacityPercent = json.optInt("timelineOverlayOpacityPercent", 22),
            composerBackgroundOpacityPercent = json.optInt("composerBackgroundOpacityPercent", 0),
            wallpaperBlurDp = json.optInt("wallpaperBlurDp", 0),
            showEncryptionStatus = json.optBoolean("showEncryptionStatus", false),
            topBarBackgroundColorHex = json.optString("topBarBackgroundColorHex").takeIf { it.isNotBlank() && it != "null" },
            topBarTextColorHex = json.optString("topBarTextColorHex").takeIf { it.isNotBlank() && it != "null" },
            composerBackgroundColorHex = json.optString("composerBackgroundColorHex").takeIf { it.isNotBlank() && it != "null" },
            serviceBubbleColorHex = json.optString("serviceBubbleColorHex").takeIf { it.isNotBlank() && it != "null" },
            serviceTextColorHex = json.optString("serviceTextColorHex").takeIf { it.isNotBlank() && it != "null" },
            incomingBubbleColorHex = json.optString("incomingBubbleColorHex").takeIf { it.isNotBlank() && it != "null" },
            outgoingBubbleColorHex = json.optString("outgoingBubbleColorHex").takeIf { it.isNotBlank() && it != "null" },
            incomingBubbleGradientToColorHex = json.optString("incomingBubbleGradientToColorHex").takeIf { it.isNotBlank() && it != "null" },
            outgoingBubbleGradientToColorHex = json.optString("outgoingBubbleGradientToColorHex").takeIf { it.isNotBlank() && it != "null" },
            homeBackgroundColorHex = json.optString("homeBackgroundColorHex").takeIf { it.isNotBlank() && it != "null" },
            homeBackgroundImageUri = json.optString("homeBackgroundImageUri").takeIf { it.isNotBlank() && it != "null" },
            defaultRoomWallpaperStyle = json.optString("defaultRoomWallpaperStyle").takeIf { it.isNotBlank() && it != "null" },
            enableChatAnimations = json.optBoolean("enableChatAnimations", true),
            enableBlurEffects = json.optBoolean("enableBlurEffects", true),
            callAudioBackgroundStyle = json.optString("callAudioBackgroundStyle", CallAudioBackgroundStyles.GRADIENT),
            callPreferEarpieceByDefault = json.optBoolean("callPreferEarpieceByDefault", true),
            callProximitySensorEnabled = json.optBoolean("callProximitySensorEnabled", true),
            initialTimelineItemCount = json.optInt("initialTimelineItemCount", 12),
        )
    }.getOrNull()
}

@Composable
private fun PreviewStatusText(color: Color, style: androidx.compose.ui.text.TextStyle) {
    var text by remember { mutableStateOf("в сети") }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            text = "в сети"
            kotlinx.coroutines.delay(2500)
            repeat(6) { i ->
                text = "печатает" + ".".repeat(i % 3 + 1)
                kotlinx.coroutines.delay(450)
            }
        }
    }
    Text(text = text, color = color, style = style)
}

@Composable
private fun PreviewWaveform(color: Color, modifier: Modifier = Modifier) {
    val heights = remember { listOf(6, 12, 18, 10, 22, 14, 8, 20, 16, 9, 13, 19, 7, 15, 11) }
    Row(modifier = modifier.height(24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        heights.forEach { h ->
            Box(Modifier.width(3.dp).height(h.dp).clip(CircleShape).background(color.copy(alpha = 0.8f)))
        }
    }
}
