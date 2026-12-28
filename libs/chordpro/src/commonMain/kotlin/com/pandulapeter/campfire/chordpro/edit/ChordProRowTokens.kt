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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProMarkup
import com.pandulapeter.campfire.chordpro.syntax.ChordProRowMarks

/**
 * A chord row's marks (`|`, `|:`, `x4`, [ChordProRowMarks]) edited where the row is written, as the editor's Visual pane
 * edits them, and its chords where it holds marks ([ChordProLyricChords] hands those here). A row is a run of tokens, each
 * a bracket holding something or a word outside the brackets, and every edit takes a token out or sets one between two,
 * never inside one, a single space parting it from its neighbours: a chord standing inside a mark's word (`x[G]4`), or
 * two words run together, would make the row a lyric line saying them. So **an edit never turns a chord row into a lyric
 * line, nor a lyric line into a chord row**: one that would (or a line that is no row of tokens the parser reads alike)
 * gives the text back. A mark is named by its place among the row's marks, a place in the row by its offset into
 * [ChordProLine.Lyrics.text], a token going after every token standing at or before it. Taking out a marked row's last
 * chord takes out the row, whose marks would read as words without it.
 */
public object ChordProRowTokens {

    /** Whether [lyrics] is a chord row, its chords and marks standing over no words: a row marks can be added to. */
    public fun isChordRow(lyrics: ChordProLine.Lyrics): Boolean = lyrics.chords.isNotEmpty() && lyrics.text.isBlank()

    /** Whether [word] reads as a mark of a chord row. */
    public fun isMark(word: String): Boolean = ChordProRowMarks.isMark(word)

    /** The count of the repeat count [mark] (`3` of `x3` or `(3x)`), or null where it is no repeat count. */
    public fun repeatCountOf(mark: String): Int? =
        mark.takeIf { ChordProRowMarks.isRepeatCount(it) }?.filter { it.isDigit() }?.toIntOrNull()

    /** The repeat count [mark] counting [count] instead, written as it was (`(2x)` to `(3x)`). */
    public fun withRepeatCount(mark: String, count: Int): String = if (repeatCountOf(mark) == null) {
        mark
    } else {
        mark.replace(Regex("[0-9]+"), count.coerceAtLeast(0).toString())
    }

    /** [text] with [mark] set at [position] of the chord row [line]. */
    public fun withMarkAdded(text: String, line: Int, position: Int, mark: String): String {
        if (!isMark(mark)) return text
        return withRow(text, line) { raw, tokens, chords -> insertedAt(raw, tokens, gapOf(chords, position, moved = null), mark) }
    }

    /** [text] with the mark [mark] of the chord row [line] made [name]. */
    public fun withMarkNamed(text: String, line: Int, mark: Int, name: String): String {
        if (!isMark(name)) return text
        return withRow(text, line) { raw, tokens, _ ->
            val found = tokens.filter { it.isMark }.getOrNull(mark) ?: return@withRow raw
            raw.replaceRange(found.range, name)
        }
    }

    /** [text] without the mark [mark] of the chord row [line]. */
    public fun withMarkRemoved(text: String, line: Int, mark: Int): String = withRow(text, line) { raw, tokens, _ ->
        tokens.indexOfNth(mark, isMark = true)?.let { removedFrom(raw, tokens, it) } ?: raw
    }

    /** [text] with the mark [mark] of the chord row [line] moved to [position] of its row. */
    public fun withMarkMoved(text: String, line: Int, mark: Int, position: Int): String = withRow(text, line) { raw, tokens, chords ->
        tokens.indexOfNth(mark, isMark = true)?.let { movedTo(raw, tokens, chords, it, position) } ?: raw
    }

    /** Whether the written line [raw] is a chord row holding marks, whose chords are edited here. */
    internal fun isMarkedRow(raw: String): Boolean = ChordProParser.parseLyrics(raw).chords.any { it.isMark }

    /** [text] with the chord [written] (its brackets included) set at [position] of the marked row [line]. */
    internal fun withChordAdded(text: String, line: Int, position: Int, written: String): String = withRow(text, line) { raw, tokens, chords ->
        insertedAt(raw, tokens, gapOf(chords, position, moved = null), written)
    }

    /** [text] with the chord [bracket] of the marked row [line] moved to [position] of its row. */
    internal fun withChordMoved(text: String, line: Int, bracket: Int, position: Int): String = withRow(text, line) { raw, tokens, chords ->
        tokens.indexOfNth(bracket, isMark = false)?.let { movedTo(raw, tokens, chords, it, position) } ?: raw
    }

    /** [text] without the chord [bracket] of the marked row [line], and without the row and its strokes where it was its last. */
    internal fun withChordRemoved(text: String, line: Int, bracket: Int): String {
        val lines = ChordProLines.splitLines(text)
        val raw = lines.getOrNull(line) ?: return text
        val tokens = tokensOf(raw) ?: return text
        val index = tokens.indexOfNth(bracket, isMark = false) ?: return text
        if (tokens.count { !it.isMark } == 1) return ChordProLines.joinLines(lines.subList(0, LyricMarkLines.startOf(lines, line)) + lines.subList(line + 1, lines.size), text)
        return withRow(text, line) { row, rowTokens, _ -> removedFrom(row, rowTokens, index) }
    }

