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

import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordPlacement.bracketed
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordPlacement.inline
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordPlacement.isUnaligned
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordPlacement.merge
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.chordRow
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowChord
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowChordName
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.tokens
import com.pandulapeter.campfire.chordpro.convert.ChordSheetText.headerValue
import com.pandulapeter.campfire.chordpro.convert.ChordSheetText.headingLabel

/**
 * Every decision about a song's body: where its sections open and close (by heading or by look), which heading recalls a
 * chorus, the runs of tablature and grid, where key and tempo changes go, the blank lines between parts, and which
 * wrapped rows join the line above. [SongWriter] writes the result as it stands.
 */
internal object SongStructure {

    /** A whole song: its [header]'s directives, each written once, and the [parts] of its body. */
    data class Song(val header: List<String>, val parts: List<Part>)

    /** The repeat signs a sheet types with a double bar that ChordPro writes with a single one. */
    private val gridBarLines = mapOf("||:" to "|:", ":||" to ":|")

    /** A rule a sheet draws across the page with one symbol (`*****`, `=====`), which parts what follows from the song. */
    private val divider = Regex("^\\s*([*=_~#])\\1{4,}\\s*$")

    /** A grid's shape as ChordPro writes it, its measures by beats with an optional margin each side (`1+4x2+4`). */
    private val gridShape = Regex("(?:[0-9]+\\+)?[0-9]+[x\u00d7][0-9]+(?:\\+[0-9]+)?", RegexOption.IGNORE_CASE)

    /** What is played as a part of the song, where a riff or a guitar's name says what goes under the words. */
    private val partsOfTheirOwn = setOf("intro", "outro", "ending", "coda", "interlude", "solo", "instrumental")

    sealed interface Part {
        data class Loose(val lines: List<Line>) : Part

        /** [label] is null only for a chorus no heading names, which is set apart by its look alone. */
        data class Section(val type: String, val label: String?, val lines: List<Line>) : Part
    }

    sealed interface Line {
        data object Blank : Line

        /** A lyric with its chords already set in, `[G]Hello`. */
        data class Lyric(val text: String) : Line

        /** A row of chords no lyric is written under, each bracketed. */
        data class Chords(val text: String) : Line
        data class Comment(val text: String, val isBoxed: Boolean) : Line

        /** A line of a tab or a grid, kept as it stands. */
        data class Raw(val text: String) : Line

        /** [lines] are [Raw] rows, and the comments over a staff and the changes that fall inside the run. */
        data class TabRun(val label: String?, val lines: List<Line>) : Line

        /** [lines] are [Raw] rows, and the changes that fall inside the run; [shape] is the one printed over it (`4x4`). */
        data class GridRun(val shape: String?, val lines: List<Line>) : Line

        /** A chorus sung again, [label] the heading's where it says more than the chorus's name (`Chorus x2`). */
        data class Recall(val label: String?) : Line

        /** A key, tempo, or time change, as its directive. */
        data class Change(val directive: String) : Line
    }

