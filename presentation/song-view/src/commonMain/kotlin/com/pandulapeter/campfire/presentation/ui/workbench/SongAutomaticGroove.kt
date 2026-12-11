/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_new_groove
import com.pandulapeter.campfire.presentation.resources.backing_songs_groove_automatic_note
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.SongGroove
import com.pandulapeter.campfire.presentation.ui.backing.fits
import com.pandulapeter.campfire.presentation.ui.chart.HeadNote
import com.pandulapeter.campfire.presentation.ui.chart.HeadNoteText
import com.pandulapeter.campfire.presentation.ui.groovePicker.GroovePill
import com.pandulapeter.campfire.presentation.ui.songBacking.SongsGrooveChoice

/**
 * What the side panel shows of a song on the automatic style with the song's groove picked in its row, in place of an
 * editor of a groove the song does not have: that it has none, so its parts that name none play a simple accompaniment;
 * Choose, making one of the grooves the song holds of its meter its own ([onSongGroovePicked], where it holds any), and
 * New groove, a starting point made the song's ([onNewGroove]); then which parts play the automatic style ([note]).
 */
@Composable
internal fun SongAutomaticGroove(
    reading: BackingDraftReading,
    note: HeadNote,
    contentPadding: PaddingValues,
    onSongGroovePicked: (name: String) -> Unit,
    onNewGroove: () -> Unit,
) = Column(
    modifier = Modifier.padding(
        start = contentPadding.calculateStartPadding(LocalLayoutDirection.current) + STEP_GRID_MARGIN,
        end = contentPadding.calculateEndPadding(LocalLayoutDirection.current) + STEP_GRID_MARGIN,
    ),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    val choices = remember(reading) { songGrooveChoicesOf(reading) }
    Text(
        text = stringResource(Res.string.backing_songs_groove_automatic_note),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (choices.isNotEmpty()) SongsGrooveChoice(choices = choices, isEnabled = true, onPicked = onSongGroovePicked)
        val newGroove = stringResource(Res.string.backing_new_groove)
        GroovePill(text = newGroove, onClickLabel = newGroove, onClick = onNewGroove)
    }
    HeadNoteText(note = note)
}

/** The grooves [reading] holds that may become the song's own: each of the song's meter, by name. */
internal fun songGrooveChoicesOf(reading: BackingDraftReading): List<SongGroove> =
    reading.heldGrooves.filter { it.fits(reading.timeSignature) }.map { SongGroove(name = it.name, title = it.name) }.sortedBy { it.title.lowercase() }
