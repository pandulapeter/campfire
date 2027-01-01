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
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricChords
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricWords
import com.pandulapeter.campfire.chordpro.edit.ChordProRowTokens
import com.pandulapeter.campfire.chordpro.grid.ChordSuggestions
import com.pandulapeter.campfire.chordpro.grid.GridSection
import com.pandulapeter.campfire.presentation.ui.chart.SectionDragScroll
import com.pandulapeter.campfire.presentation.ui.chart.SongPart
import com.pandulapeter.campfire.presentation.ui.visual.ANNOTATION_MARK
import com.pandulapeter.campfire.presentation.ui.visual.ChordMoves
import com.pandulapeter.campfire.presentation.ui.visual.LyricChordPlace
import com.pandulapeter.campfire.presentation.ui.visual.LyricChordSheet
import com.pandulapeter.campfire.presentation.ui.visual.PendingLine
import com.pandulapeter.campfire.presentation.ui.visual.isEmptied
import com.pandulapeter.campfire.presentation.ui.visual.bracketAddedAt
import com.pandulapeter.campfire.presentation.ui.visual.isRunRightToLeftAt
import com.pandulapeter.campfire.presentation.ui.visual.lyricsAt

/**
 * The sheet of the chord at [opened] of a lyric line of the Visual pane, or of a place to add one ([LyricChordSheet]),
 * offering first the chords the song most likely wants there (`ChordSuggestions`, from its [parts], its [grids], and its
 * [key]): a pick renames the chord, or adds it, the sheet then picking for the chord added ([onOpened]). Each pick is
 * written into the draft's text as it is when it runs ([changeText]), the chord found by its line and bracket, a mark
 * by its line and its place among the row's marks (`ChordProRowTokens`); words are written as an annotation (`[*…]`).
 * A chord picked for a line not yet written writes the line ([onLineAdded], answering its index in the text).
 * The chord moved by its sheet's buttons ([ChordMoves]) is one undo step with the presses before it.
 */
@Composable
internal fun LyricChordSheetHost(
    opened: LyricChordPlace?,
    parts: List<SongPart>,
    grids: List<GridSection>,
    key: String?,
    keys: List<String>,
    notation: ChordNotation,
    changeText: (edit: (String) -> String) -> Unit,
    changeTextMerged: (merge: Any?, edit: (String) -> String) -> Unit,
    onLineAdded: (place: PendingLine, line: String) -> Int?,
    onOpened: (LyricChordPlace?) -> Unit,
    onRemoved: (isLineRemoved: Boolean) -> Unit,
    onTopMoved: (Float) -> Unit,
    page: SectionDragScroll,
    isLineRightToLeft: Boolean,
) {
    val place = opened ?: return
    val suggestions = remember(parts, grids, key, place) {
        // A line not yet written is read as standing before the first chord of the line it goes before.
        val pending = place.pending
        ChordSuggestions.atLyricPlace(
            blocks = parts.map { it.songBlock },
            grids = grids,
            key = key,
            line = if (pending == null) place.line else pending.before ?: place.line,
            position = if (pending == null) place.position else -1,
            bracket = place.bracket,
        )
    }
    val mark = place.mark
    // A line written over several is written on one by its first edit, as every writer edits one written line.
    val changeLine = { edit: (String) -> String -> changeText { current -> edit(ChordProLyricWords.withLineUnbroken(current, place.line)) } }
    val isAddedOnRow = place.bracket == null && mark == null && lyricsAt(parts, place.line)?.let(ChordProRowTokens::isChordRow) == true
    val write: (name: String, how: String) -> Unit = { name, how ->
        val bracket = place.bracket
        val kind = if (name.startsWith(ANNOTATION_MARK)) "annotation" else "chord"
        if (place.pending != null) {
            println("Visual $kind added on a new line$how")
            onLineAdded(place.pending, "[$name]")?.let { onOpened(LyricChordPlace(line = it, bracket = 0, position = 0, name = name)) }
        } else if (bracket == null) {
            println("Visual $kind added$how")
            val added = lyricsAt(parts, place.line)?.let { bracketAddedAt(it, place.position) }
            changeLine { current -> ChordProLyricChords.withChordAdded(current, place.line, place.position, name) }
            onOpened(added?.let { place.copy(bracket = it, name = name) })
        } else {
            println("Visual $kind picked$how")
            changeLine { current -> ChordProLyricChords.withChordNamed(current, place.line, bracket, name) }
            onOpened(place.copy(name = name))
        }
    }
    val move = remember { Any() }
    val lyrics = remember(parts, place.line) { lyricsAt(parts, place.line) }
    val moveOf = { isForward: Boolean ->
        val bracket = place.bracket
        val step = lyrics?.takeIf { bracket != null && it.chords.none { chord -> chord.isMark } }?.let { ChordProLyricChords.letterStepOf(it, place.position, isForward) }
        if (lyrics == null || bracket == null || step == null) {
            null
        } else {
            {
                println("Visual chord moved: pressed")
                changeTextMerged(move) { current -> ChordProLyricChords.withChordMoved(ChordProLyricWords.withLineUnbroken(current, place.line), place.line, bracket, step) }
                onOpened(place.copy(bracket = ChordProLyricChords.bracketMovedTo(lyrics, bracket, step), position = step))
            }
        }
    }
    val isRightToLeft = lyrics != null && isRunRightToLeftAt(lyrics.text, place.position, isLineRightToLeft)
    LyricChordSheet(
        chord = place.name,
        isMark = mark != null,
        canHoldMarks = mark != null || isAddedOnRow,
        suggestions = suggestions,
        keys = keys,
        notation = notation,
        moves = if (place.bracket == null || lyrics?.chords?.any { it.isMark } != false) null else ChordMoves(left = moveOf(isRightToLeft), right = moveOf(!isRightToLeft)),
        onPicked = { name -> write(name, "") },
        onChosen = { name, isTyped -> write(name, if (isTyped) ": typed" else ": suggested") },
        onWords = { words -> write("$ANNOTATION_MARK$words", "") },
        onMark = { name ->
            if (mark != null) {
                println("Visual mark picked")
                changeLine { current -> ChordProRowTokens.withMarkNamed(current, place.line, mark, name) }
                onOpened(place.copy(name = name))
            } else {
                println("Visual mark added")
                changeLine { current -> ChordProRowTokens.withMarkAdded(current, place.line, place.position, name) }
            }
        },
        onRemove = {
            val bracket = place.bracket
            val isLineRemoved = lyrics != null && lyrics.chords.size == 1 && lyrics.copy(chords = emptyList()).isEmptied()
            if (bracket != null) {
                println("Visual ${if (place.name?.startsWith(ANNOTATION_MARK) == true) "annotation" else "chord"} removed")
                changeLine { current -> ChordProLyricChords.withChordRemoved(current, place.line, bracket) }
                onRemoved(isLineRemoved)
            } else if (mark != null) {
                println("Visual mark removed")
                changeLine { current -> ChordProRowTokens.withMarkRemoved(current, place.line, mark) }
                onRemoved(isLineRemoved)
            }
        },
        onTopMoved = onTopMoved,
        page = page,
        onDismiss = { onOpened(null) },
    )
}
