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

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricChords
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricWords
import com.pandulapeter.campfire.chordpro.edit.ChordProRowTokens
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockChords
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockChanges
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockComments
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockItems
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockLines
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockSections
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.chordpro.model.CommentStyle
import com.pandulapeter.campfire.chordpro.grid.SongBlockEdit
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingText
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.visual.LineFormat
import com.pandulapeter.campfire.presentation.ui.visual.PartAddition
import com.pandulapeter.campfire.presentation.ui.visual.LinePlace
import com.pandulapeter.campfire.presentation.ui.visual.PendingLine
import com.pandulapeter.campfire.presentation.ui.visual.onlyItemOf
import com.pandulapeter.campfire.presentation.ui.visual.sourceLinesOf
import com.pandulapeter.campfire.presentation.ui.visual.withLineFormatted

/**
 * An empty lyric section of [environment] labelled [label] after the block [after] (null: before the first), where it
 * stands, for the players [selector] names where its start takes one (`ChordProConditionals.withSelectorOnAdded`).
 */
internal fun LaneEdits.sectionInserted(after: Int?, environment: String, label: String?, selector: String?, breadcrumb: String): Int? =
    blocksAdded(breadcrumb) { current ->
        ChordProBlockSections.withSectionInserted(current, after, environment, label)?.let { it.copy(text = ChordProConditionals.withSelectorOnAdded(current, it.text, selector)) }
    }

/** A `{chorus}` after the block [after]: where it stands among the blocks, null where none was written. */
internal fun LaneEdits.chorusRepeated(after: Int): Int? {
    var added: Int? = null
    changeText { current -> ChordProSongBlocks.withChorusRecalled(current, after).also { if (it != current) added = after + 1 } }
    println(if (added == null) "Visual chorus not repeated" else "Visual chorus repeated")
    return added
}

/**
 * The block [block] cut before its line [line], the rest a section of [environment] labelled [label]: the index in the
 * text written of the line it was cut before, now the new section's first, or null where nothing was cut.
 */
internal fun LaneEdits.sectionSplit(block: Int, line: Int, environment: String, label: String?): Int? {
    var first: Int? = null
    blocksAdded("Visual section split") { current ->
        ChordProBlockSections.withBlockSplit(current, block, line, environment, label)?.also { edit ->
            first = edit.blocks.firstOrNull()?.let { ChordProSongBlocks.blocksOf(edit.text).getOrNull(it) }?.lines?.firstOrNull()?.line
        }
    }
    return first
}

/** The line at [place] deleted, with its words and chords. */
internal fun LaneEdits.lineDeleted(place: LinePlace) {
    println("Visual line removed")
    changeText { current -> ChordProBlockLines.withLineRemoved(current, place.block, place.at)?.text ?: current }
}

/** A copy of the line at [place], its words and chords, written after it: the index of its line in the text, null where none was. */
internal fun LaneEdits.lineDuplicated(place: LinePlace): Int? {
    var copy: Int? = null
    changeText { current ->
        val edit = ChordProBlockLines.withLineDuplicated(current, place.block, place.at)
        copy = edit?.lines?.firstOrNull()
        edit?.text ?: current
    }
    if (copy != null) println("Visual line duplicated")
    return copy
}

/**
 * The line at [place] moved one place up ([isUp]) or down ([ChordProBlockLines.withLineMoved]), one undo step: the index
 * in the text written of its first written line where it moved, null where it could not.
 */
internal fun LaneEdits.lineMoved(place: LinePlace, isUp: Boolean): Int? {
    var moved: Int? = null
    changeText { current ->
        // A line written over several moves written on one, as any edit of it writes it.
        val line = ChordProSongBlocks.blocksOf(current).getOrNull(place.block)?.lines?.getOrNull(place.at)?.line
        val edit = ChordProBlockLines.withLineMoved(line?.let { ChordProLyricWords.withLineUnbroken(current, it) } ?: current, place.block, place.at, isUp)
        moved = edit?.lines?.firstOrNull()
        edit?.text ?: current
    }
    println(if (moved == null) "Visual line not moved: nowhere to go" else "Visual line moved")
    return moved
}

