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
 * The lines that open a chorus with its label before their first words (`Ref.: Sing it out`), which name their stanza as a
 * verse's number does ([ChordSheetVerseNumbers]) rather than head it from a line of their own. A word that is sung too
 * needs its colon (`Coro. Canta` is a lyric), and a letter alone more than a stop: a second one, or verses numbered beside it.
 * Where the page does not show the line the chorus ends at ([Ends]) the label stays a word of the lyric, since a chorus
 * that takes in the next verse is worse than none.
 */
internal object ChordSheetChorusLabels {

    /**
     * A label's [text] as typed, its [name] as [ChordSheetHeadings.bareName] gives a heading's, where the words after it
     * start ([end]), and the line its chorus ends before ([until]), which is known once the song's other labels are.
     */
    data class Label(val text: String, val name: String, val hasColon: Boolean, val end: Int, val until: Int = 0)

    /**
     * The lyrics of [lines] (of the kinds in [kinds], the headings among them opening a section of the type in [types]) that
     * open a chorus with its label, by index. [verseNumbers] are the song's numbered lines, [looks] how its lyrics are set,
     * null for any line but one of them, and [unlabelled] the first lines of the stanzas set apart by their type ([ChordSheetLook.unlabelled]).
     */
    fun of(lines: List<Rendered>, kinds: List<LineKind>, types: List<String?>, verseNumbers: Set<Int>, looks: List<ChordSheetLook?>, unlabelled: Set<Int>): Map<Int, Label> {
        val labels = lines.indices.filter { kinds[it] == LineKind.LYRIC }.mapNotNull { at -> label(lines[at].text)?.let { at to it } }
        val isLetterEnough = verseNumbers.isNotEmpty() || labels.count { (_, label) -> label.name.length == 1 && !label.hasColon } > 1
        val found = labels.filter { (at, label) ->
            // A letter and a colon among others of the kind is a field of a tune (`R: Jig in D`).
            if (label.name.length > 1) true else if (label.hasColon) !isField(lines, at - 1) && !isField(lines, at + 1) else isLetterEnough
        }.toMap()
        val ends = Ends(lines, kinds, types, verseNumbers, found.keys, looks, unlabelled)
        return found.entries.mapNotNull { (at, label) -> ends.after(at)?.let { at to label.copy(until = it) } }.toMap()
    }

    /** Whether [text] opens a chorus with a whole word, or more, as its label. A letter alone may be a name's (`R. Someone`). */
    fun isLabelled(text: String) = label(text).let { it != null && it.name.length > 1 }

    /** [line] without the [label] it opens with. */
    fun withoutLabel(line: Rendered, label: Label): Rendered =
        line.copy(text = line.text.substring(label.end), positions = line.positions.copyOfRange(label.end, line.positions.size))

