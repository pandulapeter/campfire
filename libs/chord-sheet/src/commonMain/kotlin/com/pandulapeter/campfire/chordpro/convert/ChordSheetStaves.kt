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
     * print it. The B string is named `H` in a sheet written in German or Hungarian (`H|---`). The second needs the dash to touch the name and at least three dashes on the line, since a chord written
     * with dashes for its beats (`A - - -`, `E - x2`) is otherwise a staff too, two such lines a tab, its chords lost. Its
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

    /** [text] with what a string carries besides its frets and techniques swapped for marks of the staff's own, see [isTabString], and bar lines drawn as a box is (`e╫-0-┼`) for the usual ones. */
    private fun withoutNotes(text: String) = capitalTechnique.replace(staffNote.replace(drawnBar.replace(text, "|"), "~"), "$1h")

    /**
     * Which of [texts] are strings of a tab: the named ones ([isTabString]), the lines beside one that are drawn alike
     * ([isDrawn]), and those of a staff that names none, three lines or more in a row with a fret or a bar line somewhere,
     * half of them and three at least holding a run of dashes, which a rule, a table, or a strumming pattern is not. Between two strings a line
     * with such a run is one whatever else it holds (`G|--5-slide-7--|`).
     */
    fun tabStrings(texts: List<String>): List<Boolean> {
        val lines = texts.map { withoutNotes(hyphenated(it.trim())) }
        val strings = lines.map(::isTabString).toMutableList()
        val isAlike = lines.mapIndexed { index, line -> strings[index] || isDrawn(line) }
        var start = 0
        for (index in 0..lines.size) {
            if (index < lines.size && isAlike[index]) continue
            val run = start until index
            val isNamed = index - start > 1 && run.any { strings[it] }
            if (isNamed || index - start >= FEWEST_STRINGS && run.count { DASHES in lines[it] } >= maxOf(FEWEST_STRINGS, (index - start + 1) / 2) && run.any { at -> lines[at].any { it.isDigit() || it == '|' } }) {
                run.forEach { strings[it] = true }
            }
            start = index + 1
        }
        for (index in 1 until lines.lastIndex) if (strings[index - 1] && strings[index + 1] && DASHES in lines[index] && lines[index].any { it.isDigit() || it == '|' }) strings[index] = true
        return strings
    }

    /** [lines] with the strings among them that are drawn with long dashes written with hyphens, as every other rule and the app's tabs read them. */
    fun hyphenated(lines: List<Rendered>): List<Rendered> {
        val written = lines.map { hyphenated(it.text) }
        val isString = written.mapIndexed { index, text -> text != lines[index].text && withoutNotes(text.trim()).let { isTabString(it) || isDrawn(it) } }
        // Dashes alone are as likely a rule drawn across the page, unless a string with something on it is drawn so too.
        if (isString.indices.none { index -> isString[index] && written[index].any { it.isDigit() || it == '|' } }) return lines
        return lines.mapIndexed { index, line -> if (isString[index]) line.copy(text = written[index]) else line }
    }

    /**
     * [lines] without the blank ones, up to [WIDEST_GAP], between the strings of a staff whose every line stands alone. A gap
     * wider than the one the staff opens with parts it from the next.
     */
    fun closedUp(lines: List<Rendered>): List<Rendered> {
        val printed = lines.indices.filter { lines[it].text.isNotBlank() }
        val isAlone = printed.indices.map { at -> (at == 0 || printed[at] - printed[at - 1] > 1) && (at == printed.lastIndex || printed[at + 1] - printed[at] > 1) }
        val dropped = mutableSetOf<Int>()
        var start = 0
        for (at in printed.indices) {
            val widest = if (at > start) printed[start + 1] - printed[start] - 1 else WIDEST_GAP
            val goesOn = at < printed.lastIndex && isAlone[at] && isAlone[at + 1] && printed[at + 1] - printed[at] - 1 <= widest && isStringLike(lines[printed[at]]) && isStringLike(lines[printed[at + 1]])
            if (goesOn) continue
            val run = printed.subList(start, at + 1)
            if (run.size > 1 && tabStrings(run.map { lines[it].text }).all { it }) dropped += (run.first()..run.last()).filter { lines[it].text.isBlank() }
            start = at + 1
        }
        return if (dropped.isEmpty()) lines else lines.filterIndexed { index, _ -> index !in dropped }
    }

    private fun isStringLike(line: Rendered) = withoutNotes(line.text.trim()).let { isTabString(it) || DASHES in it && isDrawn(it) }

    /** [text] with its long dashes as hyphens where it holds a few. */
    private fun hyphenated(text: String) = if (text.count { it in LONG_DASHES } < FEWEST_DASHES) text else buildString { text.forEach { append(if (it in LONG_DASHES) '-' else it) } }

    /**
     * Whether [text] is drawn like a string: from its first dash or bar line, after a short name at most, it holds nothing but
     * a staff's marks, apart from a note in the margin after its last bar line. A third of them are dashes, or it opens with a
     * bar line and holds a run of them. One opening with `#` would be a comment in the file.
     */
    private fun isDrawn(text: String): Boolean {
        val start = text.indexOfFirst { it == '-' || it == '|' }
        if (start !in 0..LONGEST_NAME || text.startsWith('#')) return false
        val bar = text.lastIndexOf('|')
        val end = if (bar > start && text.substring(bar + 1).trim().length <= LONGEST_MARGIN && (bar until text.length).any { text[it] !in MARKS }) bar + 1 else text.length
        val staff = text.substring(start, end).filterNot { it == '|' || it.isWhitespace() }
        return staff.all { it in MARKS } && (start == 0 && text.startsWith('|') && DASHES in text || staff.length >= FEWEST_MARKS && staff.count { it == '-' }.let { it > 0 && it * 3 >= staff.length })
    }

    private const val DASHES = "--"
    private const val FEWEST_STRINGS = 3
    private const val FEWEST_DASHES = 3
    private const val FEWEST_MARKS = 4
    private const val WIDEST_GAP = 3
    private const val LONGEST_NAME = 8
    private const val LONGEST_MARGIN = 24
    private const val LONG_DASHES = "\u2010\u2011\u2012\u2013\u2014\u2015\u2212\u2500"

    /** What stands on a string, and what sites write there besides (`#1#`, `{0}`, a quarter bend, an `I` for a bar line). */
    private const val MARKS = "-_0123456789|hpbrsxXtvo=/\\~(). :*<>^[]#{}I\u00bc\u00bd\u00be"
    private const val STAFF_MARKS = "[-0-9|hpbrsxXtvo=/\\\\~(). :*<>^\\[\\]]+(?:\\|\\s*[^|\\s][^|]{0,23})?$"
    private val tab = Regex("^[a-hA-H](?:[#b])?(?:\\s*\\||-(?=(?:[^-]*-){2}))$STAFF_MARKS")

    private val staffNote = Regex("\\([A-Za-z][A-Za-z .]{0,15}\\)")

    private val drawnBar = Regex("[\u2502\u2503\u2551\u251c\u2524\u253c\u256a\u256b\u256c]")
    private val capitalTechnique = Regex("([0-9])[HPBRS](?=[0-9])")
}
