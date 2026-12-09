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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricChords
import com.pandulapeter.campfire.presentation.ui.chart.SongPart
import com.pandulapeter.campfire.presentation.ui.visual.LyricChordPlace
import com.pandulapeter.campfire.presentation.ui.visual.LyricChordSheet
import com.pandulapeter.campfire.presentation.ui.visual.bracketAddedAt
import com.pandulapeter.campfire.presentation.ui.visual.chordBefore
import com.pandulapeter.campfire.presentation.ui.visual.lyricsAt

/**
 * The sheet of the chord at [opened] of a lyric line of the Visual pane, or of a place to add one ([LyricChordSheet]):
 * a pick renames the chord, or adds it, the sheet then picking for the chord added ([onOpened]); Previous chord writes
 * the chord sounding before it. Each pick is written into the draft's text as it is when it runs ([changeText]), the
 * chord found by its line and bracket. Once Remove is pressed, the sheet writes nothing more while it slides out.
 */
@Composable
internal fun LyricChordSheetHost(
    opened: LyricChordPlace?,
    parts: List<SongPart>,
    keys: List<String>,
    notation: ChordNotation,
    changeText: (edit: (String) -> String) -> Unit,
    onOpened: (LyricChordPlace?) -> Unit,
) {
    var isRemoved by remember { mutableStateOf(false) }
    val place = opened ?: return
    val before = remember(parts, place) { chordBefore(parts, place) }
    LyricChordSheet(
        chord = place.name,
        canHold = before != null,
        keys = keys,
        notation = notation,
        onPicked = { picked ->
            val name = picked ?: before
            val bracket = place.bracket
            if (name != null && !isRemoved) {
                if (bracket == null) {
                    println("Visual chord added")
                    val added = lyricsAt(parts, place.line)?.let { bracketAddedAt(it, place.position) }
                    changeText { current -> ChordProLyricChords.withChordAdded(current, place.line, place.position, name) }
                    onOpened(added?.let { place.copy(bracket = it, name = name) })
                } else {
                    println(if (picked == null) "Visual chord picked: previous" else "Visual chord picked")
                    changeText { current -> ChordProLyricChords.withChordNamed(current, place.line, bracket, name) }
                    onOpened(place.copy(name = name))
                }
            }
        },
        onRemove = {
            val bracket = place.bracket
            if (bracket != null && !isRemoved) {
                println("Visual chord removed")
                changeText { current -> ChordProLyricChords.withChordRemoved(current, place.line, bracket) }
                isRemoved = true
            }
        },
        onDismiss = {
            isRemoved = false
            onOpened(null)
        },
    )
}
