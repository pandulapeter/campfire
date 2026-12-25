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

import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.chord
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.furniture
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isBareLatinNote
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowChord
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.tokens
import com.pandulapeter.campfire.chordpro.convert.ChordSheetConverter.isChordLine
import com.pandulapeter.campfire.chordpro.convert.ChordSheetConverter.isHeading

/** What a line of a song is to the converter, decided for each line before the song is written. */
internal enum class LineKind {
    BLANK, TAB, GRID, COMMENT, SECTION, METADATA, CHORD, RULE, LYRIC;

    /** Whether a line of this kind is a song's own and no page's: what a header stands over, and prose has none of. */
    val isSongStructure get() = this == CHORD || this == SECTION || this == TAB || this == GRID
}

/**
 * The kind of each of a song's lines, given by the first of a list of named rules that has evidence for one, in the order
 * they are listed; a line no rule speaks for is a lyric.
 *
 * A rule that reads a line on its own gives strong evidence. One that guesses from a neighbour (a word as likely sung
 * as a heading, a single chord, a chord row over a lyric) gives weak evidence, its kind without the neighbour, which a
 * second pass keeps or drops by the kinds around it: walking from the last line up, a line's next neighbour is already
 * resolved and its previous one has its first-pass kind. A dropped kind falls to the next rule with evidence.
 */
internal object LineKinds {

    /** What a rule says a line is, and whether it says so on the line's own evidence ([isStrong]). */
    data class Evidence(val kind: LineKind, val isStrong: Boolean)

    private class Context(
        val lines: List<Rendered>,
        val features: List<LineFeatures>,
        val candidates: List<List<Token>?>,
        val isStaff: List<Boolean>,
        val hasStructure: Boolean,
        val hasRowOfSeveral: Boolean,
        val hasUnambiguousChords: Boolean,
        val isItalicComment: List<Boolean>,
    ) {
        /** The first blank line with nothing but blank lines and credits after it, or the end of the song without one. */
        val footerStart: Int by lazy {
            val lastSung = lines.indices.lastOrNull { !lines[it].text.isBlank() && !isCredit(this, it) } ?: -1
            (lastSung + 1..lines.lastIndex).firstOrNull { lines[it].text.isBlank() } ?: lines.size
        }

        /**
         * For each line in a run of rows of one chord written with a capital, the run; found once for the song, since a
         * generated or damaged file may hold thousands of them, which a walk from every one of its lines reads again.
         */
        val singleChordRuns: Array<IntRange?> by lazy {
            fun isSingle(at: Int) = candidates[at]?.filter { rowChord(it.text) }?.let { it.size == 1 && it.single().text.first().isUpperCase() } == true
            val runs = arrayOfNulls<IntRange>(lines.size)
            var at = 0
            while (at < lines.size) {
                if (!isSingle(at)) { at++; continue }
                val start = at
                while (at < lines.size && isSingle(at)) at++
                val run = start until at
                for (index in run) runs[index] = run
            }
            runs
        }

        /** For each run's first line ([singleChordRuns]), the line above it and above the runs a blank line apart before it. */
        val singleChordRunAbove: IntArray by lazy {
            val above = IntArray(lines.size) { -1 }
            for (start in lines.indices) {
                if (singleChordRuns[start]?.first != start) continue
                val line = start - 1
                val runBefore = if (line > 0 && lines[line].text.isBlank()) singleChordRuns[line - 1] else null
                above[start] = if (runBefore == null) line else above[runBefore.first]
            }
            above
        }

        val isLoneChord: BooleanArray by lazy { if (hasUnambiguousChords) ChordSheetLoneChords.of(lines, features, candidates, singleChordRuns) else BooleanArray(lines.size) }
    }

    /**
     * The kinds around a line in the second pass: the [previous] line's first-pass kind, the [next] line's resolved one,
     * and the next line's first-pass kind ([nextAtFirst]), each null past the song's edge.
     */
    private class Neighbours(val previous: LineKind?, val next: LineKind?, val nextAtFirst: LineKind?)

    /** A rule, and whether its weak evidence stands between its [Neighbours] ([keeps]). */
    private class Rule(val give: (Context, Int) -> Evidence?, val keeps: (Neighbours) -> Boolean = { true })

