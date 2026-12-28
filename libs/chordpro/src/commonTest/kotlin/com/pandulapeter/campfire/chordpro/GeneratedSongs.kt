/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro

import kotlin.random.Random
import kotlin.test.fail

/** Runs [check] on [iterations] songs of lines [generate]d for each of [seeds], reporting the seed and the shortest failing text cutting lines reaches. */
internal fun forEachGeneratedSong(seeds: IntRange, iterations: Int, generate: Random.() -> List<String>, check: (String) -> Unit) = seeds.forEach { seed ->
    val random = Random(seed)
    repeat(iterations) { iteration ->
        val lines = random.generate()
        if (!lines.passes(check)) {
            val shrunk = lines.shrunk(check)
            val failure = runCatching { check(shrunk.joinToString("\n")) }.exceptionOrNull()
            fail("Seed $seed, iteration $iteration, shrunk to:\n${shrunk.joinToString("\n")}\n---\n$failure", failure)
        }
    }
}

/** Whether [check] ends on this text without throwing: a crash of the code under test is a failure as a wrong answer is. */
private fun List<String>.passes(check: (String) -> Unit) = runCatching { check(joinToString("\n")) }.isSuccess

private fun List<String>.shrunk(check: (String) -> Unit): List<String> {
    var current = this
    var isShrinking = true
    while (isShrinking) {
        isShrinking = false
        var index = 0
        while (index < current.size) {
            val candidate = current.filterIndexed { candidateIndex, _ -> candidateIndex != index }
            if (!candidate.passes(check)) {
                current = candidate
                isShrinking = true
            } else {
                index++
            }
        }
    }
    return current
}
