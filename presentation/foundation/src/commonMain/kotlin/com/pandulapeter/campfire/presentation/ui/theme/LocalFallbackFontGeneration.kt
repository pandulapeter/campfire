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

import androidx.compose.runtime.compositionLocalOf

/**
 * How many times the text engine has been given a further font to fall back to since the app started. Compose lays out
 * again every text of its own that lacked a character, but knows nothing of the widths and layouts a component keeps,
 * which are keyed on this. It only ever moves on the web, where a character the bundled fonts lack is drawn once Compose
 * has downloaded a font for it (see [ProvideFallbackFonts]).
 */
val LocalFallbackFontGeneration = compositionLocalOf { 0 }