    /**
     * The body of the song in [lines], each line of the kind in [kinds]; lines at [omitted] went into the header, and
     * [changes] are the directives a line at their index changes the song with.
     */
    fun of(
        lines: List<Rendered>,
        features: List<LineFeatures>,
        kinds: List<LineKind>,
        candidates: List<List<Token>?>,
        omitted: Set<Int>,
        changes: Map<Int, List<String>>,
        convertParentheses: Boolean,
    ): List<Part> = with(SongStructureBuilder()) {
        val marginLabels = lines.filter { it.isMarginLabel }.map { it.text }
        val types = lines.indices.map { if (kinds[it] == LineKind.SECTION) type(lines[it], features[it], marginLabels) else null }
        val verseNumbers = ChordSheetVerseNumbers.of(lines, kinds)
        namesParagraphs = verseNumbers.isEmpty() && !headsVerse(types, kinds, omitted)
        fun continues(at: Int) = features[at].isWrapped
        // A line with no word (a tab's string or a stray accidental the reading took for a lyric) is not sung.
        val looks = lines.indices.map { at -> features[at].look.takeIf { kinds[at] == LineKind.LYRIC && at !in omitted && features[at].isSung } }
        val unlabelled = ChordSheetLook.unlabelled(
            looks,
            breaks = kinds.map { it == LineKind.BLANK || it == LineKind.RULE || it == LineKind.SECTION || it == LineKind.COMMENT || it == LineKind.TAB || it == LineKind.GRID },
            rows = kinds.map { it == LineKind.CHORD },
        )
        fun lyricAt(at: Int) = if (at in verseNumbers) ChordSheetVerseNumbers.withoutNumber(lines[at]) else lines[at]
        fun follow(at: Int) { if (features[at].isSung) features[at].look?.let { follow(it, lyricAt(at).text) } }
        // A verse's number names its stanza alone, so a chorus set apart by its look ends it.
        fun openUnlabelled(at: Int) { if (at in unlabelled) { closeNumbered(); openChorus() } }
        val tabIndents = ChordSheetTabIndents.of(lines, kinds)
        val unopenedNumbers = verseNumbers.toMutableMap()
        /** The lyric under the blank lines at [at], with or without a chord row over it. */
        fun lyricAfter(at: Int): Int? {
            var next = at
            while (isSpace(kinds.getOrNull(next))) next++
            if (kinds.getOrNull(next) == LineKind.CHORD) next++
            return next.takeIf { kinds.getOrNull(it) == LineKind.LYRIC }
        }
        // Found once for the song: the next line after each that is written and no comment.
        val contentAfter = arrayOfNulls<Int>(lines.size)
        for (at in lines.lastIndex - 1 downTo 0) contentAfter[at] = if (isSpace(kinds[at + 1]) || kinds[at + 1] == LineKind.COMMENT || at + 1 in omitted) contentAfter[at + 1] else at + 1
        // A staff under the blank lines is the section's next line of music, whose words are printed under each.
        fun isStaffAfter(at: Int) = contentAfter[at]?.let { kinds[it] } == LineKind.TAB
        // Decided at the first of a run of blank lines, for all of them.
        fun endStanza(at: Int) { if (!isSpace(kinds.getOrNull(at - 1))) closeStanza { isStaffAfter(at) || lyricAfter(at)?.let { sections.goesOnIn(features[it].look, lyricAt(it).text) } == true } }
        fun isPlayed(at: Int) = kinds[at] == LineKind.TAB || kinds[at] == LineKind.GRID || kinds[at] == LineKind.CHORD && kinds.getOrNull(at + 1) != LineKind.LYRIC
        fun isChorusLineAfter(at: Int) = kinds.getOrNull(at + 1).let { it == LineKind.LYRIC || it == LineKind.CHORD } &&
            (if (kinds[at + 1] == LineKind.LYRIC) at + 1 else at + 2).let { kinds.getOrNull(it) == LineKind.LYRIC && ChordSheetHeadings.isLabelledChorusLine(lines[it].text) }
        fun isCue(at: Int) = lines[at].text.trimStart().startsWith('(') && types[at] == null &&
            ChordSheetHeadings.playedType(headingLabel(lines[at].text)) !in partsOfTheirOwn &&
            !isSpace(kinds.getOrNull(at - 1)) && kinds.getOrNull(at + 1).let { it == LineKind.LYRIC || it == LineKind.CHORD }
        // Where the choruses are headed, what no heading or number names goes on the verse before it.
        val headsChorus = "chorus" in types
        // A chord alone between two rows, or under the same one alone, is one more of a column of them, whatever word it reads as, though too likely that word to be written as one.
        fun isInColumn(at: Int) = candidates[at]?.singleOrNull()?.let { rowChord(it.text) && (kinds.getOrNull(at + 1) == LineKind.CHORD || it.text == candidates.getOrNull(at - 1)?.singleOrNull()?.text) } == true
        var index = 0
        while (index < lines.size) {
            changes[index]?.let { pendingChanges += it }
            if (index in omitted) { index++; continue }
            val line = lines[index]
            // A comment over a staff is the tab's own, as a label over it is the tab's.
            if (kinds[index] != LineKind.TAB && !(kinds[index] == LineKind.COMMENT && contentAfter[index]?.let { kinds[it] } == LineKind.TAB)) closeTab()
            if (kinds[index] != LineKind.GRID) closeGrid()
            // A change before a heading belongs to the section it heads rather than to the end of the one before.
            if (kinds[index] != LineKind.SECTION && kinds[index] != LineKind.BLANK) flushChanges()
            // A grid's shape printed over it, as ChordPro writes it in the grid's own directive, opens no section.
            if (kinds[index] == LineKind.SECTION && gridShape.matches(headingLabel(line.text)) && contentAfter[index]?.let { kinds[it] } == LineKind.GRID) {
                // ChordPro reads a shape's `x` in lowercase only, and an `X` or a `×` would make the shape the label.
                pendingGridShape = headingLabel(line.text).map { if (it == 'X' || it == '×') 'x' else it }.joinToString("")
                index++
                continue
            }
            // A row over a number standing alone is played before the verse, one over its first line in it.
            val number = unopenedNumbers.remove(index) ?: unopenedNumbers.takeIf { kinds[index] == LineKind.CHORD && !ChordSheetVerseNumbers.isLine(lines.getOrNull(index + 1)?.text.orEmpty()) }?.remove(index + 1)
            if (number != null) {
                closeSection()
                // Nor does a blank line end a verse its number stands a blank line over.
                openNumbered(number, isStanza = !headsChorus && !(ChordSheetVerseNumbers.isLine(line.text) && kinds.getOrNull(index + 1) == LineKind.BLANK))
                // A number on a line of its own heads the verse under it and is no line of it.
                if (ChordSheetVerseNumbers.isLine(line.text)) {
                    index++
                    while (isSpace(kinds.getOrNull(index))) index++
                    continue
                }
            }
            when (kinds[index]) {
                LineKind.COMMENT -> {
                    var end = index
                    while (end < lines.lastIndex && kinds[end + 1] == LineKind.COMMENT && end + 1 !in omitted) end++
                    // A comment the next section (or the song's end) follows stands after the section it is printed under.
                    if (!isInTab && contentAfter[end]?.let { kinds[it] == LineKind.SECTION } != false) {
                        closeSection()
                        if (endsInText()) add(Line.Blank)
                    }
                    add(Line.Comment(headerValue((index..end).joinToString(" ") { lines[it].text.trim() }), isBoxed = false))
                    index = end
                }
                LineKind.GRID -> {
                    if (!isInGrid) openGrid()
                    // ChordPro reads a grid's cells between spaces, so a bar typed against its chord (`|Am F|`) is set apart,
                    // its chords are spelled as a chord row's are, and a repeat it has no bar line for (`||:`, `:||`) is
                    // written as the one it has, which it would otherwise read as a chord.
                    val cells = tokens(line.text).map { if (rowChord(it.text)) rowChordName(it.text) else gridBarLines[it.text] ?: it.text }
                    add(Line.Raw(cells.joinToString(" ")))
                }
                // What is played under the words of an open section, named in brackets among them, is a note inside it.
                LineKind.SECTION -> if (isInSection && isCue(index)) add(Line.Comment(headerValue(headingLabel(line.text)), isBoxed = false)) else {
                    closeSection()
                    flushChanges()
                    val label = headerValue(headingLabel(line.text))
                    val type = types[index]
                    val next = ((index + 1)..lines.lastIndex).firstOrNull { !isSpace(kinds[it]) && it !in omitted }
                    // Under a chorus heading, lines neither set the way the song set its chorus apart nor singing its words
                    // are sung after it.
                    val lyric = ((index + 1)..lines.lastIndex).takeWhile { kinds[it] != LineKind.SECTION }.firstOrNull { kinds[it] == LineKind.LYRIC && it !in omitted }
                    val isApart = isSpace(kinds.getOrNull(index + 1))
                    val isUnderText = !isSpace(kinds.getOrElse(index - 1) { LineKind.BLANK })
                    val isAskedFor = features[index].heading?.let { it.isRepeat || it.trailsOff && sections.hasChorus } == true && lyric?.let { sections.isOfChorus(lines[it].text) } != true
                    // `CHORUS` closing a verse; a colon would introduce words of its own.
                    val closesVerse = isUnderText && ':' !in line.text && sections.isChorusUnderText == false
                    val isRecall = type != null && lyric != null && (sections.isRecall(type, features[lyric].look, lines[lyric].text) ||
                        type == "chorus" && (isApart || closesVerse) && ChordSheetHeadings.isBareName(label) && sections.isChorusOver(lines[lyric].text))
                    val content = contentAfter[index]
                    if (type == "chorus") {
                        sections.isChorusApart = isApart
                        if (sections.isChorusUnderText == null) sections.isChorusUnderText = isUnderText
                    }
                    if (type == "chorus" && (next == null || kinds[next] == LineKind.SECTION && !isCue(next) || isAskedFor || isRecall)) add(Line.Recall(label.takeUnless(ChordSheetHeadings::isBareName)))
                    // A label naming no kind of section (`Part 1 of 2`) is the tab's own.
                    else if (content?.let { kinds[it] } == LineKind.TAB && (features[index].isLabel || type == null && ChordSheetHeadings.sectionType(label) == "verse")) pendingTabLabel = label
                    // One with nothing under it holds no words to be a section of.
                    else if (type != null && type != "chorus" && !features[index].isLabel && !line.isMarginLabel && next != null && kinds[next] == LineKind.SECTION && !isCue(next)) addComment(label)
                    // A passage is sung as often as played, which what it opens with tells.
                    else if (type != null && content != null && isPlayed(content) && ChordSheetHeadings.isPassage(label)) openInstrumental(type, label)
                    else if (type != null) open(type, label)
                    // A heading naming no section of its own (`Intro`, `Solo`, `Main Riff`) over a tab heads what is
                    // played there, so the tab is that section's rather than loose under a comment.
                    else if (content?.let { kinds[it] } == LineKind.TAB) openInstrumental(ChordSheetHeadings.sectionType(label), label)
                    else addComment(label)
                }
                LineKind.TAB -> { if (!isInTab) openTab(); add(Line.Raw(" ".repeat(tabIndents[index] ?: 0) + if (candidates[index] == null) line.text else line.text.replace("((", "(").replace("))", ")  ").trimEnd())) }
                LineKind.CHORD -> {
                    openUnlabelled(index + 1)
                    if (!line.isFromLabel && kinds.getOrNull(index + 1) == LineKind.LYRIC && index + 1 !in omitted && index + 1 !in unopenedNumbers && ChordSheetUnsung.holdsChordsOver(lines[index + 1]) && (line.isBehindWords || !isInColumn(index + 1) && !isUnaligned(line, candidates[index]!!, lyricAt(index + 1)))) {
                        if (features[index + 1].isSung || isWords(lines[index + 1].text)) closeInstrumental()
                        follow(index + 1)
                        addLyric(merge(line, lyricAt(index + 1), convertParentheses), continues(index + 1))
                        index++
                    } else add(Line.Chords(bracketed(ChordSheetRowColumns.inPlayedOrder(line, candidates[index]!!, lines.getOrNull(index + 1)?.takeIf { kinds[index + 1] == LineKind.LYRIC }), chordRow(line))))
                }
                LineKind.LYRIC -> {
                    if (isWords(line.text)) closeInstrumental()
                    openUnlabelled(index)
                    follow(index)
                    val lyric = inline(lyricAt(index), convertParentheses)
                    // A lyric under a row of beats was indented to line up under it, which means nothing once the row is a
                    // grid of its own.
                    addLyric(if (kinds.getOrNull(index - 1) == LineKind.GRID) lyric.trimStart() else lyric, continues(index))
                }
                LineKind.BLANK -> { if (isChorusLineAfter(index)) closeNumbered(); endStanza(index); add(Line.Blank) }
                // Drawn to part what stands on its two sides, which a blank line does here, unless it stands between two already.
                LineKind.RULE -> {
                    if (divider.matches(line.text)) closeAtDivider()
                    if (isChorusLineAfter(index)) closeNumbered()
                    endStanza(index)
                    if (index > 0 && kinds[index - 1] == LineKind.BLANK && kinds.getOrElse(index + 1) { LineKind.BLANK } == LineKind.BLANK) add(Line.Lyric(inline(line, convertParentheses)))
                    else if (endsInContent()) add(Line.Blank)
                }
                LineKind.METADATA -> Unit
            }
            index++
        }
        closeTab()
        closeGrid()
        closeSection()
        flushChanges()
        built()
    }

