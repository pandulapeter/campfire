/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.musicxml

import com.pandulapeter.campfire.data.formats.musicxml.MusicXmlScore.Companion.TICKS_PER_WHOLE_NOTE

/** Lengths as ABC writes them after a note, counted in eighths (`L:1/8`). */
internal object AbcLengths {

    private const val UNIT = TICKS_PER_WHOLE_NOTE / 8

    /** Two positions closer than this are one: a program's rounded triplets add up to a few ticks more or less than a beat. */
    const val TOLERANCE = TICKS_PER_WHOLE_NOTE / 256

    /** Every length one note's shape can have, up to two dots, the longest first; abc2svg refuses what is no whole number of 128ths. */
    private val SHAPES = (1 downTo -7).flatMap { power ->
        val plain = if (power > 0) TICKS_PER_WHOLE_NOTE shl power else TICKS_PER_WHOLE_NOTE shr -power
        listOf(plain * 7 / 4, plain * 3 / 2, plain)
    }.filter { it % (TICKS_PER_WHOLE_NOTE / 128) == 0 }.sortedDescending()

    fun of(ticks: Int): String {
        val divisor = gcd(ticks, UNIT)
        val count = ticks / divisor
        val unit = UNIT / divisor
        return (if (count == 1) "" else "$count") + if (unit == 1) "" else "/$unit"
    }

    /** [ticks] of a whole note as the fraction a `Q:` field counts in. */
    private fun fraction(ticks: Int): String = gcd(ticks, TICKS_PER_WHOLE_NOTE).let { "${ticks / it}/${TICKS_PER_WHOLE_NOTE / it}" }

    /** [tempo] as a `Q:` field writes it. */
    fun tempo(tempo: MusicXmlScore.Tempo): String = "${fraction(tempo.beat)}=${tempo.perMinute}"

    /** Whether one note's shape lasts [ticks]. */
    fun isShape(ticks: Int) = ticks in SHAPES

    /** [ticks] as the fewest shapes that last as long, the longest first; what is shorter than any is left out. */
    fun shapesOf(ticks: Int): List<Int> {
        val shapes = mutableListOf<Int>()
        var left = ticks
        while (true) {
            val shape = SHAPES.firstOrNull { it <= left + TOLERANCE / 2 } ?: return shapes
            shapes += shape
            left -= shape
        }
    }

    private tailrec fun gcd(first: Int, second: Int): Int = if (second == 0) first else gcd(second, first % second)
}
