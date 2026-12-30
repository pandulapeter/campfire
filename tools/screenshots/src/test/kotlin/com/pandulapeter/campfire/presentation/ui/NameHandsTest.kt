/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import com.pandulapeter.campfire.screenshots.NameAction
import com.pandulapeter.campfire.screenshots.NameSimulation
import com.pandulapeter.campfire.screenshots.nameStepsOf
import com.pandulapeter.campfire.screenshots.runSequences
import com.pandulapeter.campfire.screenshots.seedsOf
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * However many songs have had one name by turns, and whatever was still under way as the next thing was done to them, no
 * text that was saved is lost, what is typed stays with its song, setlists and how a song is played follow the right one,
 * and the lists and the screens show the files that are there ([NameSimulation]).
 */
class NameHandsTest {

    @Test
    fun `every song keeps its text and its place whoever else has had its name`() {
        val seeds = seedsOf(SEEDS)
        val counts = runSequences(SEEDS, seeds, stepsOf = { nameStepsOf(Random(it), STEPS) }) { _, steps, counts ->
            NameSimulation(steps, counts, longestWaitMillis = if (steps.size == STEPS) LONGEST_WAIT_MILLIS else LONGEST_WAIT_AGAIN_MILLIS).run()
        }
        (NameAction.entries.map(NameAction::name) + NameSimulation.OUTCOMES).forEach { name ->
            assertTrue((counts[name] ?: 0) >= seeds.count() / RAREST_ONE_IN, "$name came only ${counts[name]} times in ${seeds.count()} sequences")
        }
    }

    private companion object {
        const val SEEDS = "campfire.nameSequences"
        const val STEPS = 40

        /** Each action and outcome comes in at least one sequence of so many. */
        const val RAREST_ONE_IN = 100
        const val LONGEST_WAIT_MILLIS = 10_000L

        /** While a sequence known to fail is shortened, which waits in vain every time it fails. */
        const val LONGEST_WAIT_AGAIN_MILLIS = 1_000L
    }
}
