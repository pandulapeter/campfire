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

import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricEdit
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricWords
import com.pandulapeter.campfire.chordpro.edit.ChordProTypedEdit
import com.pandulapeter.campfire.chordpro.edit.ChordProTypingPlace
import com.pandulapeter.campfire.chordpro.model.ChordProLine

/**
 * The words of a line of the Visual pane typed into in place: the line as typed ([lyrics], its chords moved with its
 * letters by `ChordProLyricWords`) and the field's [text], which holds [WORDS_START] before the words.
 *
 * That character is how Backspace at the line's start is heard: a field has nothing to take there, and a touch keyboard
 * sends no key for a Backspace that takes nothing, but one that takes the character is a change like any other. It is
 * never drawn (`LyricLineFieldWords`), and put back before the words whatever took or moved it.
 *
 * The line as typed is what is drawn, not the draft's, which comes back a frame or more later: a text written by typing
 * and still on its way ([unread]) is not taken for a change from elsewhere ([follow]), which would put back what was
 * typed since.
 *
 * A chord row's marks are words here, the line being one a letter typed may make a chord row (`[G]` followed by `-`) and
 * the next make words again.
 */
@Stable
internal class VisualLineFieldState(written: ChordProLine.Lyrics, caret: Int) {

    var lyrics by mutableStateOf(withMarksAsWords(written))
        private set

    val text = TextFieldState(WORDS_START + lyrics.text, fieldSelectionOf(TextRange(caret), lyrics.text.length))

    /** Where the caret stands in the words as typed: the start of the selection, [WORDS_START] left out. */
    val caret get() = (text.selection.start - WORDS_START.length).coerceIn(0, lyrics.text.length)

    /** What is selected of the words as typed, [WORDS_START] left out: collapsed at the [caret] where nothing is. */
    val selection get() = TextRange(
        (text.selection.min - WORDS_START.length).coerceIn(0, lyrics.text.length),
        (text.selection.max - WORDS_START.length).coerceIn(0, lyrics.text.length),
    )

    /** Whether the field holds no words and its caret stands after [WORDS_START], where Backspace joins the line. */
    val isEmptyAtStart get() = lyrics.text.isEmpty() && text.selection == TextRange(WORDS_START.length)

    /** Whether the field has had the focus, so that the first report of none, as it is placed, ends nothing. */
    var hasBeenFocused = false

    /** The run of typing the field goes on with ([TypingRun]), one undo step across the pending line written by it. */
    private var run: TypingRun? = null

    /** Where typing stands in the line since the last change, null where none was made yet. */
    private var place: ChordProTypingPlace? = null

    private val unread = mutableListOf<String>()
    private var isEdited = false

    /**
     * Whether lines were pasted into the field: handed over once, since the paste ends the typing, and a text input
     * may hand the field the same commit again before the field is gone.
     */
    private var isPasted = false

    /** Follows the draft's line ([draft]): the line as typed where its words are those typed, else as written there. */
    fun follow(draft: ChordProLine.Lyrics) {
        val written = withMarksAsWords(draft)
        when {
            written.text == lyrics.text -> {
                lyrics = written
                unread.clear()
            }
            written.text in unread -> Unit
            else -> {
                // Another edit (an undo, a chord moved) wrote the line; the next letter typed starts a step of its own.
                lyrics = written
                text.edit {
                    val selection = TextRange(selection.start - WORDS_START.length, selection.end - WORDS_START.length)
                    replace(0, length, WORDS_START + written.text)
                    this.selection = fieldSelectionOf(selection, written.text.length)
                }
                unread.clear()
                run = null
                place = null
            }
        }
    }

