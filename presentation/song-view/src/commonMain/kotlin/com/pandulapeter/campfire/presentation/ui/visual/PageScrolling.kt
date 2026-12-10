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
 * Whether the page the Visual pane's song scrolls in is moving (`SectionDragScroll.isScrolling`), read as a lyric line
 * is pressed: a press that only stops a fling starts no typing and opens no sheet.
 */
val LocalIsPageScrolling = staticCompositionLocalOf<() -> Boolean> { { false } }
