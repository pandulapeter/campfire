/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.abc.api.AbcPerformance
import com.pandulapeter.campfire.abc.api.AbcRenderer
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.grid.ChordProTunes
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabPlayback
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.implementation.AccompanimentRenderer
import com.pandulapeter.campfire.metronome.implementation.ClickStream
import com.pandulapeter.campfire.metronome.implementation.MetronomeSequencer
import com.pandulapeter.campfire.presentation.ui.notation.NotationChordSpelling
import com.pandulapeter.campfire.presentation.ui.notation.renderNotationDrawing
import com.pandulapeter.campfire.screenshots.HOME_ON_THE_RANGE
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.SoundSimulation
import com.pandulapeter.campfire.screenshots.VirtualMain
import com.pandulapeter.campfire.screenshots.demoSongText
import com.pandulapeter.campfire.screenshots.resourceText
import com.pandulapeter.campfire.screenshots.runHeadlessApp
import com.pandulapeter.campfire.screenshots.runSequences
import com.pandulapeter.campfire.screenshots.seedsOf
import kotlinx.coroutines.runBlocking
import kotlin.concurrent.thread
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Songs that play, with their tempos, time signatures, grids, styles, tabs, and tunes broken at random ([SongDamage]), taken all the way
 * their sound goes: heard and engraved by abc2svg, arranged into the backing's loop, placed by the metronome's sequencer, and mixed.
 * Nothing fails or goes on for good, the loop has the bars the page lights, and its beats go on at a tempo the metronome has.
 */
internal class BrokenSongSoundTest {

    @Test
    fun `a song broken anywhere plays what is left of it or nothing`() = VirtualMain().let { main ->
        main.use {
            runHeadlessApp(main, songs = emptyMap()) {
                val renderer = koin.get<AbcRenderer>()
                val seeds = seedsOf(SEEDS)
                val counts = runSequences(SEEDS, seeds, stepsOf = { songDamagesOf(Random(it), SONGS.size) }) { _, damages, counts ->
                    val text = brokenSong(SONGS, damages)
                    inTime(text) { BrokenSong(text, renderer, counts).play() }
                }
                OUTCOMES.forEach { assertTrue((counts[it] ?: 0) >= seeds.count() / RAREST_ONE_IN, "$it came only ${counts[it]} times in ${seeds.count()} songs") }
            }
        }
    }

    /** Runs [play] on a thread of its own, so that one that never ends fails with where it is. */
    private fun inTime(text: String, play: () -> Unit) {
        var failure: Throwable? = null
        val playing = thread(isDaemon = true) { failure = runCatching(play).exceptionOrNull() }
        playing.join(LONGEST_MILLIS)
        if (playing.isAlive) failure = IllegalStateException("still playing after $LONGEST_MILLIS ms").apply { stackTrace = playing.stackTrace }
        failure?.let { throw AssertionError(" ms: ${it::class.simpleName}: ${it.message}\n$text", it) }
    }

    private class BrokenSong(private val text: String, private val renderer: AbcRenderer, private val counts: MutableMap<String, Int>) {
        private val song = ChordProParser.parse(text)

        /** No tab is heard where a fret is past every neck: from about 70 on, the string it asks for keeps the whole backing from being heard. */
        private val tabs = SoundSimulation.GUITAR.takeIf { text.lines().filter(STAFF_LINE::containsMatchIn).all { line -> FRET.findAll(line).all { it.value.length < 3 && it.value.toInt() <= HIGHEST_FRET } } }

        fun play() {
            val tunes = tunes()
            val plays = songBackingPlaysOf(song, text, tabs, tunes)
            val loop = loopOf(BackingSource(text, tabs = tabs, tunes = tunes))
            val heard = plays?.heard.orEmpty().size
            check((loop?.accompaniment?.bars ?: 0) == heard) { "the loop has ${loop?.accompaniment?.bars} bars, and the page lights $heard" }
            if (loop != null) hear(loop) else countOf(SILENT)
            if (tabs != null) ChordProTabPlayback.tabsOf(song, tabs).take(MOST_TABS).forEach { tab ->
                loopOf(BackingSource(text, tabs = tabs, onlyTab = tab.environment))?.let {
                    hear(it)
                    countOf(TAB_ALONE)
                }
            }
        }

        private fun tunes(): Map<Int, PlayableTune> = ChordProTunes.tunesOf(song).withIndex().mapNotNull { (environment, tune) ->
            val drawing = runBlocking { renderNotationDrawing(renderer, tune.text, PAGE_WIDTH, NotationChordSpelling(semitones = tune.transpose, preferFlats = null, notation = ChordNotation.STANDARD), songTitle = null) }
            countOf(if (drawing == null) NOT_ENGRAVED else ENGRAVED)
            when (val performance = runBlocking { renderer.perform(tune.text, tune.transpose) }) {
                is AbcPerformance.Failed -> null
                is AbcPerformance.Tunes -> playableTuneOf(environment, performance.tunes)?.also { countOf(TUNE_PLAYED) }
            }
        }.associateBy { it.environment }

        private fun loopOf(source: BackingSource) = runBlocking { backingLoopOf(source, storedShapes = emptyMap(), referencePitch = 440) }

