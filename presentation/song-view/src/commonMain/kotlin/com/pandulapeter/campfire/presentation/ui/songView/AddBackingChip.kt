/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add
import com.pandulapeter.campfire.presentation.resources.backing_add_to
import com.pandulapeter.campfire.presentation.resources.ic_add
import org.jetbrains.compose.resources.painterResource

/**
 * Add backing, under the head of a part of the song editor's Visual pane that holds chords and plays nothing, where the
 * note naming the bars it is played over will stand: a plus and its words in the style chip's outlined round chip, no
 * taller than the line unless a large text size wraps them, read as "Add backing to Verse 1" ([title], the part's).
 */
@Composable
internal fun AddBackingChip(
    modifier: Modifier = Modifier,
    title: String,
    style: TextStyle,
    onClick: () -> Unit,
) = StyleChipSurface(
    modifier = modifier,
    description = textResource(Res.string.backing_add_to, title),
    clickLabel = null,
    isSelected = null,
    onClick = onClick,
) {
    Icon(
        modifier = Modifier.padding(end = 4.dp).size(lineHeightOf(style) * 0.8f),
        painter = painterResource(Res.drawable.ic_add),
        contentDescription = null,
    )
    Text(text = stringResource(Res.string.backing_add), style = style)
}
