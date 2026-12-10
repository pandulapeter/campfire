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

import com.pandulapeter.campfire.presentation.ui.chart.SectionDragScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_chart
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayer
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.components.controls.TextTranspositionControls
import kotlinx.coroutines.flow.StateFlow

/**
 * The chart, the page's last part: the draft's key, the editor's text transposition stepper, which moves every section's
 * chords as the editor moves a file, never the style, over the draft's sections ([BackingChordLaneHost]). On a song
 * ([isSong]) there is no key pill, the song editor's own stepper above the page being the song's key, and the sections
 * keep their order, and the heading waits for a grid, the song's words being no chart; without the backing
 * ([isBackingShown]) nothing is lit, nothing playing, and no heading: the page is the song alone, with nothing of a chart
 * beside it to tell apart. The [lead] heads the sections: the song editor's offer of Chart
 * from chords. The Backing screen's heading ends in From a song… ([onFromSong], [ChartFromSongButton]); a song's has none.
 */
@Composable
internal fun BackingChartPart(
    modifier: Modifier = Modifier,
    reading: BackingDraftReading,
    sectionDragScroll: SectionDragScroll,
    player: BackingPlayer,
    edits: BackingEdits,
    isSong: Boolean,
    isBackingShown: Boolean,
    grooves: BackingGrooves,
    session: BackingSession,
    userPreferences: StateFlow<UserPreferences?>,
    contentPadding: PaddingValues,
    lead: @Composable () -> Unit,
    onFromSong: (() -> Unit)?,
) = BackingPart(
    modifier = modifier,
    title = if (isBackingShown && (!isSong || reading.sectionGrooves.isNotEmpty())) stringResource(Res.string.backing_chart) else null,
    contentPadding = contentPadding,
    action = onFromSong?.let { { ChartFromSongButton(onClick = it) } },
) {
    val layoutDirection = LocalLayoutDirection.current
    val loop by player.loop.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier.padding(
            start = contentPadding.calculateStartPadding(layoutDirection) + STEP_GRID_MARGIN,
            end = contentPadding.calculateEndPadding(layoutDirection) + STEP_GRID_MARGIN,
        ),
    ) {
        lead()
        if (!isSong) TextTranspositionControls(
            modifier = Modifier.padding(top = 8.dp),
            key = reading.key,
            isEnabled = true,
            widestValues = WIDEST_KEYS,
            onTransposed = { semitones ->
                println("Backing key moved")
                edits.change(merge = KEY_EDIT) { current -> BackingDraftText.withKeyMoved(current, semitones) }
            },
        )
        BackingChordLaneHost(
            reading = reading,
            sectionDragScroll = sectionDragScroll,
            heardBeat = player.heardBeat,
            loop = loop.takeIf { isBackingShown },
            userPreferences = userPreferences,
            readingOf = edits::readingOf,
            grooves = grooves,
            session = session,
            onDraftChanged = { merge, change -> edits.change(merge = merge, change = change) },
            isSong = isSong,
            isBackingShown = isBackingShown,
        )
    }
}

/** What the key's steps merge by, so that a run of them is undone as one. */
private const val KEY_EDIT = "key"

/** The longest keys a step can reach, a minor with an accidental, so that the key pill keeps its width between keys. */
private val WIDEST_KEYS = listOf("C#m", "D#m", "Ebm", "F#m", "G#m", "Abm", "A#m", "Bbm")
