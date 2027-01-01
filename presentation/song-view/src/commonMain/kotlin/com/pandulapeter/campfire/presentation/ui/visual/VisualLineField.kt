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
import com.pandulapeter.campfire.presentation.ui.songView.CHORD_STAND_IN
import com.pandulapeter.campfire.presentation.ui.songView.withChordStandIns

/**
 * The words of a line of the Visual pane typed into in place: the line as typed ([lyrics], its chords moved with its
 * letters by `ChordProLyricWords`) and the field's [text], which holds [WORDS_START] before the words.
 *
 * That character is how Backspace at the line's start is heard: a field has nothing to take there, and a touch keyboard
 * sends no key for a Backspace that takes nothing, but one that takes the character is a change like any other. It is
 * never drawn (`LyricLineFieldWords`), and put back before the words whatever took or moved it.
 *
 * A field is never rewritten while a keyboard composes in it (a letter waiting for its accent, a word it may still
 * correct): the keyboard, and the browser above all, goes on by the places of the text it wrote, and would write every
 * further letter beside the last. So what the field holds may differ from the line for that long, the words composed
 * standing before [WORDS_START] or in its place (a browser's own caret goes there), or a chord taken with the words they
 * replaced: what is typed is read against what the field was left with ([shown]), and [settle] puts the field right after.
 *
 * The line as typed is what is drawn, not the draft's, which comes back a frame or more later: a text written by typing
 * and still on its way ([unread]) is not taken for a change from elsewhere ([follow]), which would put back what was
 * typed since.
 *
 * A chord row's marks are words here, the line being one a letter typed may make a chord row (`[G]` followed by `-`) and
 * the next make words again.
 *
 * Where the chords are drawn among the words ([areChordsInline]) the field holds a [CHORD_STAND_IN] for each, so the caret
 * stands on one side of a chord or the other, and what is typed goes there. Taking one takes no chord, as no letters taken
 * do: it is put back and the caret passes it.
 */
@Stable
internal class VisualLineFieldState(written: ChordProLine.Lyrics, caret: Int, private val areChordsInline: Boolean = false, caretChords: Int? = null) {

    var lyrics by mutableStateOf(withMarksAsWords(written))
        private set

    /** The line as the field holds it after [WORDS_START]. */
    private val held get() = heldOf(lyrics)

    /**
     * A line selected at a chord is typed into after it, next to the word the chord is played on, unless said otherwise
     * ([VisualLineEditing.caretChords]).
     */
    val text = TextFieldState(WORDS_START + held, fieldSelectionOf(TextRange(caretChords?.takeIf { areChordsInline }?.plus(caret) ?: heldOffsetOf(lyrics, caret)), held.length))

    /** Where the caret stands in the words as typed: the start of the selection, [WORDS_START] left out. */
    val caret get() = wordsOffsetOf(text.selection.start)

    /** What is selected of the words as typed, [WORDS_START] left out: collapsed at the [caret] where nothing is. */
    val selection get() = TextRange(
        wordsOffsetOf(text.selection.min),
        wordsOffsetOf(text.selection.max),
    )

    /** Whether the field holds no words and its caret stands after [WORDS_START], where Backspace joins the line. */
    val isEmptyAtStart get() = lyrics.text.isEmpty() && text.selection == TextRange(WORDS_START.length)

    /** Whether the field has had the focus, so that the first report of none, as it is placed, ends nothing. */
    var hasBeenFocused = false

    /** The run of typing the field goes on with ([TypingRun]), one undo step across the pending line written by it. */
    private var run: TypingRun? = null

    /** Where typing stands in the line since the last change, null where none was made yet. */
    private var place: ChordProTypingPlace? = null

    /** The pair of brackets among the words whose inside was last typed into, the caret in it since ([pairLeft]). */
    private var pair: TextRange? = null

    private val unread = mutableListOf<String>()
    private var isEdited = false

    /** The words as the field was left with them, [WORDS_START] left out: what is [held], but for a composition's time. */
    private var shown = held

