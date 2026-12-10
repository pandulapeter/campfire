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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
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
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_groove_name
import com.pandulapeter.campfire.presentation.resources.backing_songs_groove
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.resources.groove_starting_point
import com.pandulapeter.campfire.presentation.resources.rename_groove
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.GrooveStart
import com.pandulapeter.campfire.presentation.ui.backing.SongGrooveEditing
import com.pandulapeter.campfire.presentation.ui.chart.SheetRemoveButton
import com.pandulapeter.campfire.presentation.ui.components.animatePlacement
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.groovePicker.GroovePill
import com.pandulapeter.campfire.presentation.ui.components.fadingVerticalEdges
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.BottomSheetContentScope
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.TitleEdit
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.groovePicker.GrooveStartSheet
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController

/**
 * Song details' groove sheet: the groove a song's [editing] edits, over the song's own grids, and nothing else of the
 * song, titled by the groove's name alone (a song's groove has no saved version to differ from, so there is no `*`; the automatic style, which
 * has none, is the song's groove), which a press renames wherever the song names it ([GrooveNameSheet],
 * [SongGrooveEditing.rename]), the song named under it ([subtitle]), Remove in its header taking the groove out of the song
 * ([BackingSession.remove], one undo step; not offered for the automatic style). Pinned under its header, the workbench's transport
 * ([BackingTopControls]: Undo, Redo, the click, and play and stop) in one row, with no menu and no Visual / Text choice;
 * scrolling under it, the groove part alone ([BackingEditedGroove], no heading of its own): the song's grooves as chips
 * ending in New groove ([SongGrooveEditing.create]), the Starting point pill (a starting point poured in,
 * [BackingSession.pour], which gives the automatic style's song a groove) beside the swing, and the step grid; no time
 * signature (the chart's, edited in the song editor), tempo, key, or chart. Space plays and stops the loop, as on the
 * song's screen. What the session writes stays in it until the sheet closes, which its host writes ([onDismiss]).
 */
@Composable
fun SongGrooveSheet(
    editing: SongGrooveEditing,
    grooves: BackingGrooves,
    controller: MetronomeController,
    subtitle: String,
    onDismiss: () -> Unit,
) {
    val session = editing.session
    val settledText by session.draft.settled.collectAsStateWithLifecycle()
    val editedGroove by session.editedGroove.collectAsStateWithLifecycle()
    val reading = remember(session, settledText) { settledText?.let(session.draft::readingOf) }
    val name = reading?.grooveNamed(editedGroove)?.name
    val naming by editing.naming.collectAsStateWithLifecycle()
    var renamed by remember { mutableStateOf<String?>(null) }
    val renameLabel = stringResource(Res.string.rename_groove)
    CampfireBottomSheet(
        title = name ?: stringResource(Res.string.backing_songs_groove),
        subtitle = subtitle,
        keyShortcut = KeyShortcut.PLAY to session::toggle,
        // The automatic style has no groove to name.
        titleEdit = name?.let { TitleEdit(label = renameLabel, onClick = { renamed = it }) },
        // Removing is one undo step of the sheet's history, so the sheet stays open rather than closing as other sheets'
        // Remove does: closing would write the removal before Undo could take it back.
        actions = name?.let { removed -> { SheetRemoveButton(onRemove = { session.remove(removed) }, close = {}) } },
        onDismiss = onDismiss,
    ) { contentPadding ->
        CountAsOverlay()
        // A groove just created asks for its name at once, its default offered selected, so a key typed replaces it.
        naming?.let { created ->
            GrooveNameSheet(
                title = renameLabel,
                label = stringResource(Res.string.backing_groove_name),
                name = created,
                confirmLabel = stringResource(Res.string.done),
                isNameFree = { editing.canRename(created, it) },
                isNameReserved = ChordProBacking::isReservedName,
                onNamed = editing::named,
                onDismiss = { editing.named(null) },
            )
        }
        renamed?.let { from ->
            GrooveNameSheet(
                title = renameLabel,
                label = stringResource(Res.string.backing_groove_name),
                name = from,
                confirmLabel = stringResource(Res.string.done),
                isNameFree = { editing.canRename(from, it) },
                isNameReserved = ChordProBacking::isReservedName,
                onNamed = { named ->
                    renamed = null
                    editing.rename(from = from, name = named)
                },
                onDismiss = { renamed = null },
            )
        }
        // The song's text is read as the sheet opens, which shows only its header for that moment.
        if (reading != null) {
            SongGrooveSheetContent(
                editing = editing,
                reading = reading,
                editedGroove = editedGroove,
                grooves = grooves,
                controller = controller,
                subtitle = subtitle,
                contentPadding = contentPadding,
            )
        }
    }
}

