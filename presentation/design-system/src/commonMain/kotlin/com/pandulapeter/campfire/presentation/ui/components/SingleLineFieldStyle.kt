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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle

/**
 * This style for the text of a single-line Material text field, so that the field keeps its height as the first character
 * is typed. Wherever Skia lays text out (the desktop, iOS, and the web), an empty field measures its line about a dp
 * taller than any text it holds, which pushes the field past its minimum height until something is typed, and the field
 * then shrinks. Trimming the line height's room above and below the one line keeps both measures within the field's
 * minimum height; the line is still centered in the field, so typed text stands exactly where it did. A field of several
 * lines must not take it: there the room is the spacing between its first and last lines and their neighbours.
 *
 * On a screen of one pixel to the dp the room above is kept: a line trimmed on both sides is rounded a pixel shorter than
 * its letters there, and the field cuts the tails off a g or a y. So it is with larger text, which fills more than the
 * minimum height, and would then stand higher than the field's middle.
 */
@Composable
@ReadOnlyComposable
fun TextStyle.forSingleLineField(): TextStyle {
    val density = LocalDensity.current
    return copy(
        lineHeightStyle = LineHeightStyle(
            alignment = LineHeightStyle.Alignment.Center,
            trim = if (density.density <= 1f || density.fontScale > 1f) LineHeightStyle.Trim.LastLineBottom else LineHeightStyle.Trim.Both,
        ),
    )
}
