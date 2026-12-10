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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.data.model.groove.GrooveOrigin
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_start_over
import com.pandulapeter.campfire.presentation.resources.ic_refresh
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.GrooveStart
import com.pandulapeter.campfire.presentation.ui.backing.SongGrooveEditing
import com.pandulapeter.campfire.presentation.ui.backing.canSwing
import com.pandulapeter.campfire.presentation.ui.backing.fits
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.groovePicker.GrooveStartSheet
import org.jetbrains.compose.resources.painterResource

/**
 * The groove [session] edits ([style], the song's or a section's, and its [grid]), as the workbench and song details'
 * groove sheet show it: its part ([BackingGroovePart]) headed by its name, the style pill, the time signature pill, and
 * the swing, the chart's grooves to pick the one edited from, the step grid, and the sheet of a track whose head is
 * selected ([BackingTrackSheetHost]). A song's own grooves ([isSongsOwn]: the song editor's, the groove sheet's) carry no
 * `*` and mark no row of the picker, being no preset's. The groove sheet ([songEditing]) has no style pill, which would
 * name a starting point, nor the time signature's (the meter is the song editor's): Start over pours a starting point into
 * the groove ([SongGrooveEditing.pour]), and the chips are always there, ending in New groove ([SongGrooveEditing.create]).
 */
@Composable
internal fun BackingEditedGroove(
    session: BackingSession,
    grooves: BackingGrooves,
    reading: BackingDraftReading,
    style: BackingStyle?,
    grid: StepGrid?,
    edits: BackingEdits,
    isSongsOwn: Boolean,
    songEditing: SongGrooveEditing?,
    contentPadding: PaddingValues,
) {
    var openedTrack by remember { mutableStateOf<Int?>(null) }
    var isNewGroovePicked by remember { mutableStateOf(false) }
    if (songEditing != null && isNewGroovePicked) {
        GrooveStartSheet(
            grooves = grooves,
            timeSignature = songEditing.target.timeSignature,
            onPicked = { choice, tab -> songEditing.create(GrooveStart.Preset(choice, tab)) },
            onBlank = { name -> songEditing.create(GrooveStart.Blank(name)) },
            onDismiss = { isNewGroovePicked = false },
        )
    }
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
        grooveName = rememberGrooveName(grooves = grooves, style = style, origin = origin)?.let { if (isSongsOwn) it.copy(isEdited = false) else it },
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
                isEditedMarked = !isSongsOwn,
                onNewGroove = songEditing?.let { { isNewGroovePicked = true } },
            )
        },
        styleControls = { modifier ->
            if (songEditing == null) {
                StyleControls(
                    modifier = modifier,
                    style = style,
                    allGrooves = reading.grooves.filter { it.fits(reading.timeSignature) },
                    origin = origin,
                    grooves = grooves,
                    timeSignature = reading.timeSignature,
                    isPickedMarked = !isSongsOwn,
                    session = session,
                    edits = edits,
                )
            } else {
                SongGrooveControls(modifier = modifier, style = style, grooves = grooves, songEditing = songEditing, edits = edits)
            }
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
 * meter ([allGrooves]), a section in a meter of its own keeping its grooves.
 */
@Composable
private fun StyleControls(
    modifier: Modifier,
    style: BackingStyle?,
    allGrooves: List<BackingStyle>,
    origin: GrooveOrigin?,
    grooves: BackingGrooves,
    timeSignature: TimeSignature,
    isPickedMarked: Boolean,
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
    onTimeSignatureChanged = { picked, opening ->
        if (picked != timeSignature) {
            println("Backing time signature changed: $picked")
            edits.change(merge = opening) { current -> BackingDraftText.withTimeSignature(current, picked, opening.styles) }
        }
    },
    onSwingChanged = edits::changeSwing,
    isPickedMarked = isPickedMarked,
)

/**
 * The groove sheet's head of the groove: Start over, opening the starting points to pour one into the groove edited, From
 * scratch emptying it (one undo step, its name kept), and the swing where the groove can swing.
 */
@Composable
private fun SongGrooveControls(
    modifier: Modifier,
    style: BackingStyle?,
    grooves: BackingGrooves,
    songEditing: SongGrooveEditing,
    edits: BackingEdits,
) {
    var isPresetPicked by remember { mutableStateOf(false) }
    if (isPresetPicked) {
        GrooveStartSheet(
            grooves = grooves,
            timeSignature = style?.let { TimeSignature(it.beats, it.unit) } ?: songEditing.target.timeSignature,
            onPicked = { choice, tab -> songEditing.pour(GrooveStart.Preset(choice, tab)) },
            onBlank = { name -> songEditing.pour(GrooveStart.Blank(name)) },
            onDismiss = { isPresetPicked = false },
        )
    }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        CampfireIconButton(
            icon = painterResource(Res.drawable.ic_refresh),
            label = stringResource(Res.string.backing_start_over),
            onClick = { isPresetPicked = true },
        )
        AnimatedVisibility(
            visible = style != null && canSwing(style),
            enter = fadeIn() + expandHorizontally(),
            exit = fadeOut() + shrinkHorizontally(),
        ) {
            SwingStepper(
                modifier = Modifier.padding(start = 8.dp),
                swing = style?.swing ?: BackingStyle.STRAIGHT,
                onSwingChanged = edits::changeSwing,
            )
        }
    }
}

/** A swing set by the stepper, a run of steps being one undo step, as the tempo's is. */
private fun BackingEdits.changeSwing(swing: Int) {
    println("Backing swing set: $swing")
    changeStyle(merge = SwingSteps) { current, _ -> current.copy(swing = swing) }
}