    /**
     * Whether a sheet heads any of its verses by a word, with a line of the song under it. One that does
     * heads its other parts too, so each runs to the next heading; one that does not leaves its verses unlabelled, so a
     * heading names only the paragraph under it, and the next one is a verse.
     */
    private fun headsVerse(types: List<String?>, kinds: List<LineKind>, omitted: Set<Int>) = types.indices.any { index ->
        types[index] == "verse" && index !in omitted &&
            (index + 1..kinds.lastIndex).firstOrNull { !isSpace(kinds[it]) && kinds[it] != LineKind.COMMENT }
                ?.let { kinds[it] == LineKind.LYRIC || kinds[it] == LineKind.CHORD || kinds[it] == LineKind.GRID } == true
    }

    /** Whether a line of [kind] only parts what stands around it. */
    private fun isSpace(kind: LineKind?) = kind == LineKind.BLANK || kind == LineKind.RULE

    /** The section the heading on [line] opens, null for one written as a comment. */
    private fun type(line: Rendered, features: LineFeatures, marginLabels: List<String>) = when {
        line.isMarginLabel -> ChordSheetMarginLabels.type(line.text, marginLabels)
        features.isLabel -> ChordSheetHeadings.sectionType(headerValue(headingLabel(line.text)))
        else -> features.heading?.type
    }

    /** Whether [text] is sung rather than what stands beside a staff (a voice's name, a string's end): two words or more. */
    private fun isWords(text: String) = text.split(' ').count { word -> word.any(Char::isLetter) } > 1
}
