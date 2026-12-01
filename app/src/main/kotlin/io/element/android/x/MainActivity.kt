/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2022-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.x

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.Density
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.bumble.appyx.core.integration.NodeHost
import com.bumble.appyx.core.integrationpoint.NodeActivity
import com.bumble.appyx.core.plugin.NodeReadyObserver
import io.element.android.compound.colors.SemanticColorsLightDark
import io.element.android.compound.tokens.generated.SemanticColors
import io.element.android.compound.theme.ElementTheme
import io.element.android.features.lockscreen.api.LockScreenEntryPoint
import io.element.android.features.lockscreen.api.LockScreenLockState
import io.element.android.features.lockscreen.api.LockScreenService
import io.element.android.features.lockscreen.api.handleSecureFlag
import io.element.android.libraries.architecture.bindings
import io.element.android.libraries.core.log.logger.LoggerTag
import io.element.android.libraries.designsystem.theme.ElementThemeApp
import io.element.android.libraries.designsystem.theme.LocalSetkaCustomization
import io.element.android.libraries.designsystem.theme.SetkaCustomization
import io.element.android.libraries.designsystem.theme.parseSetkaColorOrNull
import io.element.android.libraries.designsystem.utils.snackbar.LocalSnackbarDispatcher
import io.element.android.services.analytics.compose.LocalAnalyticsService
import io.element.android.x.di.AppBindings
import io.element.android.x.intent.SafeUriHandler
import io.element.android.x.update.AppUpdatePrompt
import io.element.android.x.update.AppUpdatePromptState
import io.element.android.x.update.isMandatoryUpdate
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import timber.log.Timber

private val loggerTag = LoggerTag("MainActivity")

