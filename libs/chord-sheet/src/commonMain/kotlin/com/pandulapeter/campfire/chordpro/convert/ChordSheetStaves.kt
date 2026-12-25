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
 * Which lines of a sheet are the strings of a tab. One is told by its name and the staff after it, and otherwise by the
 * lines round it: sites leave the names out, write them their own way (`E:`, `6/E`, `III(G)`), or put a mark of their own on
 * one string, and only the block says what each of its lines is.
 */
internal object ChordSheetStaves {

    /**
     * A string's name, then its staff: after a bar line (`e|---`), or straight after the name (`e-----`), as many sites
     * print it. The B string is named `H` in a sheet written in German or Hungarian (`H|---`). The second needs the
     * dash to touch the name and at least three dashes on the line, since a chord written with dashes for its beats
     * (`A - - -`, `E - x2`) is otherwise a staff too, two such lines a tab, its chords lost. Its
     * techniques are written as letters too: hammer-on, pull-off, bend, release, dead note, and slide (`4s5`), and as
     * marks: an artificial harmonic (`3*`), a natural one (`<12>`, `[12]`), a tap (`t`), a vibrato bar (`v`, `^`), and a note
     * held (`5==`); an `o` is a repeat's dot (`|o---`).
     *
     * A string may carry a short note of its own, in parentheses inside the staff (`-0(let ring)|`) or in the margin
     * after its last bar line (`|(repeat`, `|  5x)`, `| repeat once`), as a sheet prints a repeat beside the middle
     * strings: read as a lyric, that string would cut the staff in two. The note stays on the line as it stands.
     *
     * The notes are swapped for a mark of the staff's own before [tab] reads the line rather than being a second
     * alternative inside its repetition: `(x)` and `(hp)` are staff letters too, and the two ways of reading each would
     * be tried against each other on a line that fails, twice the time for every note, which no engine without atomic
     * groups (JavaScript's, the web build's) cuts short.
     *
     * Some sheets write the techniques in capitals (`3H5P3`). A capital is read as one only between two frets, where no
     * chord or word stands, and only inside a line that is a staff by every other rule: so a row of chords between bars
     * (`B | H | E`, `H7 | E`) never becomes one, and the letter, part of the staff, never says what notation a sheet is in.
     */
    private fun isTabString(text: String) = tab.matches(text)

    /**
     * [text] with what a string carries besides its frets and techniques swapped for marks of the staff's own, see
     * [isTabString], and with the usual bar lines ([withBars]).
     */
    private fun withoutNotes(text: String) = capitalTechnique.replace(staffNote.replace(withBars(text), "~"), "$1h")

    /** [text] with the usual bar lines for ones drawn as a box is (`e╫-0-┼`). */
    fun withBars(text: String) = drawnBar.replace(text, "|")

    /**
     * Which of [texts] are strings of a tab, each told by the lines it touches: those drawn alike ([isDrawn]) that make a
     * staff together ([isStaff]), and any line opening as the string over or under it does ([opensAs]), whatever words it
     * holds (`G|--5-slide-7--|`). A line touching no other is one only as a whole tab of one string ([isLongString]). A second
     * reading knows the names the first found.
     */
    fun tabStrings(texts: List<String>): List<Boolean> {
        val lines = texts.map { withoutNotes(hyphenated(it.trim())) }
        val first = strings(lines, known = emptySet())
        val known = lines.indices.filter { first[it] }.map { nameOf(lines[it]) }.filter { it.isNotEmpty() }.toSet()
        return if (known.isEmpty()) first else strings(lines, known)
    }

    /** Which of [lines] are strings, [known] being the names other staves of the song give theirs. */
    private fun strings(lines: List<String>, known: Set<String>): List<Boolean> {
        val isNamed = lines.map(::isTabString)
        val strings = isNamed.toMutableList()
        for (run in runsOf(lines.indices.map { isNamed[it] || isDrawn(lines[it]) })) {
            if (isStaff(run.map { lines[it] }, isNamed.subList(run.first, run.last + 1), known)) run.forEach { strings[it] = true }
        }
        for (index in 1..lines.lastIndex) if (strings[index - 1] && opensAs(lines[index], lines[index - 1])) strings[index] = true
        for (index in lines.lastIndex - 1 downTo 0) if (strings[index + 1] && opensAs(lines[index], lines[index + 1])) strings[index] = true
        for (index in 1 until lines.lastIndex) {
            if (strings[index - 1] && strings[index + 1] && DASHES in lines[index] && holdsFretOrBar(lines[index])) strings[index] = true
        }
        return strings.indices.map { strings[it] && (strings.getOrNull(it - 1) == true || strings.getOrNull(it + 1) == true || isLongString(lines[it])) }
    }