    private val rules = listOf(
        Rule(::blank),
        Rule(::label),
        Rule(::staff),
        Rule(::grid) { it.next != LineKind.LYRIC },
        Rule(::rule),
        Rule(::heading) { it.next == null || it.next in afterHeading },
        Rule(::metadata),
        Rule(::noteOverStaff),
        Rule(::italicComment),
        Rule(::severalChords),
        Rule(::singleChordUnderHeading) {
            it.previous == LineKind.SECTION && (it.next == null || it.next == LineKind.BLANK || it.next == LineKind.SECTION)
        },
        Rule(::singleChordsAfterRow) { it.next == null || it.next == LineKind.BLANK || it.next == LineKind.SECTION || it.next == LineKind.CHORD },
        Rule(::chordOverLyric) { it.next == LineKind.LYRIC && it.nextAtFirst != LineKind.CHORD },
        Rule(::loneChord),
    )

    fun of(lines: List<Rendered>, features: List<LineFeatures>, candidates: List<List<Token>?>): List<LineKind> {
        val strings = tabStrings(lines.map { it.text.trim() })
        fun isString(index: Int) = strings.getOrElse(index) { false }
        val isStaff = lines.indices.map { index ->
            (isString(index) || tabMarks.matches(lines[index].text.trim())) && (isString(index - 1) || isString(index + 1))
        }
        val isOfPlayedBook = isOfPlayedBook(lines, candidates)
        val context = Context(lines, features, candidates, isStaff, hasStructure(lines, candidates), isOfPlayedBook || candidates.any(::isRowOfSeveral), isOfPlayedBook || hasUnambiguousChords(lines, candidates), italicComments(lines, features, candidates))
        val firstPass = lines.indices.map { index -> rules.firstNotNullOfOrNull { rule -> rule.give(context, index) }?.kind ?: LineKind.LYRIC }
        val kinds = firstPass.toMutableList()
        for (index in lines.indices.reversed()) {
            val neighbours = Neighbours(firstPass.getOrNull(index - 1), kinds.getOrNull(index + 1), firstPass.getOrNull(index + 1))
            kinds[index] = rules.firstNotNullOfOrNull { rule ->
                rule.give(context, index)?.takeIf { it.isStrong || rule.keeps(neighbours) }
            }?.kind ?: LineKind.LYRIC
        }
        return kinds
    }

    private fun isRowOfSeveral(candidate: List<Token>?) = candidate != null && candidate.count { rowChord(it.text) } > 1

    private fun hasUnambiguousChords(lines: List<Rendered>, candidates: List<List<Token>?>) =
        candidates.any(::isRowOfSeveral) || ChordSheetLoneChords.areUnambiguous(lines, candidates)

    /** Whether a sheet reads as a song rather than prose: rows that can only be chords, or a heading that is one on its own. */
    internal fun hasStructure(lines: List<Rendered>, candidates: List<List<Token>?>) =
        hasUnambiguousChords(lines, candidates) || lines.any { isHeading(it.text) }

    /** Whether [lines] hold rows of chords by what their book shows, where they show no more than single ones: two chords at least, not all of them syllables. */
    private fun isOfPlayedBook(lines: List<Rendered>, candidates: List<List<Token>?>) = lines.any { it.writing?.isPlayed == true } &&
        candidates.filterNotNull().flatten().map { it.text }.filter(::rowChord).distinct().let { names -> names.size > 1 && !names.all(::isBareLatinNote) }

    private fun Boolean.gives(kind: LineKind) = if (this) Evidence(kind, isStrong = true) else null

    private fun blank(context: Context, index: Int) = context.lines[index].text.isBlank().gives(LineKind.BLANK)

    private fun label(context: Context, index: Int) = context.features[index].isLabel.gives(LineKind.SECTION)

