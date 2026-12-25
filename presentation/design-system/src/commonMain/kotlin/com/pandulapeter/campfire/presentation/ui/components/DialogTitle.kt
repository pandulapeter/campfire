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

/**
 * The title of an alert dialog, wrapping as it needs to, and made smaller only for a word wider than the dialog: on a
 * narrow phone at a large text size one would otherwise be broken between two letters.
 */
@Composable
fun DialogTitle(text: String) = Text(
    text = text,
    autoSize = LocalTextStyle.current.fontSize.shrinkToFit(wrapsFirst = true),
)
