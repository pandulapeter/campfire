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

import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.grid.SongBlockLine
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.chart.typedChordOf
import com.pandulapeter.campfire.presentation.ui.visual.CurrentLineTyping
import com.pandulapeter.campfire.presentation.ui.visual.LinePlace
import com.pandulapeter.campfire.presentation.ui.visual.PartLineEditing
import com.pandulapeter.campfire.presentation.ui.visual.PartPlace
import com.pandulapeter.campfire.presentation.ui.visual.TypedInPart
import com.pandulapeter.campfire.presentation.ui.visual.VisualItemActions
import com.pandulapeter.campfire.presentation.ui.visual.VisualLineActions
import com.pandulapeter.campfire.presentation.ui.visual.VisualLineEditing
import com.pandulapeter.campfire.presentation.ui.visual.VisualLineFieldState
import com.pandulapeter.campfire.presentation.ui.visual.VisualTypedLineActions
import com.pandulapeter.campfire.presentation.ui.visual.withMarksAsWords

/**
 * A song's [text] whose lines are typed into as the Visual pane's are, without drawing it: the fields, what a line does
 * with what is typed, and the edits of the text are the pane's own, and the text keeps its undo steps as the editor does.
 * A part's lines are counted from the first of the text, as those of its first part are.
 */
internal class TypedSong(text: String, line: Int, caret: Int, private val notation: ChordNotation = ChordNotation.STANDARD, val areChordsInline: Boolean = false) {

    var text = text
        private set

    private val steps = mutableListOf<String>()
    private val undone = mutableListOf<String>()
    private var lastMerge: Any? = null

    private val edits = LaneEdits(
        readingOf = ::BackingDraftReading,
        onDraftChanged = { merge, change ->
            val changed = change(this.text)
            if (changed != this.text) {
                if (merge == null || merge !== lastMerge) steps += this.text
                undone.clear()
                lastMerge = merge
                this.text = changed
            }
        },
        isInert = { false },
        keepsStyles = true,
    )
    private val editing = VisualLineEditing()
    private val part = PartLineEditing(editing, PartPlace(block = 0) { emptyList() }) { TypedInPart(editing.line, editing.pending, editing.source) }

    /** The part typed into, by its place among the song's. */
    private val block get() = editing.pending?.block ?: ChordProSongBlocks.blocksOf(text).indexOfFirst { part -> part.lines.any { it.line == editing.line } }.coerceAtLeast(0)
    private val typedPart get() = ChordProSongBlocks.blocksOf(text).getOrNull(block)
    private val lines get() = typedPart?.lines.orEmpty()

    private val actions = VisualLineActions(
        onChordClicked = {},
        onChordMoved = { _, _, _ -> },
        onMarkMoved = { _, _, _ -> },
        onChordRemoved = { _, _ -> },
        onWordsEdited = edits::wordsEdited,
        onLineJoined = edits::lineJoined,
        onLinesAdded = edits::linesAdded,
        onLineRemoved = edits::lineEmptied,
        typed = VisualTypedLineActions(
            onChordOpened = {},
            onSectionSplit = { _, _, _ -> null },
            onNoteAdded = {},
            onChangeAdded = { _, _ -> },
            onLineDeleted = {},
            onLineDuplicated = { null },
            onLineMoved = { _, _ -> null },
            onLineFormatted = { _, _, _, _ -> null },
            lineAcross = { _, _ -> null },
        ),
        onLyricsPasted = { place, pasted -> edits.lyricsPasted(place, pasted, notation) },
        items = VisualItemActions(sourceOf = { null }, onEdited = { _, _, _, _ -> }, onMoved = { _, _ -> null }, canMove = { _, _ -> false }, onRemoved = {}),
    )

    private lateinit var field: VisualLineFieldState
    private lateinit var typing: CurrentLineTyping
    private var session = -1
    private var followed: ChordProLine.Lyrics? = null

    init {
        editing.start(line, caret)
        draw()
    }

    val isTyping get() = editing.isTyping

    /** The line typed into as its field has it. */
    val lyrics get() = field.lyrics

    /** The words the field holds, and where the caret stands in them. */
    val words get() = field.text.text.toString().removePrefix(VisualLineFieldState.WORDS_START)
    val caret get() = field.caret

