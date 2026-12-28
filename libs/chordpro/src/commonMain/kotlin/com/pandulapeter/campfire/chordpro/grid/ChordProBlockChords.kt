/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import com.pandulapeter.campfire.chordpro.edit.ChordProLyricChords
import com.pandulapeter.campfire.chordpro.edit.ChordProRowTokens
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.text.Graphemes

/**
 * One song block's chords given to another ("Use Verse 1's chords"), so that a verse sung like the first gets its chords
 * in one step. A chord is copied by the word it starts on, never by its column: words of another verse fall elsewhere.
 * Each line is written once, in its own place, so no line is taken out or put in and every stroke stays above its line.
 */
public object ChordProBlockChords {

    /**
     * [text] with the chords of every lyric line of the block [target] replaced by those of the line at the same place among the
     * lyric lines of the block [source] (blank lines not counted), in the source's order: each starts on the word with the
     * source's word index, as far into it as in the source where the target word is that long, else (and one letter into another
     * word, where no syllable of it is likely to start) on its first character; a chord after the source's last word goes after
     * the target's, and one past the target's words on its last word, by the same rule. A place another copied chord took gives
     * the next free character after it. A target chord row holding marks stays one ([ChordProRowTokens.withChordsReplaced]).
     * Annotations and marks on the target stay, and so do the chords of a line the source has none for, of a line of chords alone
     * where the source's line has none (it would be left blank), and of a line written over several (whose places the line edits
     * cannot name). Null where either names no lyric section, or nothing changes.
     */
    public fun withChordsCopied(text: String, source: Int, target: Int): String? {
        if (source == target) return null
        val blocks = ChordProSongBlocks.blocksOf(text)
        val (from, to) = listOf(source, target).map { index -> blocks.getOrNull(index)?.takeIf { it.isLyricSection && it.recall == null } ?: return null }
        val sung = from.lines.mapNotNull { it.lyrics }
        val written = ChordProLines.splitLines(text).toMutableList()
        to.lines.filter { it.lyrics != null }.forEachIndexed { index, line ->
            val lyrics = line.lyrics ?: return@forEachIndexed
            val copied = sung.getOrNull(index) ?: return@forEachIndexed
            if (!line.isContinued) written[line.line] = withLineChords(written[line.line], lyrics, copied)
        }
        return ChordProLines.joinLines(written, text).takeIf { it != text }
    }

    /** The written line [raw], read as [lyrics], with its chords replaced by those of [source]. */
    private fun withLineChords(raw: String, lyrics: ChordProLine.Lyrics, source: ChordProLine.Lyrics): String {
        val copied = source.chords.filter { it.isChord }
        if (ChordProRowTokens.isMarkedRow(raw)) return ChordProRowTokens.withChordsReplaced(raw, copied.map { it.name })
        val from = wordsOf(source.text)
        val to = wordsOf(lyrics.text)
        val taken = HashSet<Int>()
        val placed = copied.map { chord ->
            freePlace(lyrics.text, placeOf(chord.position, source.text, lyrics.text, from, to), taken).also { taken += it } to chord.name
        }
        return ChordProLyricChords.withChordsReplaced(raw, lyrics, placed)
    }

    private val ChordProLine.Lyrics.Chord.isChord get() = !isMark && !isAnnotation && name.isNotEmpty()

    /** Where in [targetText], its words [to], a chord standing at [position] of [sourceText], its words [from], goes. */
    private fun placeOf(position: Int, sourceText: String, targetText: String, from: List<IntRange>, to: List<IntRange>): Int {
        val word = from.indexOfFirst { position <= it.last }
        if (word < 0 || to.isEmpty()) return if (to.isEmpty()) 0 else targetText.length
        val target = to[minOf(word, to.lastIndex)]
        val offset = (position - from[word].first).coerceAtLeast(0)
        if (offset == 1 && !sourceText.substring(from[word]).equals(targetText.substring(target), ignoreCase = true)) return target.first
        return if (offset <= target.last - target.first) target.first + offset else target.first
    }

    /** [position], else the first character after it no chord in [taken] stands at (the line's end where none is). */
    private fun freePlace(text: String, position: Int, taken: Set<Int>): Int {
        var place = if (position < text.length) Graphemes.clusterStart(text, position) else position
        while (place in taken && place < text.length) place = Graphemes.clusterEnd(text, place)
        return place
    }

    /** The words of [text]: its runs of characters that are no whitespace. */
    private fun wordsOf(text: String): List<IntRange> {
        val words = mutableListOf<IntRange>()
        var start = -1
        text.forEachIndexed { index, character ->
            if (character.isWhitespace()) {
                if (start >= 0) words += start until index
                start = -1
            } else if (start < 0) {
                start = index
            }
        }
        if (start >= 0) words += start until text.length
        return words
    }
}