        /** The loop as the metronome's engine is given it, its beats followed for a while and the first of them mixed. */
        private fun hear(loop: BackingLoop) {
            countOf(HEARD)
            if (loop.spans.map { it.styleIndex }.distinct().size > 1) countOf(SEVERAL_STYLES)
            val span = loop.accompaniment.spanAt(0)
            val pattern = MetronomePattern(bpm = span?.bpm ?: MetronomePattern.DEFAULT_BPM, accompaniment = loop.accompaniment)
                .let { if (span == null) it else it.copy(timeSignature = span.timeSignature) }
            check(pattern.bpm in MetronomePattern.BPM_RANGE) { "it starts at ${pattern.bpm} bpm" }
            val ticks = MetronomeSequencer(SAMPLE_RATE, pattern, SOUNDS.loopOf(pattern)).ticksUntil(FOLLOWED_SECONDS * SAMPLE_RATE)
            ticks.forEach { tick ->
                check(tick.bpm in MetronomePattern.BPM_RANGE && tick.beatIndex < tick.timeSignature.beats) { "a beat is $tick" }
                check(tick.accompanimentBar in 0 until loop.accompaniment.bars) { "a beat is of bar ${tick.accompanimentBar} of ${loop.accompaniment.bars}" }
            }
            ticks.zipWithNext().forEach { (beat, next) ->
                check(next.frame - beat.frame in SHORTEST_BEAT..LONGEST_BEAT) { "a beat lasts ${next.frame - beat.frame} frames of $SAMPLE_RATE a second" }
            }
            val samples = ShortArray(MIXED_FRAMES)
            ClickStream(SAMPLE_RATE, pattern, SOUNDS).renderPcm(samples, MIXED_FRAMES)
            check(samples.any { it != 0.toShort() }) { "nothing is heard" }
        }

        private fun countOf(name: String) = counts.merge(name, 1, Int::plus)
    }

    private companion object {
        const val SEEDS = "campfire.brokenSongSequences"
        const val RAREST_ONE_IN = 50
        const val LONGEST_MILLIS = 60_000L
        const val MOST_TABS = 2
        const val HIGHEST_FRET = 24
        val STAFF_LINE = Regex("-\\||\\|-|--")
        val FRET = Regex("[0-9]+")
        const val PAGE_WIDTH = 800
        const val SAMPLE_RATE = 8_000
        const val FOLLOWED_SECONDS = 40L
        const val MIXED_FRAMES = SAMPLE_RATE
        const val SHORTEST_BEAT = 60L * SAMPLE_RATE / 300 - 1
        const val LONGEST_BEAT = 60L * SAMPLE_RATE / 30 + 1

        const val HEARD = "heard"
        const val SILENT = "nothing to hear"
        const val TAB_ALONE = "a tab alone"
        const val ENGRAVED = "engraved"
        const val NOT_ENGRAVED = "not engraved"
        const val TUNE_PLAYED = "a tune played"
        const val SEVERAL_STYLES = "in several styles"
        val OUTCOMES = listOf(HEARD, SILENT, TAB_ALONE, ENGRAVED, NOT_ENGRAVED, TUNE_PLAYED, SEVERAL_STYLES)

        /** Kept from song to song, as the engine keeps the sounds it rendered. */
        val SOUNDS = AccompanimentRenderer(SAMPLE_RATE)

        /** What the damaged songs are made of: every way a song can sound, in the files the tests and the demo library have, and in one here. */
        val SONGS = listOf(HOUSE_OF_THE_RISING_SUN, HOME_ON_THE_RANGE).map(::demoSongText) +
            listOf("a_song_with_a_backing", "a_tune", "a_second_tune", "the_music_song", "the_long_road_north").map { resourceText("songs/campfire_tests-$it.cho") } +
            """
                {title: Everything}
                {key: G}
                {tempo: 96}
                {time: 3/4}
                {x_campfire_style: Mine}

                {x_campfire_start_of_style: label="Mine" time="3/4" swing="0.3"}
                {x_campfire_track: kick:   x . . . . .}
                {x_campfire_track: hat:    x . x . x .}
                {x_campfire_track: bass:   R - - . 5 .}
                {x_campfire_track: guitar: R . x u x u}
                {x_campfire_track: keys:   x - - - - -}
                {x_campfire_end_of_style}

                {x_campfire_start_of_style: label="Four" time="4/4"}
                {x_campfire_track: snare:  . . x . . . x .}
                {x_campfire_track: bass:   R . 3 . 5 . 8 .}
                {x_campfire_end_of_style}

                {start_of_grid: Verse shape="0+4x3+0"}
                | G . . | C . . | D7 . . | % . . |
                |: Em . . | Am . D |1 G . . :|2 G ~ . |
                {end_of_grid}

                {start_of_verse}
                {x_campfire_over: Verse}
                [G]One line [C]over it, [D7]and on
                {end_of_verse}

                {tempo: 140}
                {time: 4/4}
                {start_of_grid: Chorus}
                {x_campfire_style: Four}
                || C . G . | Am . F . | x4
                {end_of_grid}

                {start_of_tab: Riff}
                {x_campfire_time: 4/4}
                e|-0---3---5---3-|-0-------|
                B|---1-----------|---1---3-|
                G|-----0h2-----0-|-----2---|
                D|---------2p0---|---------|
                A|-3-------------|-3-------|
                E|---------------|---------|
                {end_of_tab}

                {start_of_abc}
                X:1
                M:6/8
                L:1/8
                Q:3/8=100
                K:D
                V:1
                A|"D"d2f "G"(3gab g|[1 "A7"e>c A2 z:|[2 "D"d6|]
                [M:2/4][Q:1/4=70] "Em"[EGB]2 e/f/g/^a/|"A"A4-|A4|]
                {end_of_abc}
            """.trimIndent()
    }
}
