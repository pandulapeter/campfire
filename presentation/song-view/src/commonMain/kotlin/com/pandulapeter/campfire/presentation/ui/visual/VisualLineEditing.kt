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
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenuState

/**
 * Which line of the Visual pane has its words typed into, if any: a written one ([line], its index in the text) or one
 * that exists only on the screen until its first character is typed ([pending], a place in a block), and where
 * its caret starts ([caret], an offset into its words). Each start is a [session] of its own, so a field left behind by a
 * split or a join, losing its focus to the next line's, never ends the next one's. A pending line written by its first
 * character, and a line emptied into a pending one, stay in their session: they are one field on the screen
 * ([VisualLyricLine]), whose text input session carries on, so a touch keyboard keeps the word or syllable it is composing.
 *
 * A line is pending rather than written blank because a blank line is no line to the text: it would end a paragraph,
 * and the player never asked for one. So the text holds a line only once it has a word ([pendingTyped]), a line whose
 * every word and chord is taken leaves the text and stays on the screen as a pending line at its place
 * ([lineEmptied]), and a pending line left (a press elsewhere, Escape, Enter on it) is simply dropped.
 *
 * An item the pane types as written (a tab, a tune, a text block, lines it has no drawing for) is typed into as a whole
 * ([source], the index in the text of its first line, [sourceLineCount] its lines as typed), one typing at a time with
 * the lines'.
 */
@Stable
internal class VisualLineEditing {

    var line by mutableStateOf<Int?>(null)
        private set

    var pending by mutableStateOf<PendingLine?>(null)
        private set

    var source by mutableStateOf<Int?>(null)
        private set

    /**
     * How many lines the item typed as written holds as typed, kept outside the snapshot system: it changes with every
     * line break typed, and only the reads of the text that follow it want it.
     */
    var sourceLineCount = 0

    var session by mutableIntStateOf(0)
        private set

    /** The picture menu of the Add under the line typed into or selected, one at a time, which its keys open too. */
    val pictures = OverflowMenuState()

    var caret = 0
        private set

    /**
     * How many of the line's chords the [caret] starts after, or null for every one standing there: it is next to the
     * word they are played on.
     */
    var caretChords: Int? = null
        private set

    private var ahead = ""

    /**
     * What the field typed into still has to write before typing goes on in another line, set by the field: the next line's
     * session, once started, is no longer its own to write in.
     */
    var onLeaving: (() -> Unit)? = null

    /** Whether anything is typed into: a line, written or pending, or an item as written. */
    val isTyping get() = line != null || pending != null || source != null

    /** The lines of the text typed into: the line's, or the item's typed as written; null while nothing written is. */
    val typedLines get() = line?.let { it..it } ?: source?.let { it until it + sourceLineCount }

    /** Starts typing into the line [line], the caret at [caret], after [caretChords] of its chords where that is said. */
    fun start(line: Int, caret: Int, caretChords: Int? = null) {
        this.caret = caret
        this.caretChords = caretChords
        startSession()
        pending = null
        source = null
        this.line = line
    }

    private fun startSession() {
        session++
        ahead = ""
    }

    /**
     * Keeps [words], all that was typed into the field of a session left for another before the new one's field was there to
     * take them (Enter and the next line's first letters between two frames), for that field ([takeTypedAhead]).
     */
    fun typedAhead(words: String) {
        ahead = words
    }

    /** What was [typedAhead] of the field of the session going on, handed over once. */
    fun takeTypedAhead() = ahead.also { ahead = "" }

    /** Starts typing the item whose first line is [line] as written, its [lineCount] lines in one field. */
    fun startSource(line: Int, lineCount: Int) {
        startSession()
        this.line = null
        pending = null
        sourceLineCount = lineCount
        source = line
    }

    /** Starts typing into a line not yet written, at [place]. */
    fun startPending(place: PendingLine) {
        caret = 0
        caretChords = null
        startSession()
        line = null
        source = null
        pending = place
    }

    /** Ends whatever typing goes on. */
    fun stop() {
        startSession()
        line = null
        pending = null
        source = null
    }

    /** Ends the typing of [session], unless another has started since. */
    fun end(session: Int) {
        if (session != this.session) return
        line = null
        pending = null
        source = null
    }

