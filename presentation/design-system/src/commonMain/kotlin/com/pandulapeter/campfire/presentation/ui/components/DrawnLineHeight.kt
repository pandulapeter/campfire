/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp

/**
 * How tall one line of [style] is drawn, for what is laid out around a line before it is measured; both its sizes are in sp.
 *
 * Never `lineHeight.toDp()`: Android enlarges small sizes more than large ones, so a line height converted by itself
 * comes out shorter than the line, which Compose draws in the proportion the style gives it to its letters, and a box
 * of that height cuts the feet of the text off. Where sizes grow evenly the two are the same.
 */
fun Density.drawnLineHeight(style: TextStyle): Dp = style.fontSize.toDp() * style.lineHeight.value / style.fontSize.value