    /**
     * Where the choruses labelled on the lines in [labels] end: at the blank line under them, at a line that opens with a
     * number, whether or not the song's numbers are in order, or at a heading, whichever comes first. One in parentheses that
     * numbers no verse of the song is the chorus's own, on a line its repeats end with in turn (`(1) by the shore`).
     */
    private class Ends(
        private val lines: List<Rendered>,
        private val kinds: List<LineKind>,
        private val types: List<String?>,
        private val verseNumbers: Set<Int>,
        private val labels: Set<Int>,
        private val looks: List<ChordSheetLook?>,
        private val unlabelled: Set<Int>,
    ) {
        /** The song's first lyric, past its title. */
        private val firstSung = looks.indexOfFirst { it != null }

        /** Whether the sheet sets each lyric with its chords apart from the next, so that a blank line ends no stanza there. */
        private val isSpacedApart = kinds.indices.filter { kinds[it] == LineKind.LYRIC && kinds.getOrNull(it - 1) == LineKind.CHORD }.let { chorded ->
            chorded.size > 2 && chorded.count(::isAlone) * 5 >= chorded.size * 4
        }

        /** Where the song first shows that it parts its stanzas, past its title. */
        private val firstBreak = kinds.indices.dropWhile { looks[it] == null }.firstOrNull { isSpace(it) || kinds[it] == LineKind.SECTION || isNumbered(it) }

        /** The line the chorus labelled on the line at [at] ends before, null where nothing shows it. */
        fun after(at: Int): Int? {
            var last = at
            // Whether a blank line was passed for the sheet's spacing alone, so that what is under it may be the next verse.
            var isSpacedOn = false
            for (index in at + 1..lines.lastIndex) {
                // Nothing parts this chorus's lines from the next one's, so what stands between them may be a verse.
                if (index in labels || types[index] == "chorus") return null
                if (kinds[index] == LineKind.SECTION) return index.takeIf { !isSpacedOn || types[index] == "verse" }
                if (isNumbered(index)) return if (kinds[index - 1] == LineKind.CHORD) index - 1 else index
                if (isSpace(index) && !isSpace(index - 1)) {
                    val next = lineUnder(index)
                    if (next == lines.size) break
                    if (isSetAlike(last, next)) continue
                    if (!isSpacedAlike(last, next)) return index.takeIf { !isSpacedOn || isVerseStart(next) }
                    // Under a chorus the song opens with stands its first verse, which a second one's number does not part from it.
                    if (at <= firstSung) return null
                    isSpacedOn = true
                }
                // The rest of a wrapped lyric has no look of its own.
                if (looks[index] != null) last = index
            }
            // The song's end closes its last stanza, not a song whose stanzas nothing parts.
            return lines.size.takeIf { !isSpacedOn && firstBreak != null && firstBreak < at }
        }

        /** The line under the blank lines at [blank], past a chord row over it, or the song's end. */
        private fun lineUnder(blank: Int): Int {
            val start = (blank..kinds.lastIndex).firstOrNull { !isSpace(it) } ?: return kinds.size
            return if (kinds[start] == LineKind.CHORD) start + 1 else start
        }

        /** Whether the stanza opening at [next] is set apart from the verses in the type of the [last] lyric over it, which sings on in it. */
        private fun isSetAlike(last: Int, next: Int) = next in unlabelled && isPlain(next) && looks[last]?.let { looks[next]?.differsInType(it) } == false

        /** Whether the lyric at [next] is parted from the [last] one as the whole sheet parts each from the next. */
        private fun isSpacedAlike(last: Int, next: Int) = isSpacedApart && isPlain(next) && isAlone(last) && isAlone(next)

        /** Whether the line at [at] opens a stanza that is no chorus's, by its words or its heading. A bridge or a solo may stand after a verse as well. */
        private fun isVerseStart(at: Int) = types.getOrNull(at) == "verse" || kinds.getOrNull(at) == LineKind.LYRIC && at !in labels

        /** Whether the line at [at] is a lyric that no label or number opens. */
        private fun isPlain(at: Int) = kinds.getOrNull(at) == LineKind.LYRIC && at !in labels && !isNumbered(at)

        /** Whether the lyric at [at] stands with the chords over it and nothing else between two blank lines or headings, or under the song's title. */
        private fun isAlone(at: Int) = kinds.getOrNull(at - 1) == LineKind.CHORD && (at == firstSung || isEdge(at - 2)) && isEdge(at + 1)

        private fun isEdge(at: Int) = isSpace(at) || kinds[at] == LineKind.SECTION

        private fun isNumbered(at: Int) = at in verseNumbers || kinds[at] == LineKind.LYRIC && numbered.containsMatchIn(lines[at].text)

        /** Whether the line at [at] only parts what stands around it, as the song's own edges do. */
        private fun isSpace(at: Int) = kinds.getOrNull(at).let { it == null || it == LineKind.BLANK || it == LineKind.RULE }
    }

    private fun isField(lines: List<Rendered>, at: Int) = lines.getOrNull(at)?.let { field.containsMatchIn(it.text) } == true

    private fun label(line: String): Label? {
        val match = opening.find(ChordSheetHeadings.foldedLabel(line)) ?: return null
        val name = ChordSheetHeadings.bareName(match.groupValues[1]) ?: return null
        val hasColon = ':' in match.value
        val end = match.value.length
        // An abbreviation's stop before a small letter or a comma ends no label: a singer's part (`R. zze:`) or a cue (`Ref., solo`).
        if (!hasColon && line.trimStart().first().isUpperCase() && line[end].let { it.isLowerCase() || it == ',' }) return null
        val words = line.substring(end).split(' ').filter { word -> word.any(Char::isLetter) }
        return Label(line.substring(0, end).trimEnd { it.isWhitespace() || it == ':' || it == ';' }.trimStart(), name, hasColon, end).takeIf {
            (ChordSheetHeadingWords.types[name] ?: ChordSheetHeadingWords.abbreviations[name]) == "chorus" &&
                (hasColon || name !in ChordSheetHeadingWords.sung || name.length == 1) &&
                words.size > 1 && words.sumOf { word -> word.count(Char::isLetter) } >= MIN_LETTERS
        }
    }

    /** Fewer letters than these are a count or a name of a chord, not the words of a chorus. */
    private const val MIN_LETTERS = 4
    private val opening = Regex("^\\s*(\\p{L}[\\p{L} ]{0,11}?) ?[0-9]{0,2}\\s*(?:\\. ?[;:]|[.:])(?:\\s?(?:[0-9]{1,2}|[iI]{1,3}) ?[.:]|[0-9]{1,2}(?=\\s))?\\s*(?=\\S)")
    private val numbered = Regex("^\\s*[1-9][0-9]?(?:\\.\\)|[.):])(?![0-9])")
    private val field = Regex("^\\s*\\p{L}:")
}
