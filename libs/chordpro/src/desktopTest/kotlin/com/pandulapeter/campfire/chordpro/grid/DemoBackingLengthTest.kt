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

import com.pandulapeter.campfire.chordpro.ChordProDuration
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import java.io.File
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** The demo songs' backings against the `{duration}` each writes: a backing written to the record lasts about as long. */
class DemoBackingLengthTest {

    private fun withoutDuration(path: String) = File(path).readText().lines().filterNot { it.startsWith("{duration:") }.joinToString("\n")

    private fun assertNear(written: Duration, calculated: Duration?) {
        assertNotNull(calculated)
        println("Written ${ChordProDuration.format(written)}, calculated ${ChordProDuration.format(calculated)}")
        assertTrue((calculated - written).absoluteValue < 20.seconds, "$calculated is far from $written")
    }

    @Test
    fun `Jingle Bells lasts about as long as it writes once its tune is heard`() {
        val song = ChordProParser.parse(withoutDuration(JINGLE_BELLS))
        assertNull(ChordProBackingLength.of(song), "A tune not heard leaves the song without a length.")
        // The tune is sixteen whole bars of 4/4, as the engine would hear it.
        val bar = GridPlayedBar(chords = listOf(GridPlayedChord("C", 4.0)), cells = 4, strokes = null, line = 0, bar = 0)
        val tune = PlayableTune(environment = 0, time = "4/4", tempo = null, bars = List(16) { bar }, notes = listOf(TuneNote(0, 0.0, 1.0, 64, 0)))
        assertNear(written = 2.minutes(57), calculated = ChordProBackingLength.of(song, tunes = mapOf(0 to tune)))
    }

    @Test
    fun `House of the Rising Sun lasts about as long as it writes for every reader`() {
        val text = withoutDuration(RISING_SUN)
        assertNear(written = 4.minutes(27), calculated = ChordProBackingLength.of(ChordProParser.parse(text)))
        val guitar = listOf("guitar")
        assertNear(written = 4.minutes(27), calculated = ChordProBackingLength.of(ChordProParser.parse(ChordProConditionals.resolved(text, guitar)), guitar))
    }

    private fun Int.minutes(seconds: Int) = (this * 60 + seconds).seconds

    private companion object {
        const val JINGLE_BELLS = "../../tools/promo-video/library/library/songs/james_lord_pierpont-jingle_bells_one_horse_open_sleigh.cho"
        const val RISING_SUN = "../../presentation/resources/src/commonMain/composeResources/files/demo/traditional_american-house_of_the_rising_sun.cho"
    }
}
