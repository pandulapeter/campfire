/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

/**
 * Every chord of a grid made half or twice as long, its bars rewritten in the same time signature and tempo: twice as
 * long, `| C . D . |` is `| C . . . | D . . . |`, and half as long is the way back. Each line is rewritten on its own
 * (its margin, its count, and every bar line that is no plain `|` kept where they stand), so repeats, voltas, and counts
 * play the same bars as before, half or twice as long, and the grid's lines are then broken as every grid's are
 * ([ChordProGridRowBreaks]). A bar a sign repeats or an empty one keeps its sign where it still
 * says the same (`%` twice as long is `%%`, `%%` half as long `%`), else is written out as heard. Either way and back
 * gives the text as written where nothing was written out.
 */
public object ChordProGridLengths {

    /** Why a grid's chords cannot be made half or twice as long. */
    public enum class Refusal {

        /** A strum row plays its bars, whose strokes have no shorter or longer writing of their own. */
        STRUM_ROW,

        /** Half as long, a line has an odd number of bars, or a repeat sign or a volta between the two bars of a pair. */
        UNPAIRED_BARS,

        /** A cell splits into an odd number of chords (`C~G~D`) that no number of cells can share evenly. */
        SPLIT_CELL,
    }

    private const val PLAIN_BAR_LINE = "|"

    /** Why the chords of grid [environment] of [text] cannot be made half as long, or null where they can. */
    public fun shorterRefusalOf(text: String, environment: Int): Refusal? = shorter(text, environment).refusal

    /** Why the chords of grid [environment] of [text] cannot be made twice as long, or null where they can. */
    public fun longerRefusalOf(text: String, environment: Int): Refusal? = longer(text, environment).refusal

    /**
     * [text] with every chord of grid [environment] half as long: each line's bars merged in pairs (`| C . . . | D . . . |`
     * into `| C . D . |`), a cell held after another taken out, two chords left in a cell its halves (`C~G`), and a pair
     * of cells that neither can say kept as two cells of a bar counted in twice as many. Unchanged where
     * [shorterRefusalOf] gives a reason.
     */
    public fun withChordsShorter(text: String, environment: Int): String = shorter(text, environment).text

    /**
     * [text] with every chord of grid [environment] twice as long: each bar written as two bars of as many cells, each
     * cell followed by one holding it (`| C . D . |` into `| C . . . | D . . . |`), and a cell's halves given a cell each.
     * Unchanged where [longerRefusalOf] gives a reason.
     */
    public fun withChordsLonger(text: String, environment: Int): String = longer(text, environment).text

    private class Outcome(val text: String, val refusal: Refusal?)

    /** A bar as these edits read and write it. */
    private sealed interface Content {
        data class Timed(val cells: List<List<String>>) : Content
        data object Empty : Content
        data object OneBarRepeat : Content
        data object TwoBarRepeat : Content

        /** The empty bar after a `%%`, which the sign stands over. */
        data object Covered : Content
    }

    private class LineBars(val text: GridLineText, val contents: List<Content>, val heard: List<List<List<String>>?>)

    /** What a line's bars are rewritten as, or why they cannot be. */
    private sealed interface Rewrite {
        class Bars(val contents: List<Content>) : Rewrite
        class Refused(val refusal: Refusal) : Rewrite
    }

    private fun longer(text: String, environment: Int): Outcome = rewritten(text, environment) { bars ->
        val refused = Rewrite.Refused(Refusal.SPLIT_CELL)
        Rewrite.Bars(
            bars.contents.indices.flatMap { index ->
                when (val content = bars.contents[index]) {
                    is Content.Timed -> halvesOf(stretched(content.cells, 2) ?: return@rewritten refused)
                    Content.Empty -> listOf(Content.Empty, Content.Empty)
                    Content.OneBarRepeat -> listOf(Content.TwoBarRepeat, Content.Covered)
                    // A `%%` twice as long would repeat four bars, which no sign says.
                    Content.TwoBarRepeat, Content.Covered -> bars.heard[index]?.let { heard ->
                        halvesOf(stretched(heard, 2) ?: return@rewritten refused)
                    } ?: listOf(Content.Empty, Content.Empty)
                }
            },
        )
    }

    private fun shorter(text: String, environment: Int): Outcome = rewritten(text, environment) { bars ->
        val unpaired = Rewrite.Refused(Refusal.UNPAIRED_BARS)
        if (bars.contents.size % 2 != 0) return@rewritten unpaired
        Rewrite.Bars(
            bars.contents.indices.step(2).map { first ->
                val between = bars.text.bars[first].closing?.let { bars.text.words[it].value }
                if (between != PLAIN_BAR_LINE) return@rewritten unpaired
                val pair = bars.contents[first] to bars.contents[first + 1]
                when (pair) {
                    Content.TwoBarRepeat to Content.Covered -> Content.OneBarRepeat
                    Content.Empty to Content.Empty -> Content.Empty
                    else -> merged(bars.heard[first], bars.heard[first + 1]) ?: return@rewritten Rewrite.Refused(Refusal.SPLIT_CELL)
                }
            },
        )
    }