/**
 * The lyric line [line] given [format] over its words from [start] to [end] ([withLineFormatted]), one undo step: the index
 * of the line where it then stands, null where nothing was written.
 */
internal fun LaneEdits.lineFormatted(line: Int, format: LineFormat, start: Int, end: Int): Int? {
    var formatted: Int? = null
    changeLine { current -> withLineFormatted(current, line, format, start, end)?.also { formatted = it.second }?.first ?: current }
    println(
        when {
            formatted == null -> "Visual line not formatted: no words"
            format is LineFormat.Styled -> "Visual line formatted: ${format.style.name.lowercase()}"
            else -> "Visual line coloured: ${(format as LineFormat.Colored).setting.name.lowercase()}"
        },
    )
    return formatted
}

/**
 * The item written on [lines] moved past the line or item above ([isUp]) or below it ([ChordProBlockItems.withItemMoved]),
 * one undo step: the index of its first line where it moved, null where it could not.
 */
internal fun LaneEdits.itemMoved(lines: IntRange, isUp: Boolean): Int? {
    var moved: Int? = null
    changeText { current ->
        val edit = ChordProBlockItems.withItemMoved(current, lines, isUp)
        moved = edit?.lines?.firstOrNull()
        edit?.text ?: current
    }
    println(if (moved == null) "Visual item not moved: nowhere to go" else "Visual item moved")
    return moved
}

/** The item written on [lines] taken out, one undo step. */
internal fun LaneEdits.itemRemoved(lines: IntRange) {
    println("Visual item removed")
    changeText { current -> ChordProBlockItems.withItemRemoved(current, lines) ?: current }
}

/** The block [block] merged into the one above it. */
internal fun LaneEdits.sectionMerged(block: Int) {
    println("Visual section merged")
    changeText { current -> ChordProBlockSections.withBlockMerged(current, block)?.text ?: current }
}

/** The chords of the block [source] copied onto the block [target]'s words. */
internal fun LaneEdits.chordsCopied(source: Int, target: Int) {
    println("Visual chords copied")
    changeText { current -> ChordProBlockChords.withChordsCopied(current, source, target) ?: current }
}

/** [text], its chords in [notation], pasted at [place] ([withLyricsPasted]), one undo step. */
internal fun LaneEdits.lyricsPasted(place: PendingLine, text: String, notation: ChordNotation) {
    var pasted: PastedLyrics? = null
    changeText { current -> withLyricsPasted(current, place.block, place.before, text, notation)?.also { pasted = it }?.text ?: current }
    pasted?.let {
        println(
            when (it.readAs) {
                PastedAs.LYRICS -> "Visual lyrics pasted"
                PastedAs.CHORD_SHEET -> "Visual lyrics pasted: converted"
                PastedAs.CHORDPRO -> "Visual lyrics pasted: ChordPro"
            },
        )
    }
}

/** Writes [edit], logging [breadcrumb] where it added a block: the place of the first block it added, if any. */
private fun LaneEdits.blocksAdded(breadcrumb: String, edit: (String) -> SongBlockEdit?): Int? {
    var added: Int? = null
    changeText { current ->
        val written = edit(current)
        added = written?.blocks?.firstOrNull()
        written?.text ?: current
    }
    if (added != null) println(breadcrumb)
    return added
}

/** The comment [comment] saying [words] instead, its directive and style kept, one undo step. */
internal fun LaneEdits.noteWritten(comment: SongBlockContent.Comment, words: String) {
    println("Visual note edited")
    changeText { current -> ChordProBlockComments.withCommentWritten(current, comment, words) ?: current }
}

/** The comment [comment] written in the look [style], one undo step. */
internal fun LaneEdits.noteStyled(comment: SongBlockContent.Comment, style: CommentStyle) {
    println("Visual note styled: ${style.name.lowercase()}")
    changeText { current -> ChordProBlockComments.withCommentStyled(current, comment, style) ?: current }
}

/** The comment [comment] moved past the line or item above ([isUp]) or below it, one undo step: the comment it now is. */
internal fun LaneEdits.noteMoved(comment: SongBlockContent.Comment, isUp: Boolean): SongBlockContent.Comment? {
    var moved: SongBlockContent.Comment? = null
    changeText { current ->
        val edit = ChordProBlockComments.withCommentMoved(current, comment, isUp)
        val line = edit?.lines?.firstOrNull()
        moved = line?.let { ChordProSongBlocks.blocksOf(edit.text).flatMap { it.contents }.filterIsInstance<SongBlockContent.Comment>().firstOrNull { it.line == line } }
        edit?.text ?: current
    }
    println(if (moved == null) "Visual note not moved: nowhere to go" else "Visual note moved")
    return moved
}

