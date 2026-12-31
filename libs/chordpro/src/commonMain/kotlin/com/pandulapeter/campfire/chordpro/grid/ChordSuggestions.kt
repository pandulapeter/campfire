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

import com.pandulapeter.campfire.chordpro.chords.ChordProChords
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricChords
import com.pandulapeter.campfire.chordpro.model.Chord
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.scales.ScaleChords
import com.pandulapeter.campfire.chordpro.scales.Scales

/**
 * The chords a player most likely wants at a place of a song being edited, most likely first, at most [MAX_COUNT], each
 * in the standard notation and spelled as the song writes it: the chord at the same place of the nearest other section
 * of the same kind (a lyric place only), the chords that most often follow the one sounding before the place, the
 * section's chords and then the song's by how often they are written, and last the key's own chords. A song with no chord written
 * and no key is offered the ones most songs start with ([STARTING_CHORDS]). Chords are told
 * apart by what they sound ([Chord]), so a key's `C#` is no second `Db`. The chord the place holds is never offered; the
 * one sounding before it is offered last, since a chord repeated mid-line is rare, unless the section's twin names it.
 * Annotations, a chord row's marks, names that read as no chord (`N.C.`), and hidden grids (a lyric section's own
 * bars, its chords written twice) are neither offered nor counted. Linear in the song: read once per sheet opened.
 */
public object ChordSuggestions {

    /** The most chords offered. */
    public const val MAX_COUNT: Int = 8

    /**
     * The chords for the place [position] of the lyric line [line] (its index in the text) among [blocks]
     * ([ChordProSongBlocks.blocksOf]), or for its chord [bracket] ([ChordProLyricChords.bracketOf]) where it holds one.
     * [grids] are the text's grids ([ChordProGridSections.sectionsOf]) and [key] the song's key (`G`, `Em`), else the
     * one its chords are heard in, else null.
     */
    public fun atLyricPlace(blocks: List<SongBlock>, grids: List<GridSection>, key: String?, line: Int, position: Int, bracket: Int?): List<String> {
        val read = SongReading(blocks, grids, LyricPlace(line, position, bracket))
        val block = blocks.getOrNull(read.placeBlock)
        return suggestionsOf(
            twin = block?.let { twinChordOf(blocks, read.placeBlock, line, read.placeOrdinal) },
            before = read.chords.getOrNull(read.placeIndex - 1),
            current = read.current,
            reading = read.chords,
            section = block?.let { chordsOf(it, grids) }.orEmpty(),
            key = key,
        )
    }

    /**
     * The chords for a bar of the grid [environment] among [grids], as [atLyricPlace] lists them with no section's twin:
     * [chordBefore] sounding before it, [chord] the one it holds, if any.
     */
    public fun atBar(blocks: List<SongBlock>, grids: List<GridSection>, key: String?, environment: Int, chordBefore: String?, chord: String?): List<String> =
        suggestionsOf(
            twin = null,
            before = chordBefore,
            current = chord,
            reading = SongReading(blocks, grids, place = null).chords,
            section = grids.firstOrNull { it.environment == environment }?.chordNames().orEmpty(),
            key = key,
        )

    private fun suggestionsOf(twin: String?, before: String?, current: String?, reading: List<String>, section: List<String>, key: String?): List<String> {
        val seen = mutableSetOf<Chord>()
        val offered = mutableListOf<String>()
        fun offer(name: String) {
            val chord = ChordProChords.parse(name) ?: return
            if (seen.add(chord)) offered += name
        }
        current?.let(ChordProChords::parse)?.let(seen::add)
        twin?.let(::offer)
        val heldBack = before?.takeIf { name -> ChordProChords.parse(name)?.let(seen::add) == true }
        val beforeChord = before?.let(ChordProChords::parse)
        followersOf(reading, beforeChord).forEach(::offer)
        byCount(section).forEach(::offer)
        byCount(reading).forEach(::offer)
        keyChordsOf(key).forEach(::offer)
        if (offered.isEmpty() && reading.isEmpty()) STARTING_CHORDS.forEach(::offer)
        return if (heldBack == null) offered.take(MAX_COUNT) else offered.take(MAX_COUNT - 1) + heldBack
    }

    /** The chords coming right after [before] in [reading], most often first; a chord written again is no change. */
    private fun followersOf(reading: List<String>, before: Chord?): List<String> {
        if (before == null) return emptyList()
        val chords = reading.map(ChordProChords::parse)
        val followers = mutableListOf<String>()
        chords.forEachIndexed { index, chord ->
            if (chord != before) return@forEachIndexed
            val next = (index + 1 until chords.size).firstOrNull { chords[it] != before } ?: return@forEachIndexed
            followers += reading[next]
        }
        return byCount(followers)
    }

    /** [names] most often written first, a tie in the order they are first written; spellings of one chord count as one. */
    private fun byCount(names: List<String>): List<String> {
        val counts = LinkedHashMap<Chord, Pair<String, Int>>()
        names.forEach { name ->
            val chord = ChordProChords.parse(name) ?: return@forEach
            counts[chord] = (counts[chord]?.first ?: name) to (counts[chord]?.second ?: 0) + 1
        }
        return counts.values.sortedByDescending { it.second }.map { it.first }
    }

