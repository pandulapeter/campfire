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
 * Where a document's songs start. A songbook sets every song's title in one type, the type that opens more than one
 * song: a cover or a contents page set in a type of its own opens one at most, so the first title of the document is
 * not the type's measure. A song running onto another page keeps it whole even where that page starts with a line
 * [ChordSheetConverter] would take for a title on its own, such as a chorus set in bold, and a page repeating the title
 * of the song it continues (`Title (cont.)`) never opens one. A type standing out by its size opens a song on any line
 * of a page, as a typeset songbook runs one song after another; a bold title of the body's size, which many sheets set a
 * chorus in too, only at the top of a page.
 *
 * A book is looked at as a whole first ([ChordSheetTitleTypes]), and by the above only where no type opens songs all through it.
 *
 * Its contents tell a title where the type cannot: a line listed together with the others on a page of their own
 * ([ChordSheetIndexTitles]) opens a song where it stands on another page, in the titles' type where they have one, so a
 * title of the body's size with a bold chorus under it opens its song too. A songbook set in one type throughout tells
 * its titles by its contents alone.
 */
internal object ChordSheetSongSplit {
    /**
     * A page's line as the split sees it, without what is printed far behind a title ([ChordSheetHeaderParts.titleAndTail]). [isTitleShaped] is whether nothing but its type keeps it from being a title
     * (no chord row, heading, or field), [isTitle] whether the converter takes it for a title on its page by its type, asked
     * only of a page's first line.
     */
    class Line(val text: String, val line: ChordSheet.Line, val isChordRow: Boolean, val isTitleShaped: Boolean, val isTitle: Boolean)

    /** A place in the document: the [line]th line of page [page]. */
    data class Place(val page: Int, val line: Int) {
        companion object {
            val ORDER = compareBy<Place>({ it.page }, { it.line })
        }
    }

    /**
     * The song openings and the lines left out (a repeated title, a chapter's name, the number over a title), by place, the document's first line
     * always an opening. [numbers] is how many characters of an opening's text, from its first that is not blank, are the
     * number the songbook counts its songs by, [titles] the openings a book's type or its contents name as titles whatever their look.
     */
    class Cuts(val opens: Set<Place>, val dropped: Set<Place>, val numbers: Map<Place, Int>, val titles: Set<Place>)

