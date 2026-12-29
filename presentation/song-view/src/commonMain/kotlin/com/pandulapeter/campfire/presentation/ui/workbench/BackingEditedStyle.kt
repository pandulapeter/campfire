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
import com.pandulapeter.campfire.data.model.style.StyleOrigin
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.chart.HeadNote

/**
 * The style [session] edits ([style], the song's or a section's, and its [grid]), as the workbench and a song's
 * style sheet show it: its part ([BackingStylePart]) headed by [title] (Style, never the style's name, which its pill
 * says), the controls at the style's head ([styleControls], given the style's origin: the workbench's style and time signature pills and swing,
 * [BackingStyleControls], or the style sheet's own), the chart's styles to pick the one edited from ([BackingStyleChips],
 * always shown and ending in New style where [onNewStyle] is given; none where not [areChipsShown], the side panel's
 * row of the song's styles standing over it), the step grid, and the sheet of a track whose
 * head is selected ([BackingTrackSheetHost]). A song's own styles ([isSongs]: the song editor's, the style sheet's)
 * carry no `*`, having no saved version to differ from. The title's row ends in [titleAction], and [chipsNote] stands
 * under the chips, as [BackingStylePart] places them, the title pinned on the transport's line where a [pinnedTitle] is given.
 * One [isLocked] by read only mode is shown and heard as it is, only its tracks' mix, never written into it, still set.
 */
@Composable
internal fun BackingEditedStyle(
    session: BackingSession,
    styles: BackingStyles,
    reading: BackingDraftReading,
    style: BackingStyle?,
    grid: StepGrid?,
    edits: BackingEdits,
    isSongs: Boolean,
    title: String?,
    styleControls: @Composable (modifier: Modifier, origin: StyleOrigin?) -> Unit,
    onNewStyle: (() -> Unit)?,
    contentPadding: PaddingValues,
    titleAction: (@Composable () -> Unit)? = null,
    areChipsShown: Boolean = true,
    chipsNote: HeadNote? = null,
    pinnedTitle: PinnedPartTitleState? = null,
    isLocked: Boolean = false,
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
            styleName = style.name,
            session = session,
            stamps = stamps,
            isLocked = isLocked,
            onMoved = { openedTrack = it },
            onStyleChanged = { edit -> edits.changeStyle(edit = edit) },
            onDismiss = { openedTrack = null },
        )
    }
    val songOrigin by session.draft.origin.collectAsStateWithLifecycle()
    val styleOrigins by session.draft.styleOrigins.collectAsStateWithLifecycle()
    val origin = if (style == null || style.name == reading.style?.name) songOrigin else styleOrigins[style.name]
    BackingStylePart(
        title = title,
        styleName = style?.name,
        styleChips = { startPadding, endPadding ->
            if (areChipsShown) BackingStyleChips(
                reading = reading,
                edited = style,
                songOrigin = songOrigin,
                styleOrigins = styleOrigins,
                styles = styles,
                session = session,
                startPadding = startPadding,
                endPadding = endPadding,
                isSongs = isSongs,
                onNewStyle = onNewStyle,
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
        pinnedTitle = pinnedTitle,
        isLocked = isLocked,
    )
}
