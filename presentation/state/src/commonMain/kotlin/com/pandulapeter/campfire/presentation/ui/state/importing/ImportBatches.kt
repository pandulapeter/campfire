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

import com.pandulapeter.campfire.domain.api.importing.DeleteImportStagingUseCase
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Every batch the import has been handed and is not done with, and what each still owes: its content handed over to
 * somewhere safe ([handedOver]), and its place in the queue given up ([finished]). What would be lost were the process to
 * end is known from that alone, and kept in step with [mark].
 *
 * A batch is at risk until its content is handed over, unless whoever sent it still holds it
 * ([ImportRequest.isHeldBySender]) or the user has been shown what it came to ([outcomeShown]): a failure has already said
 * that nothing was imported.
 */
internal class ImportBatches(
    private val scope: CoroutineScope,
    private val deleteStaging: DeleteImportStagingUseCase,
    private val mark: UnfinishedImportMark,
) {

    private val unfinished = mutableSetOf<ImportRequest>()

    /** How many batches have arrived and are not yet [finished]. */
    val count = MutableStateFlow(0)

    /** Whether an import was cut off, by the last process ending or with its view model, and nobody has said so yet. */
    private val isCutOff = MutableStateFlow(false)

    /** What [mark] is to say. */
    private val isMarked = MutableStateFlow(false)

    /** Held for every write of [mark], see [writeMark]. */
    private val markWriting = Mutex()

    /** The deletions [finished] started, which [finishAll] waits for. */
    private val stagingDeletions = mutableListOf<Job>()

    fun arrived(request: ImportRequest) {
        unfinished += request
        update()
    }

    /** The content of [request] is safe: written, in the editor's draft, or dropped with the user's knowledge. */
    fun handedOver(request: ImportRequest) {
        request.settled.complete(Unit)
        update()
    }

    /** The user is looking at what [requests] came to, whether or not Try again can still read them. */
    fun outcomeShown(requests: List<ImportRequest>) {
        requests.forEach { it.isOutcomeShown = true }
        update()
    }

    /** [request] is read, for the first time or again, so any outcome shown of it is past. */
    fun reading(request: ImportRequest) {
        request.isOutcomeShown = false
        update()
    }

    /**
     * The queue is done with [request]: it is no longer counted, and one still at risk is cut off. What it staged is
     * deleted, on [scope] so that no view model leaving takes the deletion with it: imported, cancelled, or failed and
     * dismissed, nothing staged outlives its batch in this process.
     */
    fun finished(request: ImportRequest) {
        if (unfinished.remove(request) && request.isAtRisk) isCutOff.value = true
        update()
        // A batch let go of before its preparation took its files holds them still: archives being received, and ones
        // already staged.
        val arrived = (request.source as? ImportSource.Files)?.files.orEmpty()
        val receptions = arrived.mapNotNull { it.receiving }
        request.stagedFiles += arrived.mapNotNull { it.staged }
        stagingDeletions.removeAll { it.isCompleted }
        if (receptions.isNotEmpty()) stagingDeletions += scope.launch { receptions.asReversed().forEach { it.discard() } }
        if (request.stagedFiles.isNotEmpty()) {
            val staged = request.stagedFiles.toList()
            request.stagedFiles.clear()
            stagingDeletions += scope.launch { deleteStaging(staged) }
        }
    }

    /** Drops every batch on purpose, as the process ends right after: returns once the staging is deleted and the cleared [mark] stored. */
    suspend fun finishAll() {
        unfinished.toList().forEach { request ->
            handedOver(request)
            finished(request)
        }
        stagingDeletions.toList().joinAll()
        writeMark()
    }

    /** Suspends until an import has been cut off, and answers each one once: whoever waits is to say so. */
    suspend fun awaitCutOff() {
        isCutOff.first { it }
        isCutOff.value = false
        update()
    }

    /**
     * Brings [mark] in line with [isMarked], one write at a time: the preferences publish a change before they store it, so
     * [finishAll] finding the mark cleared by the write under way would otherwise return, and the process end, before the
     * storage has it.
     */
    private suspend fun writeMark() = markWriting.withLock { mark.set(isMarked.value) }

    private fun update() {
        count.value = unfinished.size
        isMarked.value = isCutOff.value || unfinished.any { it.isAtRisk }
    }

    init {
        scope.launch {
            // Read before the first write over it.
            if (mark.isSet()) isCutOff.value = true
            update()
            isMarked.collect { writeMark() }
        }
    }
}

/**
 * Says, once each, that an import was cut off by the last process ending, or went with a view model. The import screen is
 * never restored, and its plan is far too large to be saved, so this is all the user hears of it.
 */
internal suspend fun ImportBatches.reportCutOffs(messageSink: MessageSink) {
    while (true) {
        awaitCutOff()
        println("Import: the last one was cut off by the app closing")
        messageSink.sendMessage(Message.ImportInterrupted)
    }
}
