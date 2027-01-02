/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.time.Duration.Companion.minutes

/**
 * [SyncSimulation] over a fixed list of seeds, on every cloud a subclass names, so that a failure names a seed that
 * replays it step by step. Run with many more seeds by hand when sync changes; the ones here keep the suite to a few
 * seconds.
 *
 * The seeds run on one thread with no virtual delays but the providers' own, so the whole list is CPU time against
 * `runTest`'s wall-clock timeout; a few seconds on a developer machine is more than its default minute on a busy
 * two-core CI runner, and the iOS simulator's debug binary is slower still. So the seeds are split over three tests,
 * each with a timeout of its own, which leaves every platform the margin for a slow runner without dropping a seed.
 */
abstract class SyncSimulationTest {

    /** How many seeds a run takes, fewer where each costs more. */
    abstract val seeds: Int

    /** Seeds past [seeds] that found a defect in a sweep by hand, run as well so that it stays fixed. */
    open val pinnedSeeds = emptyList<Int>()

    /** The cloud the simulation of [seed] syncs with, on the test's scheduler. */
    internal abstract fun TestScope.cloudOf(seed: Int): TestCloud

    @Test
    fun `random edits and runs on several devices never lose a saved version and settle on one library over the first third of the seeds`() =
        simulate(part = 0)

    @Test
    fun `random edits and runs on several devices never lose a saved version and settle on one library over the second third of the seeds`() =
        simulate(part = 1)

    @Test
    fun `random edits and runs on several devices never lose a saved version and settle on one library over the last third and the pinned seeds`() =
        simulate(part = 2)

    private fun simulate(part: Int) = runTest(timeout = 10.minutes) {
        val partSeeds = (1..seeds).chunked((seeds + PARTS - 1) / PARTS)[part] + if (part == PARTS - 1) pinnedSeeds else emptyList()
        partSeeds.forEach { seed ->
            // A pinned seed replays the steps it was found with, which had nothing put back.
            val isFound = seed in pinnedSeeds
            SyncSimulation(seed = seed, steps = STEPS, cloud = cloudOf(seed), isRestoring = !isFound, isPuttingBack = !isFound, isNoting = !isFound && seed % 2 == 0).run(this)
        }
    }

    private companion object {
        const val STEPS = 60
        const val PARTS = 3
    }
}

/**
 * The in-memory folder, for what neither real provider's service does: listings that are stale or partial over names that
 * ignore case, in every other seed, whose provider confirms an absence before the engine acts on it (`SyncFolder.stillHolds`).
 */
class FakeProviderSyncSimulationTest : SyncSimulationTest() {

    override val seeds = 500

    override fun TestScope.cloudOf(seed: Int) = FakeCloud(FakeSyncProvider(ignoresCase = true, confirmsAbsences = seed % 2 != 0))
}

/** Dropbox's real provider on the in-memory folder, logging nothing, its rate limits and expiries drawn from the seed. */
class DropboxSyncSimulationTest : SyncSimulationTest() {

    override val seeds = 300

    override fun TestScope.cloudOf(seed: Int) = DropboxCloud(StandardTestDispatcher(testScheduler), logger = {}, faults = Random(-seed))
}

/**
 * Google Drive's real provider on the in-memory Drive, logging nothing, as the simulation's devices do, Drive's own
 * lags drawn from the seed. A seed costs about three of the fake provider's, so it takes a third of the seeds, keeping
 * the iOS simulator's share of CI time in line with the fake provider's.
 */
class GoogleDriveSyncSimulationTest : SyncSimulationTest() {

    override val seeds = 300

    /** 64622: a device read the list of shares from one lineage while another live one had stopped a share in it. */
    override val pinnedSeeds = listOf(64622)

    override fun TestScope.cloudOf(seed: Int) = DriveCloud(StandardTestDispatcher(testScheduler), logger = {}, faults = Random(-seed))
}
