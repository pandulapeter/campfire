/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.document

import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeSource
import kotlin.time.measureTime

/**
 * The wall-clock limit of a `runTest` that times its own work over and over: `runTest`'s default minute is a harness
 * limit, not a performance guard, and an unoptimized iOS test binary or a busy CI runner reads the whole input of such a
 * test a dozen times past ten minutes. What guards against the slowdown is the comparison inside the test.
 */
internal val TIMED_TEST_TIMEOUT = 30.minutes

/**
 * Compares the time [read] takes over the input [inputOf] builds of [wholeSize] with the time it takes over one a
 * sixty-fourth as large, rather than with a fixed bound, since a CI runner is several times slower than a laptop and an
 * unoptimized test binary several times slower again: work growing with the product of two parts of a hostile document
 * (a margin's lines and the page's, a run of marks and what follows each) outgrows the reader's own work in proportion
 * to the input at the sizes these tests pick. Both inputs are built before any run is timed, since building a million
 * spans is often slower than reading them and the collections its garbage brings land on whichever run follows. Both
 * sizes are then timed five times, alternately, and their fastest runs compared: a shared runner's other test workers
 * and a collection pause land on single runs, often ten times slower than the rest. Even the fastest run of a linear
 * reader over the whole there takes several times its share, the small input living in the caches and the whole in
 * memory, so the sizes lie far apart: a linear reader grows sixty-four times, a step gone quadratic four thousand, and
 * the bound sits between them, eight times from either.
 */
internal inline fun <T> assertTakesTimeInProportion(wholeSize: Int, inputOf: (size: Int) -> T, read: (input: T) -> Unit) {
    val (part, whole) = fastestRuns(inputOf(wholeSize / 64), inputOf(wholeSize), read)
    assertTrue(whole < part * 512, "$whole for the whole input, $part for a sixty-fourth of it")
}

/**
 * Compares the time [read] takes over the input [inputOf] builds of [wholeSize] repetitions with the time it takes over
 * a sixteenth of them, for repetitions that should cost next to nothing: those past the budget that refuses a hostile
 * input (a sixteenth already past it), or a part read once however often it is used. A budget charged before the work
 * it pays for stops both at the same point, and a part read once is read once, so sixteen times the repetitions take
 * about as long, while work done before it is charged, or again at every use, grows with them, sixteen times. The bound
 * sits between, four times from either, and holds on any machine and binary, since both sides run on the same one.
 */
internal inline fun <T> assertTakesTimeCapped(wholeSize: Int, inputOf: (size: Int) -> T, read: (input: T) -> Unit) {
    val (part, whole) = fastestRuns(inputOf(wholeSize / 16), inputOf(wholeSize), read)
    assertTrue(whole < part * 4, "$whole for the whole input, $part for a sixteenth of it")
}

/**
 * Compares the time [read] takes over the hostile [input] with the time it takes over its [twin], an input of the same
 * size doing what a real document does, rather than with a fixed bound: a reader that refuses the hostile one early,
 * or reads it at the twin's pace, stays within [times] the twin's time, while one that does the work the hostile input
 * asks for (billions of writes) takes thousands of times as long, on any machine and binary.
 */
internal inline fun <T> assertTakesTimeLikeItsTwin(input: T, twin: T, times: Int, read: (input: T) -> Unit) {
    val (twinTime, inputTime) = fastestRuns(twin, input, read)
    assertTrue(inputTime < twinTime * times, "$inputTime for the input, $twinTime for its twin")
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