    /**
     * [text] with each chord line of grid [environment] rewritten as [rewrite] makes its bars, or unchanged with the
     * reason the first line it refuses gives.
     */
    private fun rewritten(text: String, environment: Int, rewrite: (LineBars) -> Rewrite): Outcome {
        val edit = GridEdit(text, environment)
        if (edit.written.any { it.isStrumRow }) return Outcome(text, Refusal.STRUM_ROW)
        val laneBars = ChordProGridWriter.barsOf(edit)
        val contents = laneBars.map(::contentOf)
        val heard = heardOf(contents)
        var start = 0
        laneBars.groupBy { it.line }.forEach { (line, barsOfLine) ->
            val range = start until start + barsOfLine.size
            start += barsOfLine.size
            val lineText = edit.textOf(line) ?: return Outcome(text, null)
            when (val result = rewrite(LineBars(lineText, contents.slice(range), heard.slice(range)))) {
                is Rewrite.Refused -> return Outcome(text, result.refusal)
                is Rewrite.Bars -> edit.write(line, lineWith(lineText, result.contents, halves = result.contents.size > barsOfLine.size))
            }
        }
        return Outcome(ChordProGridRowBreaks.withStandardRows(edit.applied(), environment), null)
    }

    private fun contentOf(bar: GridLaneBar) = when {
        bar.written.isCoveredByRepeat -> Content.Covered
        bar.written.repeatedBars == 1 -> Content.OneBarRepeat
        bar.written.repeatedBars == 2 -> Content.TwoBarRepeat
        bar.cells.isEmpty() -> Content.Empty
        else -> Content.Timed(bar.cells)
    }

    /**
     * The cells each bar of [contents] is heard as, or null for one holding the chord before throughout (an empty bar, or a
     * sign repeating one): a `%` the bar before's, a `%%` and the bar it covers those two bars back.
     */
    private fun heardOf(contents: List<Content>): List<List<List<String>>?> {
        val heard = mutableListOf<List<List<String>>?>()
        contents.forEachIndexed { index, content ->
            heard += when (content) {
                is Content.Timed -> content.cells
                Content.Empty -> null
                Content.OneBarRepeat -> heard.getOrNull(index - 1)
                Content.TwoBarRepeat, Content.Covered -> heard.getOrNull(index - 2)
            }
        }
        return heard
    }

    /** [cells] (an even number of them) as two bars, a half each. */
    private fun halvesOf(cells: List<List<String>>) = cells.chunked(cells.size / 2).map(Content::Timed)

    /**
     * Two bars heard as [first] and [second] (null holding throughout) as one bar: each counted in as many cells as both
     * need, those cells laid end to end, and every two of them made one ([folded]) where each pair can be. Null where a
     * bar's cells cannot be counted so ([stretched]).
     */
    private fun merged(first: List<List<String>>?, second: List<List<String>>?): Content? {
        if (first == null && second == null) return Content.Empty
        val count = lcm(first?.size ?: second!!.size, second?.size ?: first!!.size)
        val cells = listOf(first, second).flatMap { heard ->
            if (heard == null) List(count) { emptyList() } else stretched(heard, count / heard.size) ?: return null
        }
        return Content.Timed(folded(cells) ?: cells)
    }

    /**
     * [cells] in [factor] times as many, each chord starting where it started: a cell of one chord followed by cells
     * holding it, a cell's equal parts shared out among its new cells (`C~G` over two is `C G`, `C~D~E~F` `C~D E~F`);
     * null where a cell's parts cannot be shared out evenly.
     */
    private fun stretched(cells: List<List<String>>, factor: Int): List<List<String>>? {
        if (factor == 1) return cells
        return cells.flatMap { cell ->
            when {
                cell.isEmpty() -> List(factor) { emptyList() }
                factor % cell.size == 0 -> cell.flatMap { chord -> listOf(listOf(chord)) + List(factor / cell.size - 1) { emptyList() } }
                cell.size % factor == 0 -> cell.chunked(cell.size / factor)
                else -> return null
            }
        }
    }

    /**
     * [cells] in half as many, each two made one: the first where the second holds it or repeats its one chord, both
     * chords as halves where each is one; null where a pair can be neither (a held cell before a chord, a cell already
     * in halves before a chord), the cells then staying as they are.
     */
    private fun folded(cells: List<List<String>>): List<List<String>>? = cells.chunked(2).map { (first, second) ->
        when {
            second.isEmpty() || (first.size == 1 && first == second) -> first
            first.size == 1 && second.size == 1 -> first + second
            else -> return null
        }
    }

    /** [lineText] with its bars written as [contents], the bar lines between them kept ([halves]: a plain `|` between halves). */
    private fun lineWith(lineText: GridLineText, contents: List<Content>, halves: Boolean): String {
        val bars = lineText.bars
        val start = bars.first().let { span -> (span.opening ?: span.cells.first).let { lineText.words[it].range.first } }
        val end = bars.last().let { span -> (span.closing ?: span.cells.last).let { lineText.words[it].range.last } }
        val wordOf = { index: Int? -> index?.let { lineText.words[it].value } ?: PLAIN_BAR_LINE }
        val closings = if (halves) {
            bars.flatMap { listOf(PLAIN_BAR_LINE, wordOf(it.closing)) }
        } else {
            bars.chunked(2).map { wordOf(it.last().closing) }
        }
        val body = contents.zip(closings).joinToString("") { (content, closing) ->
            val cells = wordsOf(content).joinToString(" ")
            if (cells.isEmpty()) " $closing" else " $cells $closing"
        }
        return lineText.raw.substring(0, start) + wordOf(bars.first().opening) + body + lineText.raw.substring(end + 1)
    }

    private fun wordsOf(content: Content) = when (content) {
        is Content.Timed -> content.cells.map(ChordProGridWriter::wordOf)
        Content.OneBarRepeat -> listOf("%")
        Content.TwoBarRepeat -> listOf("%%")
        Content.Empty, Content.Covered -> emptyList()
    }

    private fun lcm(a: Int, b: Int): Int {
        var x = a
        var y = b
        while (y != 0) x = y.also { y = x % y }
        return a / x * b
    }
}
