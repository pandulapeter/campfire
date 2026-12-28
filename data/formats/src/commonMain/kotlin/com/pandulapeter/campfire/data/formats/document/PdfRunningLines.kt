/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.document

import com.pandulapeter.campfire.chordpro.convert.ChordSheetConverter
import com.pandulapeter.campfire.chordpro.text.findAllInOnePass
import com.pandulapeter.campfire.data.formats.document.PdfLineLayout.Line
import com.pandulapeter.campfire.data.formats.document.PdfTextExtractor.Page
import kotlin.math.abs
import kotlin.math.roundToInt

/** The headers and footers a document repeats on its pages, and its page numbers, which are left out of the text. */
internal object PdfRunningLines {
    fun signature(line: Line, height: Double): String {
        val text = line.text.replace(number, "#").trim()
        val x = ((line.spans.firstOrNull()?.start ?: 0.0) / 5).toInt()
        val y = (line.y / height * 100).toInt()
        return "$x:$y:$text"
    }
    /**
     * The signatures of the lines repeated at the same place on at least half of the pages, and on two at least. A
     * number in one is the same on every page or counts the pages (`Page 3`, `3 of 9`): a section heading that happens
     * to open two pages (`Verse 2`, `Verse 6`) is the song's own. A line that is a page count of its own everywhere
     * (`Page 1 of 2`) is a running one whatever its numbers, since a songbook counts each song's pages; never a bare
     * `1/2`, which is how a time signature at the top of each song reads too. A line in the top margin that counts no
     * pages and is set over the same line of the body on every page it opens is a passage the song repeats (a chorus
     * printed again under its label), never a header, which stands over whatever each page holds. Nor is one
     * whose numbers change where its pages have their titles ([isSetAsTitle]), which names a song a page (`Psalm 7`).
     */
    fun runningLines(pages: List<Page>): Set<String> {
        if (pages.size < 2) return emptySet()
        val numbersBySignature = mutableMapOf<String, MutableMap<Int, List<Long>>>()
        val isOwnPageCountBySignature = mutableMapOf<String, Boolean>()
        val bodyLinesUnderBySignature = mutableMapOf<String, MutableSet<String?>>()
        val isTitleBySignature = mutableMapOf<String, Boolean>()
        pages.forEachIndexed { index, page ->
            // Searched for every line of the top margin, which may hold as many lines as the page.
            val body = page.lines.filter { it.text.isNotBlank() }.sortedBy { it.y }
            page.edges.filter { it.text.isNotBlank() }.forEach { line ->
                val signature = signature(line, page.height)
                if (line.y < page.height / 2) bodyLinesUnderBySignature.getOrPut(signature) { mutableSetOf() } += bodyLineUnder(line, page, body)
                val numbersByPage = numbersBySignature.getOrPut(signature) { mutableMapOf() }
                if (index !in numbersByPage) numbersByPage[index] = number.findAllInOnePass(line.text).map { it.value.take(MAX_DIGITS).toLong() }.toList()
                isOwnPageCountBySignature[signature] = isOwnPageCountBySignature[signature] != false && isOwnPageCount(line.text.trim())
                isTitleBySignature[signature] = isTitleBySignature[signature] != false && isSetAsTitle(line, page)
            }
        }
        return numbersBySignature.filter { (signature, numbers) ->
            numbers.size >= 2 && numbers.size * 2 >= pages.size && (isOwnPageCountBySignature[signature] == true || isRunningNumbers(numbers) && (isTitleBySignature[signature] != true || numbers.values.distinct().size == 1)) &&
                (numbers.values.distinct().size > 1 || bodyLinesUnderBySignature[signature]?.singleOrNull() == null)
        }.keys
    }

