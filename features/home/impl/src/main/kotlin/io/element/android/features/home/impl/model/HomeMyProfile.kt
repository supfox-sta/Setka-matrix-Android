package io.element.android.features.home.impl.model

/** The current user's Setka profile extras plus contact details, shown on the Profile tab. */
data class HomeMyProfile(
    val bio: String = "",
    val colorHex: String = "",
    val backgroundMxc: String = "",
    val backgroundIsVideo: Boolean = false,
    /** Local file with the downloaded video background (only when [backgroundIsVideo]). */
    val backgroundVideoPath: String? = null,
    val phone: String = "",
    val email: String = "",
)
