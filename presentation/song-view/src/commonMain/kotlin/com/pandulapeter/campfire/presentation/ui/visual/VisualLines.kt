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

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricChords
import com.pandulapeter.campfire.chordpro.grid.SongBlock
import com.pandulapeter.campfire.chordpro.grid.SongBlockLine
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.presentation.ui.chart.SongPart

/**
 * A chord of a lyric line of the Visual pane, a chord row's mark, or a place to add one: the [line] it is written on (its
 * index in the text), its [bracket] there (`ChordProLyricChords`; null for a mark or a chord not yet added), a mark's
 * place among its row's marks ([mark], `ChordProRowTokens`), its [position] in the line's words, and its [name] as its
 * bracket holds it (a chord in the standard notation, an annotation after its `*`; null for none yet). A chord asked for on a
 * line not yet written names that line instead ([pending], its [line] then none of the text's), until the pick that writes it.
 */
@Immutable
internal data class LyricChordPlace(
    val line: Int,
    val bracket: Int?,
    val position: Int,
    val name: String?,
    val mark: Int? = null,
    val pending: PendingLine? = null,
) {

    /** Whether this is a place to add a chord rather than one written. */
    val isAdded get() = bracket == null && mark == null

    companion object {

        /** The place a chord is asked for at on the line [pending], not yet written. */
        fun onPending(pending: PendingLine) = LyricChordPlace(line = -1, bracket = null, position = 0, name = null, pending = pending)
    }
}

/** Whether the chord at [chord] of [lyrics] is one the Visual pane edits as a chord: a chord or an annotation, never a mark. */
internal fun isEditableChord(lyrics: ChordProLine.Lyrics, chord: Int): Boolean = ChordProLyricChords.bracketOf(lyrics, chord) != null

/** The place among its row's marks of the chord at [chord] of [lyrics], or null where it is no mark. */
internal fun markIndexOf(lyrics: ChordProLine.Lyrics, chord: Int): Int? =
    lyrics.chords.takeIf { it.getOrNull(chord)?.isMark == true }?.subList(0, chord)?.count { it.isMark }

/** The place [chord] of [lyrics] opens its sheet on: its bracket for a chord or an annotation (`*` and its words), else a mark's. */
internal fun lyricChordPlaceOf(line: Int, lyrics: ChordProLine.Lyrics, chord: Int): LyricChordPlace {
    val written = lyrics.chords[chord]
    val name = if (written.isAnnotation && !written.isMark) "$ANNOTATION_MARK${written.name}" else written.name
    return LyricChordPlace(line, ChordProLyricChords.bracketOf(lyrics, chord), written.position, name, markIndexOf(lyrics, chord))
}

/** The index among the chords of [lyrics] of the one written at [place] ([lyricChordPlaceOf] the other way), null for none. */
internal fun chordIndexOf(lyrics: ChordProLine.Lyrics, place: LyricChordPlace): Int? = if (place.isAdded) {
    null
} else {
    lyrics.chords.indices.firstOrNull { ChordProLyricChords.bracketOf(lyrics, it) == place.bracket && markIndexOf(lyrics, it) == place.mark }
}

/**
 * What a chord asked for at the [caret] of the line [line], its words [lyrics], opens: the chord already standing there, to
 * be changed, moved, or removed rather than have another stacked on it (the last of several, which stands by the letter),
 * else a place to add one. The end of a row of chords alone is always such a place, every chord there but the last being
 * followed by the next.
 */
internal fun caretChordPlaceOf(line: Int, lyrics: ChordProLine.Lyrics?, caret: Int): LyricChordPlace {
    val standing = lyrics?.takeIf { caret < it.text.length || it.text.isNotBlank() }
        ?.let { words -> words.chords.indices.lastOrNull { words.chords[it].position == caret && !words.chords[it].isAnnotation && isEditableChord(words, it) } }
    return if (standing == null) LyricChordPlace(line, null, caret, null) else lyricChordPlaceOf(line, lyrics, standing)
}

/** What a bracket's name starts with to be an annotation rather than a chord (`[*let ring]`). */
internal const val ANNOTATION_MARK = '*'

/** The bracket a chord added at [position] of [lyrics] becomes (`ChordProLyricChords.bracketAddedAt`). */
internal fun bracketAddedAt(lyrics: ChordProLine.Lyrics, position: Int): Int = ChordProLyricChords.bracketAddedAt(lyrics, position)

/**
 * For each line of [block] (its `lines`), its index among the lines of its section as [song] reads them, every piece in
 * order (what a sung line is named by, `SungLine.line`), or null for a blank line or one the reading has none for: the
 * lines read as lyrics are matched in order (`SongBlockLine.lyricIndex`, a text block's prose counted).
 */
internal fun sungLineIndicesOf(block: SongBlock, song: ChordProSong): List<Int?> {
    val read = block.pieces.flatMap { piece -> (song.blocks.getOrNull(piece) as? ChordProBlock.Section)?.lines.orEmpty() }
        .withIndex().filter { it.value is ChordProLine.Lyrics }.map { it.index }
    return block.lines.map { line -> line.lyricIndex?.let(read::getOrNull) }
}

