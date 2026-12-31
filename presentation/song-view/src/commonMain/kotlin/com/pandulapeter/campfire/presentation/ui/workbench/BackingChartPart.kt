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

import com.pandulapeter.campfire.presentation.ui.components.controls.key.keyChipDescription
import com.pandulapeter.campfire.presentation.ui.chart.SectionDragScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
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
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayer
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.components.animatePlacement
import com.pandulapeter.campfire.presentation.ui.components.controls.TextTranspositionControls
import com.pandulapeter.campfire.presentation.ui.components.controls.keyOfTextChip
import com.pandulapeter.campfire.chordpro.scales.SongKeys
import kotlinx.coroutines.flow.StateFlow

/**
 * The chart, the page's last part: the draft's key, the editor's text transposition stepper, which moves every section's
 * chords as the editor moves a file, never the style, and beside it the draft's [tempo] (the Backing screen's alone), in
 * a row that wraps rather than cuts a pill short, over the draft's sections ([BackingChordLaneHost]). The key and the tempo
 * belong to the progression, so Replace the chart… leads their row and sets them both. On a song
 * ([isSong]) there is no key pill, the song editor's own stepper above the page being the song's key, and the sections
 * keep their order, and the heading waits for a grid, the song's words being no chart; without the backing
 * ([isBackingShown]) nothing is lit, nothing playing, and no heading: the page is the song alone, with nothing of a chart
 * beside it to tell apart. The [lead] heads the sections, as the song editor's offer of Add backing
 * to every section, and the [tail] ends them. Only the Backing screen has Replace the chart… ([onReplace], [ChartReplaceButton]), and a title that pins
 * ([pinnedTitle]). While read only mode locks the draft ([isLocked]) a chart is still taken to play, nothing else changed.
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
    styles: BackingStyles,
    session: BackingSession,
    userPreferences: StateFlow<UserPreferences?>,
    contentPadding: PaddingValues,
    lead: @Composable () -> Unit,
    tail: @Composable () -> Unit,
    onReplace: (() -> Unit)?,
    tempo: (@Composable () -> Unit)?,
    pinnedTitle: PinnedPartTitleState? = null,
    isLocked: Boolean = false,
) = BackingPart(
    modifier = modifier,
    title = if (isBackingShown && (!isSong || reading.sectionStyles.isNotEmpty())) stringResource(Res.string.backing_chart) else null,
    contentPadding = contentPadding,
    pinnedTitle = pinnedTitle,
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
        if (!isSong) BackingKeyAndTempo(reading = reading, edits = edits, onReplace = onReplace, tempo = tempo, isLocked = isLocked)
        BackingChordLaneHost(
            reading = reading,
            sectionDragScroll = sectionDragScroll,
            heardBeat = player.heardBeat,
            loop = loop.takeIf { isBackingShown },
            userPreferences = userPreferences,
            readingOf = edits::readingOf,
            styles = styles,
            session = session,
            onDraftChanged = { merge, change ->
                edits.change(merge = merge) { current ->
                    // Before the edit's own reading, which takes the place of the draft's as the one kept.
                    val before = edits.readingOf(current)
                    val changed = change(current)
                    // A song's key is the editor's own to name, its stepper above the page showing it.
                    if (isSong) changed else BackingDraftText.withKeyFollowed(before = before, after = edits.readingOf(changed))
                }
            },
            isSong = isSong,
            isBackingShown = isBackingShown,
            isLocked = isLocked,
        )
        tail()
    }
}

/**
 * Replace the chart… ([onReplace]) leading the draft's key and [tempo], which it sets, right under the heading it acts on;
 * wrapping, each pill whole, travelling to its new place as the row wraps.
 */
@Composable
private fun BackingKeyAndTempo(
    reading: BackingDraftReading,
    edits: BackingEdits,
    onReplace: (() -> Unit)?,
    tempo: (@Composable () -> Unit)?,
    isLocked: Boolean,
) = FlowRow(
    modifier = Modifier.padding(top = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    val placement = Modifier.animatePlacement(MaterialTheme.motionScheme.defaultSpatialSpec())
    if (onReplace != null) ChartReplaceButton(modifier = placement, onClick = onReplace)
    val key = keyOfTextChip(key = reading.key?.let(SongKeys::nameOf), capo = null, canTranspose = true)
    LockableValue(modifier = placement, isLocked = isLocked, value = keyChipDescription(key)) {
        TextTranspositionControls(
            text = key,
            isEnabled = true,
            widestKeys = WIDEST_KEYS,
            onTransposed = { semitones ->
                println("Backing key moved")
                edits.change(merge = KEY_EDIT) { current -> BackingDraftText.withKeyMoved(current, semitones) }
            },
        )
    }
    if (tempo != null) Box(modifier = placement) { tempo() }
}

/** What the key's steps merge by, so that a run of them is undone as one. */
private const val KEY_EDIT = "key"

/** The longest keys a step can reach, a minor with an accidental, so that the key pill keeps its width between keys. */
private val WIDEST_KEYS = listOf("C#m", "D#m", "Ebm", "F#m", "G#m", "Abm", "A#m", "Bbm")
