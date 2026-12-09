/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.metronome.implementation

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DrumSynthesizerTest {

    @Test
    fun `every drum is heard below full scale and starts and ends without a click`() = GOLDEN_CHECKSUMS.keys.forEach { key ->
        val samples = render(key)
        val peak = samples.maxOf { abs(it) }
        assertTrue(peak in 0.25f..0.85f, "$key peaks at $peak")
        assertTrue(abs(samples.first()) < 0.01f, "$key starts at ${samples.first()}")
        assertTrue(abs(samples.last()) < 0.01f, "$key ends at ${samples.last()}")
    }

    @Test
    fun `the toms are pitched from low to high`() {
        // Zero crossings over the ring after the pitch has settled count twice the tom's frequency.
        fun crossings(key: Int) = render(key).let { samples ->
            (SAMPLE_RATE / 10 until SAMPLE_RATE / 5).count { (samples[it - 1] < 0f) != (samples[it] < 0f) }
        }
        val pitches = listOf(LOW_TOM, MID_TOM, HIGH_TOM).map(::crossings)
        assertEquals(pitches.sorted(), pitches)
        assertEquals(pitches.size, pitches.distinct().size)
    }

    @Test
    fun `a crash rings on after a ride has fallen to its wash`() {
        fun level(key: Int, from: Int) = render(key).let { samples ->
            (from until from + SAMPLE_RATE / 10).maxOf { abs(samples[it]) } / samples.maxOf { abs(it) }
        }
        assertTrue(level(CRASH, from = SAMPLE_RATE / 2) > level(RIDE, from = SAMPLE_RATE / 2))
    }

    @Test
    fun `every drum stays finite and within full scale at a low output rate`() = GOLDEN_CHECKSUMS.keys.forEach { key ->
        val samples = DrumSynthesizer.render(listOf(key), 8_000)
        assertTrue(samples.all { it.isFinite() && abs(it) <= 1f }, "$key at 8 kHz")
    }

    /**
     * The drums are deterministic, so their 16-bit samples are compared with what they were when they were last listened
     * to, as the voices' are (`InstrumentSynthesizerTest`, whose drum hit strikes the first six together).
     */
    @Test
    fun `the drums are what they were`() {
        val checksums = GOLDEN_CHECKSUMS.keys.associateWith { key ->
            render(key).fold(17L) { hash, sample -> hash * 31 + (sample * Short.MAX_VALUE).toInt() }
        }
        assertEquals(GOLDEN_CHECKSUMS, checksums)
    }

    private fun render(key: Int) = DrumSynthesizer.render(listOf(key), SAMPLE_RATE)

    private companion object {
        const val SAMPLE_RATE = 48_000
        const val LOW_TOM = 45
        const val MID_TOM = 47
        const val HIGH_TOM = 50
        const val CRASH = 49
        const val RIDE = 51

        val GOLDEN_CHECKSUMS = mapOf(
            36 to 754687411749862851,
            38 to -6110480719499096021,
            42 to 7463194993196510844,
            46 to -8699976085009571048,
            37 to 8628470754242071299,
            39 to 2624025210753161674,
            LOW_TOM to 756273734939254936,
            MID_TOM to -7076914024577608413,
            HIGH_TOM to -9007380993487720594,
            CRASH to 1554923280731282279,
            RIDE to 5134878323869240064,
            82 to 7456558383654991930,
            54 to -2233137066864490141,
            56 to 6642346052325985517,
        )
    }
}
