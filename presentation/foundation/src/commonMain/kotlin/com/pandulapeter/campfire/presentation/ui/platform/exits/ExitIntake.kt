/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform.exits

/**
 * Writes the system's records that are new into the log, and calls [onCrash] where one of them is to be offered to the
 * developer. One per process, built as the log is installed; calls must not overlap.
 *
 * Where there are no whole notes (an update from a version that kept none, a caches directory the system emptied, a write cut
 * short), what the system has by then is written down and asks nothing: it can be weeks old, or answered about already.
 *
 * @param exception What the crash marker found at this start names.
 * @param save Returns false where the notes could not be stored. Then nothing is offered, as every start would offer it again.
 */
internal class ExitIntake(
    storedNotes: String?,
    exception: NotedException?,
    processId: Long,
    private val save: (String) -> Boolean,
    private val write: (String) -> Unit,
    private val onCrash: () -> Unit,
) {
    private val previousNotes = ExitNotes.decoded(storedNotes.orEmpty())

    /** The process before this one, null where none left whole notes. */
    val previousProcessId = previousNotes.processId

    private var notes = previousNotes.copy(processId = processId).let { if (exception == null) it else it.with(exception) }

    /** False until the first records of a start without notes have been taken. */
    private var mayAsk = save(notes.encoded()) && previousProcessId != null

    fun take(records: List<ExitRecord>) {
        val taken = notes.take(records)
        val isAsking = taken.isCrash && mayAsk
        mayAsk = true
        if (taken.texts.isEmpty()) return
        notes = taken.notes
        // Before anything is written, so that a record that ends the process as it is read is not read at every start.
        val isSaved = save(notes.encoded())
        taken.texts.forEach { write("The system's record: $it") }
        if (isAsking && isSaved) onCrash()
    }
}