    /**
     * A row of bars holding chords: a chord grid. One that opens with a bar line is strong evidence, since a chord row
     * typed over its syllables starts with its first chord, and a sheet starting its rows with bars counts them out
     * instead, whether it marks the beats between them (`| Dm . Am . | G . |`) or not (`| Am | F |`); its lyric stands
     * under the row rather than in it. The rest of a row a column wrapped (`D . . . | G . . . |`) needs its beats, and is
     * weak evidence, kept where no lyric follows it, since a chord row over a lyric may mark its bars and beats too.
     *
     * Its margins may hold text, as ChordPro's do: a label before the first bar line (`Intro |: Am . |`), which then opens
     * the row as the bar line would, and a word or two after the last one (`x2`, `(twice)`).
     */
    private fun grid(context: Context, index: Int): Evidence? {
        if (context.lines[index].isBehindWords) return null
        val words = tokens(context.lines[index].text).map { it.text }
        val first = words.indexOfFirst(::isGridBar)
        val last = words.indexOfLast(::isGridBar)
        if (first < 0) return null
        val margin = words.take(first)
        val trailing = words.drop(last + 1)
        val isLabelled = margin.size == 1 && !isGridCell(margin.single())
        val cells = (if (isLabelled) emptyList() else margin) + words.subList(first, last + 1) +
            (if (trailing.all(::isGridCell)) trailing else emptyList())
        val opensWithBar = first == 0 || isLabelled
        val isGrid = cells.count(::isGridBar) >= 2 && cells.any(::rowChord) && cells.all(::isGridCell) &&
            (trailing.all(::isGridCell) || trailing.size <= MAX_TRAILING_WORDS) &&
            (opensWithBar || cells.any { it in gridBeats })
        return if (isGrid) Evidence(LineKind.GRID, isStrong = opensWithBar) else null
    }

    private fun isGridBar(word: String) = word in gridBars || gridVolta.matches(word)

    private fun isGridCell(word: String) = isGridBar(word) || word in gridBeats || rowChord(word)

    /**
     * A row of chord names right over a staff names its bars, its columns the staff's, so it stays in the tab as it stands
     * rather than being set over a lyric line it was never written for.
     */
    private fun staff(context: Context, index: Int) =
        (context.isStaff[index] || context.candidates[index] != null && context.isStaff.getOrNull(index + 1) == true).gives(LineKind.TAB)

    /**
     * A heading, a margin label, or a bracketed name. A word that is as likely sung is weak evidence, kept where a chord
     * row, a staff, a blank line, or the song's end follows it, as one does a heading, and it is not sung under a row ([isSungUnderRow]).
     */
    private fun heading(context: Context, index: Int): Evidence? {
        val heading = context.features[index].heading
        return when {
            context.lines[index].isMarginLabel -> Evidence(LineKind.SECTION, isStrong = true)
            heading?.isAmbiguous == true && isSungUnderRow(context, index) -> null
            heading != null -> Evidence(LineKind.SECTION, isStrong = !heading.isAmbiguous)
            else -> (context.hasStructure && isBracketedHeading(context.lines[index].text)).gives(LineKind.SECTION)
        }
    }

    private fun isSungUnderRow(context: Context, index: Int) = isSungUnder(context.lines.getOrNull(index - 1), context.candidates.getOrNull(index - 1), context.lines[index].text, isRowNext = context.candidates.getOrNull(index + 1) != null)

    /**
     * Whether the [chords] on the line [above] are those of the line [text] under it: any but a row cut from its label, which
     * no lyric is set under, and one over a single word that has no place for several or a row of its own next ([isRowNext]).
     */
    internal fun isSungUnder(above: Rendered?, chords: List<Token>?, text: String, isRowNext: Boolean): Boolean {
        val row = if (above?.isFromLabel == true) 0 else chords?.count { rowChord(it.text) } ?: 0
        return row > 0 && (row == 1 && !isRowNext || ' ' in text.trim())
    }

    /**
     * A detail in the song's header or on a line known to hold one ([Rendered.isDetail]), a copyright or CCLI line anywhere, or a credit of its composer or lyricist ending it
     * ([isFooterCredit]); any other detail past the header is as likely sung.
     */
    private fun metadata(context: Context, index: Int): Evidence? {
        val features = context.features[index]
        return (
            (ChordSheetProfile.isInHeader(index) || context.lines[index].isDetail) && (features.metadata?.second?.isNotBlank() == true || features.headerRow != null) ||
                isFooterCredit(context, index) ||
                features.metadata?.first == "copyright" || features.metadata?.first == ChordSheetSiteDetails.CCLI ||
                features.bodyRow != null
            ).gives(LineKind.METADATA)
    }