    /**
     * The pending line's words now [words], written as [written], a line of it for each of theirs: put into the text by
     * [write] once there is more than spaces (given the pending line's place and those lines, answering the index in the text of the last line it wrote, or null where it wrote none),
     * typing then going on at the end of the last line written, in the same session where that is the one line typed.
     */
    fun pendingTyped(words: String, written: List<String>, write: (place: PendingLine, lines: List<String>) -> Int?) {
        val place = pending ?: return
        if (written.all { it.isBlank() }) return
        val last = write(place, written) ?: return
        val caret = words.split('\n')[written.indexOfLast { it.isNotBlank() }].trimEnd().length
        if (written.size == 1) {
            this.caret = caret
            caretChords = null
            pending = null
            line = last
        } else {
            start(last, caret)
        }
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
     * The words and chords of the line typed into all taken: the line taken out of the text by [remove], typing going on in
     * a pending line at the place it answers, where the line stood, in the same session, or false where [remove] could not
     * keep the part (a paragraph's only line takes the paragraph with it) and typing ends.
     */
    fun lineEmptied(remove: () -> PendingLine?): Boolean {
        val place = remove() ?: return false
        caret = 0
        caretChords = null
        line = null
        pending = place
        return true
    }
}

/**
 * A line of the Visual pane typed into before it is written: in the block [block], drawn and then written before the written
 * line [before] of the text, so that what stands beside it (a comment, a tab) stays on its side of it; null puts it first.
 */
@Immutable
internal data class PendingLine(val block: Int, val before: Int?)

/** A line of the Visual pane that is written: the line [at] among the [SongBlock.lines] of the block [block]. */
@Immutable
internal data class LinePlace(val block: Int, val at: Int)

/**
 * The line Backspace at the start of a pending line standing before line [at] of [lines] goes to: the nearest lyric line above it
 * in its part, past stanza gaps, else null.
 */
internal fun lineAboveOf(lines: List<SongBlockLine>, at: Int): SongBlockLine? = lines.subList(0, at.coerceIn(0, lines.size)).lastOrNull { it.lyrics != null }

/**
 * How many times the draft's text has changed from outside the Visual pane (an undo or a redo of the editor's field, a
 * sync followed: the session's `moves` counted on) into a different number of lines, or into another line at the index
 * of the line typed into. A line typed into is named by its index in the text, so after such a change it may be another
 * line, which typing must not go on in: an undo of a split would otherwise move the caret into the line after the one
 * split, and an undo of a part moved into the line of the part moved back over it. A change of the line typed into alone
 * (an undo of its words, which its field follows) and a change that leaves it as it was keep the typing; so does a change
 * of an item typed as written within its lines.
 */
internal class OutsideLineMoves {

    private var text: String? = null
    private var draftMoves = 0
    private var moves = 0

    /**
     * The count once the draft's text is [text], the draft having been moved from outside [draftMoves] times, the lines
     * [typedLines] of the text being typed into, if any.
     */
    fun of(text: String, draftMoves: Int, typedLines: IntRange?): Int {
        val previous = this.text
        if (previous != null && draftMoves != this.draftMoves && isAnotherLine(previous.split('\n'), text.split('\n'), typedLines)) moves++
        this.text = text
        this.draftMoves = draftMoves
        return moves
    }

    /** Whether [after] holds another number of lines than [before], or another line among [typedLines] along with any other. */
    private fun isAnotherLine(before: List<String>, after: List<String>, typedLines: IntRange?): Boolean {
        if (before.size != after.size) return true
        if (typedLines == null || typedLines.all { before.getOrNull(it) == after.getOrNull(it) }) return false
        return before.indices.any { it !in typedLines && before[it] != after[it] }
    }
}

/**
 * [OutsideLineMoves]' count for the draft's [text], read with how many times the draft was moved from outside
 * ([draftMoves]) and the lines typed into ([typedLines]).
 */
@Composable
internal fun rememberLinesMovedFromOutside(text: String, draftMoves: () -> Int, typedLines: () -> IntRange?): Int {
    val moves = remember { OutsideLineMoves() }
    return remember(text) { moves.of(text, draftMoves(), typedLines()) }
}
