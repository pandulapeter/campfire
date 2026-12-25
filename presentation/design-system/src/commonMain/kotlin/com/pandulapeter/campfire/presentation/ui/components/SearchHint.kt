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

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp

/**
 * What an empty search field says it searches, on one line. It is read whole or not at all, its last word being what tells
 * the fields apart, and a field is as narrow as a third of a phone beside the key stepper, so it shrinks before it is cut.
 */
@Composable
fun SearchHint(
    text: String,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
) = Text(
    text = text,
    style = style,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
    autoSize = ShrinkToFit(minFontSize = MIN_HINT_FONT_SIZE, maxFontSize = style.fontSize),
)

/** What the longest hints need in the narrowest field, the chords' beside the key stepper and the floating pill. */
private val MIN_HINT_FONT_SIZE = 10.sp
