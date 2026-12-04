/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.voicings

import com.pandulapeter.campfire.chordpro.chords.ChordProChords
import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.chordpro.model.ChordVoicing
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ChordVoicingTablesTest {

    @Test
    fun `every shape of the tables sounds exactly the chord it is filed under`() {
        tablesByTuning.forEach { (tuning, lines) ->
            val instrument = tuning.instrument
            lines.forEach { line ->
                val shape = assertIs<ChordProDefinitions.Reading.Shape>(ChordProDefinitions.read(line, instrument.id), line)
                assertEquals(instrument, shape.instrument, line)
                val chord = assertNotNull(ChordProChords.parse(shape.name), line)
                val voicing = assertIs<ChordVoicing.Fretted>(shape.voicing)
                val played = if (instrument.playsChordOver) chord.copy(bass = null) else chord
                val sounded = ChordShapeGeometry.pitchClasses(voicing, tuning.strings)
                val fifth = (played.root + 7) % 12
                assertTrue(played.pitchClasses.containsAll(sounded), "$line sounds only notes of its chord")
                assertTrue(
                    (played.pitchClasses - sounded).all { it == fifth && played.intervals.size >= 4 || it == played.root && played.pitchClasses.size > instrument.tuning.size },
                    "$line leaves out ${played.pitchClasses - sounded}",
                )
                if (!instrument.playsChordOver) {
                    assertTrue(soundsBassLowest(chord, tuning, voicing.frets), "$line sounds its bass or root lowest, or an open tuning's open string its fifth")
                }
            }
        }
    }

    @Test
    fun `every fingering names as many fingers as frets are stopped`() {
        tablesByTuning.forEach { (tuning, lines) ->
            lines.forEach { line ->
                val voicing = (ChordProDefinitions.read(line, tuning.instrument.id) as ChordProDefinitions.Reading.Shape).voicing as ChordVoicing.Fretted
                assertTrue(ChordShapeGeometry.isHoldable(voicing.frets), line)
                val fingers = voicing.fingers ?: return@forEach
                voicing.frets.forEachIndexed { string, fret ->
                    assertEquals(fret != null && fret > 0, fingers[string] > 0, "$line, string ${string + 1}")
                }
                assertTrue(fingers.all { it in 0..4 }, line)
            }
        }
    }

    @Test
    fun `neither the index nor the middle finger stands on a higher fret than a finger after it`() {
        tablesByTuning.forEach { (tuning, lines) ->
            lines.forEach { line ->
                val voicing = (ChordProDefinitions.read(line, tuning.instrument.id) as ChordProDefinitions.Reading.Shape).voicing as ChordVoicing.Fretted
                val fretsByFinger = (voicing.fingers ?: return@forEach).zip(voicing.frets.map { it ?: 0 }).groupBy({ it.first }, { it.second })
                // The ring finger may stand over the little one, which is how the open A9 is held.
                (1..2).forEach { finger ->
                    (finger + 1..4).forEach { next -> assertTrue((fretsByFinger[finger]?.max() ?: 0) <= (fretsByFinger[next]?.min() ?: Int.MAX_VALUE), line) }
                }
            }
        }
    }

    @Test
    fun `a finger laid across several strings has no string between them sounding lower`() {
        tablesByTuning.forEach { (tuning, lines) ->
            lines.forEach { line ->
                val voicing = (ChordProDefinitions.read(line, tuning.instrument.id) as ChordProDefinitions.Reading.Shape).voicing as ChordVoicing.Fretted
                val fingers = voicing.fingers ?: return@forEach
                voicing.frets.indices.filter { fingers[it] > 0 && (voicing.frets[it] ?: 0) > 0 }
                    .groupBy { fingers[it] to voicing.frets[it]!! }
                    .filterValues { it.size >= 2 }
                    .forEach { (finger, strings) ->
                        // A muted string between is allowed: the finger rests on it. One that sounds open or lower cannot be.
                        (strings.min()..strings.max()).forEach { string ->
                            val fret = voicing.frets[string]
                            assertTrue(fret == null || fret >= finger.second, "$line: finger ${finger.first} lies across string ${string + 1}")
                        }
                    }
            }
        }
    }

    @Test
    fun `a shape spans five frets only where its chord has no shape within four`() {
        tablesByTuning.forEach { (tuning, lines) ->
            lines.forEach { line ->
                val shape = ChordProDefinitions.read(line, tuning.instrument.id) as ChordProDefinitions.Reading.Shape
                val stopped = (shape.voicing as ChordVoicing.Fretted).frets.filterNotNull().filter { it > 0 }
                val stretch = if (stopped.isEmpty()) 0 else stopped.max() - stopped.min()
                assertTrue(stretch <= 4, line)
                if (stretch == 4) assertTrue(ChordVoicingSearch.search(ChordProChords.parse(shape.name)!!, tuning).isEmpty(), "$line has a narrower shape")
            }
        }
    }

    @Test
    fun `a shape that leaves out its chord’s root sounds no note twice where its chord has a shape that does not`() {
        tablesByTuning.forEach { (tuning, lines) ->
            val instrument = tuning.instrument
            lines.forEach { line ->
                val shape = ChordProDefinitions.read(line, instrument.id) as ChordProDefinitions.Reading.Shape
                val chord = ChordProChords.parse(shape.name)!!.let { if (instrument.playsChordOver) it.copy(bass = null) else it }
                val voicing = shape.voicing as ChordVoicing.Fretted
                if (chord.bass != null || !doublesWithoutRoot(chord.root, voicing, tuning)) return@forEach
                val better = ChordVoicingSearch.search(chord, tuning)
                    .filter { it.frets.filterNotNull().max() <= 12 }
                    .any { !doublesWithoutRoot(chord.root, it, tuning) }
                assertTrue(!better, "$line leaves out its root and sounds a note twice")
            }
        }
    }

    @Test
    fun `every table is checked here`() {
        ChordTuning.entries.filter { it.tableTuning == it }.forEach { assertTrue(it in tablesByTuning || !it.instrument.isFretted, it.id) }
    }

    /** Whether [voicing] leaves out [root] and sounds another note on two strings, the banjo's drone not counted. */
    private fun doublesWithoutRoot(root: Int, voicing: ChordVoicing.Fretted, tuning: ChordTuning): Boolean {
        if (root in ChordShapeGeometry.pitchClasses(voicing, tuning.strings)) return false
        val drone = tuning.instrument.droneString
        val notes = voicing.frets.indices.filter { voicing.frets[it] != null && it != drone }.map { (tuning.strings[it] + voicing.frets[it]!!) % 12 }
        return notes.size != notes.toSet().size
    }
}