    /**
     * A composer's or lyricist's credit labelled with a colon (`Composição: Someone`, which Cifra Club prints under every
     * song) after a blank line, with only blank lines and such credits after it: a song's last words are never a label,
     * a colon, and a name.
     */
    private fun isFooterCredit(context: Context, index: Int) = isCredit(context, index) && index > context.footerStart

    private fun isCredit(context: Context, index: Int) = context.lines[index].text.contains(':') &&
        context.features[index].metadata?.takeIf { it.second.isNotBlank() }?.first in footerCredits

    private val footerCredits = setOf("composer", "lyricist")

    /**
     * A note to the player in parentheses on a line of its own right over a staff or the chord row naming its bars
     * (`(let last note of each bar ring)`): a comment, kept in the section the tab is played in, which as a lyric it
     * would end. A sung line in parentheses (a backing vocal) stands over a lyric or under a chord row, never over a staff.
     */
    private fun noteOverStaff(context: Context, index: Int) =
        (context.candidates[index] == null && isParenthesizedNote(context.lines[index].text.trim()) &&
            index < context.lines.lastIndex && staff(context, index + 1) != null)
            .gives(LineKind.COMMENT)

    private fun italicComment(context: Context, index: Int) = context.isItalicComment[index].gives(LineKind.COMMENT)

    /**
     * Whether each line is a comment by its type (`last time slower`): a line set wholly in italics on its own, in a song
     * whose lyrics are not, before a chord row or a heading. A run of such lines is lyrics set in italics, a chorus as many
     * sheets set one, and so is one under a chord row or before a lyric (a backing vocal); the two lines under a title, or
     * under the song's first line, are its credit and its album.
     */
    private fun italicComments(lines: List<Rendered>, features: List<LineFeatures>, candidates: List<List<Token>?>): List<Boolean> {
        val isItalic = lines.indices.map { index ->
            candidates[index] == null && lines[index].source.spans.filter { it.text.isNotBlank() }.let { spans -> spans.isNotEmpty() && spans.all { it.isItalic } }
        }
        val lyrics = lines.indices.filter { features[it].isSung && candidates[it] == null }
        if (lyrics.count { isItalic[it] } * 2 > lyrics.size) return lines.map { false }
        val profile = ChordSheetProfile.of(lines.map { it.source })
        val filled = lines.indices.filter { lines[it].text.isNotBlank() }
        // Looked up rather than searched for, since a long document has as many lines to ask about as to search.
        val filledAt = IntArray(lines.size) { -1 }.also { at -> filled.forEachIndexed { position, index -> at[index] = position } }
        return lines.indices.map { index ->
            val at = filledAt[index]
            val above = filled.getOrNull(at - 1)
            val isUnderTitle = at < 2 || filled.subList(maxOf(0, at - 2), at).any { other -> lines[other].source.spans.any { profile.isLarger(it.size) } }
            val below = filled.getOrNull(at + 1)
            val opensPart = below != null && (candidates[below] != null || features[below].heading != null || features[below].isLabel || lines[below].isMarginLabel)
            isItalic[index] && above?.let { isItalic[it] || candidates[it] != null } != true && opensPart && !isUnderTitle
        }
    }

    private fun severalChords(context: Context, index: Int): Evidence? {
        val candidate = context.candidates[index] ?: return null
        return (candidate.count { rowChord(it.text) } > 1 || context.lines[index].isBehindWords).gives(LineKind.CHORD)
    }

    /**
     * A row of one chord, written with a capital: weak evidence, kept under a heading where nothing is set under it, a
     * blank line, a heading, or the song's end following it.
     */
    private fun singleChordUnderHeading(context: Context, index: Int): Evidence? {
        val chords = context.candidates[index]?.filter { rowChord(it.text) } ?: return null
        return if (chords.size == 1 && chords.all { it.text.first().isUpperCase() }) Evidence(LineKind.CHORD, isStrong = false) else null
    }

