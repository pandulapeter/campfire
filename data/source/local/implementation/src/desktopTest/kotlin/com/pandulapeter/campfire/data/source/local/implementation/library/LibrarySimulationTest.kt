/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.library

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlin.test.Test

/**
 * [LibrarySimulation] over a fixed list of seeds, so that a failure names a seed and the steps that led to it. Run with
 * many more by hand when the library's writes, the import, or the deletions change; the ones here keep the suite to a few
 * seconds.
 */
class LibrarySimulationTest {

    @Test
    fun `a library used at random and cut off anywhere holds what the user was promised`() {
        // Each has a storage and an app of its own, so they run side by side. A failure is caught within its own seed: one
        // that cancelled the others would carry the failure of each, which Gradle's report of it copies once for every
        // level, filling the heap of the tests that run next.
        val failures = runBlocking(Dispatchers.Default) {
            (1..SEEDS).map { seed -> async { runCatching { LibrarySimulation(seed).run(STEPS) }.exceptionOrNull() } }.awaitAll().filterNotNull()
        }
        failures.firstOrNull()?.let { throw it }
    }

    private companion object {
        const val SEEDS = 500
        const val STEPS = 40
    }
}