/** The comment [comment] taken out, one undo step. */
internal fun LaneEdits.noteRemoved(comment: SongBlockContent.Comment) {
    println("Visual note removed")
    changeText { current -> ChordProBlockComments.withCommentRemoved(current, comment) ?: current }
}

/** A comment of [style] saying [words] after the line at [after], for the players [selector] names, one undo step. */
internal fun LaneEdits.noteAdded(after: LinePlace, words: String, style: CommentStyle, selector: String?) {
    println("Visual note added: ${style.name.lowercase()}")
    changeText { current ->
        // Where its line is gone from the song, after its part, so that its words are never dropped.
        val edit = ChordProBlockComments.withCommentAdded(current, after.block, after.at, words, style)
            ?: ChordProBlockComments.withCommentAfterBlock(current, blockNearest(current, after.block), words, style)
        edit?.text?.let { ChordProConditionals.withSelectorOnAdded(current, it, selector) } ?: current
    }
}

/** A comment of [style] saying [words] on a line of its own after the part [after], for the players [selector] names. */
internal fun LaneEdits.noteAddedAfterPart(after: Int?, words: String, style: CommentStyle, selector: String?) {
    println("Visual note added: ${style.name.lowercase()}")
    changeText { current ->
        ChordProBlockComments.withCommentAfterBlock(current, after, words, style)?.text?.let { ChordProConditionals.withSelectorOnAdded(current, it, selector) } ?: current
    }
}

/**
 * What Add puts after the part [after] ([PartAddition]), for the players [selector] names: a note's sheet opened first
 * ([onNote]), bars named as picked, an empty chart's starting bars, or an environment ([itemAdded]). Answers the part
 * written, with the lines to be typed as written at once where it is a tab or a tune; null where none was.
 */
internal fun LaneEdits.partAdded(after: Int?, addition: PartAddition, selector: String?, onNote: (after: Int?) -> Unit): AddedPart? = when (addition) {
    PartAddition.Note -> {
        onNote(after)
        null
    }
    is PartAddition.Bars ->
        itemAdded(after, ChordProGridSections.linesOf(SongBackingText.startingChartOf(addition.label).single()), selector, "Visual bars added")?.copy(typedLines = null)
    is PartAddition.Written -> itemAdded(after, addition.lines, selector, "Visual ${addition.kind} added")
    // A change is added after a line ([changeAdded]) or before a part ([changeAddedBefore]), never after a song's last.
    is PartAddition.Change -> null
}

/** A part written by Add ([partAdded]): its place among the blocks, and the lines of it typed as written at once, if any. */
internal data class AddedPart(val block: Int, val typedLines: IntRange?)

/**
 * A change of [setting] after the line at [after], at the value in force there (else the song's own, its header's in [reading]),
 * one undo step, as the quick buttons write one at the caret, never for the players Who it’s for names: the written line it
 * stands on.
 */
internal fun LaneEdits.changeAdded(after: LinePlace, setting: SongBlockContent.Change.Setting, reading: BackingDraftReading): Int? =
    changeWrittenBy(setting, reading) { current, songValue -> ChordProBlockChanges.withChangeAdded(current, after.block, after.at, setting, songValue) }

/** A change of [setting] between the block [block] and the one before it, as [changeAdded] adds one: the one there already, where one is. */
internal fun LaneEdits.changeAddedBefore(block: Int, setting: SongBlockContent.Change.Setting, reading: BackingDraftReading): Int? =
    changeWrittenBy(setting, reading) { current, songValue -> ChordProBlockChanges.withChangeBefore(current, block, setting, songValue) }

