/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProMarkup
import com.pandulapeter.campfire.chordpro.text.Graphemes

/**
 * The chords of a lyric line edited where the line is written, as the editor's Visual pane edits them: a chord renamed,
 * removed, moved over another character, or added, and a line added under another. A line is named by its index among the
 * text's written lines ([com.pandulapeter.campfire.chordpro.grid.SongBlockLine.line]); a chord by its place among the
 * line's chords as [ChordProLine.Lyrics.chords] lists them, a chord row's marks left out ([bracketOf]); a place in the
 * line by its offset into [ChordProLine.Lyrics.text], markup taken out. A chord is set before the character at that
 * place, outside the markup tags that open it, never inside a tag, a character reference, or a cluster. Every other
 * character of the text is kept; an edit naming no such line or chord gives the text back. A chord row holding marks is
 * edited as a row of tokens ([ChordProRowTokens]), so that a chord never lands inside a mark, and its last chord taken
 * out takes the row.
 */
public object ChordProLyricChords {

    /** The place among the brackets of its line of the chord [chord] of [lyrics], or null for a mark or none at all. */
    public fun bracketOf(lyrics: ChordProLine.Lyrics, chord: Int): Int? = bracketsOf(lyrics).getOrNull(chord)

    /** [bracketOf] for every chord of [lyrics] in one pass, for a reader that asks about all of them. */
    public fun bracketsOf(lyrics: ChordProLine.Lyrics): List<Int?> {
        var count = 0
        return lyrics.chords.map { chord -> if (chord.isMark) null else count++.takeIf { chord.name.isNotEmpty() } }
    }

    /**
     * The bracket a chord [withChordAdded] sets at [position] of the line read as [lyrics] becomes: after every chord
     * standing at or before that place.
     */
    public fun bracketAddedAt(lyrics: ChordProLine.Lyrics, position: Int): Int = lyrics.chords.count { !it.isMark && it.name.isNotEmpty() && it.position <= position }

    /**
     * Where a chord at [position] of [lyrics] stands moved by one word ([withChordMoved]): the start of the next word
     * after it ([isForward]), else of the last word starting before it, words being parted by whitespace; null where
     * there is no such word.
     */
    public fun wordStepOf(lyrics: ChordProLine.Lyrics, position: Int, isForward: Boolean): Int? {
        val words = lyrics.text
        // From the chord outwards, since it is asked of every chord of a line.
        val places = if (isForward) (position + 1).coerceAtLeast(0)..words.lastIndex else minOf(position - 1, words.lastIndex) downTo 0
        return places.firstOrNull { isWordStart(words, it) }
    }

    /**
     * Where a chord at [position] of [lyrics] stands moved by one letter ([withChordMoved]), a cluster never parted: up to
     * the line's end ([isForward]) or its start; null where it stands there.
     */
    public fun letterStepOf(lyrics: ChordProLine.Lyrics, position: Int, isForward: Boolean): Int? = when {
        isForward -> if (position < lyrics.text.length) Graphemes.clusterEnd(lyrics.text, Graphemes.clusterStart(lyrics.text, position.coerceAtLeast(0))) else null
        else -> if (position > 0) Graphemes.clusterStart(lyrics.text, minOf(position, lyrics.text.length) - 1) else null
    }

    /** The bracket the chord [bracket] of [lyrics] becomes as [withChordMoved] sets it at [position]: past every chord already there. */
    public fun bracketMovedTo(lyrics: ChordProLine.Lyrics, bracket: Int, position: Int): Int {
        val moved = bracketsOf(lyrics).indexOf(bracket)
        return bracketAddedAt(lyrics.copy(chords = lyrics.chords.filterIndexed { index, _ -> index != moved }), position)
    }

    /**
     * The place a chord asked for by a press at [position] of [lyrics] is meant for: the start of a word the press is one
     * letter off, the word it landed in before the one it stands in front of; [position] itself farther in, at the line's end,
     * and where a chord stands at that start already.
     */
    public fun pressedPlaceOf(lyrics: ChordProLine.Lyrics, position: Int): Int {
        val words = lyrics.text
        if (position !in words.indices || isWordStart(words, position)) return position
        return listOf(position - 1, position + 1).firstOrNull { isWordStart(words, it) && lyrics.chords.none { chord -> chord.position == it } } ?: position
    }

    /**
     * The place a chord dropped at [position] of [lyrics] is meant for: the word starting right after the space it landed
     * on, unless a chord stands there already; [position] itself anywhere else, as a chord inside a word is meant for that letter.
     */
    public fun droppedPlaceOf(lyrics: ChordProLine.Lyrics, position: Int): Int =
        (position + 1).takeIf { lyrics.text.getOrNull(position)?.isWhitespace() == true && isWordStart(lyrics.text, it) && lyrics.chords.none { chord -> chord.position == it } } ?: position

    private fun isWordStart(words: String, position: Int) =
        position in words.indices && !words[position].isWhitespace() && (position == 0 || words[position - 1].isWhitespace())

    /** [text] with the chord [bracket] of the line [line] named [name] (written as `[name]`). */
    public fun withChordNamed(text: String, line: Int, bracket: Int, name: String): String = withLine(text, line) { raw ->
        val found = chordBracketsOf(raw).getOrNull(bracket) ?: return@withLine raw
        val written = nameOf(name) ?: return@withLine raw
        raw.substring(0, found.range.first) + "[$written]" + raw.substring(found.range.last + 1)
    }