    /**
     * The marked row [raw] with its chords named [names] in order, its marks and annotations staying: more of them than it
     * holds follow its last chord, and the ones left over go. [raw] itself where there are no names or it holds no chord to
     * name, as a row of marks alone would read as words.
     */
    internal fun withChordsReplaced(raw: String, names: List<String>): String {
        val tokens = tokensOf(raw) ?: return raw
        val chords = ChordProParser.parseLyrics(raw).chords
        val own = tokens.indices.filter { !chords[it].isMark && !chords[it].isAnnotation }
        if (names.isEmpty() || own.isEmpty()) return raw
        var result = raw
        own.withIndex().reversed().forEach { (place, index) ->
            result = when {
                place >= names.size -> removedFrom(result, tokens, index)
                else -> result.replaceRange(tokens[index].range, (if (place == own.lastIndex) names.drop(place) else listOf(names[place])).joinToString(" ") { "[$it]" })
            }
        }
        return if (tokensOf(result) != null && isChordRow(ChordProParser.parseLyrics(result))) result else raw
    }

    /**
     * [text] with the row [line] edited by [edit] (given its tokens and the chords the parser reads them as, one to one),
     * kept only where the row is still a chord row read as tokens alike.
     */
    private fun withRow(text: String, line: Int, edit: (raw: String, tokens: List<Token>, chords: List<ChordProLine.Lyrics.Chord>) -> String): String {
        val lines = ChordProLines.splitLines(text)
        val raw = lines.getOrNull(line) ?: return text
        val tokens = tokensOf(raw) ?: return text
        if (!isChordRow(ChordProParser.parseLyrics(raw))) return text
        val edited = edit(raw, tokens, ChordProParser.parseLyrics(raw).chords)
        if (edited == raw || tokensOf(edited) == null || !isChordRow(ChordProParser.parseLyrics(edited))) return text
        return ChordProLines.joinLines(lines.toMutableList().apply { set(line, edited) }, text)
    }

    /**
     * The tokens of [raw] left to right, or null where the parser reads it otherwise (a word that is no mark, a tag
     * parted from its word by a space): one for each chord it reads, a mark being a word.
     */
    private fun tokensOf(raw: String): List<Token>? {
        val tokens = mutableListOf<Token>()
        val brackets = ChordProDirectives.brackets(raw)
        var next = 0
        var index = 0
        while (index < raw.length) {
            val bracket = brackets.getOrNull(next)
            when {
                bracket != null && bracket.range.first == index -> {
                    if (ChordProMarkup.bracketText(bracket.content).isNotEmpty()) tokens += Token(bracket.range, isMark = false)
                    index = bracket.range.last + 1
                    next++
                }
                raw[index].isWhitespace() -> index++
                else -> {
                    val start = index
                    while (index < raw.length && !raw[index].isWhitespace() && (bracket == null || index < bracket.range.first)) index++
                    tokens += Token(start until index, isMark = true)
                }
            }
        }
        val chords = ChordProParser.parseLyrics(raw).chords
        return tokens.takeIf { it.size == chords.size && it.zip(chords).all { (token, chord) -> token.isMark == chord.isMark } }
    }

    /** Where among [chords] a token set at [position] goes: after every one standing at or before it but [moved]. */
    private fun gapOf(chords: List<ChordProLine.Lyrics.Chord>, position: Int, moved: Int?) =
        chords.withIndex().count { (index, chord) -> index != moved && chord.position <= position }

    /** [raw] with [written] set as a token between [tokens] [gap] − 1 and [gap], a space parting it from each. */
    private fun insertedAt(raw: String, tokens: List<Token>, gap: Int, written: String): String {
        val before = tokens.getOrNull(gap - 1)
        val after = tokens.getOrNull(gap)
        return when {
            after == null -> {
                val end = before?.let { it.range.last + 1 } ?: raw.length
                raw.substring(0, end) + " " + written + raw.substring(end)
            }
            before != null && before.range.last + 1 == after.range.first -> raw.replaceRange(after.range.first, after.range.first, " $written ")
            else -> raw.replaceRange(after.range.first, after.range.first, "$written ")
        }
    }

    /**
     * [raw] without the token [index] of [tokens] and the spaces before it (after it, for the first), a space kept
     * between the tokens it stood between where it touched both.
     */
    private fun removedFrom(raw: String, tokens: List<Token>, index: Int): String {
        val range = tokens[index].range
        var start = range.first
        var end = range.last + 1
        if (index > 0) {
            while (start > 0 && raw[start - 1].isWhitespace()) start--
        } else {
            while (end < raw.length && raw[end].isWhitespace()) end++
        }
        val touches = start > 0 && end < raw.length && !raw[start - 1].isWhitespace() && !raw[end].isWhitespace()
        return raw.replaceRange(start, end, if (touches) " " else "")
    }

    /** [raw] with the token [index] of [tokens] moved to [position] of the row, or [raw] where it would land where it is. */
    private fun movedTo(raw: String, tokens: List<Token>, chords: List<ChordProLine.Lyrics.Chord>, index: Int, position: Int): String {
        val gap = gapOf(chords, position, moved = index)
        if (gap == index) return raw
        val without = removedFrom(raw, tokens, index)
        val left = tokensOf(without) ?: return raw
        return insertedAt(without, left, gap, raw.substring(tokens[index].range))
    }

    /** The index among these tokens of the [nth] mark ([isMark]) or chord. */
    private fun List<Token>.indexOfNth(nth: Int, isMark: Boolean): Int? =
        withIndex().filter { it.value.isMark == isMark }.getOrNull(nth)?.index

    /** A chord's bracket or a mark's word in a written row. */
    private class Token(val range: IntRange, val isMark: Boolean)
}
