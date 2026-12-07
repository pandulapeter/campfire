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

import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

/**
 * A sine read from a table, linearly interpolated: the voices that add or modulate sines call it several times a frame
 * for every note, where `sin` itself would make a chord's rendering several times slower. With 4,096 points the error
 * is under a hundred-thousandth, below what a 16-bit sample can carry.
 */
internal object SineTable {

    private const val SIZE = 4_096
    private val table = DoubleArray(SIZE + 1) { sin(2 * PI * it / SIZE) }

    /** The sine of [cycles] whole turns (any real number, negative too). */
    fun of(cycles: Double): Double {
        val position = (cycles - floor(cycles)) * SIZE
        val index = position.toInt()
        val fraction = position - index
        return table[index] + (table[index + 1] - table[index]) * fraction
    }
}
