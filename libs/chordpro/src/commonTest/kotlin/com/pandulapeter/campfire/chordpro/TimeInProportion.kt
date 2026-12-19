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

import kotlin.test.fail
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlin.time.measureTime

/**
 * Compares the time [read] takes over the input [inputOf] builds of [wholeSize] with the time it takes over one a
 * sixty-fourth as large, rather than with a fixed bound, since a CI runner is several times slower than a laptop and an
 * unoptimized test binary (the iOS simulator's) several times slower again. Both inputs are built before any run is
 * timed, and their fastest runs compared. Even the fastest run of linear work over the whole takes several times its
 * share, the small input living in the caches and the whole in memory, so the sizes lie far apart: linear work grows
 * sixty-four times, a step gone quadratic four thousand, and the bound sits between them, eight times from either.
 * `:data:formats`, `:libs:chord-sheet`, `:data:source:remote:implementation`, and `:presentation:song-view` keep copies of
 * their own, test sources not being shared between modules.
 */
internal inline fun <T> assertTakesTimeInProportion(wholeSize: Int, inputOf: (size: Int) -> T, read: (input: T) -> Unit) {
    assertTakesLessThan(times = 512, baseline = inputOf(wholeSize / 64), input = inputOf(wholeSize), read = read)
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