/** The written line of the change of [setting] that [add] adds, handed the song's own value, as the header of [reading] has it. */
private fun LaneEdits.changeWrittenBy(
    setting: SongBlockContent.Change.Setting,
    reading: BackingDraftReading,
    add: (text: String, songValue: String) -> SongBlockEdit?,
): Int? {
    val songValue = (if (setting == SongBlockContent.Change.Setting.TIME) reading.songTimeSignature else reading.songTempo).toString()
    var line: Int? = null
    changeText { current ->
        val edit = add(current, songValue)
        line = edit?.lines?.firstOrNull()
        edit?.text ?: current
    }
    println(if (line == null) "Visual change not added: no such place" else "Visual ${setting.name.lowercase()} change added")
    return line
}

/** The change [change] set to [value], merged into one undo step with the edits before it naming the same [run]. */
internal fun LaneEdits.changeWritten(change: SongBlockContent.Change, value: String, run: Any) {
    println("Visual ${change.setting.name.lowercase()} change set")
    changeTextMerged(run) { current -> ChordProBlockChanges.withChangeWritten(current, change, value) ?: current }
}

/** The change [change] taken out, with the end that only closes it where it is a colour, one undo step. */
internal fun LaneEdits.changeRemoved(change: SongBlockContent.Change) {
    println("Visual ${change.setting.name.lowercase()} change removed")
    changeText { current -> ChordProBlockChanges.withChangeRemoved(current, change) ?: current }
}

/**
 * The environment [lines] write (a tab's empty staff, a tune's header, a grid) after the part [after], for the players
 * [selector] names, logging [breadcrumb]: where it stands, with the lines of the item it is, as they are typed as written
 * ([sourceLinesOf]).
 */
private fun LaneEdits.itemAdded(after: Int?, lines: List<String>, selector: String?, breadcrumb: String): AddedPart? {
    var item: IntRange? = null
    val added = blocksAdded(breadcrumb) { current ->
        ChordProBlockSections.withEnvironmentAdded(current, after, lines)?.let { it.copy(text = ChordProConditionals.withSelectorOnAdded(current, it.text, selector)) }?.also { edit ->
            item = edit.blocks.firstOrNull()?.let { ChordProSongBlocks.blocksOf(edit.text).getOrNull(it) }?.let { block -> onlyItemOf(block)?.let { sourceLinesOf(block, it) } }
        }
    }
    return added?.let { AddedPart(block = it, typedLines = item) }
}

/** The comment [comment] written for the players [selector] names (null: any instrument), one undo step. */
internal fun LaneEdits.notePlayersSet(comment: SongBlockContent.Comment, selector: String?) {
    println("Visual note players set: ${selector ?: "any instrument"}")
    changeText { current -> ChordProConditionals.withSelectorOnLine(current, comment.line, selector) }
}

/** The chord [bracket] of the line [line] taken out, as a screen reader's action on the line asks: whether any line of the text went with it. */
internal fun LaneEdits.chordRemoved(line: Int, bracket: Int): Boolean {
    println("Visual chord removed")
    return chordsChanged(line, ::changeText) { ChordProLyricChords.withChordRemoved(it, line, bracket) }
}

/** The chord [bracket] of the line [line] dragged to [position] of its words: whether any line of the text went with it. */
internal fun LaneEdits.chordMoved(line: Int, bracket: Int, position: Int): Boolean {
    println("Visual chord moved")
    return chordsChanged(line, ::changeLine) { ChordProLyricChords.withChordMoved(it, line, bracket, position) }
}

/** Whether an edit took a line out of the text [than], leaving [text]. */
internal fun hasFewerLines(text: String, than: String) = text.count { it == '\n' } < than.count { it == '\n' }

/** The mark [mark] of the chord row [line] dragged to [position] of its row, landing between two of its tokens: whether any line of the text went with it. */
internal fun LaneEdits.markMoved(line: Int, mark: Int, position: Int): Boolean {
    println("Visual mark moved")
    return chordsChanged(line, ::changeLine) { ChordProRowTokens.withMarkMoved(it, line, mark, position) }
}

/** [edit] made through [change] of the text with the continued line [line] written on one line: whether the text has fewer lines after it. */
private fun chordsChanged(line: Int, change: ((String) -> String) -> Unit, edit: (String) -> String): Boolean {
    var isLineGone = false
    change { current -> edit(ChordProLyricWords.withLineUnbroken(current, line)).also { isLineGone = hasFewerLines(it, than = current) } }
    return isLineGone
}
