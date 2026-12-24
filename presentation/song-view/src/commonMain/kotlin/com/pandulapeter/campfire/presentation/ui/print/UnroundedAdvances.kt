/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.print

import androidx.compose.ui.text.TextStyle

/**
 * This style with every letter as wide as its font draws it, for text laid out at one pixel to the point and then enlarged
 * onto the page. The platforms' own settings fit letters to a screen's pixels, which may round each one's advance to a whole
 * pixel: here a whole point, up to a seventh of a letter, seen as gaps inside words. Android does so for any text not said to
 * move, and the web on a Mac or Windows, whose hinting Compose asks the browser build's own font engine for.
 */
internal expect fun TextStyle.withUnroundedAdvances(): TextStyle
