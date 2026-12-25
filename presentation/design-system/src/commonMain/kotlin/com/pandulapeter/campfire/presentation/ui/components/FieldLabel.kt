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
import androidx.compose.ui.text.style.TextOverflow

/**
 * The label of an outlined text field, on one line however large the text: it stands in the field's border, where a
 * second line would run into what is typed under it.
 */
@Composable
fun FieldLabel(text: String) = Text(
    text = text,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
    autoSize = LocalTextStyle.current.fontSize.shrinkToFit(),
)