    /**
     * The lines of each page's margins that run over a stretch of the document alone (a chapter's name, a title over its
     * song's pages, a header on every other page), by their [runKey] ([fewestPages]), with at most one
     * between any two. Its numbers stand still or rise with the
     * page on most of them. Only the outermost lines run, since a line under one that does not is the song's, and what a
     * song is made of ([isOfSong]) never does, nor a song's title counted on from page to page ([isSetAsTitle]). A line that names a stretch, any number in it the same
     * on every page, is kept where the stretch starts, however much of the document it runs over: there it is as likely the
     * title of a song over all of its pages. A document's own header, at one place throughout, is [runningLines]' to leave out.
     */
    fun stretches(pages: List<Page>): List<Set<String>> {
        val margins = pages.map { page -> listOf(true, false).map { isTop -> margin(page, isTop) } }
        val places = mutableMapOf<String, MutableMap<Int, Line>>()
        margins.forEachIndexed { index, sides ->
            sides.forEachIndexed { side, lines ->
                lines.asReversed().forEach { line -> places.getOrPut(runKey(line, isTop = side == 0)) { mutableMapOf() }[index] = line }
            }
        }
        val running = pages.map { mutableSetOf<String>() }
        val named = pages.map { mutableSetOf<String>() }
        places.forEach { (key, lines) ->
            val isNumbered = '#' in key
            // A header resumes after the page each chapter opens with, and is no name to keep there again.
            val stretches = stretchesOf(lines.keys.toList()).filter { it.size >= fewestPages(key, isStanding(it, lines)) }
            stretches.forEach { stretch ->
                val line = lines.getValue(stretch.first())
                val isRunning = if (isNumbered) isCounting(stretch.map { it to numbersOf(lines.getValue(it)) }, line.text) else (key[0] == '_' && stretch.size * 2 >= pages.size || !isOverOnePassage(stretch, lines, pages))
                val isTitle = isNumbered && !isStanding(stretch, lines) && stretch.all { isSetAsTitle(lines.getValue(it), pages[it]) }
                if (!isRunning || isTitle || isOfSong(line.text.trim(), stretch.size)) return@forEach
                stretch.forEach { running[it] += key }
                if (isStanding(stretch, lines) && stretch === stretches.first()) named[stretch.first()] += key
            }
        }
        return pages.indices.map { index ->
            margins[index].flatMapIndexed { side, lines ->
                lines.map { it to runKey(it, isTop = side == 0) }
                    .takeWhile { (line, key) -> key in running[index] || line.text.trim().all(Char::isDigit) || isPageCount(line.text.trim(), index + 1, pages.size) }.map { it.second }
            }.toSet() - named[index]
        }
    }

    /** Whether [line], which counts the pages, names a song where [page] has its title. A header in type as large stands over the title, and leaves the page one. */
    private fun isSetAsTitle(line: Line, page: Page) = page.title?.let { abs(it.y - line.y) < 1 } == true && ChordSheetConverter.isCountedTitle(line.text)

    /** Whether the line is the same on every page of [stretch], its numbers too. */
    private fun isStanding(stretch: List<Int>, lines: Map<Int, Line>) = stretch.map { lines.getValue(it).text.filterNot(Char::isWhitespace).lowercase() }.distinct().size == 1

    /**
     * How many pages near each other a line runs over: three where it is a name, more where it is a number after words atop
     * the page or before them, as the titles of a book's psalms or of one Mass's parts are too, unless it is the same on
     * all of them ([isStanding]), as a year is, or parted from the words by a rule (`Songs of the sea____12`), as a page's is.
     */
    private fun fewestPages(key: String, isStanding: Boolean) = when {
        key[1] == '#' -> 4
        key[0] == '^' && '#' in key && ruled !in key -> if (isStanding) 5 else 10
        else -> 3
    }

    /**
     * Whether [text], atop [count] pages, is as likely a part of the songs there: chords, a heading, or a field (`Capo 2`).
     * A lone letter over more pages than that is a thumb index's.
     */
    private fun isOfSong(text: String, count: Int) = ChordSheetConverter.isSongPart(text) && (text.length > 1 || count < FEWEST_OF_THUMB_INDEX)

    /** What [line] shares with the ones it runs with: its margin and its words, wherever a left or a right page sets them. */
    fun runKey(line: Line, isTop: Boolean) = (if (isTop) "^" else "_") + line.text.filterNot(Char::isWhitespace).lowercase().replace(number, "#")

    /** The outermost few printed lines of a margin of [page], from its edge. */
    private fun margin(page: Page, isTop: Boolean) = page.edges.filter { it.text.isNotBlank() && (it.y < page.height / 2) == isTop }
        .sortedBy { if (isTop) it.y else -it.y }.take(DEEPEST_RUNNING)

    private fun stretchesOf(pages: List<Int>): List<List<Int>> {
        val stretches = mutableListOf<MutableList<Int>>()
        pages.forEach { page -> if (stretches.lastOrNull()?.last()?.let { page - it <= 2 } == true) stretches.last() += page else stretches += mutableListOf(page) }
        return stretches
    }

    private fun numbersOf(line: Line) = number.findAllInOnePass(line.text).map { it.value.take(MAX_DIGITS).toLong() }.toList()

    /** Whether the [numbers] of a line, by page, count the pages: each of them, or the first where it has words too (`Songs.indd 12 14:02:11`). */
    private fun isCounting(numbers: List<Pair<Int, List<Long>>>, text: String): Boolean {
        val positions = 0 until numbers.minOf { it.second.size }
        fun rises(position: Int) =
            numbers.groupingBy { (page, values) -> values[position] - page }.eachCount().values.max() * 3 >= numbers.size * 2
        fun stands(position: Int) = numbers.map { it.second[position] }.distinct().size == 1
        val hasWords = text.count(Char::isLetter) >= 4
        return positions.all { rises(it) || stands(it) } && (hasWords || positions.any(::rises)) || hasWords && (rises(0) || stands(0))
    }

