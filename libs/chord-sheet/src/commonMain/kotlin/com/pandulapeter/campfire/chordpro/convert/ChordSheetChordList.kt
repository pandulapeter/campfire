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

import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.chordRow
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowChord
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowChordName

/**
 * The list of the chords a song plays that a chord site prints beside it, one a line (`Am`, `C`, `F/C` under one
 * another, with or without a blank line between them), each name once. A single chord on a line is as likely a bar of the
 * song, so a run is a list only where it is corroborated: three chords or more, none named twice, every one played
 * elsewhere in the song (before the song three of every four do, of four or more), standing before the
 * song's first row of chords or after its last, there under a label or naming three of every four chords the song plays
 * (its last bars may be set so too), under no heading (an `Outro:` played one chord a line), and before a
 * blank line, a detail of the song (`Key: C`, Cifra Club's `Tono: C` right under its diagrams), or the song's end, since a chord over a
 * lyric is that lyric's, but no chord stands over a detail. The fret a diagram
 * starts at, printed between the names (`2fr`), goes with the list, and so does a short line right above it naming
 * chords in a language of the app ([chordWords], `Chords in the song`, `Akkordok a dalban`), the list's label. A list on
 * the line of its label (`Chords: Am G F`) is one by the same measure.
 */
internal object ChordSheetChordList {

    fun withoutList(lines: List<Rendered>): List<Rendered> {
        val rows = lines.map { line -> line.text.takeIf { it.isNotBlank() }?.let { chordRow(line) } }
        val songRows = rows.indices.filter { index -> (rows[index]?.tokens?.count { rowChord(it.text) } ?: 0) >= 2 }
        if (songRows.isEmpty()) return lines
        val last = songRows.last()
        val lastPrinted = lines.indexOfLast { it.text.isNotBlank() }
        // A staff's string is named by a chord's letter too (`A-----`).
        fun single(index: Int) = rows[index]?.takeIf { "--" !in lines[index].text }?.takeIf { it.annotation == null && it.notes.isEmpty() }?.tokens?.singleOrNull()?.takeIf { rowChord(it.text) }
        // The song has started where a chord alone stands straight over a lyric too.
        val first = minOf(songRows.first(), rows.indices.firstOrNull { at -> single(at) != null && lines.getOrNull(at + 1)?.text?.trim().let { it != null && it.any(Char::isLetter) && it.none(Char::isDigit) && rows[at + 1] == null && !fret.matches(it) && ChordSheetMetadata.metadata(it) == null } } ?: songRows.first())
        fun playedIn(index: Int) = rows[index]?.tokens.orEmpty().filter { rowChord(it.text) }.map { name(it.text) }
        // Counted once for the sheet and less each run's own, as a sheet of thousands of runs would read every row again for each.
        val playedCounts = rows.indices.flatMap(::playedIn).groupingBy { it }.eachCount()
        // The rows' own `B` may have been read as the flat it is by now ([ChordSheetFlatB]), which leaves a line of text as typed.
        fun asPlayed(name: String) = if (name.startsWith('B') && name !in playedCounts) name.replaceFirst("B", "Bb").takeIf { it in playedCounts } ?: name else name
        val dropped = mutableSetOf<Int>()
        fun isPlayed(names: List<String>, own: Map<String, Int>, isBefore: Boolean): Boolean {
            val played = names.count { (playedCounts[it] ?: 0) > (own[it] ?: 0) }
            return names.size >= MIN_CHORDS && names.distinct().size == names.size &&
                (played == names.size || isBefore && names.size > MIN_CHORDS && played * 4 >= names.size * 3)
        }
        lines.forEachIndexed { index, line -> if (labelled(line.text)?.map { asPlayed(name(it)) }?.let { isPlayed(it, own = emptyMap(), isBefore = false) } == true) dropped += index }
        var start = 0
        while (start < lines.size) {
            if (single(start) == null) { start++; continue }
            var end = start
            val isSpaced = start + 2 < lines.size && lines[start + 1].text.isBlank() && single(start + 2) != null
            while (end + 1 < lines.size && (single(end + 1) != null || fret.matches(lines[end + 1].text.trim()) || isSpaced && lines[end + 1].text.isBlank() && end + 2 < lines.size && single(end + 2) != null)) end++
            while (single(end) == null) end--
            val run = start..end
            val names = run.mapNotNull(::single).map { name(it.text) }
            val playedInRun = run.flatMap(::playedIn).groupingBy { it }.eachCount()
            val above = (start - 1 downTo 0).firstOrNull { lines[it].text.isNotBlank() }
            val isParted = lines.getOrNull(end + 1)?.text?.let { it.isBlank() || ChordSheetMetadata.metadata(it) != null } != false
            val isBefore = end < first && isParted
            val label = above?.takeIf { it == start - 1 && isLabel(lines[it].text) }
            fun namesMost() = names.size * 4 >= playedCounts.count { (name, count) -> count > (playedInRun[name] ?: 0) } * 3
            // One a blank line apart after the song's rows is a list only where nothing more is sung: bars are set so too.
            if (isPlayed(names, playedInRun, isBefore) && (isBefore || start > last && isParted && (!isSpaced || end == lastPrinted) && (label != null || namesMost())) &&
                above?.let { ChordSheetHeadings.parse(lines[it].text) } == null
            ) {
                dropped += run
                label?.let { dropped += it }
            }
            start = end + 1
        }
        return if (dropped.isEmpty()) lines else lines.filterIndexed { index, _ -> index !in dropped }
    }

