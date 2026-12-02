/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlin.time.measureTime

/**
 * Compares the time [read] takes over the input [inputOf] builds of [wholeSize] with the time it takes over one a
 * sixty-fourth as large, rather than with a fixed bound, since a CI runner is several times slower than a laptop and an
 * unoptimized test binary (the iOS simulator's) several times slower again. Both inputs are built before any run is
 * timed, then timed five times, alternately, after a warm-up, and their fastest runs compared: another test worker or a
 * collection pause lands on single runs. Even the fastest run of linear work over the whole takes several times its
 * share, the small input living in the caches and the whole in memory, so the sizes lie far apart: linear work grows
 * sixty-four times, a step gone quadratic four thousand, and the bound sits between them, eight times from either.
 * `:data:formats` and `:libs:chordpro` keep copies of their own, test sources not being shared between modules.
 */
internal inline fun <T> assertTakesTimeInProportion(wholeSize: Int, inputOf: (size: Int) -> T, read: (input: T) -> Unit) {
    val (part, whole) = fastestRuns(inputOf(wholeSize / 64), inputOf(wholeSize), read)
    assertTrue(whole < part * 512, "$whole for the whole input, $part for a sixty-fourth of it")
}

/**
 * The fastest of five runs of [read] over [first] and over [second], timed alternately after a warm-up run of [first],
 * so that a pause of the runner or the collector lands on single runs rather than on one side. A browser's clock is
 * coarse on purpose, and a run shorter than its tick reads as nothing, or as a whole tick when it happens to straddle
 * one, so each run repeats [read] the same number of times on both sides, which keeps their ratio, and the five runs are
 * timed again with twice the repetitions until even the fastest over [first] reads at least twenty milliseconds.
 */
internal inline fun <T> fastestRuns(first: T, second: T, read: (input: T) -> Unit): Pair<Duration, Duration> {
    read(first)
    var repetitions = 1
    while (true) {
        val firsts = mutableListOf<Duration>()
        val seconds = mutableListOf<Duration>()
        repeat(5) {
            firsts += TimeSource.Monotonic.measureTime { repeat(repetitions) { read(first) } }
            seconds += TimeSource.Monotonic.measureTime { repeat(repetitions) { read(second) } }
        }
        if (firsts.min() >= 20.milliseconds || repetitions >= 1 shl 20) return firsts.min() to seconds.min()
        repetitions *= 2
    }
}