    fun cuts(pages: List<List<Line>>, profile: ChordSheetProfile): Cuts {
        val leads = pages.mapIndexed { pageIndex, page -> page.indexOfFirst { it.text.isNotBlank() }.takeIf { it >= 0 }?.let { lead(pages, Place(pageIndex, it)) } }
        val index = ChordSheetIndexTitles.of(pages, ::key)
        val types = ChordSheetTitleTypes.of(pages, profile)
        val reference = if (types != null) null else reference(leads.filterNotNull().filter { it.line.isTitle }, profile, index?.titles.orEmpty())
        val typed = reference?.let { typedOpenings(pages, leads, it, profile) }.orEmpty()
        val byType = typed.distinctBy { comparableWords(it.line.text) }.size >= 2
        val typeTitles = types?.titles.orEmpty().map { pages[it.page][it.line] }
        val named = typeTitles.mapTo(mutableSetOf()) { key(it.text) }
        val looks = typeTitles.map { it.line }.distinctBy { Triple(size(it), isBold(it), it.isHeading) }
        // A title's credit may be as bold as it is. That is one where the book has no other of the name, atop its page in a size of its own or in the others' look under a box printed beside it.
        fun isUnnamed(place: Place) = pages[place.page][place.line].let { line -> types != null && isBold(line.line) && key(line.text) !in named && (place == leads[place.page]?.place || looks.any { isSameType(it, line.line) }) }
        // An index of artists names the credit under each title too, which is never in the titles' type, and an entry
        // wrapped by its column names the rest of a title wrapped by its own.
        val listed = index?.titles.orEmpty().filter { place ->
            // An index of first lines names one inside a song too, set as every other line of it, and the one under each title.
            if (types != null) return@filter !pages[place.page][place.line].text.trimEnd().endsWith(':') && (standsOut(lead(pages, place), profile) || isCounted(pages, place) || isUnnamed(place)) && printedAbove(pages, place, count = 3).none { it in types.titles }
            reference == null || !byType || isSameType(pages[place.page][place.line].line, reference.line.line) && !isWrapped(pages, place, reference)
        }
        // A type that a few of a book's titles happen to stand out by does not outweigh contents naming a song atop page after page.
        val atop = index?.titles.orEmpty().filter { it == leads[it.page]?.place }.toSet()
        val told = atop.takeIf { it.size >= FEWEST_ATOP && it.size > (types?.titles ?: typed).size * 2 }.orEmpty()
        val titles = types?.titles.orEmpty() + told + if (told.isEmpty()) listed.filter(::isUnnamed) else listed
        val openings = titles + types?.numbered.orEmpty().keys + (if (byType) typed.map { it.place } else emptyList()) + listed
        val opens = mutableSetOf(Place(0, 0))
        val dropped = mutableSetOf<Place>()
        var title = leads.firstOrNull()?.takeIf { it.line.isTitle || it.place in openings }
        pages.indices.forEach { pageIndex ->
            val lead = leads[pageIndex] ?: return@forEach
            val current = title
            when {
                pageIndex == 0 -> Unit
                current != null && repeatsTitle(lead, current) -> if (isRunningTitle(lead, current, profile)) dropped += lead.place
                lead.place in openings || index != null && pageIndex in index.pages && pageIndex - 1 !in index.pages -> {
                    opens += lead.place
                    title = lead
                }
            }
            pages[pageIndex].indices.filter { it > lead.place.line }.map { Place(pageIndex, it) }.filter { it in openings }.forEach { place ->
                val opening = lead(pages, place)
                // The page's running title stands over its song's own.
                if (lead.place !in openings && printedAbove(pages, place, count = 2).singleOrNull() == lead.place && comparableWords(lead.line.text) == comparableWords(opening.line.text)) dropped += lead.place
                if (title?.let { repeatsTitle(opening, it) && !(place in types?.titles.orEmpty() && isAnotherSong(pages, opening, it, profile)) } != true) {
                    opens += place
                    title = opening
                }
            }
        }
        // A chapter's name the contents list too opens none: it is larger than the title right under it.
        opens.sortedWith(Place.ORDER).zipWithNext().filter { (place, next) -> next in types?.titles.orEmpty() && isRightOver(pages, place, next) }.forEach { (place, _) ->
            opens -= place
            dropped += place
        }
        // The document's first place is an opening even where its first page has no line at all (a PDF's blank cover).
        val songs = opens.sortedWith(Place.ORDER).associateWith { pages.getOrNull(it.page)?.getOrNull(it.line)?.text.orEmpty() }
        if (opens.size > 1) pages.forEachIndexed { pageIndex, page -> page.forEachIndexed { lineIndex, line -> if (isContinuation(line.text)) dropped += Place(pageIndex, lineIndex) } }
        // A number alone on the line over a book's title counts the songs or the pages, and is no part of the song before it.
        if (types != null) dropped += opens.mapNotNull { place -> lineAbove(pages, place) }.filter { it !in opens && pages[it.page][it.line].text.trim().matches(bareNumber) }
        return Cuts(opens, dropped + types?.headings.orEmpty(), ChordSheetSongNumbers.leading(songs) + types?.numbered.orEmpty(), titles)
    }

    /** Whether [lead] is set apart from the text around it by its look, whatever the type of the book's other titles. */
    private fun standsOut(lead: Lead, profile: ChordSheetProfile) =
        lead.line.line.isHeading || profile.isLarger(size(lead.line.line)) || isBold(lead.line.line) && !lead.isFollowedByBold

    /**
     * Whether the line at [place] is a title numbered as in the contents rather than one more of their entries, which another
     * follows. A first verse is numbered too, so a 1 says nothing.
     */
    private fun isCounted(pages: List<List<Line>>, place: Place): Boolean {
        val page = pages[place.page]
        if ((ChordSheetSongNumbers.of(page[place.line].text)?.value ?: return false) <= 1) return false
        return (place.line + 1..page.lastIndex).firstOrNull { page[it].text.isNotBlank() }?.let { ChordSheetSongNumbers.of(page[it].text) == null } != false
    }

    /** A line with what the type rules ask of the lines under it. */
    private class Lead(val place: Place, val line: Line, val isFollowedByBold: Boolean)

    private fun lead(pages: List<List<Line>>, place: Place): Lead {
        val page = pages[place.page]
        val next = (place.line + 1..page.lastIndex).firstOrNull { page[it].text.isNotBlank() && !page[it].isChordRow }?.let(page::get)
        return Lead(place, page[place.line], next != null && isBold(next.line))
    }

