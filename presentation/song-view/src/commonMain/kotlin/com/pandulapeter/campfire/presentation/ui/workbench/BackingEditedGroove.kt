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
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.chart.HeadNote

/**
 * The groove [session] edits ([style], the song's or a section's, and its [grid]), as the workbench and song details'
 * groove sheet show it: its part ([BackingGroovePart]) headed by [title] (Groove, never the groove's name, which its pill
 * says), the controls at the groove's head ([styleControls], given the groove's origin: the workbench's style and time signature pills and swing,
 * [BackingStyleControls], or the groove sheet's own), the chart's grooves to pick the one edited from ([BackingGrooveChips],
 * always shown and ending in New groove where [onNewGroove] is given; none where not [areChipsShown], the side panel's
 * row of the song's grooves standing over it), the step grid, and the sheet of a track whose
 * head is selected ([BackingTrackSheetHost]). A song's own grooves ([isSongs]: the song editor's, the groove sheet's)
 * carry no `*`, having no saved version to differ from. The title's row ends in [titleAction], and [chipsNote] stands
 * under the chips, as [BackingGroovePart] places them.
 */
@Composable
internal fun BackingEditedGroove(
    session: BackingSession,
    grooves: BackingGrooves,
    reading: BackingDraftReading,
    style: BackingStyle?,
    grid: StepGrid?,
    edits: BackingEdits,
    isSongs: Boolean,
    title: String?,
    styleControls: @Composable (modifier: Modifier, origin: GrooveOrigin?) -> Unit,
    onNewGroove: (() -> Unit)?,
    contentPadding: PaddingValues,
    titleAction: (@Composable () -> Unit)? = null,
    areChipsShown: Boolean = true,
    chipsNote: HeadNote? = null,
) {
    var openedTrack by remember { mutableStateOf<Int?>(null) }
    val stamps = rememberStepStamps(style?.name)
    val opened = openedTrack
    if (style != null && grid != null && opened != null) {
        BackingTrackSheetHost(
            index = opened,
            style = style,
            grid = grid,
            canRemove = style.tracks.size > 1,
            groove = style.name,
            player = session.player,
            stamps = stamps,
            onStyleChanged = { edit -> edits.changeStyle(edit = edit) },
            onDismiss = { openedTrack = null },
        )
    }
    val songOrigin by session.draft.origin.collectAsStateWithLifecycle()
    val grooveOrigins by session.draft.grooveOrigins.collectAsStateWithLifecycle()
    val origin = if (style == null || style.name == reading.style?.name) songOrigin else grooveOrigins[style.name]
    BackingGroovePart(
        title = title,
        groove = style?.name,
        grooveChips = { startPadding, endPadding ->
            if (areChipsShown) BackingGrooveChips(
                reading = reading,
                edited = style,
                songOrigin = songOrigin,
                grooveOrigins = grooveOrigins,
                grooves = grooves,
                session = session,
                startPadding = startPadding,
                endPadding = endPadding,
                isSongs = isSongs,
                onNewGroove = onNewGroove,
            )
        },
        styleControls = { modifier -> styleControls(modifier, origin) },
        grid = grid,
        player = session.player,
        edits = edits,
        stamps = stamps,
        onTrackHeadClicked = { openedTrack = it },
        contentPadding = contentPadding,
        titleAction = titleAction,
        chipsNote = chipsNote,
    )
}
