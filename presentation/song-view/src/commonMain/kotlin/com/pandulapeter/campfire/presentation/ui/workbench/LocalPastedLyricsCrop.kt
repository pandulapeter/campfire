/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.runtime.staticCompositionLocalOf
import com.pandulapeter.campfire.domain.api.importing.CropPastedLyricsUseCase

/**
 * What takes the lines around the song out of a paste into the Visual pane (the page model's crop), provided once by
 * `CampfireApp`; where nothing provides one, a paste goes in whole.
 */
val LocalPastedLyricsCrop = staticCompositionLocalOf<CropPastedLyricsUseCase?> { null }
