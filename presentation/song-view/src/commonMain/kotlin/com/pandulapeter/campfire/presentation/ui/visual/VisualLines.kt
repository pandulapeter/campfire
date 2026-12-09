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
 * A chord of a lyric line of the Visual pane, or a place to add one: the [line] it is written on (its index in the text),
 * its [bracket] there (`ChordProLyricChords`; null for a chord not yet added), its [position] in the line's words, and
 * its [name] in the standard notation (null for none yet).
 */
@Immutable
data class LyricChordPlace(val line: Int, val bracket: Int?, val position: Int, val name: String?)

/** Whether the chord at [chord] of [lyrics] is one the Visual pane edits: a chord, never an annotation or a mark. */
internal fun isEditableChord(lyrics: ChordProLine.Lyrics, chord: Int): Boolean {
    val named = lyrics.chords.getOrNull(chord) ?: return false
    return !named.isAnnotation && ChordProLyricChords.bracketOf(lyrics, chord) != null
}

/** The bracket a chord added at [position] of [lyrics] becomes: after every bracket standing at or before it. */
internal fun bracketAddedAt(lyrics: ChordProLine.Lyrics, position: Int): Int = lyrics.chords.count { !it.isMark && it.position <= position }

/**
 * The chord sounding before [place] among the song's [parts] (Previous chord): the last chord of a lyric line written
 * before it, the line's own chords before its place included, or null where none is.
 */
internal fun chordBefore(parts: List<SongPart>, place: LyricChordPlace): String? {
    var before: String? = null
    parts.forEach { part ->
        part.songBlock.lines.forEach { line ->
            val lyrics = line.lyrics ?: return@forEach
            if (line.line > place.line) return before
            lyrics.chords.forEachIndexed { index, chord ->
                val isBefore = line.line < place.line || chord.position < place.position ||
                    (chord.position == place.position && place.bracket != null && ChordProLyricChords.bracketOf(lyrics, index)?.let { it < place.bracket } == true)
                if (isBefore && isEditableChord(lyrics, index)) before = chord.name
            }
        }
    }
    return before
}

/**
 * For each line of [block] (its `lines`), its index among the lines of its section as [song] reads them, every piece in
 * order (what a sung line is named by, `SungLine.line`), or null for a blank line or one the reading has none for: the
 * lyric lines are matched in order.
 */
internal fun sungLineIndicesOf(block: SongBlock, song: ChordProSong): List<Int?> {
    val read = block.pieces.flatMap { piece -> (song.blocks.getOrNull(piece) as? ChordProBlock.Section)?.lines.orEmpty() }
        .withIndex().filter { it.value is ChordProLine.Lyrics }.map { it.index }
    var next = 0
    return block.lines.map { line -> if (line.lyrics == null) null else read.getOrNull(next++) }
}

/**
 * The line Backspace at the start of the line at [index] of [lines] joins it to: the one right above it in the text,
 * where that is a lyric line of the same part typed into in place, else null.
 */
internal fun joinedLineOf(lines: List<SongBlockLine>, index: Int): SongBlockLine? {
    val above = lines.getOrNull(index - 1) ?: return null
    val lyrics = above.lyrics ?: return null
    return above.takeIf { it.line == lines[index].line - 1 && !it.isContinued && lyrics.chords.none { chord -> chord.isMark } }
}

/** The line a line added under [block] goes after: its last lyric line, else its own first line. */
internal fun lineAddedAfter(block: SongBlock): Int = block.lines.lastOrNull { it.lyrics != null }?.line ?: block.firstLine

/** The words of the line [line] (its index in the text) among [parts], or null where none of them draws it. */
internal fun lyricsAt(parts: List<SongPart>, line: Int): ChordProLine.Lyrics? =
    parts.firstNotNullOfOrNull { part -> part.songBlock.lines.firstOrNull { it.line == line }?.lyrics }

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
