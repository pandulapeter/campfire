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

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.data.model.groove.GrooveOrigin
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.fits

/**
 * The groove [session] edits ([style], the song's or a section's, and its [grid]), as the workbench and song details'
 * groove sheet show it: its part ([BackingGroovePart]) headed by its name, the style pill and the swing, the time
 * signature pill where [isTimeSignatureShown] (the groove sheet leaves the meter to the song editor), the chart's grooves
 * to pick the one edited from, the step grid, and the sheet of a track whose head is selected ([BackingTrackSheetHost]).
 */
@Composable
internal fun BackingEditedGroove(
    session: BackingSession,
    grooves: BackingGrooves,
    reading: BackingDraftReading,
    style: BackingStyle?,
    grid: StepGrid?,
    edits: BackingEdits,
    isTimeSignatureShown: Boolean,
    contentPadding: PaddingValues,
) {
    var openedTrack by remember { mutableStateOf<Int?>(null) }
    val opened = openedTrack
    if (style != null && grid != null && opened != null) {
        BackingTrackSheetHost(
            index = opened,
            style = style,
            grid = grid,
            canRemove = style.tracks.size > 1,
            groove = style.name,
            player = session.player,
            onStyleChanged = { edit -> edits.changeStyle(edit = edit) },
            onDismiss = { openedTrack = null },
        )
    }
    val songOrigin by session.draft.origin.collectAsStateWithLifecycle()
    val grooveOrigins by session.draft.grooveOrigins.collectAsStateWithLifecycle()
    val origin = if (style == null || style.name == reading.style?.name) songOrigin else grooveOrigins[style.name]
    BackingGroovePart(
        grooveName = rememberGrooveName(grooves = grooves, style = style, origin = origin),
        grooveChips = { startPadding, endPadding ->
            BackingGrooveChips(
                reading = reading,
                edited = style,
                songOrigin = songOrigin,
                grooveOrigins = grooveOrigins,
                grooves = grooves,
                session = session,
                startPadding = startPadding,
                endPadding = endPadding,
            )
        },
        styleControls = { modifier ->
            StyleControls(
                modifier = modifier,
                style = style,
                allGrooves = reading.grooves.filter { it.fits(reading.timeSignature) },
                origin = origin,
                grooves = grooves,
                timeSignature = reading.timeSignature,
                isTimeSignatureShown = isTimeSignatureShown,
                session = session,
                edits = edits,
            )
        },
        grid = grid,
        player = session.player,
        edits = edits,
        onTrackHeadClicked = { openedTrack = it },
        contentPadding = contentPadding,
    )
}

/**
 * The style and time signature pills, at the groove's head, each pick written into the session's text: a style picked
 * replaces the groove edited ([BackingSession.pick]), and a time signature refits every groove of the text in the song's
 * meter ([allGrooves]), a section in a meter of its own keeping its grooves. No time signature pill where not
 * [isTimeSignatureShown].
 */
@Composable
private fun StyleControls(
    modifier: Modifier,
    style: BackingStyle?,
    allGrooves: List<BackingStyle>,
    origin: GrooveOrigin?,
    grooves: BackingGrooves,
    timeSignature: TimeSignature,
    isTimeSignatureShown: Boolean,
    session: BackingSession,
    edits: BackingEdits,
) = BackingSettingsRow(
    modifier = modifier,
    style = style,
    grooves = allGrooves,
    origin = origin,
    choices = grooves.choices.collectAsStateWithLifecycle().value,
    timeSignature = timeSignature,
    // A section in a meter of its own plays grooves of that meter, so its groove is replaced by one of them.
    grooveTimeSignature = style?.let { TimeSignature(it.beats, it.unit) } ?: timeSignature,
    normalizeForSearch = grooves.normalizeForSearch,
    onGroovePicked = session::pick,
    onNewGroove = rememberNewGroove(session),
    onTimeSignatureChanged = if (isTimeSignatureShown) {
        { picked, opening ->
            if (picked != timeSignature) {
                println("Backing time signature changed: $picked")
                edits.change(merge = opening) { current -> BackingDraftText.withTimeSignature(current, picked, opening.styles) }
            }
        }
    } else {
        null
    },
    onSwingChanged = { swing ->
        println("Backing swing set: $swing")
        // A run of steps is one undo step, as the tempo's is.
        edits.changeStyle(merge = SwingSteps) { current, _ -> current.copy(swing = swing) }
    },
)
