/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.importing

import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.importing.StagedFile
import com.pandulapeter.campfire.domain.api.importing.DeleteImportStagingUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** What the import still owes each batch, over the device's preferences, which outlive the processes a test starts. */
class ImportBatchesTest {

    private val storedPreferences = StoredPreferences()
    private val deletedStaging = mutableListOf<StagedFile>()
    private val isMarked get() = storedPreferences.preferences.value.isImportUnfinished

    private fun TestScope.startProcess(): Pair<ImportBatches, CoroutineScope> {
        val process = CoroutineScope(backgroundScope.coroutineContext + Job(backgroundScope.coroutineContext[Job]))
        val batches = ImportBatches(
            scope = process,
            deleteStaging = object : DeleteImportStagingUseCase {
                override suspend fun invoke(files: Collection<StagedFile>) {
                    deletedStaging += files
                }
            },
            mark = storedPreferences.unfinishedImportMark(),
        )
        runCurrent()
        return batches to process
    }

    /** How many times whoever waits for it is told by now that an import was cut off. */
    private fun TestScope.cutOffsToldBy(batches: ImportBatches): Int {
        var count = 0
        val waiting = backgroundScope.launch {
            while (true) {
                batches.awaitCutOff()
                count++
            }
        }
        runCurrent()
        waiting.cancel()
        return count
    }

    /** Ends the process once [act] has run in it, and answers whether the next one says that an import was cut off. */
    private fun TestScope.isCutOffAfter(act: ImportBatches.() -> Unit): Boolean {
        val (batches, process) = startProcess()
        batches.act()
        runCurrent()
        process.cancel()
        return cutOffsToldBy(startProcess().first) == 1
    }

    private fun request(isHeldBySender: Boolean = false, isDemoLibrary: Boolean = false) = ImportRequest(
        source = ImportSource.Files(listOf(ImportedFile(name = "a.cho", bytes = byteArrayOf(1)))),
        isHeldBySender = isHeldBySender,
        isDemoLibrary = isDemoLibrary,
    )

    @Test
    fun `the next start says that a batch waiting - or read - or read again after a failure was cut off`() = runTest {
        assertTrue(isCutOffAfter { arrived(request()) })
        assertTrue(isCutOffAfter { request().also(::arrived).also(::reading) })
        assertTrue(
            isCutOffAfter {
                val request = request().also(::arrived)
                outcomeShown(listOf(request))
                reading(request)
            },
        )
    }

    @Test
    fun `the next start says nothing after a result - a failure - or no import at all`() = runTest {
        assertFalse(isCutOffAfter { request().also(::arrived).also(::handedOver) })
        assertFalse(isCutOffAfter { outcomeShown(listOf(request().also(::arrived))) })
        assertFalse(isCutOffAfter {})
    }

    @Test
    fun `the next start says nothing of what its sender still holds or the app brings itself`() = runTest {
        assertFalse(isCutOffAfter { arrived(request(isHeldBySender = true)) })
        assertFalse(isCutOffAfter { arrived(request(isDemoLibrary = true)) })
    }

    @Test
    fun `one batch at risk keeps the mark whatever became of the others`() = runTest {
        val (batches, _) = startProcess()
        val requests = List(3) { request() }.onEach(batches::arrived)
        batches.handedOver(requests[0])
        batches.finished(requests[0])
        batches.outcomeShown(listOf(requests[1]))
        runCurrent()
        assertTrue(isMarked)
        assertEquals(2, batches.count.value)
        batches.handedOver(requests[2])
        runCurrent()
        assertFalse(isMarked)
    }

    @Test
    fun `an import cut off is said once and not again at the start after`() = runTest {
        assertTrue(isCutOffAfter { arrived(request()) })
        assertFalse(isCutOffAfter {})
    }

    @Test
    fun `an import cut off that nobody has said yet is said by the start after`() = runTest {
        val (batches, process) = startProcess()
        batches.arrived(request())
        runCurrent()
        process.cancel()
        startProcess().second.cancel()
        assertEquals(1, cutOffsToldBy(startProcess().first))
    }

    @Test
    fun `a batch finished before it was handed over is cut off in the same process`() = runTest {
        val (batches, _) = startProcess()
        val request = request().also(batches::arrived)
        batches.finished(request)
        runCurrent()
        assertTrue(isMarked)
        assertFalse(request.settled.isCompleted)
        assertEquals(1, cutOffsToldBy(batches))
        assertFalse(isMarked)
    }

    @Test
    fun `an exit drops every batch on purpose and waits for what they staged to be deleted`() = runTest {
        val (batches, process) = startProcess()
        val staged = StagedFile(name = "0123456789abcdef-1-1.zip", size = 10, sha256Hex = null)
        val requests = List(2) { request() }.onEach(batches::arrived)
        requests.first().stagedFiles += staged
        batches.finishAll()
        assertEquals(listOf(staged), deletedStaging)
        assertTrue(requests.all { it.settled.isCompleted })
        assertFalse(isMarked)
        process.cancel()
        assertEquals(0, cutOffsToldBy(startProcess().first))
    }

    @Test
    fun `an exit returns only once the cleared mark is written - whoever cleared it`() = runTest {
        storedPreferences.writeDuration = 10.milliseconds
        val (batches, _) = startProcess()
        batches.arrived(request().apply { stagedFiles += StagedFile(name = "0123456789abcdef-1-1.zip", size = 10, sha256Hex = null) })
        advanceTimeBy(1.seconds)
        assertTrue(storedPreferences.written.isImportUnfinished)
        batches.finishAll()
        assertFalse(storedPreferences.written.isImportUnfinished)
    }
}
