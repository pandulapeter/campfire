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

/**
 * The shortest of the sequences tried that still fails: [steps] with every stretch taken out that [isFailing] can do
 * without, long stretches first, then single steps, until none can go or [MOST_RUNS] have been run.
 */
internal fun <T> shortenedSteps(steps: List<T>, isFailing: (List<T>) -> Boolean): List<T> {
    var shortest = steps
    var runs = 0
    var length = steps.size / 2
    while (length > 0) {
        var isShorter = false
        var start = 0
        while (start < shortest.size && runs < MOST_RUNS) {
            val candidate = shortest.take(start) + shortest.drop(start + length)
            runs++
            if (isFailing(candidate)) {
                shortest = candidate
                isShorter = true
            } else {
                start += length
            }
        }
        if (!isShorter || length > 1) length = if (length == 1) 0 else length / 2
    }
    return shortest
}

private const val MOST_RUNS = 400
