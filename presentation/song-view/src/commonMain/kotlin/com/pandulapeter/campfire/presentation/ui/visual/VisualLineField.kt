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
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricWords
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
 */
@Stable
internal class VisualLineFieldState(written: ChordProLine.Lyrics, caret: Int) {

    var lyrics by mutableStateOf(written)
        private set

    val text = TextFieldState(WORDS_START + written.text, fieldSelectionOf(TextRange(caret), written.text.length))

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

    /** Where in the words a bracket was typed that none has closed yet: what follows it may be a chord's name. */
    private var bracketAt: Int? = null

    /** Where a chord was just typed, so that the words typed next go after it. */
    private var chordTypedAt: Int? = null

    private val unread = mutableListOf<String>()
    private var isEdited = false

    /**
     * Whether lines were pasted into the field: handed over once, since the paste ends the typing, and a text input
     * may hand the field the same commit again before the field is gone.
     */
    private var isPasted = false

    /** Follows the draft's line ([written]): the line as typed where its words are those typed, else as written there. */
    fun follow(written: ChordProLine.Lyrics) {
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
                bracketAt = null
                chordTypedAt = null
            }
        }
    }

    /**
     * Takes a change typed into the field ([buffer]) and hands it to [typing]: the words typed (a run of typing one undo
     * step), every word taken from a line left with no chord, a line break typed, or Backspace at the start. A name
     * typed in brackets becomes the chord [chordOf] reads in it; other brackets are left out, the words in them kept, and so
     * is [WORDS_START], which would be written into the file unseen; a no-break space is written as a space, as the field's
     * words are wrapped and padded at spaces.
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
        val edit = typedEditOf(old, words, selection.end.coerceIn(0, words.length))
        val written = edit.words.replace("\r\n", "\n").replace('\r', '\n').replace(NO_BREAK_SPACE, ' ')
        val typed = written.filter { it !in LEFT_OUT }
        if (typed.isEmpty() && edit.start == edit.end && written.none { it == '[' || it == ']' }) {
            buffer.revertAllChanges()
            return
        }
        if ('\n' in typed) {
            buffer.revertAllChanges()
            // Lines pasted are read as the Text pane reads a paste, a song's worth of them going into sections; a line
            // break typed, or one line pasted with one, is a line break.
            when {
                typed.lineSequence().count { it.isNotBlank() } < 2 -> typing.broken(TypedEdit(edit.start, edit.end, typed))
                !isPasted -> {
                    isPasted = true
                    // Unfiltered, since a paste may be ChordPro, whose brackets are chords.
                    typing.pasted(written)
                }
            }
            return
        }
        if (!isEdited) {
            isEdited = true
            println("Visual line edited")
        }
        val merge = TypingRun.of(run, TypedEdit(edit.start, edit.end, typed)).also { run = it }
        val caret = write(edit.copy(words = written), merge, typing, chordOf)
        when {
            lyrics.text == old -> buffer.revertAllChanges()
            typed != edit.words -> buffer.setWords(lyrics.text, TextRange(caret))
            start != 0 -> buffer.setWords(lyrics.text, selection)
        }
    }

    /**
     * Writes [edit], its words as typed, a stretch between two brackets at a time, each bracket closed around a chord's
     * name making the chord: where the caret then stands. The chord is an undo step of its own after a name typed letter
     * by letter, which undoing it gives back, and part of [run] where it came whole (a line pasted).
     */
    private fun write(edit: TypedEdit, run: TypingRun, typing: LineTyping, chordOf: (name: String) -> String?): Int {
        var start = edit.start
        var end = edit.end
        if (bracketAt?.let { start < it } == true) bracketAt = null
        val writeStretch = { words: String ->
            val typed = words.filter { it !in LEFT_OUT }
            if (typed.isNotEmpty() || end > start) {
                writeWords(TypedEdit(start, end, typed, isAfterChords = start == end && start == chordTypedAt), run, typing)
                start += typed.length
                end = start
            }
        }
        var next = 0
        edit.words.forEachIndexed { index, character ->
            if (character != '[' && character != ']') return@forEachIndexed
            writeStretch(edit.words.substring(next, index))
            next = index + 1
            if (character == '[') {
                bracketAt = start
            } else {
                start = closeBracket(start, run.takeIf { edit.words.length > 1 }, typing, chordOf)
                end = start
            }
        }
        writeStretch(edit.words.substring(next))
        return start
    }

    private fun writeWords(edit: TypedEdit, run: TypingRun, typing: LineTyping) {
        chordTypedAt = null
        lyrics = ChordProLyricWords.lyricsEdited(lyrics, edit.start, edit.end, edit.words, edit.isAfterChords)
        unread += lyrics.text
        if (lyrics.text.isEmpty() && lyrics.chords.isEmpty()) typing.emptied(run) else typing.edited(edit, run)
    }

    /** Makes the words from the open bracket until [end] the chord they name, if they do: where the caret then stands. */
    private fun closeBracket(end: Int, run: TypingRun?, typing: LineTyping, chordOf: (name: String) -> String?): Int {
        val start = bracketAt?.takeIf { it < end } ?: return end
        bracketAt = null
        val name = chordOf(lyrics.text.substring(start, end)) ?: return end
        val rest = ChordProLyricWords.lyricsEdited(lyrics, start, end, "")
        val (before, after) = rest.chords.partition { it.position <= start }
        lyrics = rest.copy(chords = before + ChordProLine.Lyrics.Chord(position = start, name = name, isAnnotation = false) + after)
        unread += lyrics.text
        chordTypedAt = start
        if (run == null) this.run = null
        typing.chordTyped(TypedEdit(start, end, ""), name, run)
        return start
    }

    /**
     * Takes a change typed into the field ([buffer]) after typing went on in another line, whose field is not there yet:
     * what it adds handed to [onTyped], the words left as they are.
     */
    fun typedAhead(buffer: TextFieldBuffer, onTyped: (String) -> Unit) {
        val words = buffer.asCharSequence().toString().replaceFirst(WORDS_START, "")
        val added = typedEditOf(lyrics.text, words, (buffer.selection.end - WORDS_START.length).coerceIn(0, words.length)).words
        buffer.revertAllChanges()
        if (added.isNotEmpty()) onTyped(added)
    }

    private fun TextFieldBuffer.setWords(words: String, selection: TextRange) {
        replace(0, length, WORDS_START + words)
        this.selection = fieldSelectionOf(selection, words.length)
    }

    companion object {

        /** What stands before the words in the field: a zero width space, which takes no room in any script. */
        const val WORDS_START = "​"

        /** What typing never writes: the brackets that would make a chord, and [WORDS_START]. */
        private val LEFT_OUT = setOf('[', ']', WORDS_START.single())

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

    /** The words from [TypedEdit.start] until [TypedEdit.end] replaced by [TypedEdit.words], one undo step with the edits of [run]. */
    fun edited(edit: TypedEdit, run: TypingRun)

    /** The words of [letters] made the chord [name], one undo step with the edits of [run], or one of its own. */
    fun chordTyped(letters: TypedEdit, name: String, run: TypingRun?)

    /** Every word of a line with no chord taken, the last of them as part of [run]. */
    fun emptied(run: TypingRun)

    /** A line break typed (Enter, or one line pasted with one): [TypedEdit.words] holds it, the field's words left as they were. */
    fun broken(edit: TypedEdit)

    /** Several lines pasted ([text]), the field's words left as they were. */
    fun pasted(text: String)

    /** Backspace at the start of the words. */
    fun joined()
}
