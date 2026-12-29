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

import com.pandulapeter.campfire.abc.api.AbcPerformance
import com.pandulapeter.campfire.abc.api.AbcPerformedTune
import com.pandulapeter.campfire.abc.api.AbcRenderer
import com.pandulapeter.campfire.abc.api.AbcRendering
import com.pandulapeter.campfire.abc.implementation.AbcModule
import com.pandulapeter.campfire.data.formats.musicxml.MusicXmlReader
import com.pandulapeter.campfire.data.formats.musicxml.MusicXmlScore
import com.pandulapeter.campfire.data.formats.musicxml.MusicXmlToAbc
import com.pandulapeter.campfire.data.source.local.implementation.backup.MusicXmlScores.attributes
import com.pandulapeter.campfire.data.source.local.implementation.backup.MusicXmlScores.note
import com.pandulapeter.campfire.data.source.local.implementation.backup.MusicXmlScores.score
import kotlinx.coroutines.runBlocking
import org.koin.dsl.koinApplication
import org.koin.plugin.module.dsl.modules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * The ABC a score becomes, engraved and played by abc2svg as the app does both: accidentals, voices, tuplets, and ties
 * written wrong still look like ABC, but do not sound like the score.
 */
class MusicXmlPerformanceTest {

    @Test
    fun `every score is engraved with nothing to complain about`() = SCORES.forEach { (name, xml) ->
        val rendering = assertIs<AbcRendering.Systems>(runBlocking { renderer.render(abcOf(xml), width = 800, transposition = 0) }, name)
        assertEquals(emptyList(), rendering.messages, name)
    }

    @Test
    fun `every note sounds at the pitch and the time the score has it`() = SCORES.filterKeys { it != "repeats" }.forEach { (name, xml) ->
        assertEquals(notesOf(MusicXmlReader.read(xml)!!), performed(xml).notes.map { Heard(it.start, it.length, it.midiNote) }.sortedWith(ORDER), name)
    }

    @Test
    fun `a repeat is heard with its endings`() {
        val heard = performed(MusicXmlScores.REPEATS).notes.map { it.midiNote }
        assertEquals(listOf(67, 72, 74, 72, 76, 78, 77), heard)
    }

    @Test
    fun `the tempo changes a score shows are written once and heard`() {
        assertEquals(listOf("Q:1/4=120", "Q:1/2=70", "Q:1/4=40"), Regex("Q:[^]\\n]+").findAll(abcOf(MusicXmlScores.TEMPOS)).map { it.value }.toList())
        val bars = performed(MusicXmlScores.TEMPOS).bars
        assertEquals(listOf<Int?>(4, 2, 4, 4), bars.map { it.meter?.beats })
        assertEquals(listOf<Float?>(120f, 140f, 62.222f, 40f), bars.map { bar -> bar.tempo?.let { (it * 1000).toInt() / 1000f } })
    }

    @Test
    fun `a score playing a tempo it does not show keeps its opening one throughout`() = MusicXmlScores.HIDDEN_TEMPOS.forEach { xml ->
        assertEquals(setOf<Float?>(120f), performed(xml).bars.map { it.tempo }.toSet())
    }

    @Test
    fun `a score naming only a later tempo opens at the usual one`() {
        val unnamed = MusicXmlScores.TEMPOS.replace("<sound tempo=\"120\"/>", "")
        assertEquals(abcOf(MusicXmlScores.TEMPOS), abcOf(unnamed))
    }

    @Test
    fun `chord symbols are heard at concert pitch where the score has them`() {
        val chords = performed(MusicXmlScores.TRANSPOSED).chords
        assertEquals(listOf(0 to "C", 768 to "G7"), chords.map { it.start to it.name })
    }

    @Test
    fun `what is kept of a score past either limit is engraved`() {
        val bar = note("C5", 1).repeat(16)
        val past = mapOf(
            "voices" to score(*Array(40) { listOf(attributes() + bar, bar) }, names = List(40) { "Part $it" }),
            "length" to score(*Array(4) { listOf(attributes() + bar) + List(400) { bar } }),
        )
        past.forEach { (name, xml) ->
            val tune = MusicXmlToAbc.write(MusicXmlReader.read(xml)!!)!!
            assertTrue(tune.leftOutPartCount > 0, name)
            assertIs<AbcRendering.Systems>(runBlocking { renderer.render(tune.abc, width = 800, transposition = 0) }, name)
        }
    }

    private data class Heard(val start: Int, val length: Int, val midiNote: Int)

    private fun abcOf(xml: String) = MusicXmlToAbc.write(MusicXmlReader.read(xml)!!)!!.abc

    private fun performed(xml: String): AbcPerformedTune =
        assertIs<AbcPerformance.Tunes>(runBlocking { renderer.perform(abcOf(xml), transposition = 0) }).tunes.single()

    /** The pitched notes of [score] from first to last, tied ones joined, in the units a performance counts in. */
    private fun notesOf(score: MusicXmlScore): List<Heard> {
        val starts = score.bars.runningFold(0) { start, bar -> start + bar.length }
        return score.parts.flatMap { part ->
            val sounding = mutableMapOf<Triple<Int, String, Int>, Heard>()
            val done = mutableListOf<Heard>()
            part.measures.forEachIndexed { index, measure ->
                measure.notes.forEach { note ->
                    note.pitches.filterNot { it.isPercussion }.forEach { pitch ->
                        val midi = 12 * (pitch.octave + 1) + "C D EF G A B".indexOf(pitch.step) + pitch.alter + part.transposition
                        val voice = Triple(note.staff, note.voice, midi)
                        val held = sounding.remove(voice)
                        val start = units(starts[index] + note.onset)
                        val heard = if (held != null && held.start + held.length == start) held.copy(length = held.length + units(note.length)) else Heard(start, units(note.length), midi).also { held?.let(done::add) }
                        if (pitch.isTied) sounding[voice] = heard else done += heard
                    }
                }
            }
            done + sounding.values
        }.sortedWith(ORDER)
    }

    private fun units(ticks: Int) = (ticks.toLong() * AbcPerformedTune.UNITS_PER_WHOLE_NOTE / MusicXmlScore.TICKS_PER_WHOLE_NOTE).toInt()

    private companion object {
        val renderer: AbcRenderer by lazy { koinApplication { modules(AbcModule::class) }.koin.get() }
        val ORDER = compareBy<Heard>({ it.start }, { it.midiNote }, { it.length })
        val SCORES = mapOf(
            "lead sheet" to MusicXmlScores.LEAD_SHEET,
            "piano" to MusicXmlScores.PIANO,
            "rhythms" to MusicXmlScores.RHYTHMS,
            "transposed" to MusicXmlScores.TRANSPOSED,
            "repeats" to MusicXmlScores.REPEATS,
            "tempos" to MusicXmlScores.TEMPOS,
        )
    }
}