    /**
     * A row of one chord in a run of them right under a row of several chords or a heading (or under runs of them each a
     * blank line apart that start so), and ending at a blank line, a heading, or the song's end: a progression whose last
     * bars, or every bar, stand on lines of their own (`Am Dm` over `Dm`), with no lyric among them for a chord to be set
     * over. Weak evidence, kept where the run goes on below.
     */
    private fun singleChordsAfterRow(context: Context, index: Int): Evidence? {
        val run = context.singleChordRuns[index] ?: return null
        val last = run.last
        val above = context.singleChordRunAbove[run.first]
        val opens = above >= 0 && ((context.candidates[above]?.count { rowChord(it.text) } ?: 0) > 1 || context.features[above].heading != null || context.features[above].isLabel)
        val closes = context.lines.getOrNull(last + 1)?.let { it.text.isBlank() || context.features[last + 1].heading != null } ?: true
        return if (opens && closes) Evidence(LineKind.CHORD, isStrong = false) else null
    }

    /**
     * A chord row, where the song has a row of several chords or the row is set as chords are: weak evidence, kept over a
     * lyric, unless that line was a chord row in the first pass: a chord row dropped to a lyric (a diagram's name over a
     * blank line) is no lyric to set chords over.
     */
    private fun chordOverLyric(context: Context, index: Int): Evidence? {
        val candidate = context.candidates[index] ?: return null
        val isChordRow = context.hasUnambiguousChords && (context.hasRowOfSeveral && !isWordEnd(context, index) || candidate.any { rowChord(it.text) && it.text.first().isUpperCase() }) || isStyledChordLine(context.lines[index], candidate, context.lines.getOrNull(index + 1))
        return if (isChordRow) Evidence(LineKind.CHORD, isStrong = false) else null
    }

    /** Whether a small letter alone stands under a chord alone: the end of a word a page broke at its chord (`noc`, `G`, `h`). */
    private fun isWordEnd(context: Context, index: Int): Boolean {
        val letter = context.candidates[index]?.singleOrNull()?.takeIf { it.text.length == 1 && it.text[0].isLowerCase() } ?: return false
        val chord = context.candidates.getOrNull(index - 1)?.singleOrNull() ?: return false
        // One further in stands over a syllable of its own.
        return context.lines[index].positions[letter.index] <= context.lines[index - 1].positions[chord.index] + 0.5
    }

    private fun loneChord(context: Context, index: Int) = context.isLoneChord[index].gives(LineKind.CHORD)

    /**
     * A line in brackets is a heading of a name no list holds (`[Riff]`, `[Primeira Parte]`), where the sheet has
     * structure to say it is a song: in prose brackets as likely hold a note, and a chord in them is the chord.
     */
    internal fun isBracketedHeading(text: String): Boolean {
        val content = bracketedLine.matchEntire(text.trim())?.groupValues?.get(1)?.trim() ?: return false
        return content.isNotEmpty() && !chord(content) && !isChordLine(content) && content.split(' ').count { it.isNotEmpty() } <= 6
    }

    /**
     * Whether a line of a single chord is one by its type, where no line of the song holds two to tell: set in bold
     * over plain lyrics of its size or larger, the way Campfire's export and most songbook layouts set chords, and written
     * with a capital, since a lowercase word is too often a word. A lyric line wrapped in a narrow column is printed
     * as several of these, each with the one chord over its part. The size keeps a songbook index out of it, whose
     * bold "A" over the titles starting with it is a heading set larger than they are; a lyric whose letters fall back
     * on another font than the chords' (a right-to-left script) is written larger than they are.
     */
    private fun isStyledChordLine(line: Rendered, tokens: List<Token>, next: Rendered?): Boolean {
        val spans = line.source.spans.filter { it.text.isNotBlank() }
        val lyrics = next?.source?.spans.orEmpty().filter { it.text.isNotBlank() && !it.isBold }
        return spans.isNotEmpty() && spans.all { it.isBold } && lyrics.isNotEmpty() &&
            tokens.all { furniture(it.text) || it.text.first().isUpperCase() } &&
            spans.all { span -> lyrics.all { ChordSheetProfile.isSameSize(it.size, span.size) || it.size > span.size } }
    }