    /**
     * The first title whose type opens two songs of different titles, else the document's first title, whose type then
     * opens no other song unless it opens one more page. Past the first title, a type of the body's size counts only
     * where the contents ([listed]) name two of its openings: a sheet sets a part's name (`Repeat Chorus`, `Middle
     * eight`) bold at the body's size as often as a title, and a contents page never lists one.
     */
    private fun reference(titles: List<Lead>, profile: ChordSheetProfile, listed: Set<Place>): Lead? {
        val first = titles.firstOrNull() ?: return null
        if (titles.count { opensSong(it, first, profile) } >= 2) return first
        return titles.firstOrNull { candidate ->
            val opened = titles.filter { opensSong(it, candidate, profile) }
            val standsOut = candidate.line.line.isHeading || profile.isLarger(size(candidate.line.line))
            (standsOut || opened.count { it.place in listed } >= 2) && opened.distinctBy { comparableWords(it.line.text) }.size >= 2
        } ?: first
    }

    /**
     * The page leads, and where the type stands out by its size the lines anywhere on a page, that open a song. A type
     * that as often sets a lyric under a chord row of its size as anything else is the song's own, standing out only from
     * the rest of the page (a sheet printed beside or under a box of small print): it opens no song past a page's lead.
     */
    private fun typedOpenings(pages: List<List<Line>>, leads: List<Lead?>, reference: Lead, profile: ChordSheetProfile): List<Lead> {
        val anywhere = reference.line.line.isHeading || profile.isLarger(size(reference.line.line))
        val firsts = mutableListOf<Lead>()
        val candidates = mutableListOf<Pair<Place, Boolean>>()
        pages.indices.forEach { pageIndex ->
            val lead = leads[pageIndex] ?: return@forEach
            val page = pages[pageIndex]
            if (opensSong(lead, reference, profile)) firsts += lead
            if (!anywhere) return@forEach
            page.indices.filter { it > lead.place.line }.forEach { lineIndex ->
                val line = page[lineIndex]
                val place = Place(pageIndex, lineIndex)
                if (line.isTitleShaped && isSameType(line.line, reference.line.line) && !isWrapped(pages, place, reference)) {
                    candidates += place to isUnderChordRow(page, lineIndex)
                }
            }
        }
        if (candidates.count { it.second } * 2 >= candidates.size) return firsts
        return (firsts + candidates.map { lead(pages, it.first) }).sortedWith(compareBy({ it.place.page }, { it.place.line }))
    }

    /**
     * Whether the line at [index] of [page] is sung under the chord row right above it, set in its size, bold or not. A lone
     * letter in the margin (a thumb index's `A`) reads as a chord too, and stands over nothing.
     */
    fun isUnderChordRow(page: List<Line>, index: Int) = page.getOrNull(index - 1)
        ?.let { it.isChordRow && ChordSheetProfile.isSameSize(size(it.line), size(page[index].line)) && standsOver(it.line, page[index].line) } == true

    private fun standsOver(row: ChordSheet.Line, line: ChordSheet.Line): Boolean {
        val chords = row.ink
        val words = line.ink
        return chords.isNotEmpty() && words.isNotEmpty() && chords.minOf { it.start } < words.maxOf { it.end } && chords.maxOf { it.end } > words.minOf { it.start }
    }

    /** The [count] printed lines but chord rows above [place] on its page. */
    private fun printedAbove(pages: List<List<Line>>, place: Place, count: Int): List<Place> =
        (place.line - 1 downTo 0).asSequence().filter { pages[place.page][it].let { line -> line.text.isNotBlank() && !line.isChordRow } }.take(count).map { Place(place.page, it) }.toList()

    /** The printed line right above [place] on its page. */
    private fun lineAbove(pages: List<List<Line>>, place: Place): Place? =
        (place.line - 1 downTo 0).firstOrNull { pages.getOrNull(place.page)?.getOrNull(it)?.text?.isNotBlank() == true }?.let { Place(place.page, it) }

    /** Whether the line at [place] stands over the one at [next] with nothing but numbers between the two, in larger type. */
    private fun isRightOver(pages: List<List<Line>>, place: Place, next: Place) = place.page == next.page && size(pages[place.page][place.line].line) > size(pages[next.page][next.line].line) &&
        pages[place.page].subList(place.line + 1, next.line).none { it.text.any(Char::isLetter) }

    /** Whether the line at [place] goes on with a title wrapped by its column, which it does in the title's type. */
    private fun isWrapped(pages: List<List<Line>>, place: Place, reference: Lead) =
        pages[place.page].subList(0, place.line).lastOrNull { it.text.isNotBlank() }?.let { isSameType(it.line, reference.line.line) } == true

