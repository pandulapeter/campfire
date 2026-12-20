/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.forms

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.ShrinkToFit

/**
 * The day picked so far, over the calendar, with the paddings and the color Material gives its own headline. At a large
 * text size it is wider than a phone, so it shrinks before its end, the year, is cut: to half its size at most, which at
 * twice the text size is the size it has at the default one.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SetlistDateHeadline(
    modifier: Modifier = Modifier,
    text: String,
    description: String,
) = Text(
    modifier = modifier
        .padding(PaddingValues(start = 24.dp, end = 12.dp, bottom = 12.dp))
        .semantics { contentDescription = description },
    text = text,
    color = DatePickerDefaults.colors().headlineContentColor,
    autoSize = LocalTextStyle.current.fontSize.let { ShrinkToFit(minFontSize = it * MIN_HEADLINE_SCALE, maxFontSize = it) },
    maxLines = 1,
)

private const val MIN_HEADLINE_SCALE = 0.5f