class MainActivity : NodeActivity() {
    private lateinit var mainNode: MainNode
    private lateinit var appBindings: AppBindings
    private val appUpdatePromptState = MutableStateFlow<AppUpdatePromptState?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        Timber.tag(loggerTag.value).w("onCreate, with savedInstanceState: ${savedInstanceState != null}")
        installSplashScreen().setOnExitAnimationListener { splash ->
            showIntroVideo(splash)
        }
        super.onCreate(savedInstanceState)
        appBindings = bindings()
        setupLockManagement(appBindings.lockScreenService(), appBindings.lockScreenEntryPoint())
        enableEdgeToEdge()
        setContent {
            MainContent(appBindings)
        }
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            introReady = true
            dismissIntroIfReady()
        }, 900)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            introDone = true
            introReady = true
            dismissIntroIfReady()
        }, 9000)
        if (savedInstanceState == null) {
            checkForAppUpdatesOnStartup()
            askFullScreenIntentPermissionOnce()
        }
    }

    private var introOverlay: android.widget.FrameLayout? = null
    private var introPlayer: android.media.MediaPlayer? = null
    private var introDone = false
    private var introReady = false

    /** Setka launch video: plays once, the last frame (the logo) stays until the app is ready, then fades out. */
    private fun showIntroVideo(splash: androidx.core.splashscreen.SplashScreenViewProvider) {
        val ok = runCatching {
            val overlay = android.widget.FrameLayout(this).apply {
                setBackgroundColor(0xFF130507.toInt())
                isClickable = true
            }
            val texture = android.view.TextureView(this)
            overlay.addView(
                texture,
                android.widget.FrameLayout.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
            addContentView(
                overlay,
                android.view.ViewGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
            introOverlay = overlay
            var splashRemoved = false
            val removeSplash = {
                if (!splashRemoved) {
                    splashRemoved = true
                    runCatching { splash.remove() }
                }
            }
            overlay.postDelayed({ removeSplash() }, 700)
            texture.surfaceTextureListener = object : android.view.TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(st: android.graphics.SurfaceTexture, w: Int, h: Int) {
                    runCatching {
                        val afd = resources.openRawResourceFd(R.raw.setka_intro)
                        val mp = android.media.MediaPlayer()
                        introPlayer = mp
                        mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                        afd.close()
                        mp.setSurface(android.view.Surface(st))
                        mp.setOnVideoSizeChangedListener { _, vw, vh ->
                            if (vw > 0 && vh > 0 && texture.width > 0 && texture.height > 0) {
                                val a = vw.toFloat() / vh
                                val b = texture.width.toFloat() / texture.height
                                val sx = if (a > b) a / b else 1f
                                val sy = if (a > b) 1f else b / a
                                texture.setTransform(
                                    android.graphics.Matrix().apply {
                                        setScale(sx, sy, texture.width / 2f, texture.height / 2f)
                                    }
                                )
                            }
                        }
                        mp.setOnInfoListener { _, what, _ ->
                            if (what == android.media.MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) removeSplash()
                            false
                        }
                        mp.setOnCompletionListener {
                            introDone = true
                            dismissIntroIfReady()
                        }
                        mp.setOnErrorListener { _, _, _ ->
                            removeSplash()
                            introDone = true
                            introReady = true
                            dismissIntroIfReady()
                            true
                        }
                        mp.setOnPreparedListener { it.start() }
                        mp.prepareAsync()
                    }.onFailure {
                        removeSplash()
                        introDone = true
                        introReady = true
                        dismissIntroIfReady()
                    }
                }

                override fun onSurfaceTextureSizeChanged(st: android.graphics.SurfaceTexture, w: Int, h: Int) = Unit
                override fun onSurfaceTextureDestroyed(st: android.graphics.SurfaceTexture): Boolean = true
                override fun onSurfaceTextureUpdated(st: android.graphics.SurfaceTexture) = Unit
            }
        }.isSuccess
        if (!ok) splash.remove()
    }

    private fun dismissIntroIfReady() {
        if (!introDone || !introReady) return
        val overlay = introOverlay ?: return
        introOverlay = null
        overlay.animate()
            .alpha(0f)
            .setDuration(350)
            .withEndAction {
                (overlay.parent as? android.view.ViewGroup)?.removeView(overlay)
                runCatching { introPlayer?.release() }
                introPlayer = null
            }
            .start()
    }

    /** Doze/standby delays or drops push (and call rings): ask once to be exempt from battery optimization. */
    private fun askIgnoreBatteryOptimizationsOnce() {
        runCatching {
            val pm = getSystemService(android.os.PowerManager::class.java)
            if (pm.isIgnoringBatteryOptimizations(packageName)) return
            val prefs = getSharedPreferences("setka_prefs", MODE_PRIVATE)
            if (prefs.getBoolean("asked_battery_opt", false)) return
            prefs.edit().putBoolean("asked_battery_opt", true).apply()
            startActivity(
                android.content.Intent(
                    android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    android.net.Uri.parse("package:$packageName"),
                )
            )
        }
    }

    /** Android 14+: full screen incoming-call UI needs a special permission; ask once, deep-linking to its settings. */
    private fun askFullScreenIntentPermissionOnce() {
        if (android.os.Build.VERSION.SDK_INT < 34) return
        runCatching {
            val manager = getSystemService(android.app.NotificationManager::class.java)
            if (manager.canUseFullScreenIntent()) return
            val prefs = getSharedPreferences("setka_prefs", MODE_PRIVATE)
            if (prefs.getBoolean("asked_full_screen_intent", false)) return
            prefs.edit().putBoolean("asked_full_screen_intent", true).apply()
            startActivity(
                android.content.Intent(
                    android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                    android.net.Uri.parse("package:$packageName"),
                )
            )
        }
    }

    @Composable
    private fun MainContent(appBindings: AppBindings) {
        val migrationState = appBindings.migrationEntryPoint().present()
        val updatePromptState by appUpdatePromptState.collectAsState()
        val colors by remember {
            appBindings.enterpriseService().semanticColorsFlow(sessionId = null)
        }.collectAsState(SemanticColorsLightDark.default)
        val accentColorHex by remember {
            appBindings.preferencesStore().getCustomizationAccentColorHexFlow()
        }.collectAsState(initial = null)
        val uiScale by remember {
            appBindings.preferencesStore().getCustomizationUiScaleFlow()
        }.collectAsState(initial = 1.0f)
        val messageScale by remember {
            appBindings.preferencesStore().getCustomizationMessageScaleFlow()
        }.collectAsState(initial = 1.0f)
        val bubbleRadiusDp by remember {
            appBindings.preferencesStore().getCustomizationBubbleRadiusDpFlow()
        }.collectAsState(initial = 12)
        val bubbleWidthPercent by remember {
            appBindings.preferencesStore().getCustomizationBubbleWidthPercentFlow()
        }.collectAsState(initial = 78)
        val timelineOverlayOpacityPercent by remember {
            appBindings.preferencesStore().getCustomizationTimelineOverlayOpacityPercentFlow()
        }.collectAsState(initial = 22)
        val composerBackgroundOpacityPercent by remember {
            appBindings.preferencesStore().getCustomizationComposerBackgroundOpacityPercentFlow()
        }.collectAsState(initial = 92)
        val wallpaperBlurDp by remember {
            appBindings.preferencesStore().getCustomizationWallpaperBlurDpFlow()
        }.collectAsState(initial = 0)
        val showEncryptionStatus by remember {
            appBindings.preferencesStore().getCustomizationShowEncryptionStatusFlow()
        }.collectAsState(initial = false)
        val topBarBackgroundColorHex by remember {
            appBindings.preferencesStore().getCustomizationTopBarBackgroundColorHexFlow()
        }.collectAsState(initial = null)
        val topBarTextColorHex by remember {
            appBindings.preferencesStore().getCustomizationTopBarTextColorHexFlow()
        }.collectAsState(initial = null)
        val composerBackgroundColorHex by remember {
            appBindings.preferencesStore().getCustomizationComposerBackgroundColorHexFlow()
        }.collectAsState(initial = null)
        val serviceBubbleColorHex by remember {
            appBindings.preferencesStore().getCustomizationServiceBubbleColorHexFlow()
        }.collectAsState(initial = null)
        val serviceTextColorHex by remember {
            appBindings.preferencesStore().getCustomizationServiceTextColorHexFlow()
        }.collectAsState(initial = null)
        val incomingBubbleColorHex by remember {
            appBindings.preferencesStore().getCustomizationIncomingBubbleColorHexFlow()
        }.collectAsState(initial = null)
        val outgoingBubbleColorHex by remember {
            appBindings.preferencesStore().getCustomizationOutgoingBubbleColorHexFlow()
        }.collectAsState(initial = null)
        val incomingBubbleGradientToColorHex by remember {
            appBindings.preferencesStore().getCustomizationIncomingBubbleGradientToColorHexFlow()
        }.collectAsState(initial = null)
        val outgoingBubbleGradientToColorHex by remember {
            appBindings.preferencesStore().getCustomizationOutgoingBubbleGradientToColorHexFlow()
        }.collectAsState(initial = null)
        val homeBackgroundColorHex by remember {
            appBindings.preferencesStore().getCustomizationHomeBackgroundColorHexFlow()
        }.collectAsState(initial = null)
        val homeBackgroundImageUri by remember {
            appBindings.preferencesStore().getCustomizationHomeBackgroundImageUriFlow()
        }.collectAsState(initial = null)
        val enableChatAnimations by remember {
            appBindings.preferencesStore().getCustomizationEnableChatAnimationsFlow()
        }.collectAsState(initial = true)
        val fastReactionEmoji by remember {
            appBindings.preferencesStore().getFastReactionEmojiFlow()
        }.collectAsState(initial = "❤️")
        val enableBlurEffects by remember {
            appBindings.preferencesStore().getCustomizationEnableBlurEffectsFlow()
        }.collectAsState(initial = true)
        val initialTimelineItemCount by remember {
            appBindings.preferencesStore().getCustomizationInitialTimelineItemCountFlow()
        }.collectAsState(initial = 12)
        val customizedColors = remember(colors, accentColorHex) {
            colors.applySetkaAccentColor(accentColorHex)
        }
        val currentDensity = LocalDensity.current
        ElementThemeApp(
            appPreferencesStore = appBindings.preferencesStore(),
            compoundLight = customizedColors.light,
            compoundDark = customizedColors.dark,
            buildMeta = appBindings.buildMeta()
        ) {
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = currentDensity.density * uiScale,
                    fontScale = messageScale,
                ),
                LocalSetkaCustomization provides SetkaCustomization(
                    accentColorHex = accentColorHex,
                    uiScale = uiScale,
                    messageScale = messageScale,
                    bubbleRadiusDp = bubbleRadiusDp,
                    bubbleWidthPercent = bubbleWidthPercent,
                    timelineOverlayOpacityPercent = timelineOverlayOpacityPercent,
                    composerBackgroundOpacityPercent = composerBackgroundOpacityPercent,
                    wallpaperBlurDp = wallpaperBlurDp,
                    showEncryptionStatus = showEncryptionStatus,
                    topBarBackgroundColorHex = topBarBackgroundColorHex,
                    topBarTextColorHex = topBarTextColorHex,
                    composerBackgroundColorHex = composerBackgroundColorHex,
                    serviceBubbleColorHex = serviceBubbleColorHex,
                    serviceTextColorHex = serviceTextColorHex,
                    incomingBubbleColorHex = incomingBubbleColorHex,
                    outgoingBubbleColorHex = outgoingBubbleColorHex,
                    incomingBubbleGradientToColorHex = incomingBubbleGradientToColorHex,
                    outgoingBubbleGradientToColorHex = outgoingBubbleGradientToColorHex,
                    homeBackgroundColorHex = homeBackgroundColorHex,
                    homeBackgroundImageUri = homeBackgroundImageUri,
                    enableChatAnimations = enableChatAnimations,
                    fastReactionEmoji = fastReactionEmoji,
                    enableBlurEffects = enableBlurEffects,
                    initialTimelineItemCount = initialTimelineItemCount,
                ),
                LocalSnackbarDispatcher provides appBindings.snackbarDispatcher(),
                LocalUriHandler provides SafeUriHandler(this),
                LocalAnalyticsService provides appBindings.analyticsService(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ElementTheme.colors.bgCanvasDefault),
                ) {
                    val currentCall by remember { appBindings.currentCallService().currentCall }.collectAsState()
                    val inChat by io.element.android.libraries.designsystem.SetkaChatPresence.inChat.collectAsState()
                    androidx.compose.foundation.layout.Column(modifier = Modifier.fillMaxSize()) {
                        // Slides in from the top and squeezes the app (like the "no network" bar); hidden inside chats.
                        ReturnToCallBanner(
                            visible = currentCall !is io.element.android.features.call.api.CurrentCall.None && !inChat,
                            onClick = {
                                startActivity(
                                    android.content.Intent().setClassName(
                                        packageName,
                                        "io.element.android.features.call.impl.ui.ElementCallActivity",
                                    ).addFlags(android.content.Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            },
                        )
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            if (migrationState.migrationAction.isSuccess()) {
                                MainNodeHost()
                            } else {
                                appBindings.migrationEntryPoint().Render(
                                    state = migrationState,
                                    modifier = Modifier,
                                )
                            }
                        }
                    }
                    updatePromptState?.let { state ->
                        AppUpdatePrompt(
                            state = state,
                            onUpdateClick = { openAppUpdateDownloadUrl(state.updateInfo.downloadUrl) },
                            onDismissClick = ::dismissOptionalAppUpdate,
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun MainNodeHost() {
        NodeHost(integrationPoint = appyxV1IntegrationPoint) {
            MainNode(
                it,
                plugins = listOf(
                    object : NodeReadyObserver<MainNode> {
                        override fun init(node: MainNode) {
                            Timber.tag(loggerTag.value).w("onMainNodeInit")
                            mainNode = node
                            mainNode.handleIntent(intent)
                        }
                    }
                ),
                context = applicationContext
            )
        }
    }

    private fun setupLockManagement(
        lockScreenService: LockScreenService,
        lockScreenEntryPoint: LockScreenEntryPoint
    ) {
        lockScreenService.handleSecureFlag(this)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                lockScreenService.lockState.collect { state ->
                    if (state == LockScreenLockState.Locked) {
                        startActivity(lockScreenEntryPoint.pinUnlockIntent(this@MainActivity))
                    }
                }
            }
        }
    }

    private fun checkForAppUpdatesOnStartup() {
        lifecycleScope.launch {
            appBindings.appUpdateService().checkForUpdate()
                .onSuccess { updateInfo ->
                    appUpdatePromptState.value = updateInfo?.let {
                        AppUpdatePromptState(
                            updateInfo = it,
                            installedVersionName = appBindings.buildMeta().versionName,
                        )
                    }
                }
                .onFailure { failure ->
                    Timber.tag(loggerTag.value).w(failure, "Failed to check for app updates")
                }
        }
    }

    private fun dismissOptionalAppUpdate() {
        val currentState = appUpdatePromptState.value ?: return
        if (currentState.updateInfo.manifest.isMandatoryUpdate()) return
        appUpdatePromptState.value = null
    }

    private fun openAppUpdateDownloadUrl(downloadUrl: String) {
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(downloadUrl)))
        }.onFailure { failure ->
            Timber.tag(loggerTag.value).w(failure, "Failed to open update download URL")
        }
    }

    /**
     * Called when:
     * - the launcher icon is clicked (if the app is already running);
     * - a notification is clicked.
     * - a deep link have been clicked
     * - the app is going to background (<- this is strange)
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        Timber.tag(loggerTag.value).w("onNewIntent")
        checkForAppUpdatesOnStartup()
        // If the mainNode is not init yet, keep the intent for later.
        // It can happen when the activity is killed by the system. The methods are called in this order :
        // onCreate(savedInstanceState=true) -> onNewIntent -> onResume -> onMainNodeInit
        if (::mainNode.isInitialized) {
            mainNode.handleIntent(intent)
        } else {
            setIntent(intent)
        }
    }

    override fun onPause() {
        super.onPause()
        Timber.tag(loggerTag.value).w("onPause")
    }

    override fun onResume() {
        super.onResume()
        Timber.tag(loggerTag.value).w("onResume")
    }

    override fun onDestroy() {
        runCatching { introPlayer?.release() }
        introPlayer = null
        super.onDestroy()
        Timber.tag(loggerTag.value).w("onDestroy")
    }
}

private fun SemanticColorsLightDark.applySetkaAccentColor(accentColorHex: String?): SemanticColorsLightDark {
    val accentColor = parseAccentColorOrNull(accentColorHex) ?: return this
    return copy(
        light = light.applySetkaAccentColor(accentColor),
        dark = dark.applySetkaAccentColor(accentColor),
    )
}

private fun SemanticColors.applySetkaAccentColor(accentColor: Color): SemanticColors {
    val hovered = lerp(accentColor, Color.Black, 0.10f)
    val pressed = lerp(accentColor, Color.Black, 0.18f)
    return copy(
        bgAccentRest = accentColor,
        bgAccentHovered = hovered,
        bgAccentPressed = pressed,
        bgAccentSelected = pressed,
        bgActionPrimaryRest = accentColor,
        bgActionPrimaryHovered = hovered,
        bgActionPrimaryPressed = pressed,
        textActionAccent = accentColor,
        iconAccentPrimary = accentColor,
        borderAccentSubtle = lerp(accentColor, Color.White, 0.45f),
        gradientActionStop1 = accentColor,
        gradientActionStop2 = hovered,
        gradientActionStop3 = pressed,
        gradientActionStop4 = accentColor,
    )
}

private fun parseAccentColorOrNull(value: String?): Color? {
    return parseSetkaColorOrNull(value)
}