    /**
     * A title set no larger than the body text is told apart only by being bold, which is how many sheets set a chorus;
     * a chorus has more bold lyrics under its first line, a title has its credit or the first verse.
     */
    private fun opensSong(lead: Lead, reference: Lead, profile: ChordSheetProfile) = lead.line.isTitle && isSameType(lead.line.line, reference.line.line) &&
        (lead.line.line.isHeading || profile.isLarger(size(lead.line.line)) || !lead.isFollowedByBold)

    private fun isSameType(line: ChordSheet.Line, other: ChordSheet.Line): Boolean {
        val size = size(line)
        return line.isHeading == other.isHeading && ChordSheetProfile.isSameSize(size(other), size) && isBold(line) == isBold(other)
    }

    /** Whether [lead] names the song [title] opened: its words, then nothing but a continuation's or a page's marks. */
    private fun repeatsTitle(lead: Lead, title: Lead): Boolean {
        val words = comparableWords(lead.line.text)
        val titleWords = comparableWords(title.line.text)
        return lead.place != title.place && titleWords.isNotEmpty() && words.take(titleWords.size) == titleWords &&
            words.drop(titleWords.size).all { it in continuationWords || it.all(Char::isDigit) }
    }

    /**
     * Whether [lead], a title in its book's type, names a song of its own though it repeats [title]'s name word for word: a
     * song's worth of lines stands above it on its page, and more than its weight sets it apart, which a refrain singing the
     * title has as well. One nearer the top is as likely the running title of a song going on.
     */
    private fun isAnotherSong(pages: List<List<Line>>, lead: Lead, title: Lead, profile: ChordSheetProfile): Boolean {
        val above = pages[lead.place.page].subList(if (title.place.page == lead.place.page) title.place.line + 1 else 0, lead.place.line)
        return (lead.line.line.isHeading || profile.isLarger(size(lead.line.line))) && comparableWords(lead.line.text) == comparableWords(title.line.text) && above.asSequence().filter { it.text.isNotBlank() }.take(FEWEST_LINES_BETWEEN).count() == FEWEST_LINES_BETWEEN
    }

    /** Whether [word] is what a page's number is printed behind (`Page 3`). */
    fun isPageWord(word: String) = word.lowercase() in pageWords

    /** Whether [text] only says that the song goes on over the page (`(cont.)`). */
    private fun isContinuation(text: String) = text.startsWith('(') && text.endsWith(')') && comparableWords(text).let { words -> words.isNotEmpty() && words.all { it in continuationWords } }

    /**
     * A repeated title is left out when it is marked as one or set in the title's type. Bare and in the body's type it
     * is as likely the song's first lyric on the page, a chorus singing the title, which is kept.
     */
    private fun isRunningTitle(lead: Lead, title: Lead, profile: ChordSheetProfile) = comparableWords(lead.line.text).size > comparableWords(title.line.text).size ||
        isSameType(lead.line.line, title.line.line) && (lead.line.line.isHeading || profile.isLarger(size(lead.line.line)))

    /**
     * What a contents entry and its song's title share: the words, leaving out the number a songbook counts its songs
     * by and the page or song number an index ends an entry in (`Song . . . . 12`). Null for a line of numbers alone.
     */
    private fun key(text: String): String? {
        val words = comparableWords(text)
        val start = if (words.firstOrNull()?.all(Char::isDigit) == true) 1 else 0
        val end = words.indexOfLast { word -> !word.all(Char::isDigit) } + 1
        return words.subList(start, maxOf(start, end)).takeIf { it.isNotEmpty() }?.joinToString(" ")
    }

    fun size(line: ChordSheet.Line) = line.ink.maxOfOrNull { it.size } ?: 0.0

    fun isBold(line: ChordSheet.Line) = line.ink.let { spans -> spans.isNotEmpty() && spans.all { it.isBold } }

    private val bareNumber = Regex("[0-9]{1,4}[.)]?")

    /** How many pages contents name the first line of at least, for them to tell a book by themselves. */
    private const val FEWEST_ATOP = 5

    /** How many printed lines stand between two songs of one title, for the second to be another. */
    private const val FEWEST_LINES_BETWEEN = 4

    private val pageWords = setOf(
        "page", "p", "pg", "pag", "pág", "folio", "sheet", "oldal", "seite", "pagina", "página", "pagină", "strana", "stránka", "strona", "bladzijde",
        "blad", "side", "sida", "сторінка", "σελίδα", "עמוד", "صفحه",
    )
    private val continuationWords = pageWords + setOf("cont", "contd", "continued", "continuation", "continua", "folyt", "folytatás", "fortsetzung", "suite", "continuare")
}