    /** The chords a line lists after its label and a colon, or null for a line that is no such list. */
    private fun labelled(text: String): List<String>? {
        val colon = text.indexOf(':')
        // `Intro chords:` lists what the intro plays.
        val label = text.substring(0, maxOf(colon, 0))
        if (!isLabel(label) || ChordSheetHeadings.labelType(label) != null || ChordSheetHeadings.playedType(label) != null) return null
        return text.substring(colon + 1).split(' ', ',', '|', '\u00a0').filter { it.isNotEmpty() }.takeIf { names -> names.all(::rowChord) }
    }

    /** A chord's name as it is compared, a German `H` read as the `B` a list beside the song may name it by. */
    private fun name(value: String) = rowChordName(value).replace('H', 'B')

    /** A short line naming chords in a language of the app, which labels a list of chords or of their shapes. */
    fun isLabel(text: String): Boolean {
        val words = text.trim().removeSurrounding("[", "]").removeSuffix(":").lowercase().split(' ').filter { it.isNotEmpty() }
        return words.size <= MAX_LABEL_WORDS && words.any { it in chordWords }
    }

    /** The word for chords in each language of the app, as its strings name the Chords screen. */
    private val chordWords = setOf(
        "chords", "akordy", "akkorde", "acordes", "accords", "\u05d0\u05e7\u05d5\u05e8\u05d3\u05d9\u05dd",
        "akkordok", "accordi", "acorduri", "akkoorden", "\u0430\u043a\u043e\u0440\u0434\u0438",
        "\u0430\u043a\u043a\u043e\u0440\u0434\u044b", "\u03c3\u03c5\u03b3\u03c7\u03bf\u03c1\u03b4\u03af\u03b5\u03c2",
        "\u03b1\u03ba\u03cc\u03c1\u03bd\u03c4\u03b1", "\u0622\u06a9\u0648\u0631\u062f",
        "\u0622\u06a9\u0648\u0631\u062f\u0647\u0627", "\u0622\u06a9\u0648\u0631\u062f\u0647\u0627\u06cc",
    )

    private const val MAX_LABEL_WORDS = 5
    private const val MIN_CHORDS = 3
    private val fret = Regex("^[0-9]{1,2}\\s*fr\\.?$", RegexOption.IGNORE_CASE)
}
