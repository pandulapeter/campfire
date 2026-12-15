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

/**
 * Has the web, which has no fonts of its own, fall back to the bundled ones for a character the font a text asks for
 * lacks. Elsewhere the platform's fonts are the fallback, and nothing is registered.
 *
 * @param content Told whether the fonts are in: always, except on the web, which has to fetch them first.
 */
@Composable
internal expect fun ProvideFallbackFonts(
    content: @Composable (areFallbackFontsIn: Boolean) -> Unit,
)
