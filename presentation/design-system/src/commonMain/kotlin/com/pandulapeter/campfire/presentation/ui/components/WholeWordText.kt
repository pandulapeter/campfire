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

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign

/**
 * A text of the app's own that takes as many lines as it needs, and is made smaller only where one of its words is wider
 * than its room. Compose breaks such a word between any two letters and without a hyphen (it hyphenates on Android alone),
 * which reads as two words that do not exist, and the languages with long words meet it on every phone at a large text
 * size. Where the room is limited in height too, the text has to scroll inside it, or it is made smaller to fit.
 */
@Composable
fun WholeWordText(
    modifier: Modifier = Modifier,
    text: String,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
) = Text(
    modifier = modifier,
    text = text,
    style = style,
    color = color,
    textAlign = textAlign,
    autoSize = style.fontSize.shrinkToFit(wrapsFirst = true),
)
