/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import com.pandulapeter.campfire.presentation.ui.chart.SectionDragScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_chart
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayer
import kotlinx.coroutines.flow.StateFlow

/**
 * The chart, the page's second part: the song's tempo and key ([BackingSongControls]) and the draft's sections
 * ([BackingChordLaneHost]); its
 * preview is the ChordPro the chart writes, the draft's header and grids as a song file holds them ([chartPreviewOf]).
 */
@Composable
internal fun BackingChartPart(
    modifier: Modifier = Modifier,
    reading: BackingDraftReading,
    sectionDragScroll: SectionDragScroll,
    player: BackingPlayer,
    edits: BackingEdits,
    userPreferences: StateFlow<UserPreferences?>,
    contentPadding: PaddingValues,
) = BackingPart(
    modifier = modifier,
    id = "chart",
    title = stringResource(Res.string.backing_chart),
    contentPadding = contentPadding,
    editor = { paneModifier ->
        val layoutDirection = LocalLayoutDirection.current
        val loop by player.loop.collectAsStateWithLifecycle()
        Column(
            modifier = paneModifier.padding(
                start = contentPadding.calculateStartPadding(layoutDirection) + STEP_GRID_MARGIN,
                end = contentPadding.calculateEndPadding(layoutDirection) + STEP_GRID_MARGIN,
            ),
        ) {
            BackingSongControls(
                bpm = reading.tempo,
                key = reading.key,
                onBpmChanged = { value -> edits.change(merge = TEMPO_EDIT) { BackingDraftText.withTempo(it, MetronomePattern.coerceBpm(value)) } },
                onKeyMoved = { semitones ->
                    println("Backing key moved")
                    edits.change(merge = KEY_EDIT) { current -> BackingDraftText.withKeyMoved(current, semitones) }
                },
            )
            BackingChordLaneHost(
                reading = reading,
                sectionDragScroll = sectionDragScroll,
                heardBeat = player.heardBeat,
                loop = loop,
                userPreferences = userPreferences,
                readingOf = edits::readingOf,
                onDraftChanged = { change -> edits.change(change = change) },
            )
        }
    },
    preview = { paneModifier ->
        val text = remember(reading) { chartPreviewOf(reading.text) }
        BackingTextPreview(modifier = paneModifier, text = text, contentPadding = contentPadding)
    },
)

/** What the tempo's steps, taps, and typed values merge by, so that a run of them is undone as one. */
private const val TEMPO_EDIT = "tempo"

/** What the key's steps merge by, so that a run of them is undone as one. */
private const val KEY_EDIT = "key"
