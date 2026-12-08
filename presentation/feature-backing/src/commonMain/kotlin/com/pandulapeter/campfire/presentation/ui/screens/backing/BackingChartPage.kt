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

import androidx.compose.foundation.ScrollState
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayer
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import kotlinx.coroutines.flow.StateFlow

/**
 * The Chart tab: the song's tempo and key ([BackingSongControls]) and the draft's sections ([BackingChordLaneHost]), scrolling as a page of their own; its
 * preview is the ChordPro the chart writes, the draft's header and grids as a song file holds them ([chartPreviewOf]).
 */
@Composable
internal fun BackingChartPage(
    modifier: Modifier = Modifier,
    draft: String,
    bpm: Int,
    key: String?,
    player: BackingPlayer,
    edits: BackingEdits,
    userPreferences: StateFlow<UserPreferences?>,
    scrollState: ScrollState,
    contentPadding: PaddingValues,
) = BackingTabPage(
    modifier = modifier,
    tab = BackingTab.CHART,
    contentPadding = contentPadding,
    editor = { paneModifier ->
        val layoutDirection = LocalLayoutDirection.current
        val loop by player.loop.collectAsStateWithLifecycle()
        Column(
            modifier = paneModifier
                .fadingTopEdge(scrollState)
                .bounceVerticalScroll(scrollState)
                .padding(
                    start = contentPadding.calculateStartPadding(layoutDirection) + STEP_GRID_MARGIN,
                    end = contentPadding.calculateEndPadding(layoutDirection) + STEP_GRID_MARGIN,
                    bottom = contentPadding.calculateBottomPadding() + 16.dp,
                ),
        ) {
            BackingSongControls(
                bpm = bpm,
                key = key,
                onBpmChanged = { value -> edits.change(merge = TEMPO_EDIT) { BackingDraftText.withTempo(it, MetronomePattern.coerceBpm(value)) } },
                onKeyMoved = { semitones ->
                    println("Backing key moved")
                    edits.change(merge = KEY_EDIT) { current -> BackingDraftText.withKeyMoved(current, semitones) }
                },
            )
            BackingChordLaneHost(
                draft = draft,
                heardBeat = player.heardBeat,
                loop = loop,
                userPreferences = userPreferences,
                onDraftChanged = { change -> edits.change(change = change) },
            )
        }
    },
    preview = { paneModifier ->
        val text = remember(draft) { chartPreviewOf(draft) }
        BackingTextPreview(modifier = paneModifier, text = text, contentPadding = contentPadding)
    },
)

/** What the tempo's steps, taps, and typed values merge by, so that a run of them is undone as one. */
private const val TEMPO_EDIT = "tempo"

/** What the key's steps merge by, so that a run of them is undone as one. */
private const val KEY_EDIT = "key"
