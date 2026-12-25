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
 * printed on, where an entry names one or two. Each entry is the title of the first line naming it that stands under no
 * chord row (a lyric singing the title stands under one), on a page that is no contents page, the top of a page before
 * any other place.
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
                    if (line.isTitleShaped) key(line.text)?.let { Entry(ChordSheetSongSplit.Place(pageIndex, lineIndex), it, titleOfCredited(line.text)?.let(key), above) } else null
                }
            }
            // A page may have the artist beside its title too.
            val pagesByWhole = written.flatten().groupBy({ it.key }, { it.place.page }).mapValues { it.value.toSet() }
            val entries = written.map { page -> page.map { if (it.title == null || pagesByWhole.getValue(it.key).size > 1) it else Entry(it.place, it.title, null, it.previous) } }
            val pagesByKey = entries.flatten().groupBy({ it.key }, { it.place.page }).mapValues { it.value.toSet() }
            val indexPages = entries.indices.filter { pageIndex ->
                // Its own page is among an entry's, which are counted, never copied: a refrain may stand on every page.
                val matched = entries[pageIndex].map { entry -> pagesByKey.getValue(entry.key) }.filter { it.size > 1 }
                val pointed = matched.count { it.size <= 3 }
                matched.size >= 3 && matched.size * 2 >= entries[pageIndex].size && pointed * 2 > matched.size &&
                    matched.asSequence().flatten().filter { it != pageIndex }.distinct().take(3).count() == 3
            }.toSet()
            if (indexPages.isEmpty()) return null
            val listed = indexPages.flatMap { pageIndex -> entries[pageIndex].map { it.key } }.toSet()
            val candidates = entries.filterIndexed { pageIndex, _ -> pageIndex !in indexPages }.flatten()
                .filter { it.key in listed && it.previous?.isChordRow != true }
            val titles = candidates.groupBy { it.key }.values.map { named -> (named.firstOrNull { it.previous == null } ?: named.first()).place }.toSet()
            return if (titles.size >= 2) ChordSheetIndexTitles(indexPages, titles) else null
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

        private const val LEADERS = ".\u2026\u00b7_"
    }

    /** A line that may be a title, by the [key] of its text and of the [title] in it where an artist stands behind that. */
    private class Entry(val place: ChordSheetSongSplit.Place, val key: String, val title: String?, val previous: ChordSheetSongSplit.Line?)
}
