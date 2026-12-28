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
import kotlin.math.abs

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
 * A title is of its type by the words it opens with too, whatever stands behind them (`Title (its tune)`, `Title Someone`).
 * Which types open songs is counted on lines of one weight all through, as a verse behind a bold label is not.
 *
 * A book is told by the numbers it counts its songs by as well, whether or not their titles have a type of their own, and
 * between a number and the next one stands no other song.
 */
internal class ChordSheetTitleTypes private constructor(
    /** The lines that open a song. */
    val titles: Set<Place>,
    /** The lines of a title's type with no song of their own, only the next title under them: a chapter's name, and the page number and the part's name printed with it. */
    val headings: Set<Place>,
    /** The lines opening a song by a number they start with, titles or not, and how many characters of each, from its first that is not blank, are that number. */
    val numbered: Map<Place, Int> = emptyMap(),
) {
    private data class Type(val size: Double, val isBold: Boolean, val isHeading: Boolean)

    /**
     * A printed line with its place and its [index] among the printed ones. [sheet] is its page, or what a page would hold
     * of a document that breaks into none, as a Word file whose pages were never laid out does.
     */
    private class Entry(val index: Int, val place: Place, val sheet: Int, val line: Line, val type: Type, val isLead: Boolean, val isUnderChordRow: Boolean, previous: Entry?) {
        /** The number the line opens with. */
        val number = ChordSheetSongNumbers.of(line.text)?.value

        /** In a book a line ending in a colon (`All:`) says who sings or what follows, though set as its titles are; a numbered one is a title. */
        val isTitleShaped = line.isTitleShaped && !isUnderChordRow && (!line.text.trimEnd().endsWith(':') || number != null) && (line.text.length <= LONGEST_TITLE || line.text.replace(blanks, " ").length <= LONGEST_TITLE) && line.text.count(Char::isLetter) >= 2

        /** Whether the line goes on with a title, one of its type, or with a list, or stands under a section's name. One with a number of its own is another title. */
        private val isWrapped = previous != null && previous.type == type && !isOver(previous) && (previous.line.isTitleShaped || ChordSheetHeadings.parse(previous.line.text) != null) && (number == null || previous.number == number - 1)
        val canOpen = isTitleShaped && !isWrapped

        /** Whether [above] heads the page over all of its columns, this line being in one of them: it is no part of this line's title. */
        fun isOver(above: Entry) = above.isLead && above.line.line.column == null && line.line.column != null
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
            val used = if (main == null || main.isLeadOnly) listOfNotNull(main) else listOf(main) + openers.filter { joins(it, main, entries) }
            val typed = used.flatMap { it.openings }
            val typedByLead = entries.filter { opensByLead(it, entries.getOrNull(it.index - 1), used) }
            // A text without pages is as likely one a page's list was copied into, which has no types to tell it by.
            val counted = if (pages.size == 1) emptyList() else counted(entries, typed + typedByLead)
            if (typed.isEmpty() && counted.isEmpty()) return ofMarginNumbers(entries)
            val all = (typed + typedByLead + counted).distinctBy { it.index }.sortedBy { it.index }
            val headings = if (main == null) emptySet() else headings(all, entries, main.type)
            val openings = withoutBetween(all - headings, counted)
            if (openings.isEmpty()) return null
            val headers = headers(openings, all - headings - openings.toSet(), entries, profile)
            if (openings.size < FEWEST_SILENT && played(openings, entries) < FEWEST_PLAYED) return null
            return ChordSheetTitleTypes(openings.map { it.place }.toSet(), (headings + headers).map { it.place }.toSet())
        }

        /**
         * The chapters' names, among [openings] or not, and the lines printed with one. One is told by its own type, larger than the
         * [main] one of the songs, or by standing over the columns the next title is in: two titles of the songs' type in a row are a
         * song the reading lost. A chapter's name on a page of its own has nothing beside it but the part's name in such a type too
         * and the page's number: a stanza there under a line of its own is a short song's.
         */
        private fun headings(openings: List<Entry>, entries: List<Entry>, main: Type): Set<Entry> {
            fun isNextTo(opening: Entry, next: Entry) = entries.subList(opening.index + 1, next.index).none { it.line.text.any(Char::isLetter) }
            val over = openings.zipWithNext().filter { (opening, next) -> opening.sheet == next.sheet && isNextTo(opening, next) && (opening.type.size > main.size && next.type == main || next.isOver(opening)) }
            val apart = openings.filter { it.isLead }.flatMap { next ->
                val page = entries.subList(0, next.index).let { before -> before.takeLastWhile { it.sheet == before.last().sheet } }
                val isApart = page.none { it.line.isChordRow } && page.size <= MOST_LINES_OF_A_CHAPTER && !isShortSong(page) && page.all { entry -> entry.type.size > main.size || entry.line.text.all(Char::isDigit) }
                if (isApart) page else emptyList()
            }
            return over.mapTo(mutableSetOf()) { it.first } + apart
        }

        /** Whether [page] is a stanza under its title, a line more than a chapter's name wraps into. */
        private fun isShortSong(page: List<Entry>) = page.count { it.line.text.any(Char::isLetter) } > LINES_OF_A_STANZA &&
            page.count { comparableWords(it.line.text).size >= FEWEST_SUNG_WORDS } >= LINES_OF_A_STANZA

        /**
         * The names over songs that are of none. Over the first of [openings] on a page, where only one line has words, it is a chapter's
         * or a book's header if it is larger than the title, stands so atop other pages too, its numbers aside, or is in a type that most pages with a title have over it, and that type is unlike the text's and unlike
         * the song's that ends on the page before, whose last line may stand there, as its credit in small print may; a label (`Intro:`) is the song's under it. Of [others], set as titles are but passed over by the book's count,
         * one atop its page right over the next song is a chapter's; further down it is as likely the last line of the song before (`Ref. a cappella`).
         */
        private fun headers(openings: List<Entry>, others: List<Entry>, entries: List<Entry>, profile: ChordSheetProfile): List<Entry> {
            val atop = openings.distinctBy { it.sheet }.mapNotNull { next ->
                val page = entries.subList(0, next.index).takeLastWhile { it.sheet == next.sheet }
                val name = page.singleOrNull { it.line.text.any(Char::isLetter) }
                val last = page.firstOrNull()?.let { entries.getOrNull(it.index - 1) }
                val isHeader = name != null && !name.line.isChordRow && !name.line.text.trimEnd().endsWith(':') && name.type != last?.type && !ChordSheetProfile.isSameSize(name.type.size, profile.bodySize)
                if (isHeader) Triple(name, page, next) else null
            }
            fun header(name: Entry) = name.type to comparableWords(name.line.text).filterNot { it.all(Char::isDigit) }
            val times = atop.groupingBy { (name) -> header(name) }.eachCount()
            val timesOfType = atop.groupingBy { (name) -> name.type }.eachCount()
            val sheets = openings.distinctBy { it.sheet }.size
            val headers = atop.filter { (name, _, next) -> name.type.size > next.type.size || times.getValue(header(name)) >= FEWEST_HEADERS || timesOfType.getValue(name.type) * 2 > sheets }.flatMap { it.second }
            val firsts = openings.mapTo(mutableSetOf()) { it.index }
            // Only what has no letters may stand between a name and its song, so the next line that has some is that song.
            return headers + others.filter { name -> name.isLead && (name.index + 1..entries.lastIndex).firstOrNull { index -> entries[index].line.text.any(Char::isLetter) } in firsts }
        }

        /**
         * Whether [entry], in a type of none of [openers] as a whole, opens a song by the words it starts with, which are of one's
         * type. A label is set apart the same way from what it says behind its colon (`Guitar: C G`), and a section's name or its
         * chords from what is sung behind them (`Ref. Sing with me`).
         */
        private fun opensByLead(entry: Entry, previous: Entry?, openers: List<Opener>): Boolean {
            if (openers.isEmpty() || !entry.isTitleShaped) return false
            val words = ChordSheetHeaderParts.leadingWords(entry.line.line)
            val letters = words.filter { span -> span.text.any(Char::isLetter) }.takeIf { it.isNotEmpty() } ?: return false
            val size = letters.maxOf { it.size }
            val type = openers.firstOrNull { opener ->
                opener.type != entry.type && opener.type.isHeading == entry.type.isHeading && opener.type.isBold == letters.first().isBold && ChordSheetProfile.isSameSize(opener.type.size, size) && (!opener.isLeadOnly || entry.isLead)
            }?.type ?: return false
            if (ChordSheetConverter.isSongPart(ChordSheetText.clean(PlacedLine.text(words)))) return false
            return (entry.isLead || previous?.type != type) && letters.sumOf { it.text.count(Char::isLetter) } >= 2 &&
                words.none { ':' in it.text } && entry.line.line.spans.drop(words.size).firstOrNull { it.text.isNotBlank() }?.text?.trimStart()?.startsWith(':') != true
        }

        /**
         * [openings] without the ones between two of [counted] that follow each other in the count, unless one has a number of
         * its own the book counts nowhere else: a chorus's name, a player's note, or a chapter's name set as titles are.
         */
        private fun withoutBetween(openings: List<Entry>, counted: List<Entry>): List<Entry> {
            val numbers = counted.mapTo(mutableSetOf()) { it.number }
            var next = 0
            return openings.filter { opening ->
                while (next < counted.size && counted[next].index <= opening.index) next++
                val from = counted.getOrNull(next - 1)
                val to = counted.getOrNull(next)
                from == null || to == null || from.index == opening.index || to.number != from.number?.plus(1) ||
                    opening.number != null && (opening.number !in numbers || opening.number == from.number || opening.number == to.number) ||
                    opening.line.text.startsWith("${from.number}")
            }
        }

        /** How many of [openings] have a chord row before the next one. */
        private fun played(openings: List<Entry>, entries: List<Entry>) = openings.indices.count { index ->
            (openings[index].index + 1 until (openings.getOrNull(index + 1)?.index ?: entries.size)).any { entries[it].line.isChordRow }
        }

        private fun entries(pages: List<List<Line>>): List<Entry> {
            // Sizes a rounding apart are one type's, by the step from the smallest of them, so that no line is of two.
            val sizes = pages.flatten().map { ChordSheetSongSplit.size(it.line) }.distinct().sorted()
            var step = 0.0
            val steps = sizes.associateWith { size -> if (size > step * (1 + ChordSheetProfile.SAME_SIZE)) step = size; step }
            val entries = mutableListOf<Entry>()
            pages.forEachIndexed { pageIndex, page ->
                var previous: Entry? = null
                page.forEachIndexed { lineIndex, line ->
                    if (line.text.isBlank()) return@forEachIndexed
                    val type = Type(steps.getValue(ChordSheetSongSplit.size(line.line)), ChordSheetSongSplit.isBold(line.line), line.line.isHeading)
                    val sheet = if (pages.size == 1) entries.size / LINES_OF_A_PAGE else pageIndex
                    entries += Entry(entries.size, Place(pageIndex, lineIndex), sheet, line, type, isLead = previous == null, ChordSheetSongSplit.isUnderChordRow(page, lineIndex), previous)
                    previous = entries.last()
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
            return followed * 4 >= openings.size * 3 && openings.distinctBy { comparableWords(it.line.text) }.size * 4 >= openings.size * 3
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

        /**
         * The lines whose numbers count a whole book's songs, each of them longer than a numbered verse: most of them in the titles'
         * type ([typed]) as well, or more than those, as a page's header counting the pages is not.
         */
        private fun counted(entries: List<Entry>, typed: List<Entry>): List<Entry> {
            val numbered = entries.mapNotNull { entry -> entry.number?.let { entry to it } }
            val candidates = numbered.indices.filter { numbered[it].first.isTitleShaped }
            val numbers = candidates.map { at ->
                val (entry, number) = numbered[at]
                ChordSheetSongNumbers.Numbered(entry.index, number, isStartedOver = numbered.getOrNull(at + 1)?.let { (_, next) -> next <= number } == true)
            }
            val chain = ChordSheetSongNumbers.longestChain(numbers, FEWEST_LINES).map { numbered[candidates[it]].first }
            val lengths = chain.zipWithNext { opening, next -> next.index - opening.index }.sorted()
            val titles = typed.mapTo(mutableSetOf()) { it.index }
            val isOfTitles = chain.count { it.index in titles } * 2 > chain.size || chain.size * 5 > titles.size * 6
            return chain.takeIf { isOfTitles && it.size >= FEWEST_COUNTED && lengths[lengths.size / 2] >= LINES_OF_A_SONG && it.distinctBy { entry -> entry.sheet }.size >= FEWEST_PAGES }.orEmpty()
        }

        /**
         * The songs of a book that prints no more over them than a number in the margin beside the first line, whether a title or a
         * chord row: most stand there alone, a few are set in the line itself (`32  C      G7`). They count the book through, and
         * not its pages.
         */
        private fun ofMarginNumbers(entries: List<Entry>): ChordSheetTitleTypes? {
            val alone = entries.zipWithNext().mapNotNull { (entry, next) ->
                val (baseline, nextBaseline) = (entry.line.line.baseline ?: return@mapNotNull null) to (next.line.line.baseline ?: return@mapNotNull null)
                val isBeside = entry.sheet == next.sheet && abs(baseline - nextBaseline) < next.type.size * SAME_BASELINE
                if (isBeside) entry.line.text.trim().takeIf { text -> text.length <= 4 && text.all { it in '0'..'9' } }?.let { entry to it.toInt() } else null
            }.toMap()
            if (alone.size < FEWEST_COUNTED) return null
            val numbered = entries.mapNotNull { entry -> (alone[entry] ?: entry.number?.takeIf { numberInLine.containsMatchIn(entry.line.text) })?.let { entry to it } }
            val numbers = numbered.map { (entry, number) -> ChordSheetSongNumbers.Numbered(entry.index, number, isStartedOver = entry in alone) }
            val chain = ChordSheetSongNumbers.longestChain(numbers, FEWEST_LINES).map(numbered::get)
            val (bare, inLine) = chain.partition { it.first in alone }
            val countingPages = chain.groupingBy { (entry, number) -> number - entry.sheet }.eachCount().values.maxOrNull() ?: 0
            val lengths = chain.zipWithNext { (opening), (next) -> next.index - opening.index }.sorted()
            // Numbered verses stand so too, but are shorter.
            if (bare.size < FEWEST_COUNTED || bare.size < inLine.size || bare.size * 2 < alone.size || lengths[lengths.size / 2] < LINES_OF_A_SONG || countingPages * 2 > chain.size || chain.distinctBy { it.first.sheet }.size < FEWEST_PAGES) return null
            val places = bare.mapTo(mutableSetOf()) { it.first.place }
            return ChordSheetTitleTypes(titles = places, headings = places, numbered = inLine.associate { (entry) -> entry.place to numberInLine.find(entry.line.text)!!.value.trimStart().length })
        }

        private val blanks = Regex("\\s+")
        private val numberInLine = Regex("^\\s*[0-9]{1,4}\\s{2,}")

        /** How far apart, in ems, the baselines of what one line prints are at most. */
        private const val SAME_BASELINE = 0.2

        /** How many pages a book's small headers stand atop at least: a single line may be the small print of the song before. */
        private const val FEWEST_HEADERS = 3
        private const val FEWEST_PAGES = 5
        private const val FEWEST_PLAYED = 5
        private const val MOST_LINES_OF_A_CHAPTER = 5
        private const val LINES_OF_A_STANZA = 4
        private const val FEWEST_SUNG_WORDS = 3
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
