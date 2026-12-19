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

import kotlin.test.fail
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlin.time.measureTime

/**
 * The wall-clock limit of a `runTest` that times its own work: `runTest`'s default minute is a harness limit, not a
 * performance guard, and an unoptimized iOS test binary on a busy CI runner takes minutes over such a test. What guards against the slowdown is the comparison inside the test.
 */
internal val TIMED_TEST_TIMEOUT = 30.minutes

/**
 * Compares the time [read] takes over the input [inputOf] builds of [wholeSize] with the time it takes over one a
 * sixty-fourth as large, rather than with a fixed bound, since a CI runner is several times slower than a laptop and an
 * unoptimized test binary several times slower again: work growing with the product of two parts of a hostile document
 * (a margin's lines and the page's, a run of marks and what follows each) outgrows the reader's own work in proportion
 * to the input at the sizes these tests pick. Both inputs are built before any run is timed, since building a million
 * spans is often slower than reading them and the collections its garbage brings land on whichever run follows. Their
 * fastest runs are then compared: a shared runner's other test workers and a collection pause land on single runs, often
 * ten times slower than the rest. Even the fastest run of a linear reader over the whole there takes several times its
 * share, the small input living in the caches and the whole in memory, so the sizes lie far apart: a linear reader grows
 * sixty-four times, a step gone quadratic four thousand, and the bound sits between them, eight times from either.
 */
internal inline fun <T> assertTakesTimeInProportion(wholeSize: Int, inputOf: (size: Int) -> T, read: (input: T) -> Unit) {
    assertTakesLessThan(times = 512, baseline = inputOf(wholeSize / 64), input = inputOf(wholeSize), read = read)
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
    assertTakesLessThan(times = 4, baseline = inputOf(wholeSize / 16), input = inputOf(wholeSize), read = read)
}

/**
 * Compares the time [read] takes over the hostile [input] with the time it takes over its [twin], an input of the same
 * size doing what a real document does, rather than with a fixed bound: a reader that refuses the hostile one early,
 * or reads it at the twin's pace, stays within [times] the twin's time, while one that does the work the hostile input
 * asks for (billions of writes) takes thousands of times as long, on any machine and binary.
 */
internal inline fun <T> assertTakesTimeLikeItsTwin(input: T, twin: T, times: Int, read: (input: T) -> Unit) {
    assertTakesLessThan(times = times, baseline = twin, input = input, read = read)
}

/**
 * Fails unless [read] takes less than [times] as long over [input] as over [baseline], by the fastest run of each: a pause
 * of the runner or the collector lands on single runs. The baseline is timed five times, or for a second, which no pause
 * outweighs, and the input until a run is within the bound, giving up only after five runs and a second as well: a further
 * run could only lower its fastest, so the one that passes settles it, a large input, which takes nearly all of the time,
 * is read once, and a quick one is not judged by five runs that a busy runner's other workers slowed together.
 * A baseline quicker than the nanosecond a time is counted in is taken for one: runs the compiler has emptied read as
 * no time at all, of which no multiple is more than the input's.
 */
internal inline fun <T> assertTakesLessThan(times: Int, baseline: T, input: T, read: (input: T) -> Unit) {
    var fastestBaseline = Duration.INFINITE
    val started = TimeSource.Monotonic.markNow()
    for (round in 1..5) {
        fastestBaseline = minOf(fastestBaseline, timeOfOneRun { read(baseline) })
        if (started.elapsedNow() > 1.seconds) break
    }
    var fastestInput = Duration.INFINITE
    val inputStarted = TimeSource.Monotonic.markNow()
    var runs = 0
    while (runs < 5 || inputStarted.elapsedNow() < 1.seconds) {
        fastestInput = minOf(fastestInput, timeOfOneRun { read(input) })
        if (fastestInput < fastestBaseline.coerceAtLeast(1.nanoseconds) * times) return
        runs++
    }
    fail("$fastestInput for the input, $fastestBaseline for what it is compared with, of which it may take $times times")
}

/**
 * The time one [run] takes. A browser's clock is coarse on purpose, and a run shorter than its tick reads as nothing, or
 * as a whole tick when it happens to straddle one, so a quick run is repeated until the clock reads at least twenty
 * milliseconds, and each input only as often as it needs: the small one's repetitions would take the large one minutes.
 */
internal inline fun timeOfOneRun(run: () -> Unit): Duration {
    var repetitions = 1
    while (true) {
        val time = TimeSource.Monotonic.measureTime { repeat(repetitions) { run() } }
        if (time >= 20.milliseconds || repetitions >= 1 shl 20) return time / repetitions
        repetitions *= 2
    }
}