/** The transport pinned and the groove scrolling under it. */
@Composable
private fun BottomSheetContentScope.SongGrooveSheetContent(
    editing: SongGrooveEditing,
    reading: BackingDraftReading,
    editedGroove: String?,
    grooves: BackingGrooves,
    controller: MetronomeController,
    subtitle: String,
    contentPadding: PaddingValues,
) {
    val session = editing.session
    val player = session.player
    val isPlaying by player.isPlaying.collectAsStateWithLifecycle()
    val isClickSounding by player.isClickSounding.collectAsStateWithLifecycle()
    val clickBeat = rememberClickBeat(controller = controller, isClickSounding = isClickSounding)
    val edits = remember(session) { BackingEdits(session) }
    val style = reading.grooveNamed(editedGroove)
    val grid = remember(style) { style?.let(::stepGridOf) }
    var isNewGroovePicked by remember { mutableStateOf(false) }
    BackingTopControls(
        session = session,
        isPlaying = isPlaying,
        isClickSounding = isClickSounding,
        clickBeat = clickBeat,
        contentPadding = PaddingValues(),
        isHistoryShown = true,
        menu = {},
        viewToggle = {},
    )
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .weight(1f, fill = false)
            .fillMaxWidth()
            .fadingVerticalEdges(scrollState, sheetContainerColor())
            .bounceVerticalScroll(scrollState)
            .padding(contentPadding.only(bottom = true))
            .padding(top = 8.dp),
    ) {
        BackingEditedGroove(
            session = session,
            grooves = grooves,
            reading = reading,
            style = style,
            grid = grid,
            edits = edits,
            isSongs = true,
            // The sheet's own title names the groove.
            title = null,
            styleControls = { modifier, _ ->
                StartingPointControls(modifier = modifier, style = style, editing = editing, grooves = grooves, subtitle = subtitle, edits = edits)
            },
            // A sheet opened on the song's groove names no section a new groove would be made for, so only a song with
            // none is offered one, which becomes its groove.
            onNewGroove = if (editing.target.isSong && reading.style != null) null else ({ isNewGroovePicked = true }),
            contentPadding = PaddingValues(),
        )
    }
    if (isNewGroovePicked) {
        GrooveStartSheet(
            grooves = grooves,
            timeSignature = editing.target.timeSignature,
            subtitle = subtitle,
            onPicked = { choice, tab -> editing.create(GrooveStart.StartingPoint(choice, tab)) },
            onBlank = { name -> editing.create(GrooveStart.Blank(name)) },
            onDismiss = { isNewGroovePicked = false },
        )
    }
}

/**
 * The head of the groove edited: Starting point, opening the starting points to pour one into it ([BackingSession.pour],
 * From scratch emptying it; one undo step, its name kept), and the swing where the groove can swing.
 */
@Composable
private fun StartingPointControls(
    modifier: Modifier,
    style: BackingStyle?,
    editing: SongGrooveEditing,
    grooves: BackingGrooves,
    subtitle: String,
    edits: BackingEdits,
) {
    var isPickerOpen by remember { mutableStateOf(false) }
    if (isPickerOpen) {
        GrooveStartSheet(
            grooves = grooves,
            timeSignature = style?.let { TimeSignature(it.beats, it.unit) } ?: editing.target.timeSignature,
            subtitle = subtitle,
            onPicked = { choice, tab -> editing.session.pour(GrooveStart.StartingPoint(choice, tab)) },
            onBlank = { name -> editing.session.pour(GrooveStart.Blank(name)) },
            onDismiss = { isPickerOpen = false },
        )
    }
    // Wrapping rather than cutting the pill short, as the workbench's row does.
    val placement = Modifier.animatePlacement(MaterialTheme.motionScheme.defaultSpatialSpec())
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        val label = stringResource(Res.string.groove_starting_point)
        GroovePill(
            modifier = placement,
            text = label,
            onClickLabel = label,
            onClick = { isPickerOpen = true },
        )
        GrooveSwing(modifier = placement, style = style, onSwingChanged = edits::changeSwing)
    }
}
