/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chords

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChordPhraseTest {

    private val notes = listOf(48, 52, 55, 60, 64)

    @Test
    fun `the arpeggio plucks every string in strum order and then strikes them all together`() {
        val hits = chordPhraseOf(notes)
        assertEquals(notes.map { listOf(it) } + listOf(notes), hits.map { it.hit.notes })
        assertTrue(hits.zipWithNext().all { (a, b) -> b.atMillis > a.atMillis })
    }

    @Test
    fun `every arpeggio note rings until the chord is struck`() {
        val hits = chordPhraseOf(notes)
        val strike = hits.last().atMillis
        hits.dropLast(1).forEach { assertEquals(strike, it.atMillis + it.hit.durationMillis) }
        assertTrue(strike - hits[hits.lastIndex - 1].atMillis > hits[1].atMillis - hits[0].atMillis, "a breath before the chord")
    }

    @Test
    fun `the chord rings out longer than the arpeggio took`() {
        val hits = chordPhraseOf(notes)
        assertTrue(hits.last().hit.durationMillis > hits.last().atMillis)
    }

    @Test
    fun `a shape with no notes plays nothing`() = assertEquals(emptyList(), chordPhraseOf(emptyList()))
}
