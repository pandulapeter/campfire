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
import com.pandulapeter.campfire.presentation.ui.chart.SectionDragScroll

/**
 * The page the Visual pane's song scrolls in, asked whether it is moving as a lyric line is pressed (a press that only
 * stops a fling starts no typing and opens no sheet), and where the line typed into stands on it.
 */
internal val LocalVisualPage = staticCompositionLocalOf<SectionDragScroll?> { null }
