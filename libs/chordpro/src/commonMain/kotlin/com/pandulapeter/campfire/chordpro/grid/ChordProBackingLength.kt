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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.ChordProTempo
import com.pandulapeter.campfire.chordpro.ChordProTime
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabPlayback
import com.pandulapeter.campfire.chordpro.tabs.PlayableTab
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * How long a song lasts by its backing: what the backing's loop plays once through, from its first play to its end, at
 * the file's own tempos and meters, for a song whose backing is the whole song. Shown where the song writes no
 * `{duration}` of its own, never written for it.
 */
public object ChordProBackingLength {

    /**
     * The time every play of [song] takes one after another, or null where the backing is not the song: no play sounds a
     * chord or a note, or a section its reader (the instrument [selectors] name, none for the song as written) sees is
     * played by none of them ([ChordProPlays.isEverySectionPlayed]). The plays are [ChordProPlays.playsOf]'s, and every tab the
     * reader sees that the file plays at its place ([PlayableTab.isPlayed]), its heard bars at its own tempo and meter.
     *
     * A bar lasts its meter's beats (or fewer where [GridShortBars] makes it short) at the play's tempo, a beat being one of
     * the meter's own (a bar of 6/8 at 120 is six eighths at 120 a minute), as the backing's engine counts it: the `{tempo}`
     * and `{time}` in force where the play is heard as the file writes them, 120 and 4/4 where the song names none, a tempo
     * held within what the metronome plays. Nothing a setlist or a device overrides is read, so a song lasts as long in
     * every list, and the count-in is no part of the song.
     *
     * A tab's notes are read only for a tuning, which this module has none of, so a tab counts as heard wherever the file
     * plays it, and a section sung over a tab leaves the song without a length. So does an ABC tune its reader sees, wherever
     * it stands: how long a tune's bars last is known only to the engine that performs it (a pickup, the short bars at
     * its repeats, its parts, and its voices), which is never run for a length.
     */
    public fun of(song: ChordProSong, selectors: List<String> = emptyList()): Duration? {
        if (holdsTune(song, selectors)) return null
        val plays = ChordProPlays.playsOf(song, player = null) + tabPlaysOf(song, selectors)
        if (plays.none { it.soundsAnything() } || !ChordProPlays.isEverySectionPlayed(song, plays, selectors)) return null
        val bars = plays.flatMap { play -> play.bars.map { it to play } }
        val beats = bars.map { (_, play) -> (ChordProTime.parse(play.time) ?: COMMON_TIME).first }
        val shortBars = GridShortBars.of(bars.map { it.first }, beats)
        val millis = bars.indices.sumOf { index ->
            val bpm = (ChordProTempo.parse(bars[index].second.tempo) ?: DEFAULT_BPM).coerceIn(BPM_RANGE)
            (shortBars[index] ?: beats[index]) * MILLIS_PER_MINUTE / bpm
        }
        return millis.milliseconds
    }

    /**
     * [of] for the song [text] holds as it is written, whoever reads it, parsed only where it may have a length: a song
     * with a tab beside its words and no grid, as most songs with a tab are, is told from its lines at a fraction of the
     * cost, which a scan of a whole library would pay on every start.
     */
    public fun of(text: String): Duration? =
        if (!ChordProChartCopy.mayHoldGrid(text) && hasUnplayedWords(text)) null else of(ChordProParser.parse(text))

    /**
     * Whether a section of [text], which holds no grid, has words nothing plays: only a tab or a tune among its own lines
     * could. Answered for a section the file opens and closes, its words right after its start; any other is left to the
     * parse, a directive above the words (a comment) maybe cutting the section in two before them.
     */
    private fun hasUnplayedWords(text: String): Boolean {
        var isInSection = false
        var hasWords = false
        ChordProLineScanner.read(text).forEach { line ->
            val directive = line.directive
            if (line.isSourceComment || line.trimmed.isEmpty()) return@forEach
            if (directive == null) {
                hasWords = isInSection
                return@forEach
            }
            val started = ChordProEnvironments.startOfEnvironment(directive.name)
            if (hasWords && (started ?: ChordProEnvironments.endOfEnvironment(directive.name)).isSection()) return true
            if (started != null || !hasWords) {
                isInSection = started.isSection()
                hasWords = false
            }
        }
        return false
    }

    /** Whether the environment is a section of its own, which its start opens and any such end closes, unlike a tab in one. */
    private fun String?.isSection() = this != null && lowercase().let { name ->
        name != ChordProVocabulary.TAB && name != ChordProVocabulary.GRID && name !in ChordProEnvironments.delegateEnvironments
    }

    /**
     * Whether [text] may have a length at all ([of]): it names a grid or a tab, without which nothing is played but a
     * tune, which this module does not hear. A cheap look at the text, so that a scan parses no other file for it.
     */
    public fun mayHaveLength(text: String): Boolean = ChordProChartCopy.mayHoldGrid(text) ||
        ChordProVocabulary.mayHold(text, "start_of_tab") || ChordProVocabulary.mayHold(text, "sot")

    private fun holdsTune(song: ChordProSong, selectors: List<String>) = song.blocks.any { block ->
        block is ChordProBlock.Section && block.lines.any { it is ChordProLine.Verbatim && it.tune != null && ChordProConditionals.holds(it.selector, selectors) }
    }

    /** Each tab of [song] the reader of [selectors] sees that the file plays at its place, as a play at its place. */
    private fun tabPlaysOf(song: ChordProSong, selectors: List<String>): List<SongPlay> {
        if (song.blocks.none { block -> block is ChordProBlock.Section && block.lines.any { it is ChordProLine.Tab && it.isPlayed } }) return emptyList()
        return ChordProTabPlayback.tabsOf(song, untunedReaderOf(selectors))
            .filter { it.isPlayed && ChordProConditionals.holds(it.selector, selectors) }
            .map { SongPlay(PlayedTab(it), sung = null, styleName = it.style) }
    }

    /** A reader of [selectors] no tuning is known of: a tab's bars, styles, tempo, and meter are read, never a note. */
    private fun untunedReaderOf(selectors: List<String>) = TabPlayer(
        selectors = selectors,
        tuning = null,
        hidesTabs = false,
        assumedTuning = { _, _ -> null },
        stringName = { "" },
        notation = ChordNotation.STANDARD,
    )

    /** Whether anything but drums sounds in this play: a chord anywhere, or a tab, taken as heard. */
    private fun SongPlay.soundsAnything() = source is PlayedTab || bars.any { bar -> bar.chords.any { it.name != null } }

    private val COMMON_TIME = 4 to 4

    /** The metronome's own (`MetronomePattern.DEFAULT_BPM` and `BPM_RANGE`), which this module cannot depend on. */
    private const val DEFAULT_BPM = 120
    private val BPM_RANGE = 30..300
    private const val MILLIS_PER_MINUTE = 60_000L
}
