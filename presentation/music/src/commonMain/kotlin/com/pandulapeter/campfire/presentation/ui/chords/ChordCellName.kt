/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chords

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.ShrinkToFit
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import com.pandulapeter.campfire.presentation.ui.theme.LocalSecondAccentColor

/**
 * The name of a [ChordLibraryCell]'s chord, over its diagram, in the chords' accent color. A long name (`C♯maj7♯5`) at a
 * large text size has less room than it needs in a cell no wider than its diagram, so it shrinks before it is cut: to
 * half its size at most, which at twice the text size is the size the name has at the default one.
 */
@Composable
internal fun ChordCellName(
    modifier: Modifier = Modifier,
    name: String,
) = Text(
    modifier = modifier.padding(horizontal = 8.dp),
    text = name,
    style = nameStyle(name, MaterialTheme.typography.titleMedium),
    autoSize = MaterialTheme.typography.titleMedium.fontSize.let { ShrinkToFit(minFontSize = it * MIN_NAME_SCALE, maxFontSize = it) },
    color = LocalSecondAccentColor.current,
    textAlign = TextAlign.Center,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
)

private const val MIN_NAME_SCALE = 0.5f
