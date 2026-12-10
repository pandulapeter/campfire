/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor.toolbar

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.chordpro.edit.ChordProGridRows
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_grid_held
import com.pandulapeter.campfire.presentation.resources.song_details_grid_repeat_bar
import com.pandulapeter.campfire.presentation.resources.song_details_grid_stroke_down
import com.pandulapeter.campfire.presentation.resources.song_details_grid_stroke_muted
import com.pandulapeter.campfire.presentation.resources.song_details_grid_stroke_up
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_bar_line
import org.jetbrains.compose.resources.StringResource

/** What goes into a grid's row of [kind], each written as a cell of its own (see [gridCellEdit]). */
@Composable
internal fun gridRowInsertions(kind: ChordProGridRows.Kind, onCell: (String) -> Unit): List<List<EditorInsertion>> {
    val cells = when (kind) {
        ChordProGridRows.Kind.STRUMS -> listOf(
            Res.string.song_details_grid_stroke_down to "d",
            Res.string.song_details_grid_stroke_up to "u",
            Res.string.song_details_grid_stroke_muted to "x",
        )
        ChordProGridRows.Kind.CHORDS -> listOf(Res.string.song_details_grid_repeat_bar to "%")
    }
    return listOf(
        cells.map { (label, cell) -> gridCell(label, cell, onCell) },
        listOf(
            gridCell(Res.string.song_details_grid_held, ".", onCell),
            gridCell(Res.string.song_editor_insert_bar_line, "|", onCell),
        ),
    )
}

/** The reader's words for a grid are written to stand inside a sentence, hence the capital. */
@Composable
private fun gridCell(label: StringResource, cell: String, onCell: (String) -> Unit) =
    EditorInsertion.action(stringResource(label).replaceFirstChar { it.titlecase() }) { onCell(cell) }
