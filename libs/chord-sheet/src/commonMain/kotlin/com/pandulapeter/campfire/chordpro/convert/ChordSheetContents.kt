/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

/**
 * The pages of a document of songs that list them, its contents and its indexes, and the cover and the imprint before
 * them: no song to import, wherever they ended up when the document was cut. The split has already read them for where
 * songs start. A page is left out only where it is recognisably one of these: a song too many is unticked in the review,
 * a song missing is never noticed.
 */
internal object ChordSheetContents {

    /**
     * [parts], the songs a document was cut into, without its lists of them and its cover. A list is told a page at a time,
     * by [firstLines] (the document's line each of its pages starts at), since an index follows the last song and a cover
     * comes before the contents in one part. A document of one or two songs lists none. Where most of the songs have chords, the
     * parts before the first and after the last of those are read for a cover and for lists by their page numbers, though a line
     * of theirs is set as the titles are: a cover's first page has nothing in the type of the text ([bodySize]).
     */
    suspend fun songs(parts: List<List<Rendered>>, firstLines: List<Int>, bodySize: Double, pause: suspend () -> Unit): List<List<Rendered>> {
        if (parts.size < 3) return parts
        val titles = parts.map(::titleOf)
        val counts = HashMap<String, Int>()
        titles.forEach { title -> if (title != null) counts[title] = (counts[title] ?: 0) + 1 }
        // The contents are a part or two of the document themselves, and a small one lists only the rest.
        val fewestNamed = (parts.size * 3 / 5).coerceIn(2, FEWEST_NAMED)
        // The contents open a part of their own, so what stands before the first title may be several.
        val firstTitled = parts.indexOfFirst { part -> part.firstOrNull { it.text.isNotBlank() }?.isSongTitle == true }
        val pagesOfParts = parts.mapIndexed { index, part ->
            pause()
            pagesOf(part, firstLines).map { lines -> Page(lines, entriesOf(lines, titles[index], counts)) }
        }
        val played = pagesOfParts.indices.filter { index -> pagesOfParts[index].any { it.isPlayed } }
        val book = if (played.size * 2 >= parts.size) played.first()..played.last() else parts.indices
        val firstPage = Page(parts.flatten().takeWhile { line -> line.origin?.let { it < firstLines[1] } != false }, emptyMap())
        val hasCover = firstPage.isCover && firstPage.lines.none { it.text.isNotBlank() && ChordSheetProfile.isSameSize(ChordSheetSongSplit.size(it.source), bodySize) }
        val songs = mutableListOf<List<Rendered>>()
        parts.forEachIndexed { index, part ->
            val pages = pagesOfParts[index]
            val isList = pages.map { it.isList(fewestNamed) }.toBooleanArray()
            // The last page of a list may hold a few of its lines only.
            for (page in 1 until pages.size) if (isList[page - 1] && pages[page].isListed) isList[page] = true
            if (index < firstTitled) {
                songs += front(pages, isList, isFirstPart = index == 0)
                return@forEachIndexed
            }
            val kept = pages.indices.map { page ->
                when {
                    isList[page] -> pages[page].aboveList()
                    // A song's last page may be a line or two and the year of its credit, and a book's last song may share its page with the imprint.
                    index !in book && (pages[page].isListOrImprint && pages[page].printed >= LINES_OF_A_STANZA && !holdsStanza(pages[page].lines) || hasCover && pages[page].lines.all { line -> line.origin?.let { it < firstLines[1] } != false }) -> emptyList()
                    else -> pages[page].lines
                }
            }
            // The split opens a list at the top of its page, where the song before it may end.
            val isSongEnd = isList.firstOrNull() == true && songs.isNotEmpty() && part.none { it.isSongTitle }
            if (isSongEnd) songs[songs.lastIndex] = songs.last() + kept.first()
            songs += kept.drop(if (isSongEnd) 1 else 0).flatten()
        }
        return songs.filter { song -> song.any { it.text.isNotBlank() } }
    }

