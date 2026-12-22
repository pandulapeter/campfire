/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.backup

import com.pandulapeter.campfire.chordpro.edit.ChordProLiteralText
import com.pandulapeter.campfire.data.formats.musicxml.AbcLyrics
import com.pandulapeter.campfire.data.formats.musicxml.MusicXmlScore
import com.pandulapeter.campfire.data.formats.musicxml.MusicXmlToAbc

/**
 * The verses of a score as lines of lyrics with its chord symbols inside them: a verse is what the score prints as one
 * numbered line of lyrics, so its repeats are not unrolled, and each line of it is one system of the score.
 */
internal object MusicXmlVerses {

    private class Syllable(val measure: Int, val onset: Int, val lyric: MusicXmlScore.Lyric)

    private class Chord(val measure: Int, val onset: Int, val name: String)

    /** The verses of [score], none where nothing is sung. Those of the topmost part with lyrics, in a choir's score. */
    fun of(score: MusicXmlScore): List<List<String>> {
        val part = score.parts.firstOrNull { part -> part.measures.any { measure -> measure.notes.any { it.lyrics.isNotEmpty() } } } ?: return emptyList()
        val sung = part.measures.flatMapIndexed { index, measure -> measure.notes.filter { it.lyrics.isNotEmpty() }.map { index to it } }
        // Two lines of notes on one staff often carry the same words: the one with more of them is the melody.
        val voice = sung.groupingBy { (_, note) -> note.staff to note.voice }.eachCount().maxByOrNull { it.value }!!.key
        val syllables = sung.filter { (_, note) -> note.staff to note.voice == voice }
            .flatMap { (measure, note) -> note.lyrics.map { Syllable(measure, note.onset, it) } }
            .groupBy { it.lyric.verse }
        val chordPart = part.takeIf { it.hasChords } ?: score.parts.firstOrNull { it.hasChords }
        val chords = chordPart?.measures.orEmpty().flatMapIndexed { index, measure -> measure.chords.map { Chord(index, it.onset, it.name) } }
        val lines = MusicXmlToAbc.lines(score.bars)
        return AbcLyrics.verseOrder(syllables.keys.toList()).mapIndexed { index, verse ->
            lines(lines, syllables.getValue(verse), chords, isFirst = index == 0)
        }.filter { it.isNotEmpty() }
    }

    private val MusicXmlScore.Part.hasChords get() = measures.any { it.chords.isNotEmpty() }

    /** One verse. A line it does not sing on is left out, unless it [isFirst]: then its chords stand alone, as an intro's do. */
    private fun lines(lines: List<IntRange>, syllables: List<Syllable>, chords: List<Chord>, isFirst: Boolean): List<String> {
        val written = mutableListOf<String>()
        var nextSyllable = 0
        var nextChord = 0
        lines.forEach { bars ->
            val line = StringBuilder()
            val start = nextSyllable
            // A word the score breaks between two systems is finished on the line it starts on.
            while (nextSyllable < syllables.size && (syllables[nextSyllable].measure <= bars.last || isInsideWord(syllables, start, nextSyllable))) {
                val syllable = syllables[nextSyllable]
                val before = chords.drop(nextChord, until = syllable)
                nextChord += before.size
                before.forEach { line.append('[').append(it.name).append(']') }
                line.append(textOf(syllable.lyric, isFirst = nextSyllable == 0))
                if (syllable.lyric.isWordEnd) line.append(' ')
                nextSyllable++
            }
            val isSung = nextSyllable > start
            val rest = chords.subList(nextChord, chords.size).takeWhile { it.measure <= bars.last }
            nextChord += rest.size
            if (isSung || isFirst) rest.forEach { line.append('[').append(it.name).append("] ") }
            line.toString().trim().takeIf { it.isNotEmpty() }?.let { written += it }
        }
        return written
    }

    private fun isInsideWord(syllables: List<Syllable>, start: Int, index: Int) = index > start && !syllables[index - 1].lyric.isWordEnd

    /** The chords from the [from]th one on that sound by the time [until] is sung. */
    private fun List<Chord>.drop(from: Int, until: Syllable) = subList(from, size)
        .takeWhile { it.measure < until.measure || (it.measure == until.measure && it.onset <= until.onset) }

    /** The syllable without the verse's number, which a score prints into the first one, and with nothing ChordPro reads as syntax. */
    private fun textOf(lyric: MusicXmlScore.Lyric, isFirst: Boolean): String {
        val text = if (isFirst) lyric.text.replace(VERSE_NUMBER, "") else lyric.text
        return ChordProLiteralText.escape(text).replace('{', '(').replace('}', ')')
    }

    private val VERSE_NUMBER = Regex("""^\d+[.)]\s*""")
}