    /**
     * Whether [run], lines drawn alike that touch, is a staff: one of its strings [isNamed], or all of them as the song's
     * other staves name theirs ([known]), or two of one length, or three and more with a fret or a bar line somewhere, half
     * of them and three at least holding a run of dashes, which a rule, a table, or a strumming pattern is not.
     */
    private fun isStaff(run: List<String>, isNamed: List<Boolean>, known: Set<String>): Boolean {
        val dashed = run.count { DASHES in it }
        val isKnown = dashed == run.size && run.all { nameOf(it) in known } && run.any(::holdsFretOrBar)
        return when (run.size) {
            1 -> (isNamed.single() || nameOf(run.single()) in known) && isLongString(run.single())
            else -> isNamed.any { it } || isKnown || run.size == 2 && dashed == 2 && isPair(run.first(), run.last()) ||
                run.size >= FEWEST_STRINGS && dashed >= maxOf(FEWEST_STRINGS, (run.size + 1) / 2) && run.any(::holdsFretOrBar)
        }
    }

    /** Whether two drawn lines are the two strings of a staff: of one length, their names too, with a fret between them. */
    private fun isPair(one: String, other: String) = one.length == other.length && one.length >= SHORTEST_STRING &&
        nameOf(one).length == nameOf(other).length && (one + other).any(Char::isDigit)

    /**
     * Whether [line], touching no other string, is a tab by itself: long, a fret among its dashes, and those in runs, or a
     * third of a staff with no space in it (`E|-9-10-10-12-`), which two shapes on a line have (`D-x-x-0-2-3-2 / x-5-7-7-7-5`).
     * A chord held for its beats (`E------- x2`) has no fret.
     */
    private fun isLongString(line: String): Boolean {
        if (line.length < SHORTEST_LONE_STRING || !dashedFret.containsMatchIn(line)) return false
        val staff = line.substring(opening(line)).filterNot { it == '|' }
        return DASHES in line || staff.none(Char::isWhitespace) && staff.count { it == '-' } * 3 >= staff.length
    }

    /**
     * Whether [line] opens as the [string] it touches does, its first dash or bar line in the same column, is dashes for a
     * third at least up to its last bar line, and holds a fret or a bar line or runs on in dashes to its end,
     * which a word held with dashes (`O-----h baby yeah`) does not. One opening with a dash is as likely a rule drawn round a word.
     */
    private fun opensAs(line: String, string: String): Boolean {
        val start = opening(line)
        if (start !in 0..LONGEST_NAME || start != opening(string) || line.first() in "-#" || DASHES !in line) return false
        if (!holdsFretOrBar(line) && line.last() != '-') return false
        val bar = line.lastIndexOf('|')
        val staff = line.substring(0, if (bar > start) bar + 1 else line.length).filterNot { it.isWhitespace() }
        return staff.length >= SHORTEST_STRING && staff.count { it == '-' } * 3 >= staff.length
    }

    /** Where the staff of [line] starts: at its first dash or bar line, -1 where it has none. */
    private fun opening(line: String) = line.indexOfFirst { it == '-' || it == '|' }

    /** What [line] has before its staff: the string's name. */
    private fun nameOf(line: String) = line.substring(0, opening(line).coerceAtLeast(0)).trim()

    private fun holdsFretOrBar(line: String) = line.any { it.isDigit() || it == '|' }

    /** The runs of consecutive indices [flags] is set at. */
    private fun runsOf(flags: List<Boolean>): List<IntRange> {
        val runs = mutableListOf<IntRange>()
        var start = 0
        for (index in 0..flags.size) {
            if (index < flags.size && flags[index]) continue
            if (index > start) runs += start until index
            start = index + 1
        }
        return runs
    }