    /** Where the caret goes in what is [held] once the field is put right, if it stands where typing left it until then. */
    private var settling: Settling? = null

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
                val old = held
                val caret = caret
                val selection = selectionInHeld()
                lyrics = written
                // A chord moved, added, or taken away moves its stand-in; the caret stays by its letters, after a chord added there.
                if (held != old) text.edit { setWords(held, if (selection.collapsed) TextRange(heldOffsetOf(lyrics, caret)) else selection) }
                unread.clear()
            }
            written.text in unread -> Unit
            else -> {
                // Another edit (an undo, a chord moved) wrote the line; the next letter typed starts a step of its own.
                val old = held
                val selection = selectionInHeld()
                lyrics = written
                text.edit { setWords(held, followedSelection(old, held, selection)) }
                unread.clear()
                run = null
                place = null
                pair = null
            }
        }
    }

    /**
     * Puts the field right: the words as they are [held], after [WORDS_START], unless a keyboard is composing in it with the
     * caret where it left it (a caret moved since is the user's, and the keyboard takes up what stands there anew), and
     * whatever is composed, a selection reaching before them, where Home, an arrow, or a press at the line's start leaves it, back to
     * their start: what is drawn there stands for [WORDS_START] too, so the field selects it along, and a Backspace or a
     * Delete would then take it alone and do nothing.
     */
    fun settle() {
        if (!text.text.contentEquals(WORDS_START + held)) {
            val typed = settling?.takeIf { it.from == text.selection }
            if (typed != null && text.composition != null) return
            val selection = typed?.to ?: selectionInHeld()
            text.edit { setWords(held, selection) }
        } else if (text.selection.min < WORDS_START.length) {
            text.edit { selection = TextRange(selection.start.coerceAtLeast(WORDS_START.length), selection.end.coerceAtLeast(WORDS_START.length)) }
        }
    }

    /**
     * Takes a change typed into the field ([buffer]) and hands it to [typing] as one change of its line: the words typed (a
     * run of typing one undo step), every word taken from a line left with no chord, a line break typed, or Backspace at the
     * start. A name typed in brackets becomes the chord [chordOf] reads in it ([ChordProTypedEdit]), an undo step of its
     * own where its letters were words already, which undoing it gives back; any other bracket is one of the words.
     * [WORDS_START] is left out, which would be written into the file unseen; a no-break space is written as a space,
     * as the field's words are wrapped and padded at spaces.
     */
    fun change(buffer: TextFieldBuffer, typing: LineTyping, chordOf: (name: String) -> String?) {
        val content = buffer.asCharSequence().toString()
        val words = content.replaceFirst(WORDS_START, "")
        val old = held
        if (WORDS_START !in content && WORDS_START in buffer.originalText && words == shown && buffer.selection == TextRange(0)) {
            // Only Backspace from a caret right after it takes that character alone; a forward Delete from before it
            // (the caret moved there by Home or an arrow) takes it too, but joins nothing. iOS takes it in two edits, first
            // selecting what its Backspace is to take, so a selection of that character is Backspace's as well.
            val isBackspace = buffer.originalSelection.max == WORDS_START.length && buffer.selection == TextRange(0)
            buffer.revertAllChanges()
            buffer.selection = fieldSelectionOf(TextRange(0), old.length)
            if (isBackspace) typing.joined()
            return
        }
        if (words == shown) return
        val selection = TextRange(shownOffsetOf(content, buffer.selection.start), shownOffsetOf(content, buffer.selection.end))
        val shownEdit = typedEditOf(shown, words, selection.end.coerceIn(0, words.length))
        // Not where a word is corrected in its middle, or a letter typed over itself and a chord.
        val isCaretAfterTyped = selection == TextRange(shownEdit.start + shownEdit.words.length)
        val taken = heldEditOf(shownEdit)
        val typed = TypedEdit(start = wordsBefore(taken.start), end = wordsBefore(taken.end), words = taken.words)
        val written = typed.words.replace("\r\n", "\n").replace('\r', '\n').replace(NO_BREAK_SPACE, ' ').replace(WORDS_START, "").replace(CHORD_STAND_IN.toString(), "")
        if (written.isEmpty() && typed.start == typed.end) {
            // Nothing but chords' stand-ins: the caret passes them, onwards where they were taken from before them.
            val isForward = buffer.originalSelection == TextRange(taken.start + WORDS_START.length)
            buffer.write(words, if (isCaretAfterTyped) TextRange(if (isForward) taken.end else taken.start) else null)
            return
        }
        // The field itself says which chords the caret stands after where it holds them.
        val from = when {
            areChordsInline -> ChordProTypingPlace(position = typed.start, chordsBefore = taken.start - typed.start)
            // The first words of a line of chords alone are sung from the chord the caret stands at, never before it.
            lyrics.text.isBlank() && lyrics.chords.isNotEmpty() && '\n' !in written ->
                ChordProTypingPlace(position = typed.start, chordsBefore = lyrics.chords.count { it.position <= typed.start })
            else -> place
        }
        val (edit, nextPlace) = ChordProTypedEdit.of(lyrics, typed.start, typed.end, written, from, chordOf)
        if ('\n' in written) {
            buffer.revertAllChanges()
            place = null
            pair = null
            // Lines pasted are read as the Text pane reads a paste, a song's worth of them going into sections; a line
            // break typed, or one line pasted with one, is a line break.
            when {
                // With the chords over the words the caret has no side of one after the last word, so Enter there leaves it.
                written.lineSequence().count { it.isNotBlank() } < 2 ->
                    typing.broken(if (!areChordsInline && written == "\n" && typed.end == lyrics.text.length) edit.copy(chordsBefore = null) else edit)
                !isPasted -> {
                    isPasted = true
                    typing.pasted(written)
                }
            }
            return
        }
        place = nextPlace
        if (!isEdited) {
            isEdited = true
            println("Visual line edited")
        }
        val isChordOfWritten = edit.start < typed.start || edit.end > typed.end
        run = if (isChordOfWritten) null else TypingRun.of(run, TypedEdit(edit.start, edit.end, edit.words))
        lyrics = ChordProLyricWords.lyricsEdited(lyrics, edit)
        pair = pairAround(lyrics.text, nextPlace.position)
        // A line of nothing but spaces would be a blank one in the text, which ends a paragraph.
        val isEmptied = lyrics.isEmptied()
        unread += if (isEmptied) "" else lyrics.text
        if (isEmptied) typing.emptied(run) else typing.edited(edit, run)
        buffer.write(words, if (held == words) selection else if (isCaretAfterTyped) TextRange(edit.caret + if (areChordsInline) nextPlace.chordsBefore else 0) else null)
    }

    /**
     * Makes the chord [chordOf] reads in the pair of brackets last typed into, as typing its closing one again would, once
     * the caret has left it or the typing ends ([isEnding]): what is in it is a name still being typed until then, `[A]` on
     * its way to `[Am7]`. An undo step of its own, which gives the letters back. Typing goes on after
     * the chord, or before it where the caret left the pair on that side.
     */
    fun pairLeft(typing: LineTyping, chordOf: (name: String) -> String?, isEnding: Boolean = false) {
        val left = pair ?: return
        val selected = selection
        // What is selected, the brackets perhaps among it, is about to be taken or replaced as it stands.
        if (!isEnding && (text.composition != null || !selected.collapsed || selected.start in left.start + 1..<left.end)) return
        pair = null
        val (edit, nextPlace) = ChordProTypedEdit.of(lyrics, left.end - 1, left.end, typed = "]", place = null, chordOf = chordOf)
        if (edit.chords.isEmpty()) return
        println("Visual chord made of the brackets left")
        val heldBefore = selectionInHeld()
        run = null
        place = nextPlace.takeIf { selected.start in left.start + 1..left.end }
        lyrics = ChordProLyricWords.lyricsEdited(lyrics, edit)
        unread += lyrics.text
        typing.edited(edit, run = null)
        val moved = { offset: Int, heldOffset: Int ->
            // The chords the field shows before the caret stay before it, the one made with them.
            val chords = if (areChordsInline) maxOf(heldOffset - offset, nextPlace.chordsBefore - 1) + 1 else 0
            if (offset <= left.start) heldOffset else ChordProLyricWords.positionAfterEdit(offset, edit.start, edit.end, edit.words.length) + chords
        }
        text.edit { setWords(held, TextRange(moved(selected.start, heldBefore.start), moved(selected.end, heldBefore.end))) }
    }

    /** Leaves the brackets last typed into as the words they are, for a chord or a place about to be picked by where it stands among them. */
    fun keepPair() {
        pair = null
    }

    /**
     * Takes a change typed into the field ([buffer]) after typing went on in another line, whose field is not there yet:
     * all that was typed since handed to [onTyped], at every change. It stays in this field meanwhile, since a touch
     * keyboard goes on with the word it is composing only where that word still stands, and writes it whole again where
     * it was taken out.
     */
    fun typedAhead(buffer: TextFieldBuffer, onTyped: (String) -> Unit) {
        val content = buffer.asCharSequence().toString()
        val words = content.replaceFirst(WORDS_START, "")
        onTyped(typedEditOf(shown, words, shownOffsetOf(content, buffer.selection.end).coerceIn(0, words.length)).words.replace(CHORD_STAND_IN.toString(), ""))
    }

    private fun heldOf(lyrics: ChordProLine.Lyrics) = if (areChordsInline) lyrics.withChordStandIns() else lyrics.text

    /** Where the character at [position] of the words of [lyrics] is held, after the chords standing before it. */
    private fun heldOffsetOf(lyrics: ChordProLine.Lyrics, position: Int) = if (areChordsInline) position + lyrics.chords.count { it.position <= position } else position

    /** The place in the words of [offset] of the field. */
    private fun wordsOffsetOf(offset: Int) = wordsBefore(heldOfShown(shownOffsetOf(text.text, offset)).coerceIn(0, held.length))

    /**
     * How many characters of the words stand before [offset] of what is [held], told by the chords' places, since the
     * words may hold the stand-in's character themselves.
     */
    private fun wordsBefore(offset: Int) = if (areChordsInline) offset - lyrics.chords.map { it.position }.sorted().withIndex().count { (index, position) -> position + index < offset } else offset

    /** What is selected of what is [held]. */
    private fun selectionInHeld() = TextRange(
        heldOfShown(shownOffsetOf(text.text, text.selection.start)),
        heldOfShown(shownOffsetOf(text.text, text.selection.end)),
    )

    /** The place of [offset] of [content], which the field holds, among its words alone, wherever [WORDS_START] stands. */
    private fun shownOffsetOf(content: CharSequence, offset: Int) = if (content.indexOf(WORDS_START) in 0 until offset) offset - WORDS_START.length else offset

    /**
     * The place in what is [held] of [offset] of what is [shown], the two walked together: they hold the same letters, but for
     * the chords' stand-ins one of them lacks there, and the brackets of a chord typed. Comparing where the two start and end
     * alike would not do, with chords missing on both sides of the letters. What was typed ahead ([typedAhead]) is in the
     * field and never [shown], so a caret after it may be past the end.
     */
    private fun heldOfShown(offset: Int): Int {
        if (shown == held) return offset
        // Which side of a chord that is not shown the caret is on, only the letters typed last can tell.
        settling?.takeIf { it.shownCaret == offset }?.to?.takeIf { it.collapsed }?.let { return it.start }
        var place = 0
        var index = 0
        while (index < minOf(offset, shown.length) && place < held.length) {
            val isSame = shown[index] == held[place] || shown[index] == NO_BREAK_SPACE && held[place] == ' '
            if (isSame || held[place] != CHORD_STAND_IN) index++
            if (isSame || held[place] == CHORD_STAND_IN) place++
        }
        return place
    }

    /** [edit] of what is [shown] as one of what is [held], the chords that are not shown at either end of it left out. */
    private fun heldEditOf(edit: TypedEdit): TypedEdit {
        if (shown == held) return edit
        val chords = if (areChordsInline) lyrics.chords.map { it.position }.sorted().mapIndexed { index, position -> position + index }.toSet() else emptySet()
        var start = heldOfShown(edit.start)
        var end = heldOfShown(edit.end)
        while (start < end && start in chords) start++
        while (start < end && end - 1 in chords) end--
        return TypedEdit(start, end, edit.words)
    }

    /**
     * Leaves the field, which holds [words], with what is [held] and [selection] in it (null where the caret stays by the
     * letters it is at): at once where words were taken alone, else once [settle] finds nothing composed. The field does not say
     * whether it is composing until its change is made, and a composition may begin with whatever is put in, at the caret or
     * over a word anywhere that is taken up again.
     */
    private fun TextFieldBuffer.write(words: String, selection: TextRange?) {
        val isStartFirst = asCharSequence().startsWith(WORDS_START)
        when {
            isStartFirst && words == held -> {
                shown = words
                settling = null
            }
            isStartFirst && selection != null && settling == null && text.composition == null && isTakingAlone -> setWords(held, selection)
            else -> {
                shown = words
                settling = Settling(from = this.selection, shownCaret = shownOffsetOf(asCharSequence(), this.selection.end), to = selection)
            }
        }
    }

    /** Whether the change took words and put none in their place. */
    private val TextFieldBuffer.isTakingAlone get() = (0 until changes.changeCount).all { changes.getRange(it).collapsed }

    private fun TextFieldBuffer.setWords(words: String, selection: TextRange) {
        replace(0, length, WORDS_START + words)
        this.selection = fieldSelectionOf(selection, words.length)
        shown = words
        settling = null
    }

    /** The field's selection as typing left it ([from]), its end in the words [shown], and what it is [to] be in the words as they are held, null where it stays by its letters. */
    private class Settling(val from: TextRange, val shownCaret: Int, val to: TextRange?)

    companion object {

        /** What stands before the words in the field: a zero width space, which takes no room in any script. */
        const val WORDS_START = "​"

        private const val NO_BREAK_SPACE = '\u00A0'

        /** The pair of brackets of [words] that [caret] stands in, with no bracket between them and it, or null. */
        private fun pairAround(words: String, caret: Int): TextRange? {
            val open = words.lastIndexOfAny(BRACKETS, startIndex = caret - 1).takeIf { caret > 0 && it >= 0 && words[it] == '[' } ?: return null
            val close = words.indexOfAny(BRACKETS, startIndex = caret).takeIf { it >= 0 && words[it] == ']' } ?: return null
            return TextRange(open, close + 1)
        }

        private val BRACKETS = charArrayOf('[', ']')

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