    /**
     * The chord at the [ordinal]-th chord of the lyric line of the block at [index] that [line] is, counted among its
     * lyric lines, in the nearest block of the same kind written before it that has one there, else after it.
     */
    private fun twinChordOf(blocks: List<SongBlock>, index: Int, line: Int, ordinal: Int): String? {
        val block = blocks[index]
        val lyricLine = block.lines.filter { it.lyrics != null }.indexOfFirst { it.line == line }.takeIf { it >= 0 } ?: return null
        val twins = (index - 1 downTo 0) + (index + 1 until blocks.size)
        return twins.asSequence()
            .map(blocks::get)
            .filter { it.recall == null && it.type == block.type }
            .firstNotNullOfOrNull { twin -> twin.lines.filter { it.lyrics != null }.getOrNull(lyricLine)?.lyrics?.let(::editableChordsOf)?.getOrNull(ordinal)?.name }
    }

    /**
     * The key's own chords, most played first: a major key's I, IV, V, vi, ii, and iii, a minor key's i, iv, v, VI, VII,
     * and III, then the major V its leading tone makes. None where [key] names no key.
     */
    private fun keyChordsOf(key: String?): List<String> {
        val written = key?.trim()?.takeIf { it.isNotEmpty() } ?: return emptyList()
        val root = KEY_ROOT.find(written)?.value ?: return emptyList()
        val chord = ChordProChords.parse(written) ?: return emptyList()
        val isMinor = MINOR_THIRD in chord.intervals && MAJOR_THIRD !in chord.intervals
        val scale = Scales.fromId(if (isMinor) "natural_minor" else "major") ?: return emptyList()
        val triads = ScaleChords.triads(scale, root).map { it.name }
        if (triads.size != DEGREES) return emptyList()
        return if (isMinor) {
            MINOR_ORDER.map(triads::get) + triads[MINOR_DOMINANT].removeSuffix("m")
        } else {
            MAJOR_ORDER.map(triads::get)
        }
    }

    private fun chordsOf(block: SongBlock, grids: List<GridSection>): List<String> =
        block.lines.flatMap { line -> line.lyrics?.let(::editableChordsOf).orEmpty().map { it.name } } +
            block.grids.flatMap { environment -> grids.firstOrNull { it.environment == environment && !it.isHidden }?.chordNames().orEmpty() }

    private fun GridSection.chordNames() = bars.flatMap { bar -> bar.cells.flatten() }

    /** The chords of [lyrics] a player edits: never an annotation or a chord row's mark. */
    private fun editableChordsOf(lyrics: ChordProLine.Lyrics) =
        lyrics.chords.filterIndexed { index, chord -> !chord.isAnnotation && ChordProLyricChords.bracketOf(lyrics, index) != null }

    /** A place on a lyric line: a chord's [bracket], or a [position] a chord is added at. */
    private class LyricPlace(val line: Int, val position: Int, val bracket: Int?)

    /**
     * The song's chords in the order they are read, each block's lyric lines and then its grids, with where [place] stands
     * among them: [placeIndex] the index of its chord, or of the chord a chord added there would come before;
     * [placeOrdinal] the same among its line's chords; [current] the chord it holds.
     */
    private class SongReading(blocks: List<SongBlock>, grids: List<GridSection>, place: LyricPlace?) {
        val chords = mutableListOf<String>()
        var placeBlock = -1
        var placeIndex = -1
        var placeOrdinal = 0
        var current: String? = null

        init {
            blocks.forEachIndexed { index, block ->
                block.lines.forEach { line ->
                    val lyrics = line.lyrics ?: return@forEach
                    val isPlace = place != null && line.line == place.line
                    if (isPlace) placeBlock = index
                    lyrics.chords.forEachIndexed { chord, named ->
                        if (named.isAnnotation) return@forEachIndexed
                        val bracket = ChordProLyricChords.bracketOf(lyrics, chord) ?: return@forEachIndexed
                        if (isPlace && placeIndex < 0 && place.isAt(bracket, named.position)) {
                            placeIndex = chords.size
                            if (bracket == place.bracket) current = named.name
                        }
                        if (isPlace && placeIndex < 0) placeOrdinal++
                        chords += named.name
                    }
                    if (isPlace && placeIndex < 0) placeIndex = chords.size
                }
                block.grids.forEach { environment -> grids.firstOrNull { it.environment == environment && !it.isHidden }?.let { chords += it.chordNames() } }
            }
            if (placeIndex < 0) placeIndex = chords.size
        }

        /** Whether the chord [bracket] at [position] is the place's, or the first a chord added there comes before. */
        private fun LyricPlace?.isAt(bracket: Int, position: Int) = this != null && if (this.bracket != null) bracket == this.bracket else position > this.position
    }

    /** The chords of the keys of G and C, the easiest to play on most instruments, those most songs start on first. */
    private val STARTING_CHORDS = listOf("G", "C", "D", "Em", "Am", "F")
    private val KEY_ROOT = Regex("^[A-G][#b]?")
    private val MAJOR_ORDER = listOf(0, 3, 4, 5, 1, 2)
    private val MINOR_ORDER = listOf(0, 3, 4, 5, 6, 2)
    private const val MINOR_DOMINANT = 4
    private const val DEGREES = 7
    private const val MINOR_THIRD = 3
    private const val MAJOR_THIRD = 4
}