    /**
     * Takes a change typed into the field ([buffer]) and hands it to [typing] as one change of its line: the words typed (a
     * run of typing one undo step), every word taken from a line left with no chord, a line break typed, or Backspace at the
     * start. A name typed in brackets becomes the chord [chordOf] reads in it ([ChordProTypedEdit]), an undo step of its
     * own where its letters were words already, which undoing it gives back; other brackets are left out, the words in them
     * kept, and so is [WORDS_START], which would be written into the file unseen; a no-break space is written as a space,
     * as the field's words are wrapped and padded at spaces.
     */
    fun change(buffer: TextFieldBuffer, typing: LineTyping, chordOf: (name: String) -> String?) {
        val content = buffer.asCharSequence().toString()
        val start = content.indexOf(WORDS_START)
        val words = if (start < 0) content else content.removeRange(start, start + WORDS_START.length)
        val old = lyrics.text
        if (start < 0 && words == old) {
            // Only Backspace from a caret right after it takes that character alone; a forward Delete from before it
            // (the caret moved there by Home or an arrow) takes it too, but joins nothing.
            val isBackspace = buffer.originalSelection == TextRange(WORDS_START.length) && buffer.selection == TextRange(0)
            buffer.revertAllChanges()
            if (isBackspace) typing.joined() else buffer.selection = fieldSelectionOf(TextRange(0), old.length)
            return
        }
        val wordsOffsetOf = { offset: Int -> if (start in 0 until offset) offset - WORDS_START.length else offset }
        val selection = TextRange(wordsOffsetOf(buffer.selection.start), wordsOffsetOf(buffer.selection.end))
        if (words == old) {
            if (start != 0) buffer.setWords(words, selection)
            return
        }
        val typed = typedEditOf(old, words, selection.end.coerceIn(0, words.length))
        val written = typed.words.replace("\r\n", "\n").replace('\r', '\n').replace(NO_BREAK_SPACE, ' ').replace(WORDS_START, "")
        val (edit, nextPlace) = ChordProTypedEdit.of(lyrics, typed.start, typed.end, written, place, chordOf)
        if ('\n' in written) {
            buffer.revertAllChanges()
            place = null
            // Lines pasted are read as the Text pane reads a paste, a song's worth of them going into sections; a line
            // break typed, or one line pasted with one, is a line break.
            when {
                written.lineSequence().count { it.isNotBlank() } < 2 -> typing.broken(edit)
                !isPasted -> {
                    isPasted = true
                    typing.pasted(written)
                }
            }
            return
        }
        place = nextPlace
        if (typed.words.isNotEmpty() && edit.words.isEmpty() && edit.chords.isEmpty()) {
            // What writes nothing takes nothing either: the words selected are there until what follows a bracket typed
            // over them takes their place, so a line is never emptied in between.
            buffer.revertAllChanges()
            return
        }
        if (!isEdited) {
            isEdited = true
            println("Visual line edited")
        }
        val isChordOfWritten = edit.start < typed.start
        run = if (isChordOfWritten) null else TypingRun.of(run, TypedEdit(edit.start, edit.end, edit.words))
        lyrics = ChordProLyricWords.lyricsEdited(lyrics, edit)
        // A line of nothing but spaces would be a blank one in the text, which ends a paragraph.
        val isEmptied = lyrics.text.isBlank() && lyrics.chords.isEmpty()
        unread += if (isEmptied) "" else lyrics.text
        if (isEmptied) typing.emptied(run) else typing.edited(edit, run)
        when {
            lyrics.text != words -> buffer.setWords(lyrics.text, TextRange(edit.caret))
            start != 0 -> buffer.setWords(lyrics.text, selection)
        }
    }

    /**
     * Takes a change typed into the field ([buffer]) after typing went on in another line, whose field is not there yet:
     * all that was typed since handed to [onTyped], at every change. It stays in this field meanwhile, since a touch
     * keyboard goes on with the word it is composing only where that word still stands, and writes it whole again where
     * it was taken out.
     */
    fun typedAhead(buffer: TextFieldBuffer, onTyped: (String) -> Unit) {
        val words = buffer.asCharSequence().toString().replaceFirst(WORDS_START, "")
        onTyped(typedEditOf(lyrics.text, words, (buffer.selection.end - WORDS_START.length).coerceIn(0, words.length)).words)
    }

    private fun TextFieldBuffer.setWords(words: String, selection: TextRange) {
        replace(0, length, WORDS_START + words)
        this.selection = fieldSelectionOf(selection, words.length)
    }

    companion object {

        /** What stands before the words in the field: a zero width space, which takes no room in any script. */
        const val WORDS_START = "​"

        private const val NO_BREAK_SPACE = '\u00A0'

        /** The field's selection of [selection] in words [length] long, never before [WORDS_START]. */
        private fun fieldSelectionOf(selection: TextRange, length: Int) = TextRange(
            selection.start.coerceIn(0, length) + WORDS_START.length,
            selection.end.coerceIn(0, length) + WORDS_START.length,
        )
    }
}

/** What a line of the Visual pane does with what is typed into its field ([VisualLineFieldState.change]). */
internal interface LineTyping {

    /** The line edited, one undo step with the edits of [run], or one of its own. */
    fun edited(edit: ChordProLyricEdit, run: TypingRun?)

    /** Every word of a line with no chord taken, or all but spaces, the last of them as part of [run]. */
    fun emptied(run: TypingRun?)

    /** A line break typed (Enter, or one line pasted with one): the words of [edit] hold it, the field's words left as they were. */
    fun broken(edit: ChordProLyricEdit)

    /** Several lines pasted ([text]), the field's words left as they were. */
    fun pasted(text: String)

    /** Backspace at the start of the words. */
    fun joined()
}