    /**
     * [lines] with their staves as every other rule and the app's tabs read them: no blank line between the strings of one
     * ([blanksInStaves]), their long dashes written with hyphens ([hyphenated]), and the ends a page wrapped put back
     * ([withEnds]). Read before anything else reads the song, which would take a string alone between blank lines for a
     * row or a lyric.
     */
    fun read(lines: List<Rendered>): List<Rendered> {
        val blanks = blanksInStaves(lines.map { it.text })
        val closed = if (blanks.isEmpty()) lines else lines.filterIndexed { index, _ -> index !in blanks }
        val staves = runsOf(tabStrings(closed.map { it.text }))
        return withEnds(hyphenated(closed, staves), staves)
    }

    /**
     * The blank ones of [texts] that stand inside a staff, up to [WIDEST_GAP] together: between strings that all stand
     * alone, a gap wider than the one the staff opens with parting it from the next; and between two runs of strings
     * that together have the names of a staff the song holds whole, or its size where it names none.
     */
    private fun blanksInStaves(texts: List<String>): Set<Int> {
        val printed = texts.indices.filter { texts[it].isNotBlank() }
        val isString = tabStrings(printed.map { texts[it] })
        fun gap(at: Int) = printed[at + 1] - printed[at] - 1
        fun isStringAt(at: Int) = isString.getOrElse(at) { false }
        fun isAlone(at: Int) = !(isStringAt(at - 1) && gap(at - 1) == 0) && !(isStringAt(at + 1) && gap(at) == 0)
        val dropped = mutableSetOf<Int>()
        fun close(above: Int, below: Int) = (printed[above]..printed[below]).filterTo(dropped) { texts[it].isBlank() }
        val runs = mutableListOf<IntRange>()
        var start = 0
        for (at in printed.indices) {
            if (!isString[at]) { start = at + 1; continue }
            if (isStringAt(at + 1)) {
                val isTouching = gap(at) == 0 && (at == start || gap(start) == 0)
                if (isTouching || gap(at) in 1..(if (at == start) WIDEST_GAP else gap(start)) && isAlone(at) && isAlone(at + 1)) continue
            }
            val run = start..at
            when {
                at == start || gap(start) == 0 -> runs += run
                tabStrings(run.map { texts[printed[it]] }).all { it } -> { close(start, at); runs += run }
                else -> run.mapTo(runs) { it..it }
            }
            start = at + 1
        }
        val names = runs.map { run -> run.map { nameOf(withoutNotes(hyphenated(texts[printed[it]].trim()))).uppercase().replace('H', 'B') } }
        val whole = names.filter { it.size in FEWEST_STRINGS..MOST_STRINGS }.toSet()
        var index = 0
        while (index < runs.lastIndex) {
            val (above, below) = runs[index] to runs[index + 1]
            val isTorn = below.first == above.last + 1 && gap(above.last) in 1..WIDEST_GAP && names[index] + names[index + 1] in whole
            if (isTorn) close(above.last, below.first)
            index += if (isTorn) 2 else 1
        }
        return dropped
    }

    /** [lines] with the long dashes of their [staves] written with hyphens. */
    private fun hyphenated(lines: List<Rendered>, staves: List<IntRange>): List<Rendered> {
        val strings = staves.flatten().toSet()
        return lines.mapIndexed { index, line -> if (index in strings) line.copy(text = hyphenated(line.text)) else line }
    }

    /**
     * [lines] with the ends of the strings of their [staves] that a page too narrow for them wrapped onto lines of their own
     * behind their strings again: under a staff none of whose strings ends in a bar line, as many scraps that all do.
     */
    private fun withEnds(lines: List<Rendered>, staves: List<IntRange>): List<Rendered> {
        val ends = mutableMapOf<Int, Int>()
        for (staff in staves) {
            val size = staff.count()
            if (size < FEWEST_STRINGS || staff.any { lines[it].text.endsWith('|') }) continue
            val under = staff.last + 1
            val areEnds = (under until under + size).all { isEnd(lines.getOrNull(it)) } && !isEnd(lines.getOrNull(under + size))
            if (areEnds) staff.forEachIndexed { at, string -> ends[string] = under + at }
        }
        if (ends.isEmpty()) return lines
        val moved = ends.values.toSet()
        return lines.mapIndexedNotNull { index, line -> if (index in moved) null else ends[index]?.let { joined(line, lines[it]) } ?: line }
    }