    /**
     * What stands before a book's first title: a song set under none, words without chords, or a preface, each run of
     * [pages] between the lists, the cover, and the imprint a part of its own. A few lines are a cover on the document's first page alone.
     */
    private fun front(pages: List<Page>, isList: BooleanArray, isFirstPart: Boolean): List<List<Rendered>> {
        val kept = mutableListOf<MutableList<Rendered>>()
        var isOpen = false
        pages.forEachIndexed { index, page ->
            val lines = when {
                isList[index] -> page.aboveList().takeIf(::holdsStanza).orEmpty()
                page.isListOrImprint || isFirstPart && index == 0 && page.isCover -> emptyList()
                else -> page.lines
            }
            if (lines.isNotEmpty()) {
                if (!isOpen) kept += mutableListOf<Rendered>()
                kept.last() += lines
            }
            isOpen = lines.isNotEmpty() && !isList[index]
        }
        return kept
    }

    /**
     * Whether [lines] of a few words each follow one another in one type, as a stanza's or a paragraph's do and a cover's
     * do not. A script that sets no spaces, or a file that lost them, has the letters of a few words in one. A line ending
     * in a number is a list's entry.
     */
    private fun holdsStanza(lines: List<Rendered>): Boolean {
        var size = 0.0
        var count = 0
        return lines.filter { it.text.isNotBlank() }.any { line ->
            val lineSize = ChordSheetSongSplit.size(line.source)
            val isSung = !line.text.endsWithNumber() && (words(line.text).size >= FEWEST_SUNG_WORDS || line.text.count(Char::isLetter) >= FEWEST_SUNG_LETTERS)
            count = if (!isSung) 0 else if (count > 0 && ChordSheetProfile.isSameSize(lineSize, size)) count + 1 else 1
            size = lineSize
            count == LINES_OF_A_STANZA
        }
    }

    /** Whether a line ends in a page's number, as one ending in how often it is sung (`x2`) does not. */
    private fun String.endsWithNumber(): Boolean {
        val text = trimEnd()
        val before = text.indexOfLast { !it.isDigit() }
        return before < text.lastIndex && (before < 0 || text[before] !in TIMES)
    }

    /** The [lines] of one part on one page, and which of them, by index, name another part's title, with that title. */
    private class Page(val lines: List<Rendered>, private val entries: Map<Int, String>) {
        val printed = lines.count { it.text.isNotBlank() }
        val chordRows = ChordSheetConverter.chordCandidates(lines).let { candidates -> lines.indices.count { candidates[it] != null || ChordSheetSpellings.isRowOfSeveral(lines[it].text) } }

        /** More than the stray letters of an index (`A`, `B`) or a preface's words read as chords. */
        val isPlayed get() = chordRows * MOST_STRAY_CHORDS > printed

        /** Whether at least half of the lines name a song, which a stanza singing one's title does not. A number may stand on a line of its own. */
        val isListed get() = !isPlayed && entries.isNotEmpty() && entries.size * 2 >= lines.count { line -> line.text.any(Char::isLetter) }

        /** A list names each song about once, and a song sings its few words, some of which are others' titles, over and over. */
        fun isList(fewestNamed: Int) = isListed && entries.size >= 2 && entries.values.distinct().size.let { it >= fewestNamed && it * 2 >= entries.size }

        /** Whether the page, standing before a book's songs, is a list by the page numbers its lines end in, holding no stanza beside them, or an imprint. */
        val isListOrImprint get() =
            !isPlayed && (lines.count { it.text.endsWithNumber() } * 5 >= printed * 2 && !holdsStanza(lines) || lines.any { imprint in it.text })

        /** Whether the page, a book's first, is its cover. */
        val isCover get() = !isPlayed && printed <= MOST_COVER_LINES && !holdsStanza(lines)

        /** The end of a song an index starts under, but not the index's own heading. */
        fun aboveList(): List<Rendered> = lines.subList(0, entries.keys.min()).takeIf { above -> above.count { it.text.isNotBlank() } > MOST_HEADING_LINES }.orEmpty()
    }

