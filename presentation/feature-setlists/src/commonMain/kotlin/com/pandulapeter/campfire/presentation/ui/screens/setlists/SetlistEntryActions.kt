/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.setlists

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_move_down
import com.pandulapeter.campfire.presentation.resources.ic_move_up
import com.pandulapeter.campfire.presentation.resources.ic_reorder_songs
import com.pandulapeter.campfire.presentation.resources.ic_setlists_remove
import com.pandulapeter.campfire.presentation.resources.setlists_move_down
import com.pandulapeter.campfire.presentation.resources.setlists_move_up
import com.pandulapeter.campfire.presentation.resources.setlists_remove_song
import com.pandulapeter.campfire.presentation.resources.setlists_reorder
import com.pandulapeter.campfire.presentation.ui.components.menu.ActionsMenu
import com.pandulapeter.campfire.presentation.ui.components.menu.ActionsMenuItem
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenuState
import com.pandulapeter.campfire.presentation.ui.components.actions.SongActionHandler
import com.pandulapeter.campfire.presentation.ui.components.actions.SongActions
import com.pandulapeter.campfire.presentation.ui.components.actions.setlistAssignmentsAction
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.ic_coffee
import com.pandulapeter.campfire.presentation.resources.ic_edit
import com.pandulapeter.campfire.presentation.resources.setlists_add_break_after
import com.pandulapeter.campfire.presentation.resources.setlists_add_note
import com.pandulapeter.campfire.presentation.resources.setlists_edit_break
import com.pandulapeter.campfire.presentation.resources.setlists_edit_note
import com.pandulapeter.campfire.presentation.resources.setlists_remove_break
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistWithSongs
import org.jetbrains.compose.resources.painterResource

/**
 * The overflow button of one row of a setlist and the actions behind it. A row whose file has gone missing has no
 * song to act on, so it is offered only what still applies to it - moving it and taking it out of the setlist -
 * rather than a list full of entries that would all fail.
 *
 * @param state Whether the menu is open, hoisted by the row, which also opens it from a long press.
 * @param note What is written on the song's place in the setlist, empty for nothing.
 * @param moves The ways the row can be moved from its menu.
 */
@Composable
internal fun SetlistEntryActions(
    state: OverflowMenuState,
    dialogHost: DialogHost,
    songActions: SongActionHandler,
    entry: SetlistWithSongs.Entry,
    note: String,
    setlistFileName: String,
    isContentLocked: Boolean,
    moves: SetlistRowMoves,
) {
    val onRemove: () -> Unit = {
        dialogHost.showDialog(
            DialogType.RemoveSongFromSetlist(
                songFileName = entry.songFileName,
                songTitle = (entry as? SetlistWithSongs.Entry.Present)?.song?.title ?: entry.songFileName,
                setlistFileName = setlistFileName,
            ),
        )
    }
    val onEditNote: () -> Unit = {
        dialogHost.showDialog(
            DialogType.SetlistNote(
                setlistFileName = setlistFileName,
                songFileName = entry.songFileName,
                songTitle = (entry as? SetlistWithSongs.Entry.Present)?.song?.title ?: entry.songFileName,
                note = note,
            ),
        )
    }
    val onAddBreak: () -> Unit = { dialogHost.showDialog(DialogType.SetlistBreak(setlistFileName = setlistFileName, afterItemId = entry.songFileName)) }
    when (entry) {
        is SetlistWithSongs.Entry.Present -> SongActions(
            state = state,
            actions = songActions,
            song = entry.song,
            isDeletable = false,
            isEditAndExportOnly = isContentLocked,
            setlistFileName = setlistFileName,
            leadingItems = {
                if (isContentLocked) {
                    emptyList()
                } else {
                    // The song is in this setlist by definition, so the star is always filled. This setlist's box is not
                    // locked the way the song details screen locks it: unticking it takes the row out from under the sheet,
                    // which leaves nothing behind it to pull the reader away from.
                    setlistRowActions(moves, hasNote = note.isNotBlank(), onEditNote = onEditNote, onAddBreak = onAddBreak, onRemove = onRemove) + setlistAssignmentsAction(
                        actions = songActions,
                        song = entry.song,
                        isInSetlist = true,
                    )
                }
            },
        )

        is SetlistWithSongs.Entry.Missing -> ActionsMenu(state = state) { setlistRowActions(moves, hasNote = note.isNotBlank(), onEditNote = onEditNote, onAddBreak = onAddBreak, onRemove = onRemove) }
    }
}

/**
 * The actions of a setlist row that are about the row rather than the song in it: the note on its place, a break after it, the ways
 * it can be moved ([setlistMoveActions]), and taking it out of the setlist. The last one carries
 * the setlists tab's list with a minus rather than the bin, since the song stays in the library and every other
 * setlist, and a menu that also offers Delete elsewhere in the app must not have the two read alike.
 */
@Composable
private fun setlistRowActions(
    moves: SetlistRowMoves,
    hasNote: Boolean,
    onEditNote: () -> Unit,
    onAddBreak: () -> Unit,
    onRemove: () -> Unit,
) = listOf(
    ActionsMenuItem(
        title = stringResource(if (hasNote) Res.string.setlists_edit_note else Res.string.setlists_add_note),
        icon = painterResource(Res.drawable.ic_edit),
        onClick = onEditNote,
    ),
    ActionsMenuItem(
        title = stringResource(Res.string.setlists_add_break_after),
        icon = painterResource(Res.drawable.ic_coffee),
        onClick = onAddBreak,
    ),
) + setlistMoveActions(moves) + ActionsMenuItem(
    title = stringResource(Res.string.setlists_remove_song),
    icon = painterResource(Res.drawable.ic_setlists_remove),
    onClick = onRemove,
)

/** The actions of a break's row: its form, the ways it can be moved, and taking it out of the setlist. */
@Composable
internal fun setlistBreakActions(
    moves: SetlistRowMoves,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
) = listOf(
    ActionsMenuItem(
        title = stringResource(Res.string.setlists_edit_break),
        icon = painterResource(Res.drawable.ic_edit),
        onClick = onEdit,
    ),
) + setlistMoveActions(moves) + ActionsMenuItem(
    title = stringResource(Res.string.setlists_remove_break),
    icon = painterResource(Res.drawable.ic_setlists_remove),
    onClick = onRemove,
)

/** The setlist's reorder mode, and the two steps a row can be moved by without a drag, for as far as it can go each way. */
@Composable
private fun setlistMoveActions(moves: SetlistRowMoves) = listOfNotNull(
    moves.onReorder?.let { onClick ->
        ActionsMenuItem(
            title = stringResource(Res.string.setlists_reorder),
            icon = painterResource(Res.drawable.ic_reorder_songs),
            onClick = onClick,
        )
    },
    moves.onMoveUp?.let { onClick ->
        ActionsMenuItem(
            title = stringResource(Res.string.setlists_move_up),
            icon = painterResource(Res.drawable.ic_move_up),
            onClick = onClick,
        )
    },
    moves.onMoveDown?.let { onClick ->
        ActionsMenuItem(
            title = stringResource(Res.string.setlists_move_down),
            icon = painterResource(Res.drawable.ic_move_down),
            onClick = onClick,
        )
    },
)
