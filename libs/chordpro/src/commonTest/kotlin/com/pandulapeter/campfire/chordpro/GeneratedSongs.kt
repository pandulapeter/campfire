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

import com.pandulapeter.campfire.chordpro.syntax.ChordProContinuations
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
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

/** [text] with some of its directives written over several lines, where the song may read them so, each broken where it likes. */
internal fun Random.withDirectivesOverSeveralLines(text: String): String {
    if ('\\' in text) return text
    val lines = ChordProLineScanner.scan(text).map { line ->
        if (line.directive == null || !ChordProContinuations.mayContinue(line.environment) || nextInt(4) == 0) return@map line.raw
        buildString {
            line.raw.forEachIndexed { index, character ->
                // The spaces a line begins with are its indentation, so none of the words' own is put there.
                if (index > line.raw.indexOf('{') && !character.isWhitespace() && nextInt(8) == 0) append("\\\n").append(listOf("", " ", "\t", "    ").random(this@withDirectivesOverSeveralLines))
                append(character)
            }
        }
    }
    return ChordProLines.joinLines(lines.toList(), original = text)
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