/**
 * The line Backspace at the start of the line at [index] of [lines] joins it to: the one right above it in the text,
 * where that is a lyric line of the same part whose words are typed into (a chord row holding marks never is), or a
 * stanza gap (a blank line, which the join takes out alone, `ChordProLyricWords.withLineJoined`), else null.
 */
internal fun joinedLineOf(lines: List<SongBlockLine>, index: Int): SongBlockLine? {
    val above = lines.getOrNull(index - 1)?.takeIf { it.lastLine == lines[index].firstLine - 1 } ?: return null
    val lyrics = above.lyrics ?: return above
    return above.takeIf { lyrics.chords.none { chord -> chord.isMark } }
}

/** The words of the line [line] (its index in the text) among [parts], or null where none of them draws it. */
internal fun lyricsAt(parts: List<SongPart>, line: Int): ChordProLine.Lyrics? =
    parts.firstNotNullOfOrNull { part -> part.songBlock.lines.firstOrNull { it.line == line }?.lyrics }

/**
 * Where a chord on the line [pending], not yet written, is read among the written ones, as a line and a place in its words:
 * before the first chord of the line it goes before, else after the last of its part's line above it; null where its part
 * has neither.
 */
internal fun pendingReadingPlaceOf(parts: List<SongPart>, pending: PendingLine): Pair<Int, Int>? {
    val lines = parts.getOrNull(pending.block)?.songBlock?.lines.orEmpty().filter { it.lyrics != null }
    val before = pending.before ?: 0
    return lines.firstOrNull { it.line >= before }?.let { it.line to -1 } ?: lines.lastOrNull()?.let { it.line to Int.MAX_VALUE }
}

/** The part among [parts] drawing the chord lane's section [section]. */
internal fun partOfSection(parts: List<SongPart>, section: Int): SongPart.Grids? =
    parts.firstOrNull { it is SongPart.Grids && section in it.sections } as? SongPart.Grids

/**
 * Where the chord lane's section [section] stands among the lane's once the part drawing it has moved [offset] places
 * among [parts]: the lane is the grids in the order the parts write them.
 */
internal fun sectionAfterMove(parts: List<SongPart>, section: Int, offset: Int): Int {
    val part = partOfSection(parts, section) ?: return section
    val order = parts.toMutableList().apply { add((part.block + offset).coerceIn(0, lastIndex), removeAt(part.block)) }
    val before = order.subList(0, order.indexOf(part)).sumOf { (it as? SongPart.Grids)?.sections?.size ?: 0 }
    return before + part.sections.indexOf(section)
}

/**
 * Where the selection goes once the line at [index] of [lines] is deleted, as a written line and the caret's place in its
 * words: at the end of the nearest line above it in its part ([lineAboveOf]), else at the start of the nearest one below
 * it, its index moved up by the written lines taken out; null where there is neither.
 */
internal fun typedAfterDeletionOf(lines: List<SongBlockLine>, index: Int): Pair<Int, Int>? {
    lineAboveOf(lines, index)?.let { above -> return above.line to (above.lyrics?.text?.length ?: 0) }
    val deleted = lines.getOrNull(index) ?: return null
    val below = lines.drop(index + 1).firstOrNull { it.lyrics != null }
    return below?.let { it.line - (deleted.lastLine - deleted.firstLine + 1) to 0 }
}

/**
 * The part Paste lyrics stands under: the first lyric section of its own holding nothing ([isEmptyLyricSection]), where no part of [parts] has a
 * lyric line at all (a new song's), else null.
 */
internal fun pasteTargetOf(parts: List<SongPart>): Int? = parts
    .takeIf { all -> all.none { part -> part.songBlock.lines.any { it.lyrics != null } } }
    ?.firstOrNull { it.songBlock.isEmptyLyricSection() }
    ?.block

/**
 * The written lines of [parts] selected in place, every lyric line, in the song's order: where Up and Down go on from a
 * line's first or last row ([lineAcrossOf]), across stanza gaps and parts.
 */
internal fun typedLinesOf(parts: List<SongPart>): List<Int> = parts.flatMap { part -> part.songBlock.lines.filter { it.lyrics != null }.map { it.line } }

/** The line Up ([isUp]) or Down goes on to from the written line [line] among [typedLines], null at the song's edge. */
internal fun lineAcrossOf(typedLines: List<Int>, line: Int, isUp: Boolean): Int? {
    val index = typedLines.indexOf(line).takeIf { it >= 0 } ?: return null
    return typedLines.getOrNull(if (isUp) index - 1 else index + 1)
}

/** Whether this is a lyric section holding nothing at all: no line, and no comment, tab, picture, or notation either. */
internal fun SongBlock.isEmptyLyricSection() = isLyricSection && recall == null && lines.isEmpty() && contents.isEmpty()

/** [lyrics] with a chord row's marks put back among its words, as it is while it is typed into. */
internal fun withMarksAsWords(lyrics: ChordProLine.Lyrics): ChordProLine.Lyrics {
    val (marks, chords) = lyrics.chords.partition { it.isMark }
    if (marks.isEmpty()) return lyrics
    return lyrics.copy(text = marks.fold(lyrics.text) { text, mark -> text.replaceRange(mark.position, mark.position + mark.name.length, mark.name) }, chords = chords)
}
