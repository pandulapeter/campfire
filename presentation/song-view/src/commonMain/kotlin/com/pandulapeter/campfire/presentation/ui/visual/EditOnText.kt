/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * What switches the song editor to its Text pane with the caret at the start of a written line, for what the Visual pane
 * draws but cannot edit (a tab, sheet music, a picture, a recall). Null where nothing provides one (the Backing screen,
 * whose song has no such pane), and then no Edit on Text is offered.
 */
val LocalEditOnText = staticCompositionLocalOf<((line: Int) -> Unit)?> { null }
