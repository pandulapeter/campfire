/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.visual_change_edit
import com.pandulapeter.campfire.presentation.ui.instrument.model.instrumentLabel
import com.pandulapeter.campfire.presentation.ui.players.instrumentWrittenFor
import com.pandulapeter.campfire.presentation.ui.songView.StyleChipSurface

/**
 * A change among a part's lines on the Visual pane ([change]: a tempo, a time signature, a key, a colour from there on),
 * a chip at the place it takes effect, in the head's outlined round chip and named for what it sets ([changeLabelOf]);
 * a press opens its sheet ([onClick]), where its value is changed or it is taken out. One written for an instrument's
 * players (`{tempo-guitar: 90}`) names the instrument first, as a note does ([VisualComment]).
 */
@Composable
internal fun VisualChange(
    modifier: Modifier = Modifier,
    change: SongBlockContent.Change,
    notation: ChordNotation,
    onClick: () -> Unit,
) = Box(modifier = modifier.fillMaxWidth().padding(vertical = 4.dp)) {
    val setting = changeLabelOf(change, notation)
    val label = instrumentWrittenFor(change.selector)?.let { listOf(instrumentLabel(it), setting).joinIsolated(" · ") } ?: setting
    StyleChipSurface(description = label, clickLabel = stringResource(Res.string.visual_change_edit), isSelected = null, onClick = onClick) {
        Text(text = label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}