    /** The lines of [part] a page at a time; one written for the sheet rather than read from it stays with those before it. */
    private fun pagesOf(part: List<Rendered>, firstLines: List<Int>): List<List<Rendered>> {
        val pages = mutableListOf<MutableList<Rendered>>()
        var page = -1
        for (line in part) {
            val linePage = line.origin?.let { origin -> firstLines.binarySearch(origin).let { if (it >= 0) lastPageAt(firstLines, it) else -it - 2 } } ?: page
            if (pages.isEmpty() || linePage != page) pages += mutableListOf<Rendered>()
            page = linePage
            pages.last() += line
        }
        return pages
    }

    /** The page holding the line [firstLines] has at [found]: an empty page starts at the same line as the next one. */
    private fun lastPageAt(firstLines: List<Int>, found: Int): Int {
        var page = found
        while (page + 1 < firstLines.size && firstLines[page + 1] == firstLines[page]) page++
        return page
    }

    /**
     * The lines, by index, that start or end with another part's title (`1. Red River Valley ....... 2`, `Newton – Amazing
     * Grace 3`), and that title. [counts] counts the parts each title opens, so one the part ([ownTitle]) shares with
     * another song still counts.
     */
    private fun entriesOf(lines: List<Rendered>, ownTitle: String?, counts: Map<String, Int>): Map<Int, String> = buildMap {
        lines.forEachIndexed { index, line ->
            entryTitle(words(line.text)) { title -> (counts[title] ?: 0) > if (title == ownTitle) 1 else 0 }?.let { put(index, it) }
        }
    }

    /**
     * The longest title [isTitle] accepts that the [words] of a line start with, else the longest they end with. The
     * prefixes and suffixes are probed one by one, never a title scanned per line, so a book of thousands of songs is
     * read in linear time; a line longer than [MAX_ENTRY_WORDS] is a lyric, never an entry.
     */
    private fun entryTitle(words: List<String>, isTitle: (String) -> Boolean): String? {
        if (words.isEmpty() || words.size > MAX_ENTRY_WORDS) return null
        val prefix = StringBuilder()
        val prefixes = words.map { word -> prefix.apply { if (isNotEmpty()) append(' ') }.append(word).toString() }
        prefixes.lastOrNull(isTitle)?.let { return it }
        val suffix = StringBuilder()
        return words.asReversed().map { word -> suffix.insert(0, if (suffix.isEmpty()) word else "$word ").toString() }.lastOrNull(isTitle)
    }

    /** The words of the first line of [part] that has any. */
    private fun titleOf(part: List<Rendered>) = part.firstNotNullOfOrNull { line -> words(line.text).takeIf { it.isNotEmpty() }?.joinToString(" ") }

    private fun words(text: String) = text.lowercase().split(nonLetters).filter { it.isNotEmpty() }

    /** What separates the words an entry is compared by, so numbers, dot leaders, and page numbers drop out. */
    private val nonLetters = Regex("[^\\p{L}]+")

    /** The most words an entry holds; a longer line is a lyric. */
    private const val MAX_ENTRY_WORDS = 24

    /** How many titles a list names at least where there are as many: an "Alleluia" sings the titles of two or three others. */
    private const val FEWEST_NAMED = 5

    /** One line in this many read as a chord row is a letter of an index, not a song's chords. */
    private const val MOST_STRAY_CHORDS = 10

    /** The most lines over a list that are its heading, not a song's end. */
    private const val MOST_HEADING_LINES = 2

    /** The most lines of a cover, where they hold no stanza. */
    private const val MOST_COVER_LINES = 8
    private const val TIMES = "xX\u00d7"
    private const val LINES_OF_A_STANZA = 4
    private const val FEWEST_SUNG_WORDS = 3
    private const val FEWEST_SUNG_LETTERS = 15

    /** The number a printed book is registered by, a book of music by the second. */
    private val imprint = Regex("\\bIS[BM]N\\b")
}
