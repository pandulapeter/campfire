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

import com.pandulapeter.campfire.chordpro.edit.ChordProLyricEdit
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricWords
import com.pandulapeter.campfire.chordpro.grid.SongBlockLine
import com.pandulapeter.campfire.chordpro.model.ChordProLine

/**
 * What the line of the Visual pane at [place] among its part's lines ([readLines]), drawn as [line] (null while it is not
 * yet written), does with what is typed into it, told by what [editing] types into now rather than by what is drawn: the
 * letters a text expander or a keyboard commits between two frames reach a line its first letter has just written, or
 * its last one taken has just left pending, before it is drawn as one.
 */
internal class CurrentLineTyping(
    private val editing: PartLineEditing,
    private val actions: VisualLineActions,
    private val endTyping: () -> Unit,
    private val place: LinePlace,
    private val line: SongBlockLine?,
    private val readLines: () -> List<SongBlockLine>,
    private val lyrics: () -> ChordProLine.Lyrics,
) : LineTyping {

    private val current: LineTyping?
        get() {
            editing.pendingNow?.let { return PendingLineTyping(editing, actions, endTyping, it, lineAboveOf(readLines(), place.at), lyrics) }
            val written = editing.lineNow ?: return null
            val drawn = line?.takeIf { it.line == written }
            return WrittenLineTyping(
                editing = editing,
                actions = actions,
                endTyping = endTyping,
                place = place,
                line = drawn ?: SongBlockLine(line = written, lyrics = null),
                joinedTo = drawn?.let { joinedLineOf(readLines(), place.at) },
                lyrics = lyrics,
            )
        }

    override fun edited(edit: ChordProLyricEdit, run: TypingRun?) = current?.edited(edit, run) ?: Unit

    override fun emptied(run: TypingRun?) = current?.emptied(run) ?: Unit

    override fun broken(edit: ChordProLyricEdit) = current?.broken(edit) ?: Unit

    override fun pasted(text: String) = current?.pasted(text) ?: Unit

    override fun joined() = current?.joined() ?: Unit
}

/**
 * What a written line of the Visual pane, [line] at [place] among its part's lines, does with what is typed into it: the
 * words written; every word of a line with no chord taken removing it, typing going on in a pending line at its place
 * ([VisualLineEditing.lineEmptied]); Enter at the end of its words and chords starting a pending line after it (with what was
 * pasted before it written first), at their start (where there are any) one before it, anywhere else splitting it;
 * several lines pasted going after it, typing ending; and Backspace at the start joining it to [joinedTo] ([joinedLineOf]). [lyrics] is the line as typed, which the draft may not hold yet.
 */
internal class WrittenLineTyping(
    private val editing: PartLineEditing,
    private val actions: VisualLineActions,
    private val endTyping: () -> Unit,
    private val place: LinePlace,
    private val line: SongBlockLine,
    private val joinedTo: SongBlockLine?,
    private val lyrics: () -> ChordProLine.Lyrics,
) : LineTyping {

    override fun edited(edit: ChordProLyricEdit, run: TypingRun?) {
        val _ = actions.onWordsEdited(line.line, edit, run)
    }

    override fun emptied(run: TypingRun?) {
        if (!editing.lineEmptied { actions.onLineRemoved(place, run) }) endTyping()
    }

    override fun broken(edit: ChordProLyricEdit) {
        val typed = lyrics()
        val isBreakLast = edit.words.indexOf('\n') == edit.words.lastIndex && edit.chords.none { it.position == edit.words.length }
        val isBeforeChord = edit.chordsBefore?.let { before -> before < typed.chords.count { !it.isMark } } == true
        when {
            isBreakLast && typed.isEndedAt(edit.end) && !isBeforeChord -> {
                val unbroken = edit.copy(words = edit.words.dropLast(1))
                val left = ChordProLyricWords.lyricsEdited(typed, unbroken)
                when {
                    unbroken.isEmpty -> editing.startPending(PendingLine(place.block, before = line.lastLine + 1))
                    left.isEmptied() -> emptied(run = null)
                    else -> {
                        val _ = actions.onWordsEdited(line.line, unbroken, null)
                        // The edit has written a continued line on one.
                        editing.startPending(PendingLine(place.block, before = line.line + 1))
                    }
                }
            }
            isBreakLast && edit.words.length == 1 && edit.end == 0 -> editing.startPending(PendingLine(place.block, before = line.line))
            else -> {
                val last = actions.onWordsEdited(line.line, edit, null) ?: return
                editing.start(last, edit.words.substringAfterLast('\n').length)
            }
        }
    }

    /** Whether nothing but spaces stands after [position], as a keyboard leaves one after a word it completes: a line of those alone would be a blank one. */
    private fun ChordProLine.Lyrics.isEndedAt(position: Int) =
        position == text.length || text.substring(position).isBlank() && pictures.none { it.position >= position }

    override fun pasted(text: String) {
        endTyping()
        actions.onLyricsPasted(PendingLine(place.block, before = line.lastLine + 1), text)
    }

    override fun joined() {
        val above = joinedTo ?: return
        val joined = actions.onLineJoined(line.line) ?: return
        // Between the chords of the two lines, so that the space the join may want goes before the joined words' own chord.
        editing.start(joined, caret = above.lyrics?.text?.length ?: 0, caretChords = above.lyrics?.chords?.size ?: 0)
    }
}

/**
 * What a pending line of the Visual pane at [place] does with what is typed into it ([VisualLineEditing.pendingTyped]): its
 * first words written as a line, typing going on in it; Enter with nothing typed ending typing; several lines pasted
 * going in its place, typing ending; and Backspace at the start
 * going to [lineAbove] ([lineAboveOf]), else ending typing. [lyrics] is the line typed so far.
 */
internal class PendingLineTyping(
    private val editing: PartLineEditing,
    private val actions: VisualLineActions,
    private val endTyping: () -> Unit,
    private val place: PendingLine,
    private val lineAbove: SongBlockLine?,
    private val lyrics: () -> ChordProLine.Lyrics,
) : LineTyping {

    override fun edited(edit: ChordProLyricEdit, run: TypingRun?) = write(lyrics(), run)

    override fun emptied(run: TypingRun?) = Unit

    override fun broken(edit: ChordProLyricEdit) {
        val typed = ChordProLyricWords.lyricsEdited(lyrics(), edit)
        if (typed.isEmptied()) endTyping() else write(typed, run = null)
    }

    override fun pasted(text: String) {
        endTyping()
        actions.onLyricsPasted(place, text)
    }

    override fun joined() {
        if (!editing.pendingJoined(lineAbove)) endTyping()
    }

    private fun write(typed: ChordProLine.Lyrics, run: TypingRun?) {
        val chords = typed.chords.map { ChordProLyricEdit.Chord(position = it.position, name = it.name) }
        editing.pendingTyped(typed.text, ChordProLyricWords.written(typed.text, chords)) { place, lines ->
            actions.onLinesAdded(place, lines, run)?.also { written ->
                // A line is added without the spaces at its end, which a keyboard committing a word with the space after it
                // has the next word follow.
                val line = lines.singleOrNull() ?: return@also
                val end = typed.text.length - (line.length - line.trimEnd().length)
                if (end < typed.text.length) {
                    val _ = actions.onWordsEdited(written, ChordProLyricEdit(end, end, typed.text.substring(end), chordsBefore = chords.size), run)
                }
            }
        }
    }
}

/** Whether nothing is left of the line but blanks: a picture among its words is still there once they are all taken. */
internal fun ChordProLine.Lyrics.isEmptied() = text.isBlank() && chords.isEmpty() && pictures.isEmpty()