    /**
     * Whether a line of a margin stands beside the same line of the body on all of [stretch]: a chorus printed again under
     * its label, or a refrain ending a few pages in a row. A footer of many lines stands on most.
     */
    private fun isOverOnePassage(stretch: List<Int>, lines: Map<Int, Line>, pages: List<Page>): Boolean {
        val under = stretch.map { index ->
            val page = pages[index]
            val line = lines.getValue(index)
            val inwards = if (line.y > page.height / 2) -1 else 1
            val next = page.lines.filter { it.text.isNotBlank() && (it.y - line.y) * inwards > (line.spans.maxOfOrNull { span -> span.size } ?: 1.0) * 0.5 }.minByOrNull { it.y * inwards }
            next?.takeUnless { isEdge(it.y, page.height) }?.text?.trim()
        }
        return under.first() != null && under.distinct().size == 1
    }

    /**
     * The line set next under [line] on [page], at its place and in its own words, where that is a line of the body,
     * outside the margins. [body] is the page's lines that are not blank, from the top.
     */
    private fun bodyLineUnder(line: Line, page: Page, body: List<Line>): String? {
        val size = line.spans.maxOfOrNull { it.size } ?: 1.0
        var low = 0
        var high = body.size
        while (low < high) { val middle = (low + high) / 2; if (body[middle].y - line.y > size * 0.5) high = middle else low = middle + 1 }
        val under = body.getOrNull(low) ?: return null
        return if (isEdge(under.y, page.height)) null else "${signature(under, page.height)}:${under.text.trim()}"
    }

    /** Whether each number of a line, by page index, is the same on every page or rises with the page. */
    private fun isRunningNumbers(numbers: Map<Int, List<Long>>) = numbers.values.first().indices.all { position ->
        val offsets = numbers.map { (index, values) -> values.getOrNull(position)?.minus(index) }
        numbers.values.map { it.getOrNull(position) }.distinct().size == 1 || offsets.distinct().size == 1
    }

    /**
     * Whether every one of [pages], two at least, ends in a footer a wide bottom margin lifts out of it (an album and its
     * year under each page of a song): the lowest line of each page outside the margins, in its lower half, the same
     * words at the same place on all of them. The song's own last line differs from page to page, unless it is chords or a
     * call for the chorus.
     */
    fun hasLiftedFooter(pages: List<Page>): Boolean {
        if (pages.size < 2) return false
        val footers = pages.map { page -> liftedFooter(page)?.let { "${signature(it, page.height)}:${it.text.trim()}" } }
        return footers.first() != null && footers.distinct().size == 1 && liftedFooter(pages.first())?.let(::isSongEnd) != true
    }

    /** The lowest line of [page] outside its margins and in its lower half, where a lifted footer stands. */
    fun liftedFooter(page: Page) = page.lines.filter { it.text.isNotBlank() && !isEdge(it.y, page.height) }.maxByOrNull { it.y }
        ?.takeIf { it.y > page.height / 2 }

    /** The printed line nearest the foot of [page]. */
    fun lowestLine(page: Page) = page.lines.filter { it.text.isNotBlank() }.maxByOrNull { it.y }

    /** The number [line] is, a page's as far as it tells by itself, or null where it holds more than one. */
    fun pageNumber(line: Line): Int? = line.text.trim().takeIf { text -> text.length <= 4 && text.all { it in '0'..'9' } }?.toIntOrNull()

    /** The number of the document's first page, where the lowest lines of half of the [pages] and of three at least count them from it. */
    fun firstPageNumber(pages: List<Page>): Int? = pages.mapIndexedNotNull { index, page -> lowestLine(page)?.let(::pageNumber)?.minus(index) }
        .groupingBy { it }.eachCount().maxByOrNull { it.value }?.takeIf { it.value >= 3 && it.value * 2 >= pages.size }?.key

    /**
     * Whether a baseline is one of [lines]', within a fifth of an em of it: a dropped running line takes its whole
     * baseline. Searched rather than compared with each of them, since a margin may hold as many lines as the page.
     */
    fun onBaselineOf(lines: List<Line>): (Double) -> Boolean {
        val bands = lines.map { line ->
            val reach = (line.spans.maxOfOrNull { it.size } ?: 1.0) * 0.22
            line.y - reach to line.y + reach
        }.sortedBy { it.first }
        val furthest = bands.map { it.second }.runningReduce(::maxOf)
        return { y ->
            var low = 0
            var high = bands.size
            while (low < high) { val middle = (low + high) / 2; if (bands[middle].first <= y) low = middle + 1 else high = middle }
            low > 0 && furthest[low - 1] >= y
        }
    }

