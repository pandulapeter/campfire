/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.appBar

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextOverflow
import com.pandulapeter.campfire.presentation.ui.components.shrinkToFit

/** A bar's title in the app's own words, on one line and made smaller rather than cut; a name somebody typed ends in an ellipsis instead. */
@Composable
fun FittedAppBarTitle(text: String) = Text(
    text = text,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
    autoSize = LocalTextStyle.current.fontSize.shrinkToFit(),
)