    /** [text] without the chord [bracket] of the line [line], nor the line's strokes where that leaves nothing on it: they would fall to the next line. */
    public fun withChordRemoved(text: String, line: Int, bracket: Int): String {
        if (isMarkedRowAt(text, line)) return ChordProRowTokens.withChordRemoved(text, line, bracket)
        val lines = ChordProLines.splitLines(text)
        val raw = lines.getOrNull(line) ?: return text
        val found = chordBracketsOf(raw).getOrNull(bracket) ?: return text
        val edited = raw.removeRange(found.range)
        if (edited.isBlank()) return ChordProLines.joinLines(lines.subList(0, LyricMarkLines.startOf(lines, line)) + lines.subList(line + 1, lines.size), text)
        return ChordProLines.joinLines(lines.subList(0, line) + edited + lines.subList(line + 1, lines.size), text)
    }

    /** [text] with the chord [bracket] of the line [line] moved before the character at [position] of the line's lyrics. */
    public fun withChordMoved(text: String, line: Int, bracket: Int, position: Int): String {
        if (isMarkedRowAt(text, line)) return ChordProRowTokens.withChordMoved(text, line, bracket, position)
        return withLine(text, line) { raw ->
            val found = chordBracketsOf(raw).getOrNull(bracket) ?: return@withLine raw
            val without = raw.removeRange(found.range)
            insertedAt(without, position, raw.substring(found.range))
        }
    }

    /** [text] with the chord [name] set before the character at [position] of the line [line]'s lyrics. */
    public fun withChordAdded(text: String, line: Int, position: Int, name: String): String {
        val written = nameOf(name) ?: return text
        if (isMarkedRowAt(text, line)) return ChordProRowTokens.withChordAdded(text, line, position, "[$written]")
        return withLine(text, line) { raw -> insertedAt(raw, position, "[$written]") }
    }

    /**
     * The written line [raw], read as [lyrics], with [chords] (each before the character at its position of the line's words)
     * in place of its own, its annotations staying; [raw] itself where that would leave nothing on it, as a blank line ends
     * a stanza and drops the line's strokes on the next one.
     */
    internal fun withChordsReplaced(raw: String, lyrics: ChordProLine.Lyrics, chords: List<Pair<Int, String>>): String {
        val own = lyrics.chords.indices.filter { !lyrics.chords[it].isMark && !lyrics.chords[it].isAnnotation }.mapNotNull(bracketsOf(lyrics)::get).toSet()
        var result = raw
        chordBracketsOf(raw).withIndex().reversed().forEach { (index, bracket) -> if (index in own) result = result.removeRange(bracket.range) }
        chords.forEach { (position, name) -> nameOf(name)?.let { result = insertedAt(result, position, "[$it]") } }
        return if (result.isBlank()) raw else result
    }

    private fun isMarkedRowAt(text: String, line: Int) = ChordProLines.splitLines(text).getOrNull(line)?.let(ChordProRowTokens::isMarkedRow) == true

    private fun withLine(text: String, line: Int, edit: (String) -> String): String {
        val lines = ChordProLines.splitLines(text)
        val raw = lines.getOrNull(line) ?: return text
        val edited = edit(raw)
        if (edited == raw) return text
        return ChordProLines.joinLines(lines.toMutableList().apply { set(line, edited) }, text)
    }

    /** The brackets of [raw] the parser reads as a chord or an annotation: every one but those holding nothing. */
    private fun chordBracketsOf(raw: String) = ChordProDirectives.brackets(raw).filter { ChordProMarkup.bracketText(it.content).isNotEmpty() }

    /** A chord's name as a bracket holds it, or null where nothing is left of it. */
    private fun nameOf(name: String) = name.filter { it != '[' && it != ']' && it != '\n' && it != '\r' }.trim().takeIf { it.isNotEmpty() }

    /**
     * [raw] with [bracket] before the character at [position] of its lyrics (its brackets and markup taken out), at the
     * line's end past its last character: right after the last bracket already standing at that place, wherever the
     * tags stand, else before the cluster there and outside the tags opening it.
     */
    private fun insertedAt(raw: String, position: Int, bracket: String): String {
        val lyric = StringBuilder()
        // Where each character of the lyric stands in the raw line: before it, past every bracket standing at its place.
        val rawOf = mutableListOf<Int>()
        // Each bracket's end in the raw line, with the place in the lyric it stands before.
        val bracketEnds = mutableListOf<Pair<Int, Int>>()
        var consumed = 0
        (ChordProDirectives.brackets(raw).map { it.range } + listOf(raw.length..raw.length)).forEach { range ->
            while (consumed < minOf(range.first, raw.length)) {
                rawOf += consumed
                lyric.append(raw[consumed++])
            }
            if (range.first < raw.length) bracketEnds += lyric.length to range.last + 1
            consumed = range.last + 1
        }
        val written = lyric.toString()
        val stripped = ChordProMarkup.strip(written)
        val target = position.coerceIn(0, stripped.text.length)
        val placeOf = { index: Int -> if (index >= written.length) stripped.text.length else stripped.offsetOf(index) }
        bracketEnds.lastOrNull { placeOf(it.first) == target }?.let { return withBracketAt(raw, it.second, bracket) }
        val at = ChordProLyricColumns.atoms(written).map { it.start }.firstOrNull { stripped.offsetOf(it) >= target } ?: written.length
        return withBracketAt(raw, rawOf.getOrNull(at) ?: raw.length, bracket)
    }

    /** [raw] with [bracket] at [offset], outside its brackets, whose end closes no `[` standing before it. */
    private fun withBracketAt(raw: String, offset: Int, bracket: String): String =
        ChordProTypedWords.withOpenBracketsWritten(raw.substring(0, offset)) + bracket + raw.substring(offset)
}