    /** Whether a line at [y] is in the top or the bottom margin, where a running line is printed. */
    fun isEdge(y: Double, height: Double) = y < height * 0.08 || y > height * 0.92

    /**
     * [pages], those starting or ending on the baseline that half of them and three at least do having what is printed there
     * among their [Page.edges]: a wide margin sets the header or the footer inside the band every page has. There songs start and
     * end as well, but no two of their first or last lines are the same, but for a footer's page number, while one header
     * stands on a chapter's every page; the chords and headings that may open several pages, and the chords and calls for a chorus that may close them without counting them, are songs' all the same. A number alone on every page is only a running one if it counts them ([firstPageNumber]).
     */
    fun withSharedMargins(pages: List<Page>): List<Page> {
        val head = sharedBaseline(pages.map { it.head }) { it }
        val foot = sharedBaseline(pages.map { it.foot }) { it.replace(number, "") }
        val counts = pages.flatMapIndexed { index, page -> page.foot.map { countKey(it, index) } }.groupingBy { it }.eachCount()
        fun isCount(line: Line, index: Int) = '#' in line.text.replace(number, "#") && counts.getValue(countKey(line, index)) >= FEWEST_COUNTED
        return pages.mapIndexed { index, page ->
            val shared = page.copy(head = page.head.takeIf { row -> head != null && baseline(row) == head && row.none { isOfSong(it.text.trim(), pages.size) } }.orEmpty(), foot = page.foot.takeIf { row -> foot != null && baseline(row) == foot && row.none { isSongEnd(it) && !isCount(it, index) } }.orEmpty())
            shared.copy(edges = shared.head + page.edges + shared.foot)
        }
    }

    /** The words of [line] with how far its numbers are ahead of the page's [index], which a footer counting the pages shares with others. */
    private fun countKey(line: Line, index: Int) = line.text.trim().replace(number, "#") to numbersOf(line).map { it - index }

    /**
     * Whether [line] is the chords or the call for a chorus that a song ends in. A lone letter is as likely a thumb index's, and
     * a number of three digits (`Ref. 1234`) counts no chorus.
     */
    private fun isSongEnd(line: Line) = line.text.trim().let { it.length > 1 && !longNumber.containsMatchIn(it) && ChordSheetConverter.isSongEnd(it) }

    private fun baseline(rows: List<Line>) = rows.firstOrNull()?.y?.roundToInt()

    private fun sharedBaseline(margins: List<List<Line>>, words: (String) -> String): Int? {
        val (shared, rows) = margins.filter { it.isNotEmpty() }.groupBy(::baseline).maxByOrNull { it.value.size } ?: return null
        val texts = rows.map { row -> words(row.joinToString(" ") { it.text.trim() }) }
        return shared.takeIf { rows.size >= 3 && rows.size * 2 >= margins.size && texts.distinct().size * 2 <= rows.size && texts.any { it.any(Char::isLetter) } }
    }

    /**
     * A footer like `2 / 3` or `Page 2 of 3` is only taken for a page number when both numbers are this page's own: a
     * chord sheet's first line near the top of the page is often a bare time signature (`3/4`, `6/8`), which a looser
     * match would drop.
     */
    fun isPageCount(text: String, page: Int, pageCount: Int) =
        pageCountPattern.matchEntire(text)?.destructured?.let { (number, total) -> number == "$page" && total == "$pageCount" } ?: false

    /** Whether [text] is nothing but a count of some pages, `Page 1 of 2` or `Page 1/2`, its page within them. */
    private fun isOwnPageCount(text: String) = ownPageCountPattern.matchEntire(text)?.groupValues?.drop(1)?.filter { it.isNotEmpty() }?.let { (page, total) ->
        val number = page.take(MAX_DIGITS).toLong()
        number in 1..total.take(MAX_DIGITS).toLong()
    } ?: false

    private val number = Regex("[0-9]+")
    private val longNumber = Regex("[0-9]{3}")
    private val ruled = Regex("__#|#__")
    private const val MAX_DIGITS = 15

    /** How many lines of a margin are looked at as running over a stretch. */
    private const val DEEPEST_RUNNING = 4
    private const val FEWEST_OF_THUMB_INDEX = 5
    private const val FEWEST_COUNTED = 3
    private val ownPageCountPattern = Regex("(?:page\\s+)?([0-9]+)\\s+of\\s+([0-9]+)|page\\s+([0-9]+)\\s*/\\s*([0-9]+)", RegexOption.IGNORE_CASE)
    private val pageCountPattern = Regex("(?:page\\s+)?([0-9]+)(?:\\s*/\\s*|\\s+of\\s+)([0-9]+)", RegexOption.IGNORE_CASE)
}
