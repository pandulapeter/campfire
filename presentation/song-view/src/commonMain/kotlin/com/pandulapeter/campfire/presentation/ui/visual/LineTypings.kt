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

import com.pandulapeter.campfire.chordpro.grid.SongBlockLine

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
    private val words: () -> String,
) : LineTyping {

    private val current: LineTyping?
        get() {
            editing.pendingNow?.let { return PendingLineTyping(editing, actions, endTyping, it, lineAboveOf(readLines(), place.at), words) }
            val written = editing.lineNow ?: return null
            val drawn = line?.takeIf { it.line == written }
            return WrittenLineTyping(
                editing = editing,
                actions = actions,
                endTyping = endTyping,
                place = place,
                line = drawn ?: SongBlockLine(line = written, lyrics = null),
                joinedTo = drawn?.let { joinedLineOf(readLines(), place.at) },
                words = words,
            )
        }

    override fun edited(edit: TypedEdit, run: TypingRun) = current?.edited(edit, run) ?: Unit

    override fun chordTyped(letters: TypedEdit, name: String, run: TypingRun?) = current?.chordTyped(letters, name, run) ?: Unit

    override fun emptied(run: TypingRun) = current?.emptied(run) ?: Unit

    override fun broken(edit: TypedEdit) = current?.broken(edit) ?: Unit

    override fun pasted(text: String) = current?.pasted(text) ?: Unit

    override fun joined() = current?.joined() ?: Unit
}

/**
 * What a written line of the Visual pane, [line] at [place] among its part's lines, does with what is typed into it: the
 * words written; every word of a line with no chord taken removing it, typing going on in a pending line at its place
 * ([VisualLineEditing.lineEmptied]); Enter at the end of its words starting a pending line after it, at their start
 * (where there are any) one before it, anywhere else splitting it; several lines pasted going after it, typing ending;
 * and Backspace at the start joining it to [joinedTo] ([joinedLineOf]). [words] are the words as typed, which the draft may not hold yet.
 */
internal class WrittenLineTyping(
    private val editing: PartLineEditing,
    private val actions: VisualLineActions,
    private val endTyping: () -> Unit,
    private val place: LinePlace,
    private val line: SongBlockLine,
    private val joinedTo: SongBlockLine?,
    private val words: () -> String,
) : LineTyping {

    override fun edited(edit: TypedEdit, run: TypingRun) = actions.onWordsEdited(line.line, edit, run)

    override fun chordTyped(letters: TypedEdit, name: String, run: TypingRun?) = actions.typed.onChordTyped(line.line, letters, name, run)

    override fun emptied(run: TypingRun) {
        if (!editing.lineEmptied { actions.onLineRemoved(place, run) }) endTyping()
    }

    override fun broken(edit: TypedEdit) {
        val length = words().length
        when {
            edit.words == "\n" && edit.start == edit.end && edit.start == length -> editing.startPending(PendingLine(place.block, before = line.lastLine + 1))
            edit.words == "\n" && edit.start == edit.end && edit.start == 0 -> editing.startPending(PendingLine(place.block, before = line.line))
            else -> {
                actions.onWordsEdited(line.line, edit, null)
                editing.start(line.line + edit.words.count { it == '\n' }, edit.words.substringAfterLast('\n').length)
            }
        }
    }

    override fun pasted(text: String) {
        endTyping()
        actions.onLyricsPasted(PendingLine(place.block, before = line.lastLine + 1), text)
    }

    override fun joined() {
        val above = joinedTo ?: return
        actions.onLineJoined(line.line)
        editing.start(above.line, above.lyrics?.text?.length ?: 0)
    }
}

/**
 * What a pending line of the Visual pane at [place] does with what is typed into it ([VisualLineEditing.pendingTyped]): its
 * first words written as a line, typing going on in it; Enter with nothing typed ending typing; several lines pasted
 * going in its place, typing ending; and Backspace at the start
 * going to [lineAbove] ([lineAboveOf]), else ending typing. [words] are the words typed so far.
 */
internal class PendingLineTyping(
    private val editing: PartLineEditing,
    private val actions: VisualLineActions,
    private val endTyping: () -> Unit,
    private val place: PendingLine,
    private val lineAbove: SongBlockLine?,
    private val words: () -> String,
) : LineTyping {

    override fun edited(edit: TypedEdit, run: TypingRun) = write(words(), run)

    /** The letters a chord is typed as have written the line already. */
    override fun chordTyped(letters: TypedEdit, name: String, run: TypingRun?) = Unit

    override fun emptied(run: TypingRun) = Unit

    override fun broken(edit: TypedEdit) {
        val typed = words().replaceRange(edit.start, edit.end, edit.words)
        if (typed.isBlank()) endTyping() else write(typed, run = null)
    }

    override fun pasted(text: String) {
        endTyping()
        actions.onLyricsPasted(place, text)
    }

    override fun joined() {
        if (!editing.pendingJoined(lineAbove)) endTyping()
    }

    private fun write(typed: String, run: TypingRun?) = editing.pendingTyped(typed) { place, lines ->
        actions.onLinesAdded(place, lines, run)?.also { written ->
            // A line is added without the spaces at its end, which a keyboard committing a word with the space after it
            // has the next word follow.
            val line = lines.singleOrNull() ?: return@also
            val end = line.trimEnd().length
            if (end < line.length) actions.onWordsEdited(written, TypedEdit(end, end, line.substring(end)), run)
        }
    }
}
