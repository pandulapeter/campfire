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

/** Things paired with other things in their order, so that what the pairs have in common is the most. */
internal object AlikePairs {

    /** The places paired, [alike] saying how much each has in common with each of the others, 0 for two that are never a pair. */
    fun of(alike: List<IntArray>, size: Int): List<Pair<Int, Int>> {
        // The most in common from one on and from the other on.
        val most = Array(alike.size + 1) { IntArray(size + 1) }
        for (one in alike.indices.reversed()) {
            for (other in (0 until size).reversed()) {
                val paired = if (alike[one][other] > 0) alike[one][other] + most[one + 1][other + 1] else 0
                most[one][other] = maxOf(paired, most[one + 1][other], most[one][other + 1])
            }
        }
        val pairs = mutableListOf<Pair<Int, Int>>()
        var one = 0
        var other = 0
        while (one < alike.size && other < size) {
            val common = alike[one][other]
            when {
                common > 0 && most[one][other] == common + most[one + 1][other + 1] -> pairs += one++ to other++
                most[one][other] == most[one][other + 1] -> other++
                else -> one++
            }
        }
        return pairs
    }
}
