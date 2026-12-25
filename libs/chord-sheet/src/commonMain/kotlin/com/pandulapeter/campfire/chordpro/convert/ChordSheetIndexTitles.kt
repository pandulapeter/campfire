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
 * A songbook's titles found through its contents, for a book set in one type throughout. A contents page is one whose
 * lines are mostly found again on other pages, at least three, on three pages or more: a page of a song repeating the
 * one before it, a chorus printed again, points at one page alone, and a chorus's lines each recur on every page it is
 * printed on, where an entry names one or two. A refrain or a verse printed again takes the lines around each of its own
 * with it, which an entry leaves on its list, so a line does not name a page it stands on between or beside the same two. Of
 * a song going on over the page such lines may come out of order as well: without the page named most often its lines must
 * still be a list, or be numbered as entries are.
 * Each entry is the title of the first line naming it that stands under no chord row (a lyric singing the title stands
 * under one), on a page that is no contents page, the top of a page before any other place.
 */
internal class ChordSheetIndexTitles(val pages: Set<Int>, val titles: Set<ChordSheetSongSplit.Place>) {
    companion object {
        fun of(pages: List<List<ChordSheetSongSplit.Line>>, key: (String) -> String?): ChordSheetIndexTitles? {
            val written = pages.mapIndexed { pageIndex, page ->
                var previous: ChordSheetSongSplit.Line? = null
                page.indices.mapNotNull { lineIndex ->
                    val line = page[lineIndex]
                    val above = previous
                    if (line.text.isNotBlank()) previous = line
                    if (line.isTitleShaped) key(line.text)?.let { Entry(ChordSheetSongSplit.Place(pageIndex, lineIndex), it, titleOfCredited(line.text)?.let(key), isNumbered(line.text), above) } else null
                }
            }
            // A page may have the artist beside its title too.
            val pagesByWhole = written.flatten().groupBy({ it.key }, { it.place.page }).mapValues { it.value.toSet() }
            val entries = written.map { page -> page.map { if (it.title == null || pagesByWhole.getValue(it.key).size > 1) it else Entry(it.place, it.title, null, it.isNumbered, it.previous) } }
            val pagesByKey = entries.flatten().groupBy({ it.key }, { it.place.page }).mapValues { it.value.toSet() }
            val copies = copies(pages, key)
            val indexPages = entries.indices.filter { pageIndex ->
                val page = entries[pageIndex]
                // Its own page is among an entry's, which are counted, never copied: a refrain may stand on every page.
                val matched = page.map { entry -> pagesByKey.getValue(entry.key).let { named -> copies[entry.place]?.let { named - it + pageIndex } ?: named } }.filter { it.size > 1 }
                val pointed = matched.filter { it.size <= 3 }.map { it - pageIndex }
                matched.size >= 3 && matched.size * 2 >= page.size && pointed.size * 2 > matched.size &&
                    matched.asSequence().flatten().filter { it != pageIndex }.distinct().take(3).count() == 3 &&
                    (page.count { it.isNumbered } * 2 >= page.size || isList(pointed, page.size))
            }.toSet()
            if (indexPages.isEmpty()) return null
            val listed = indexPages.flatMap { pageIndex -> entries[pageIndex].map { it.key } }.toSet()
            val candidates = entries.filterIndexed { pageIndex, _ -> pageIndex !in indexPages }.flatten()
                .filter { it.key in listed && it.previous?.isChordRow != true }
            val titles = candidates.groupBy { it.key }.values.map { named -> (named.firstOrNull { it.previous == null } ?: named.first()).place }.toSet()
            return if (titles.size >= 2) ChordSheetIndexTitles(indexPages, titles) else null
        }

        /** Whether [pointed], the few pages each of a page's [size] lines is found on, are many songs' and not the one page a song goes on over. */
        private fun isList(pointed: List<Set<Int>>, size: Int): Boolean {
            val next = pointed.flatten().groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: return false
            val others = pointed.map { it - next }.filter { it.isNotEmpty() }
            // Of a list too, one entry is left out with that page.
            return others.size >= 2 && others.size * 2 >= size - 1 && others.flatten().distinct().size >= 2
        }

        /** Whether [text] starts with its song's number or ends in the page it points to. */
        private fun isNumbered(text: String) = text.trim().let { it.firstOrNull()?.isDigit() == true || it.lastOrNull()?.isDigit() == true }

        /** The few pages each line is printed on together with two more in a row it stands in ([RUN]), by its place. */
        private fun copies(pages: List<List<ChordSheetSongSplit.Line>>, key: (String) -> String?): Map<ChordSheetSongSplit.Place, Set<Int>> {
            val runs = pages.flatMapIndexed { pageIndex, page ->
                page.indices.filterNot { page[it].isChordRow }.mapNotNull { index -> key(page[index].text)?.let { ChordSheetSongSplit.Place(pageIndex, index) to it } }.windowed(RUN)
            }
            val pagesByRun = runs.groupBy({ run -> run.map { it.second } }, { it.first().first.page }).mapValues { it.value.toSet() }
            val copies = mutableMapOf<ChordSheetSongSplit.Place, MutableSet<Int>>()
            for (run in runs) {
                // One on more pages than an entry names is a refrain sung all through the book, whose lines count as they are.
                val others = pagesByRun.getValue(run.map { it.second }).takeIf { it.size in 2..MOST_COPIES } ?: continue
                run.forEach { (place, _) -> copies.getOrPut(place) { mutableSetOf() } += others }
            }
            return copies
        }

        /**
         * The title of an entry with its artist behind it and the page it points to (`Title (Artist) . . . . 12`), which the
         * song's page has on a line of its own; null for any other line.
         */
        private fun titleOfCredited(text: String): String? {
            val entry = text.trimEnd()
            val number = entry.indexOfLast { !it.isDigit() } + 1
            val end = entry.substring(0, number).indexOfLast { !it.isWhitespace() && it !in LEADERS }
            if (number == entry.length || end < 0 || entry[end] != ')') return null
            return entry.substring(0, maxOf(0, entry.lastIndexOf('(', end))).takeIf { it.isNotBlank() }
        }

        /** How many printed lines in a row are found together on another page only where a song's are printed again. */
        private const val RUN = 3
        private const val MOST_COPIES = 12
        private const val LEADERS = ".\u2026\u00b7_"
    }

    /** A line that may be a title, by the [key] of its text and of the [title] in it where an artist stands behind that. */
    private class Entry(val place: ChordSheetSongSplit.Place, val key: String, val title: String?, val isNumbered: Boolean, val previous: ChordSheetSongSplit.Line?)
}
