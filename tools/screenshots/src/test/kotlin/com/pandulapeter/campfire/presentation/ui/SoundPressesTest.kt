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

import com.pandulapeter.campfire.screenshots.SoundAction
import com.pandulapeter.campfire.screenshots.SoundSimulation
import com.pandulapeter.campfire.screenshots.runSequences
import com.pandulapeter.campfire.screenshots.seedsOf
import com.pandulapeter.campfire.screenshots.soundStepsOf
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Whatever is pressed on the metronome, a song's backing, the sheets' phrases, and the tuner's tones, however soon after
 * the press before and while whatever start or stop is still under way, what plays in the end is what was asked for last,
 * and nothing sounds or holds the audio once its screen is left ([SoundSimulation]).
 */
class SoundPressesTest {

    @Test
    fun `what was asked for last is what sounds and nothing outlives its screen`() {
        val seeds = seedsOf(SEEDS)
        val counts = runSequences(SEEDS, seeds, stepsOf = { soundStepsOf(Random(it), STEPS) }) { seed, steps, counts -> SoundSimulation(seed, steps, counts).run() }
        (SoundAction.entries.map(SoundAction::name) + SoundSimulation.OUTCOMES).forEach { name ->
            assertTrue((counts[name] ?: 0) >= seeds.count() / RAREST_ONE_IN, "$name came only ${counts[name]} times in ${seeds.count()} sequences")
        }
    }

    private companion object {
        const val SEEDS = "campfire.soundSequences"
        const val STEPS = 40

        /** Each action and outcome comes in at least one sequence of so many. */
        const val RAREST_ONE_IN = 10
    }
}