    /** Whether [line] is no more than the end of a string, closed by its only bar line (`--|`, `|`). */
    private fun isEnd(line: Rendered?): Boolean {
        val text = line?.text?.trim() ?: return false
        return text.length in 1..LONGEST_END && text.indexOf('|') == text.lastIndex && text.all { it != ' ' && it in MARKS }
    }

    private fun joined(line: Rendered, end: Rendered): Rendered {
        val rest = end.text.trim()
        val after = (line.positions.lastOrNull() ?: 0.0) + 1
        return line.copy(text = line.text + rest, positions = line.positions + DoubleArray(rest.length) { after + it }, bidi = null)
    }

    /** [text] with its long dashes as hyphens. */
    private fun hyphenated(text: String) =
        if (text.none { it in LONG_DASHES }) text else buildString { text.forEach { append(if (it in LONG_DASHES) '-' else it) } }

    /**
     * Whether [text] is drawn like a string: from its first dash or bar line, or its first bar line behind a name with a
     * dash of its own (`3-rd(G) |--0--`), it holds nothing but a staff's marks, apart from a note in the margin after its last
     * bar line. A third of them are dashes, or it opens with a bar line and holds a run of them. One opening with `#` would
     * be a comment in the file.
     */
    private fun isDrawn(text: String) = isDrawnFrom(text, opening(text)) || isDrawnFrom(text, text.indexOf('|'))

    private fun isDrawnFrom(text: String, start: Int): Boolean {
        if (start !in 0..LONGEST_NAME || text.startsWith('#')) return false
        val bar = text.lastIndexOf('|')
        val hasMargin = bar > start && text.substring(bar + 1).trim().length <= LONGEST_MARGIN && (bar until text.length).any { text[it] !in MARKS }
        val end = if (hasMargin) bar + 1 else text.length
        val staff = text.substring(start, end).filterNot { it == '|' || it.isWhitespace() }
        val isDashed = staff.length >= FEWEST_MARKS && staff.count { it == '-' }.let { it > 0 && it * 3 >= staff.length }
        return staff.all { it in MARKS } && (isDashed || start == 0 && text.startsWith('|') && DASHES in text)
    }

    private const val DASHES = "--"
    private const val FEWEST_STRINGS = 3

    /** Of one staff: more strings touching are two staves, which are no measure of a torn one. */
    private const val MOST_STRINGS = 7
    private const val FEWEST_MARKS = 4
    private const val SHORTEST_STRING = 10
    private const val SHORTEST_LONE_STRING = 20
    private const val WIDEST_GAP = 3
    private const val LONGEST_END = 9
    private const val LONGEST_NAME = 8
    private const val LONGEST_MARGIN = 24
    private const val LONG_DASHES = "\u2010\u2011\u2012\u2013\u2014\u2015\u2212\u2500"

    /** What stands on a string, and what sites write there besides (`#1#`, `{0}`, a quarter bend, an `I` for a bar line). */
    private const val MARKS = "-_0123456789|hpbrsxXtvo=/\\~(). :*<>^[]#{}I\u00bc\u00bd\u00be"
    private const val STAFF_MARKS = "[-0-9|hpbrsxXtvo=/\\\\~(). :*<>^\\[\\]]+(?:\\|\\s*[^|\\s][^|]{0,23})?$"
    private val tab = Regex("^[a-hA-H](?:[#b])?(?:\\s*\\||-(?=(?:[^-]*-){2}))$STAFF_MARKS")

    private val staffNote = Regex("\\([A-Za-z][A-Za-z .]{0,15}\\)")

    private val drawnBar = Regex("[\u2502\u2503\u2551\u251c\u2524\u253c\u256a\u256b\u256c]")
    private val dashedFret = Regex("-[0-9]|[0-9]-")
    private val capitalTechnique = Regex("([0-9])[HPBRS](?=[0-9])")
}
