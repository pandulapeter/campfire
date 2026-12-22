/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily

/**
 * Composes [content] with the app's font once it is there, for the one page that is drawn outside [CampfireTheme], the
 * audience's: on a screen, or in a page, of its own.
 */
@Composable
fun AudienceFonts(content: @Composable (fontFamily: FontFamily?) -> Unit) {
    val typography = interfaceTypography()
    ProvideFallbackFonts { areFallbackFontsIn ->
        if (typography != null && areFallbackFontsIn) content(typography.bodyLarge.fontFamily)
    }
}
