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
import com.pandulapeter.campfire.domain.api.text.NaturalOrder
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_new_style
import com.pandulapeter.campfire.presentation.resources.backing_songs_style_automatic_note
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.SongStyle
import com.pandulapeter.campfire.presentation.ui.backing.fits
import com.pandulapeter.campfire.presentation.ui.chart.HeadNote
import com.pandulapeter.campfire.presentation.ui.chart.HeadNoteText
import com.pandulapeter.campfire.presentation.ui.stylePicker.StylePill
import com.pandulapeter.campfire.presentation.ui.songBacking.SongsStyleChoice

/**
 * What the side panel shows of a song on the automatic style with the song's style picked in its row, in place of an
 * editor of a style the song does not have: that it has none, so its parts that name none play a simple accompaniment;
 * Choose, making one of the styles the song holds of its meter its own ([onSongStylePicked], where it holds any), and
 * New style, a starting point made the song's ([onNewStyle]); then which parts play the automatic style ([note]).
 */
@Composable
internal fun SongAutomaticStyle(
    reading: BackingDraftReading,
    note: HeadNote,
    contentPadding: PaddingValues,
    onSongStylePicked: (name: String) -> Unit,
    onNewStyle: () -> Unit,
) = Column(
    modifier = Modifier.padding(
        start = contentPadding.calculateStartPadding(LocalLayoutDirection.current) + STEP_GRID_MARGIN,
        end = contentPadding.calculateEndPadding(LocalLayoutDirection.current) + STEP_GRID_MARGIN,
    ),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    val choices = remember(reading) { songStyleChoicesOf(reading) }
    Text(
        text = stringResource(Res.string.backing_songs_style_automatic_note),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (choices.isNotEmpty()) SongsStyleChoice(choices = choices, isEnabled = true, onPicked = onSongStylePicked)
        val newStyle = stringResource(Res.string.backing_new_style)
        StylePill(text = newStyle, onClickLabel = newStyle, onClick = onNewStyle)
    }
    HeadNoteText(note = note)
}

/** The styles [reading] holds that may become the song's own: each of the song's meter, by name. */
private fun songStyleChoicesOf(reading: BackingDraftReading): List<SongStyle> =
    reading.heldStyles.filter { it.fits(reading.timeSignature) }.map { SongStyle(name = it.name, title = it.name) }.sortedWith(compareBy(NaturalOrder) { it.title.lowercase() })