    /** Where the caret stands in what the field holds, the chords' stand-ins counted. */
    val heldCaret get() = field.text.selection.start - VisualLineFieldState.WORDS_START.length

    /** The line typed into as the text writes it, a chord row's marks among its words, null while it is pending. */
    val written: ChordProLine.Lyrics? get() = editing.line?.let { line -> lines.first { it.line == line }.lyrics?.let(::withMarksAsWords) }

    /** Draws the pane as the text now stands: the field follows its line, and typing started elsewhere gets its own. */
    fun draw() {
        val drawn = editing.line?.let { line -> lines.firstOrNull { it.line == line } }
        val read = drawn?.lyrics ?: NO_WORDS
        if (session != editing.session) {
            session = editing.session
            field = VisualLineFieldState(read, editing.caret, areChordsInline, editing.caretChords)
        } else if (read != followed) {
            field.follow(read)
        }
        settle()
        followed = read
        val at = drawn?.let(lines::indexOf) ?: lines.count { it.line < (editing.pending?.before ?: 0) }
        typing = typingOf(LinePlace(block, at), drawn)
    }

    /** Has the field put right what a composition may have left in it, as it does by itself once nothing is composed. */
    fun settle() = field.settle()

    private fun typingOf(place: LinePlace, drawn: SongBlockLine?): CurrentLineTyping {
        val typed = field
        return CurrentLineTyping(part, actions, editing::stop, place, drawn, readLines = { lines }, lyrics = { typed.lyrics })
    }

    /** Types [text] a letter at a time, the pane drawn after each where [isDrawn]. */
    fun type(text: String, isDrawn: Boolean = true) {
        var start = 0
        while (start < text.length) {
            val end = if (isWithinPair(text, start + 1)) start + 2 else start + 1
            insert(text.substring(start, end))
            if (isDrawn) draw()
            start = end
        }
    }

    /** Puts [text] at the caret, over what is selected, in one change. */
    fun insert(text: String) = change {
        val start = selection.min
        replace(start, selection.max, text)
        // A replaced selection stays selected, where an input puts the caret after what it typed.
        selection = TextRange(start + text.length)
    }

    /** Puts [text] in the place of the [count] characters before the caret, in one change, as a keyboard correcting a word does. */
    fun correct(count: Int, text: String) = change {
        val end = selection.min
        replace(end - count, end, text)
        selection = TextRange(end - count + text.length)
    }

    fun backspace() = change { if (selection.collapsed) delete(selection.start - if (isWithinPair(asCharSequence(), selection.start - 1)) 2 else 1, selection.start) else delete(selection.min, selection.max) }

    fun select(start: Int, end: Int = start) = field.text.edit { selection = TextRange(start + 1, end + 1) }

    /** The caret moved to [start] of what the field holds, or what is up to [end] selected, by a press or an arrow, the field hearing of it as the frame after does. */
    fun moveCaret(start: Int, end: Int = start) {
        select(start, end)
        settle()
        pairLeft(isEnding = false)
    }

    /** The line about to be left for another. */
    fun leave() = pairLeft(isEnding = true)

    private fun pairLeft(isEnding: Boolean) {
        if (isTyping) field.pairLeft(typing, { typedChordOf(it, notation) }, isEnding)
    }

    fun undo() = step(from = steps, to = undone)

    fun redo() = step(from = undone, to = steps)

    private fun step(from: MutableList<String>, to: MutableList<String>) {
        to += text
        text = from.removeAt(from.lastIndex)
        lastMerge = null
        draw()
    }

    private fun change(edit: TextFieldBuffer.() -> Unit) {
        if (!isTyping) return
        field.text.edit {
            edit()
            field.change(this, typing) { typedChordOf(it, notation) }
        }
        if (session != editing.session && isTyping) draw()
    }

    private fun TextFieldBuffer.delete(start: Int, end: Int) = replace(start, end, "")

    private companion object {
        /** Whether [index] is between the two halves of one character of [text], where no caret stands. */
        fun isWithinPair(text: CharSequence, index: Int) = index in 1 until text.length && text[index - 1].isHighSurrogate() && text[index].isLowSurrogate()

        val NO_WORDS = ChordProLine.Lyrics(text = "", chords = emptyList())
    }
}
