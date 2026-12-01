/*
 * Copyright (c) 2026 Setka Matrix
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 */

package io.element.android.appnav.setka

import dev.zacsweers.metro.Inject
import io.element.android.appconfig.SetkaAnalyticsEvents
import io.element.android.libraries.matrix.api.setka.SetkaAnalyticsService
import io.element.android.libraries.matrix.api.setka.SetkaLoginRecoveryEvaluation
import io.element.android.libraries.matrix.api.setka.SetkaLoginVerificationFallbackMethod
import io.element.android.libraries.matrix.api.setka.SetkaLoginVerificationService
import io.element.android.libraries.matrix.api.setka.SetkaLoginVerificationStatus
import io.element.android.libraries.matrix.api.setka.SetkaPendingRecoveryKeyStore
import io.element.android.libraries.matrix.api.setka.SetkaServerRecoveryService
import timber.log.Timber

@Inject
class SetkaLoginRecoverySync(
    private val setkaLoginVerificationService: SetkaLoginVerificationService,
    private val setkaServerRecoveryService: SetkaServerRecoveryService,
    private val pendingRecoveryKeyStore: SetkaPendingRecoveryKeyStore,
    private val setkaAnalyticsService: SetkaAnalyticsService,
    @io.element.android.libraries.di.annotations.ApplicationContext private val context: android.content.Context,
) {
    private val prefs get() = context.getSharedPreferences("setka_login_prefs", android.content.Context.MODE_PRIVATE)

    /** True once this session has passed Setka login verification on this device. */
    fun wasVerified(sessionId: String): Boolean = prefs.getBoolean("verified_$sessionId", false)

    fun markVerified(sessionId: String) {
        prefs.edit().putBoolean("verified_$sessionId", true).apply()
    }

    private var publishFreshKeyAfterLogin = false

    suspend fun trySilentLogin(existingStatus: SetkaLoginVerificationStatus? = null): Boolean {
        existingStatus ?: setkaLoginVerificationService.getStatus().getOrElse { error ->
            // Connection problems must never kick the user to "confirm login": only a definite answer does.
            Timber.w(error, "Failed to load Setka login verification status")
            return true
        }
        return when (setkaServerRecoveryService.evaluateLoginRecovery()) {
            SetkaLoginRecoveryEvaluation.ProceedWithoutFreshKey -> {
                publishFreshKeyAfterLogin = false
                true
            }
            SetkaLoginRecoveryEvaluation.ProceedWithFreshKey -> {
                publishFreshKeyAfterLogin = true
                setkaAnalyticsService.trackEvent(SetkaAnalyticsEvents.LOGIN_SKEY_SILENT_SUCCESS)
                true
            }
            SetkaLoginRecoveryEvaluation.NeedsVerification -> {
                publishFreshKeyAfterLogin = false
                false
            }
        }
    }

    fun shouldPublishFreshKeyAfterLogin(): Boolean = publishFreshKeyAfterLogin

    fun markFreshKeyPublished() {
        publishFreshKeyAfterLogin = false
    }

    suspend fun completeFallbackAndSync(method: SetkaLoginVerificationFallbackMethod): Result<Unit> {
        val pendingKey = pendingRecoveryKeyStore.consume()
        return setkaLoginVerificationService.completeFallback(method, pendingKey)
            .onFailure {
                if (pendingKey != null) {
                    pendingRecoveryKeyStore.set(pendingKey)
                }
            }
            .onSuccess {
                publishFreshKeyAfterLogin = true
            }
            .map { }
    }
}