    private val afterHeading = setOf(LineKind.CHORD, LineKind.BLANK, LineKind.RULE, LineKind.TAB, LineKind.GRID)

    /** A line drawn rather than written, with no letter, digit, or beat in it; what a staff is printed beside is the staff's. */
    private fun rule(context: Context, index: Int) =
        (ruleLine.matches(context.lines[index].text) && !isStringAt(context, index - 1) && !isStringAt(context, index + 1)).gives(LineKind.RULE)

    /** Whether a line is a staff's, or drawn like the strings of one that names none (`---2---`). */
    private fun isStringAt(context: Context, index: Int) = context.isStaff.getOrNull(index) == true || context.lines.getOrNull(index)?.text?.contains("--") == true

    private val ruleLine = Regex("^\\s*[*=_~#\u2013\u2014\u2190\u2192-][\\s*=_~#\u2013\u2014\u2190\u2192-]+$")
    private val gridBars = setOf("|", "||", "|:", ":|", "||:", ":||", ":|:", "|.")
    private val gridBeats = setOf(".", "/", "%", "%%")
    private val gridVolta = Regex(":?\\|\\d+>?")
    private const val MAX_TRAILING_WORDS = 2
    private val bracketedLine = Regex("^\\[([^\\[\\]]+)\\]$")

    /** A letter is looked for apart from the pattern, which would otherwise try every place for it on an unclosed line. */
    private fun isParenthesizedNote(text: String) = parenthesizedLine.matches(text) && text.any { it.isLetter() }

    private val parenthesizedLine = Regex("^\\([^()]*\\)$")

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
    private fun isTabString(text: String) = tab.matches(withoutNotes(text))

    /** [text] with what a string carries besides its frets and techniques swapped for marks of the staff's own, see [isTabString], and bar lines drawn as a box is (`e╫-0-┼`) for the usual ones. */
    private fun withoutNotes(text: String) = capitalTechnique.replace(staffNote.replace(drawnBar.replace(text, "|"), "~"), "$1h")

    /**
     * Which of [texts] are strings of a tab: the named ones ([isTabString]), and those of a staff that names none, as some
     * sites print theirs (`|--0--2--|`): four lines or more in a row, as few as an instrument has, each opening with a
     * bar line and holding nothing but a staff's marks, which no table and no chord grid is written as.
     */
    internal fun tabStrings(texts: List<String>): List<Boolean> {
        val strings = texts.map(::isTabString).toMutableList()
        var runStart = 0
        for (index in 0..texts.size) {
            if (index < texts.size && DASHES in texts[index] && unnamedTab.matches(withoutNotes(texts[index]))) continue
            if (index - runStart >= FEWEST_STRINGS) (runStart until index).forEach { strings[it] = true }
            runStart = index + 1
        }
        return strings
    }

    private const val DASHES = "--"
    private const val FEWEST_STRINGS = 4
    private const val STAFF_MARKS = "[-0-9|hpbrsxXtvo=/\\\\~(). :*<>^\\[\\]]+(?:\\|\\s*[^|\\s][^|]{0,23})?$"
    private val tab = Regex("^[a-hA-H](?:[#b])?(?:\\s*\\||-(?=(?:[^-]*-){2}))$STAFF_MARKS")
    private val unnamedTab = Regex("^\\|$STAFF_MARKS")

    private val staffNote = Regex("\\([A-Za-z][A-Za-z .]{0,15}\\)")

    private val drawnBar = Regex("[\u2502\u2503\u2551\u251c\u2524\u253c\u256a\u256b\u256c]")
    private val capitalTechnique = Regex("([0-9])[HPBRS](?=[0-9])")

    /**
     * A row of playing marks printed against a staff's first or last string (`PM---|   PM`, `let ring`, `N.H.`), the
     * staff's own: written as a lyric it would cut the tab in two.
     */
    private val tabMarks = Regex("^[-|.~* ]*(?:(?:P\\.?M\\.?|N\\.?H\\.?|A\\.?H\\.?|let ring|harm\\.?)[-|.~* ]*)+$", RegexOption.IGNORE_CASE)
}
