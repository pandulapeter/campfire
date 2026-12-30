/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

/** The seeds a generated test runs, from the Gradle property [name], written as its first and last one ("1..500"). */
internal fun seedsOf(name: String): LongRange {
    val (first, last) = checkNotNull(System.getProperty(name)) { "Run through Gradle, which passes the seeds." }.split("..").map(String::toLong)
    return first..last
}

/**
 * Runs [run] over the steps [stepsOf] makes for each of [seeds], and answers how often each thing it counts came. The
 * first sequence to fail does so shortened to the steps it takes, with the seed that makes it again (as [property]).
 */
internal fun <T> runSequences(property: String, seeds: LongRange, stepsOf: (seed: Long) -> List<T>, run: (seed: Long, steps: List<T>, counts: MutableMap<String, Int>) -> Unit): Map<String, Int> {
    fun failureOf(seed: Long, steps: List<T>, counts: MutableMap<String, Int> = mutableMapOf()) = runCatching { run(seed, steps, counts) }.exceptionOrNull()

    val counts = mutableMapOf<String, Int>()
    seeds.forEach { seed ->
        val steps = stepsOf(seed)
        val failure = failureOf(seed, steps, counts) ?: return@forEach
        val shortest = shortenedSteps(steps) { failureOf(seed, it)?.kind == failure.kind }
        throw AssertionError(
            "Seed $seed: ${failure.message?.lines()?.first()}\nRun it again with -P$property=$seed..$seed. Shortened to:\n" +
                "${shortest.joinToString("\n") { "    $it" }}\nwhich fails with: ${failureOf(seed, shortest)?.message ?: "nothing the next time, so it is a matter of timing: ${failure.message}"}",
            failure,
        )
    }
    println("${seeds.count()} sequences: ${counts.toSortedMap()}")
    return counts
}

/** What went wrong, without where and when it did. */
private val Throwable.kind get() = message?.lines()?.first()?.substringAfter(KIND_SEPARATOR)?.filterNot(Char::isDigit)

/** Between where a sequence failed and what went wrong there, in the message of a failure. */
internal const val KIND_SEPARATOR = " ms: "
