/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** Which of several equal lines one that left its order is, which decides where its strokes are written. */
class MovedLinesTest {

    @Test
    fun `a line out of order is the nearest equal one that is free and the earlier of two as near`() = repeat(4_000) { seed ->
        val random = Random(seed)
        fun lines() = List(random.nextInt(1, 14)) { listOf("a", "a", "b", "c", "d").random(random) }
        // Nothing in common at either end, which is matched before anything else.
        val before = listOf("start") + lines() + "end"
        val after = listOf("first") + lines() + "last"
        val inOrder = MovedLines.placesInOrder(before, after)
        val free = after.indices.filterTo(mutableListOf()) { it !in inOrder }
        val expected = before.indices.mapNotNull { line ->
            val place = inOrder[line].takeIf { it >= 0 } ?: free.filter { after[it] == before[line] }.minByOrNull { abs(it - line) }?.also(free::remove)
            place?.let { line to it }
        }.toMap()
        assertEquals(expected, MovedLines.placesOf(before, after, before.indices.toSet()), "Seed $seed: $before to $after")
    }
}
