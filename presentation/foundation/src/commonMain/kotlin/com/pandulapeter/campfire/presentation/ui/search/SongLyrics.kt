/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.search

/**
 * One song's lyrics as the search reads them, kept as two texts and one array rather than as a list of lines: a library of
 * thousands of songs is held in memory at once.
 *
 * @param shown The sung lines as written, joined by line breaks.
 * @param folded Every word of them folded, with a space between any two, a line's last and the next one's first included,
 *   so that a phrase running on into the next line is found like any other.
 * @param lineStarts Where each line of [shown] starts in [folded].
 */
class SongLyrics private constructor(
    private val shown: String,
    private val folded: String,
    private val lineStarts: IntArray,
) {

    /**
     * Where [query] is found in the lyrics, or null: its words one after the other, the first from its start and the last
     * perhaps only begun, else all of them in one line. Words found in different lines only are no match: a few common
     * ones are in most songs, and there would be no line to show for them.
     */
    fun find(query: LyricsQuery): LyricsMatch? {
        if (query.phrase.isEmpty()) return null
        val phraseStart = indexOfWord(query.phrase, isWhole = false, from = 0)
        if (phraseStart >= 0) return LyricsMatch(lyrics = this, start = phraseStart, end = phraseStart + query.phrase.length, isPhrase = true)
        return if (query.words.size > 1) findInOneLine(query.words) else null
    }

    /** Every word moves on to the line the furthest of them is in, so a long file is walked once however common they are. */
    private fun findInOneLine(words: List<String>): LyricsMatch? {
        val positions = IntArray(words.size) { -1 }
        var from = 0
        while (true) {
            words.forEachIndexed { index, word ->
                if (positions[index] < from) positions[index] = indexOfWord(word, isWhole = index != words.lastIndex, from = from)
                if (positions[index] < 0) return null
            }
            val start = positions.min()
            from = lineStarts[lineAt(positions.max())]
            if (start >= from) return LyricsMatch(lyrics = this, start = start, end = start + 1, isPhrase = false)
        }
    }

    private fun indexOfWord(word: String, isWhole: Boolean, from: Int): Int {
        var index = folded.indexOf(word, from)
        while (index >= 0) {
            if (isWordEdge(index) && (!isWhole || isWordEdge(index + word.length))) return index
            index = folded.indexOf(word, index + 1)
        }
        return -1
    }

    /** Whether a word may start or end at [index]: at a space, or beside a letter of a script that writes none ([isOfUnspacedScript]), on either side. */
    private fun isWordEdge(index: Int) = index == 0 || index == folded.length || folded[index - 1] == ' ' || folded[index] == ' ' ||
        folded[index].isOfUnspacedScript() || folded[index - 1].isOfUnspacedScript()

    /** The line holding this offset of [folded]: the last one starting at or before it, since a line of no words starts where the next one does. */
    private fun lineAt(offset: Int): Int {
        var low = 0
        var high = lineStarts.lastIndex
        while (low < high) {
            val middle = (low + high + 1) ushr 1
            if (lineStarts[middle] <= offset) low = middle else high = middle - 1
        }
        return low
    }

    /**
     * What [LyricsMatch.excerpt] shows for the words from [start] until [end] of [folded]. Only the lines up to the match's
     * are walked, none copied but its own, since a list may read it for every row it shows at every recomposition.
     */
    internal fun excerpt(start: Int, end: Int): String {
        val firstLine = lineAt(start)
        val lineStart = shownLineStart(firstLine, from = 0, line = 0)
        val lineEnd = shownLineStart(firstLine + 1, from = lineStart, line = firstLine) - 1
        val line = shown.substring(lineStart, lineEnd)
        val matchStart = shownOffset(line = line, foldedLineStart = lineStarts[firstLine], offset = start)
        val text = shown.substring(lineStart, shownLineStart(lineAt(end - 1) + 1, from = lineStart, line = firstLine) - 1).replace("\n", " / ")
        if (matchStart <= MAX_LEAD) return text
        val lead = (matchStart - MAX_LEAD until matchStart).firstOrNull { line[it] == ' ' }?.plus(1) ?: matchStart
        return if (lead == 0) text else ELLIPSIS + text.substring(lead)
    }

    /**
     * Where the line [target] of [shown] starts, walking from [from], where its line [line] starts; one past the end of
     * [shown] for the line after its last, so that a line always ends one before the next one starts.
     */
    private fun shownLineStart(target: Int, from: Int, line: Int): Int {
        var index = from
        repeat(target - line) { index = shown.indexOf('\n', index).let { if (it < 0) shown.length else it } + 1 }
        return index
    }

    /** Where the word at [offset] of [folded] starts in [line] as written, found by counting the words before it. */
    private fun shownOffset(line: String, foldedLineStart: Int, offset: Int): Int {
        var wordStart = offset
        while (wordStart > foldedLineStart && folded[wordStart - 1] != ' ') wordStart--
        var wordsBefore = (foldedLineStart until wordStart).count { folded[it] == ' ' }
        forEachWord(line) { start, end -> if (wordsBefore-- == 0) return (start + offset - wordStart).coerceAtMost(end - 1) }
        return 0
    }

    companion object {
        val Empty = SongLyrics(shown = "", folded = "", lineStarts = IntArray(1))

        /** How many letters of a line are shown before the match at most, so that it is in sight on the narrowest card. */
        private const val MAX_LEAD = 14
        private const val ELLIPSIS = "…"

        /** @param normalize The folding the titles are searched with (`NormalizeSearchTextUseCase`). */
        fun of(lines: List<String>, normalize: (String) -> String): SongLyrics {
            if (lines.isEmpty()) return Empty
            val folded = StringBuilder()
            val lineStarts = IntArray(lines.size)
            lines.forEachIndexed { index, line ->
                val previousEnd = folded.length
                appendFoldedWords(line, folded, normalize)
                // Past the space before the line's first word; a line of no words starts where the next one will.
                lineStarts[index] = if (previousEnd == 0) 0 else previousEnd + 1
            }
            return SongLyrics(shown = lines.joinToString("\n"), folded = folded.toString(), lineStarts = lineStarts)
        }
    }
}

/**
 * Where a query was found in a song's lyrics.
 *
 * @param isPhrase Whether its words follow each other there as they were typed, rather than standing in one line in any order.
 */
data class LyricsMatch(
    private val lyrics: SongLyrics,
    private val start: Int,
    private val end: Int,
    val isPhrase: Boolean,
) {

    /**
     * The line the query was found in, as written, cut to start a few words before the match where that is far into it: a
     * card shows the start of a line. A phrase running on into the next line brings that line with it.
     */
    val excerpt: String get() = lyrics.excerpt(start = start, end = end)
}

/** The songs whose lyrics answer [query], by file name. The whole library's, whatever the filters hide. */
data class LyricsMatches(
    val query: LyricsQuery,
    val byFileName: Map<String, LyricsMatch>,
) {
    /**
     * These matches without the songs [normalizedQuery] finds by their names or tags already, whose cards stay as they are:
     * only a song its lyrics alone answer for has to say why it is listed.
     */
    fun withoutSongsFoundByName(normalizedQuery: String, songs: Map<String, SearchableSong>): Map<String, LyricsMatch> =
        if (byFileName.isEmpty()) byFileName else byFileName.filterKeys { songs[it]?.matches(normalizedQuery) == false }

    companion object {
        val None = LyricsMatches(LyricsQuery.Empty, emptyMap())
    }
}
