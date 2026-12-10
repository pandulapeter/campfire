/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.pandulapeter.campfire.chordpro.grid.SongBlock
import com.pandulapeter.campfire.chordpro.grid.SongBlockLine

/**
 * Which line of the Visual pane has its words typed into, if any: a written one ([line], its index in the text) or one
 * that exists only on the screen until its first character is typed ([pending], a place among a block's lines), and where
 * its caret starts ([caret], an offset into its words). Each start is a [session] of its own, so a field left behind by a
 * split or a join, losing its focus to the next line's, never ends the next one's.
 *
 * A line is pending rather than written blank because a blank line is no line to the text: it would end a paragraph,
 * and the player never asked for one. So the text holds a line only once it has a word ([pendingTyped]), a line whose
 * every word and chord is taken leaves the text and stays on the screen as a pending line at its place
 * ([lineEmptied]), and a pending line left (a press elsewhere, Escape, Enter on it) is simply dropped.
 */
@Stable
internal class VisualLineEditing {

    var line by mutableStateOf<Int?>(null)
        private set

    var pending by mutableStateOf<PendingLine?>(null)
        private set

    var session by mutableIntStateOf(0)
        private set

    var caret = 0
        private set

    /**
     * The run of typing the line's field goes on with ([TypingRun]): the pending line's, once its first character wrote
     * it, so that the whole run is one undo step though the field is a new one.
     */
    var run: TypingRun? = null
        private set

    /** Starts typing into the line [line], the caret at [caret], going on with the run of typing [run], if any. */
    fun start(line: Int, caret: Int, run: TypingRun? = null) {
        this.caret = caret
        this.run = run
        session++
        pending = null
        this.line = line
    }

    /** Starts typing into a line not yet written, at [place]. */
    fun startPending(place: PendingLine) {
        caret = 0
        run = null
        session++
        line = null
        pending = place
    }

    /** Ends whatever typing goes on. */
    fun stop() {
        session++
        line = null
        pending = null
    }

    /** Ends the typing of [session], unless another has started since. */
    fun end(session: Int) {
        if (session != this.session) return
        line = null
        pending = null
    }

    /**
     * The pending line's words now [words], typed as part of [run]: written by [write] once they hold more than spaces
     * (each line of them, given the pending line's place, answering the index in the text of the last line it wrote, or
     * null where it wrote none), typing then going on at the end of the last line written.
     */
    fun pendingTyped(words: String, run: TypingRun?, write: (place: PendingLine, lines: List<String>) -> Int?) {
        val place = pending ?: return
        if (words.isBlank()) return
        val lines = words.split('\n')
        write(place, lines)?.let { last -> start(last, lines.last { it.isNotBlank() }.trimEnd().length, run) }
    }

    /**
     * Backspace at the start of the pending line: dropped, the caret going to the end of [above] (the nearest line above it
     * in its part, [lineAboveOf]) where there is one; false where there is none and typing ends.
     */
    fun pendingJoined(above: SongBlockLine?): Boolean {
        val lyrics = above?.lyrics ?: return false
        start(above.line, lyrics.text.length)
        return true
    }

    /**
     * The words and chords of the line at [place] all taken as part of [run]: the line taken out of the text by [remove],
     * typing going on in a pending line at its place, or false where [remove] could not keep the part (a paragraph's
     * only line takes the paragraph with it) and typing ends.
     */
    fun lineEmptied(place: PendingLine, run: TypingRun?, remove: () -> Boolean): Boolean {
        if (!remove()) return false
        startPending(place)
        this.run = run
        return true
    }
}

/** A line of the Visual pane typed into before it is written: a place among the [SongBlock.lines] of the block [block], before its line [at]. */
@Immutable
internal data class PendingLine(val block: Int, val at: Int)

/**
 * The line Backspace at the start of a pending line before line [at] of [lines] goes to: the nearest lyric line above it
 * in its part typed into in place, past stanza gaps, else null.
 */
internal fun lineAboveOf(lines: List<SongBlockLine>, at: Int): SongBlockLine? = lines.subList(0, at.coerceIn(0, lines.size)).lastOrNull { it.lyrics != null }
    ?.takeIf { line -> !line.isContinued && line.lyrics?.chords?.none { it.isMark } == true }

/**
 * How many times the draft's text has changed from outside the Visual pane (an undo or a redo of the editor's field, a
 * sync followed: the session's `moves` counted on) into a different number of lines, or into another line at the index
 * of the line typed into. A line typed into is named by its index in the text, so after such a change it may be another
 * line, which typing must not go on in: an undo of a split would otherwise move the caret into the line after the one
 * split, and an undo of a part moved into the line of the part moved back over it. A change of the line typed into alone
 * (an undo of its words, which its field follows) and a change that leaves it as it was keep the typing.
 */
internal class OutsideLineMoves {

    private var text: String? = null
    private var draftMoves = 0
    private var moves = 0

    /**
     * The count once the draft's text is [text], the draft having been moved from outside [draftMoves] times, the line
     * [typedLine] of the text being typed into, if any.
     */
    fun of(text: String, draftMoves: Int, typedLine: Int?): Int {
        val previous = this.text
        if (previous != null && draftMoves != this.draftMoves && isAnotherLine(previous.split('\n'), text.split('\n'), typedLine)) moves++
        this.text = text
        this.draftMoves = draftMoves
        return moves
    }

    /** Whether [after] holds another number of lines than [before], or another line at [typedLine] along with any other. */
    private fun isAnotherLine(before: List<String>, after: List<String>, typedLine: Int?): Boolean {
        if (before.size != after.size) return true
        if (typedLine == null || before.getOrNull(typedLine) == after.getOrNull(typedLine)) return false
        return before.indices.any { it != typedLine && before[it] != after[it] }
    }
}

/**
 * [OutsideLineMoves]' count for the draft's [text], read with how many times the draft was moved from outside
 * ([draftMoves]) and the line typed into ([typedLine]).
 */
@Composable
internal fun rememberLinesMovedFromOutside(text: String, draftMoves: () -> Int, typedLine: () -> Int?): Int {
    val moves = remember { OutsideLineMoves() }
    return remember(text) { moves.of(text, draftMoves(), typedLine()) }
}
