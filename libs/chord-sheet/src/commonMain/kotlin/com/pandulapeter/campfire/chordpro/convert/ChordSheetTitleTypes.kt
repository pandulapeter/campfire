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

import com.pandulapeter.campfire.chordpro.convert.ChordSheetSongSplit.Line
import com.pandulapeter.campfire.chordpro.convert.ChordSheetSongSplit.Place

/**
 * The titles of a book, by the type (size, weight, and heading style) that opens songs all through it, wherever on a page
 * they stand. Every type is counted over the whole document: a title's lines differ, each has a song under it, and few are
 * anything but a title. Openings on [FEWEST_PAGES] pages at least are what makes a book: a single song's labels in a
 * language the headings do not know, its bold verse starts, or a web page's clutter do as much on a page or two, and are
 * left to [ChordSheetSongSplit]'s rule for a page's lead.
 *
 * A web page's own headings (`About the song`, `Comments`) do as much over a long one, so [FEWEST_PLAYED] of the openings
 * have chords under them, but in a book of [FEWEST_SILENT] or more, which may be of words alone.
 *
 * A book whose titles have no type of their own is told by the numbers it counts its songs by.
 */
internal class ChordSheetTitleTypes private constructor(
    /** The lines that open a song. */
    val titles: Set<Place>,
    /** The lines of a title's type with no song of their own, only the next title under them: a chapter's name. */
    val headings: Set<Place>,
) {
    private data class Type(val size: Double, val isBold: Boolean, val isHeading: Boolean)

    /**
     * A printed line with its place and its [index] among the printed ones. [sheet] is its page, or what a page would hold
     * of a document that breaks into none, as a Word file whose pages were never laid out does.
     */
    private class Entry(val index: Int, val place: Place, val sheet: Int, val line: Line, val type: Type, val isLead: Boolean, val isWrapped: Boolean, val isUnderChordRow: Boolean) {
        /** In a book a line ending in a colon (`All:`) says who sings or what follows, though set as its titles are; a numbered one is a title. */
        val isTitleShaped = line.isTitleShaped && !isUnderChordRow && (!line.text.trimEnd().endsWith(':') || ChordSheetSongNumbers.of(line.text) != null) && line.text.length <= LONGEST_TITLE && line.text.count(Char::isLetter) >= 2
        val canOpen = isTitleShaped && !isWrapped
    }

    /** A type that opens songs and the lines it opens them with; [isLeadOnly] where only the ones atop a page do. */
    private class Opener(val type: Type, val openings: List<Entry>, val isLeadOnly: Boolean)

    companion object {
        fun of(pages: List<List<Line>>, profile: ChordSheetProfile): ChordSheetTitleTypes? {
            if (pages.size in 2 until FEWEST_PAGES) return null
            val entries = entries(pages)
            val openers = openers(entries, pages.size, profile)
            // The credit under every title opens as many lines as the titles do.
            val main = openers.filterNot { opener -> openers.any { it.type.size > opener.type.size && standsUnder(opener, it.type, entries) } }
                .maxWithOrNull(compareBy({ it.openings.size }, { it.type.size }))
            val joined = if (main == null || main.isLeadOnly) emptyList() else openers.filter { joins(it, main, entries) }
            val typed = (listOfNotNull(main) + joined).flatMap { it.openings }
            // A text without pages is as likely one a page's list was copied into, which has no types to tell it by.
            val counted = (if (pages.size == 1) emptyList() else counted(entries)).takeIf { it.size * 5 > typed.size * 6 }.orEmpty()
            val openings = (typed + counted).distinctBy { it.index }.sortedBy { it.index }.takeIf { it.size >= FEWEST_SILENT || played(it, entries) >= FEWEST_PLAYED } ?: return null
            // A chapter's name is told by its own larger type: two titles of the songs' type in a row are a song the reading lost.
            val headings = openings.zipWithNext().filter { (opening, next) -> next.index == opening.index + 1 && main != null && opening.type.size > main.type.size && next.type == main.type }.map { it.first.place }.toSet()
            return ChordSheetTitleTypes(openings.map { it.place }.toSet() - headings, headings)
        }

        /** How many of [openings] have a chord row before the next one. */
        private fun played(openings: List<Entry>, entries: List<Entry>) = openings.indices.count { index ->
            (openings[index].index + 1 until (openings.getOrNull(index + 1)?.index ?: entries.size)).any { entries[it].line.isChordRow }
        }

        private fun entries(pages: List<List<Line>>): List<Entry> {
            // Sizes a rounding apart are one type's, by the step from the smallest of them, so that no line is of two.
            // Chords or a capo printed far behind a title in a type of their own do not make its type another.
            val titles = pages.map { page -> page.map { ChordSheetHeaderParts.titleAndTail(it.line).first() } }
            val sizes = titles.flatten().map(ChordSheetSongSplit::size).distinct().sorted()
            var step = 0.0
            val steps = sizes.associateWith { size -> if (size > step * (1 + ChordSheetProfile.SAME_SIZE)) step = size; step }
            val entries = mutableListOf<Entry>()
            pages.forEachIndexed { pageIndex, page ->
                var previous: Type? = null
                var isLead = true
                page.forEachIndexed { lineIndex, line ->
                    if (line.text.isBlank()) return@forEachIndexed
                    val title = titles[pageIndex][lineIndex]
                    val type = Type(steps.getValue(ChordSheetSongSplit.size(title)), ChordSheetSongSplit.isBold(title), line.line.isHeading)
                    entries += Entry(entries.size, Place(pageIndex, lineIndex), if (pages.size == 1) entries.size / LINES_OF_A_PAGE else pageIndex, line, type, isLead, previous == type, ChordSheetSongSplit.isUnderChordRow(page, lineIndex))
                    previous = type.takeUnless { line.isChordRow }
                    isLead = false
                }
            }
            return entries
        }

        private fun openers(entries: List<Entry>, pageCount: Int, profile: ChordSheetProfile): List<Opener> = entries.filterNot { it.line.isChordRow }.groupBy { it.type }.mapNotNull { (type, lines) ->
            val isLarger = type.isHeading || type.size > profile.bodySize * SLIGHTLY_LARGER
            if (!isLarger && !type.isBold) return@mapNotNull null
            val openings = lines.filter { it.canOpen }
            val leads = openings.filter { it.isLead }
            when {
                opensSongs(openings, entries.size) && lines.size <= openings.size * (if (isLarger) MOST_LINES_A_TITLE else MOST_BOLD_LINES_A_TITLE) &&
                    lines.count { it.isUnderChordRow } * 5 <= openings.size -> Opener(type, openings, isLeadOnly = false)
                // One song a page: what else the type sets (a bold chorus) stands further down.
                leads.size * 2 >= pageCount && lines.size * 3 <= entries.size && opensSongs(leads, entries.size) -> Opener(type, leads, isLeadOnly = true)
                else -> null
            }
        }

        /** Whether [openings] differ, have a few lines each before the next one, and are spread over a book's pages. */
        private fun opensSongs(openings: List<Entry>, lineCount: Int): Boolean {
            if (openings.distinctBy { it.sheet }.size < FEWEST_PAGES) return false
            val followed = openings.indices.count { index -> (openings.getOrNull(index + 1)?.index ?: lineCount) - openings[index].index > FEWEST_LINES }
            return followed * 4 >= openings.size * 3 && openings.distinctBy { ChordSheetSongSplit.words(it.line.text) }.size * 4 >= openings.size * 3
        }

        /**
         * Whether [opener] sets titles beside [main]'s, larger or about as large and as bold: a book fits a long title in a
         * smaller type, or gives its chapters a larger one. The credit under every title is no title.
         */
        private fun joins(opener: Opener, main: Opener, entries: List<Entry>) = opener !== main && !opener.isLeadOnly && (opener.type.isBold || !main.type.isBold) &&
            opener.type.size >= main.type.size * SMALLEST_BESIDE && !standsUnder(opener, main.type, entries)

        /** Whether most of [opener]'s lines stand right under one of [type]. */
        private fun standsUnder(opener: Opener, type: Type, entries: List<Entry>) = opener.openings.count { opening ->
            !opening.isLead && entries[opening.index - 1].let { it.type == type && !it.line.isChordRow }
        } * 2 > opener.openings.size

        /** The lines whose numbers count a whole book's songs, each of them longer than a numbered verse. */
        private fun counted(entries: List<Entry>): List<Entry> {
            val numbered = entries.mapNotNull { entry -> ChordSheetSongNumbers.of(entry.line.text)?.let { entry to it.value } }
            val candidates = numbered.indices.filter { numbered[it].first.isTitleShaped }
            val numbers = candidates.map { at ->
                val (entry, number) = numbered[at]
                ChordSheetSongNumbers.Numbered(entry.index, number, isStartedOver = numbered.getOrNull(at + 1)?.let { (_, next) -> next <= number } == true)
            }
            val chain = ChordSheetSongNumbers.longestChain(numbers, FEWEST_LINES).map { numbered[candidates[it]].first }
            val lengths = chain.zipWithNext { opening, next -> next.index - opening.index }.sorted()
            return chain.takeIf { it.size >= FEWEST_COUNTED && lengths[lengths.size / 2] >= LINES_OF_A_SONG && it.distinctBy { entry -> entry.sheet }.size >= FEWEST_PAGES }.orEmpty()
        }

        private const val FEWEST_PAGES = 5
        private const val FEWEST_PLAYED = 5
        private const val FEWEST_SILENT = 40
        private const val LINES_OF_A_PAGE = 40
        private const val FEWEST_LINES = 4
        private const val LONGEST_TITLE = 90

        /** How many lines of a type a title is, wrapped ones included, in a type larger than the text and in one only bolder. */
        private const val MOST_LINES_A_TITLE = 3.0
        private const val MOST_BOLD_LINES_A_TITLE = 1.5

        /** The size, against the text's, a type counted all through a book needs, less than a single title's by its look. */
        private const val SLIGHTLY_LARGER = 1.04
        private const val SMALLEST_BESIDE = 0.88

        private const val FEWEST_COUNTED = 20
        private const val LINES_OF_A_SONG = 8
    }
}
