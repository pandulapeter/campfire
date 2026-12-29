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

/** An exception nobody caught, as the crash marker of the process it ended names it. */
internal data class NotedException(val processId: Long, val time: Long) {

    fun encoded() = "$processId $time"

    companion object {
        /** Null for a marker that names none: one left for a system's record, or by a version that wrote nothing into it. */
        fun decoded(text: String): NotedException? {
            val parts = text.trim().split(' ')
            return NotedException(
                processId = parts.getOrNull(0)?.toLongOrNull() ?: return null,
                time = parts.getOrNull(1)?.toLongOrNull() ?: return null,
            )
        }
    }
}

/**
 * What is remembered between starts of the system's records, as a few lines of text beside the log.
 *
 * @property seenIds The records written into the log already.
 * @property exceptions The last exceptions the crash marker told of. The system's own record of one can come some time after
 *   the next start (iOS), when the offer the marker made may have been answered already.
 * @property processId The process that wrote the notes last.
 */
internal data class ExitNotes(
    val seenIds: List<String> = emptyList(),
    val exceptions: List<NotedException> = emptyList(),
    val processId: Long? = null,
) {

    /** The process comes last, so that notes only a part of which was written, on a full disk, name none. */
    fun encoded() = buildString {
        exceptions.forEach { appendLine("$EXCEPTION${it.encoded()}") }
        seenIds.forEach { appendLine("$SEEN$it") }
        processId?.let { appendLine("$PROCESS$it") }
    }

    /** The notes with [exception] waiting for its record. */
    fun with(exception: NotedException) = copy(exceptions = (exceptions + exception).takeLast(MAX_EXCEPTIONS))

    companion object {
        private const val PROCESS = "process "
        private const val EXCEPTION = "exception "
        private const val SEEN = "seen "
        private const val MAX_EXCEPTIONS = 8

        fun decoded(text: String): ExitNotes {
            val lines = text.lines()
            fun values(prefix: String) = lines.filter { it.startsWith(prefix) }.map { it.removePrefix(prefix) }
            return ExitNotes(
                seenIds = values(SEEN),
                exceptions = values(EXCEPTION).mapNotNull(NotedException::decoded),
                processId = values(PROCESS).firstOrNull()?.toLongOrNull(),
            )
        }
    }
}

/**
 * @property texts What goes into the log, oldest first.
 * @property isCrash Whether sending the log is to be offered.
 */
internal class TakenExits(val notes: ExitNotes, val texts: List<String>, val isCrash: Boolean)

/**
 * Takes the records of [records] that are new. Whatever is new is written down, but at most [MAX_WRITTEN] of them, the last
 * ones, and only the last [MAX_DETAILED] with their details, cut to [MAX_DETAILS_LENGTH], so that a start never pushes the
 * lines before a crash out of the log. An exception's own record is written, and asks nothing: the marker did.
 */
internal fun ExitNotes.take(records: List<ExitRecord>): TakenExits {
    val seen = seenIds.toMutableSet()
    val new = records.sortedBy { it.time }.filter { seen.add(it.id) }
    val waiting = exceptions.toMutableList()
    var isCrash = false
    new.forEach { record ->
        val exception = waiting.firstOrNull(record::isOf)
        when {
            exception == null -> if (record.isCrash) isCrash = true
            // Android records an exception as it is thrown and again as the process ends, so one that names its process stays.
            record.processId == null -> waiting -= exception
        }
    }
    val detailed = new.takeLast(MAX_DETAILED)
    return TakenExits(
        notes = copy(seenIds = (seenIds + new.map { it.id }).takeLast(MAX_SEEN), exceptions = waiting),
        texts = new.takeLast(MAX_WRITTEN).map { record ->
            val details = if (record in detailed) record.details().trim() else ""
            listOf(record.headline.replace('\n', ' ').cutTo(MAX_HEADLINE_LENGTH), details.cutTo(MAX_DETAILS_LENGTH))
                .filter { it.isNotEmpty() }
                .joinToString("\n")
        },
        isCrash = isCrash,
    )
}

/**
 * A process id is used again in time, hence the day; and the system's time for the record can be a little before the
 * exception's, rounded or of another clock, hence the hour.
 */
private fun ExitRecord.isOf(exception: NotedException) = mayBeException &&
    (processId == null || processId == exception.processId) &&
    exception.time in time - DAY_IN_MILLISECONDS..time + HOUR_IN_MILLISECONDS

private fun String.cutTo(length: Int) = if (this.length <= length) this else take(length) + " (cut)"

internal const val MAX_WRITTEN = 16
internal const val MAX_DETAILED = 4
internal const val MAX_DETAILS_LENGTH = 6_000
internal const val MAX_HEADLINE_LENGTH = 500

/** More than either system hands over at once, or one forgotten here would be new at every start. */
private const val MAX_SEEN = 256
private const val HOUR_IN_MILLISECONDS = 60 * 60 * 1000L
private const val DAY_IN_MILLISECONDS = 24 * HOUR_IN_MILLISECONDS
