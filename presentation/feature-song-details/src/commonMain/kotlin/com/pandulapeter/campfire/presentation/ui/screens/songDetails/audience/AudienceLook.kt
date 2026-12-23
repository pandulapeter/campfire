/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.audience

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.pandulapeter.campfire.data.model.preferences.AudienceSettings
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.components.legibleOn
import com.pandulapeter.campfire.presentation.ui.theme.secondAccentColor

/**
 * What the Preferences' Audience page says of a page of the audience screen. What it leaves out is left out of the frame
 * sent, whose receiver may be another page or device and knows no preferences.
 */
internal data class AudienceLook(
    val accentColor: Int = 0,
    val settings: AudienceSettings = AudienceSettings(),
)

@Composable
internal fun audienceLookOf(preferences: UserPreferences?): AudienceLook {
    val settings = preferences?.audienceSettings ?: AudienceSettings()
    val accent = secondAccentColor(preferences = preferences, isDark = !settings.isLight)
    return AudienceLook(
        // The system's own palette may hold any color, picked for surfaces darker than white.
        accentColor = (if (settings.isLight) legibleOn(Color.White, accent) else accent).toArgb() and RGB_MASK,
        settings = settings,
    )
}

/** An accent colour without its opacity, which is always whole. */
private const val RGB_MASK = 0xFFFFFF
