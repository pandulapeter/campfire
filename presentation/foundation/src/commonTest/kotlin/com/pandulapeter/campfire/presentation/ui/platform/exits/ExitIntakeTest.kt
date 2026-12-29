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

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Starts of the app over what the system recorded of the ones before. */
class ExitIntakeTest {
    private var stored: String? = ExitNotes(processId = 0).encoded()
    private val written = mutableListOf<String>()
    private var offers = 0
    private var canSave = true

    /** The step that throws an error, as each does where there is no memory left. */
    private var failing: String? = null

    private fun failAt(step: String) {
        if (step == failing) throw Error("no memory for $step")
    }

    private fun ExitIntake.take(records: List<ExitRecord>) = take {
        failAt("records")
        records
    }

    private fun start(exception: NotedException? = null, processId: Long = 1) = ExitIntake(
        storedNotes = stored,
        exception = exception,
        processId = processId,
        save = { text ->
            failAt("save")
            canSave.also { if (it) stored = text }
        },
        write = { text ->
            failAt("write")
            written += text
        },
        onCrash = {
            failAt("offer")
            offers++
        },
    )

    private fun record(
        id: String,
        isCrash: Boolean = true,
        processId: Long? = 7,
        time: Long = DAY,
        mayBeException: Boolean = false,
        details: () -> String = { "" },
    ) = ExitRecord(id, isCrash, processId, time, mayBeException, headline = "headline of $id", details)

    @Test
    fun `a record is written once however often the system hands it over`() {
        start().take(listOf(record("a")))
        start().take(listOf(record("a"), record("b", isCrash = false)))
        assertEquals(1, written.count { "headline of a" in it })
        assertEquals(1, written.count { "headline of b" in it })
        assertEquals(1, offers)
    }

    @Test
    fun `an end that is no crash is written and offers nothing`() {
        start().take(listOf(record("a", isCrash = false)))
        assertEquals(1, written.size)
        assertEquals(0, offers)
    }

    @Test
    fun `several crashes found at one start are one offer`() {
        start().take(listOf(record("a"), record("b")))
        assertEquals(1, offers)
    }

    @Test
    fun `the record of an exception the marker told of is written and offers nothing more`() {
        start(exception = NotedException(processId = 7, time = DAY - 50)).take(listOf(record("a", mayBeException = true)))
        assertEquals(1, written.size)
        assertEquals(0, offers)
    }

    @Test
    fun `the record of an exception that comes only at a later start offers nothing more`() {
        start(exception = NotedException(processId = 7, time = DAY - 50)).take(emptyList())
        start().take(listOf(record("a", processId = null, mayBeException = true)))
        assertEquals(0, offers)
    }

    @Test
    fun `an exception answers for one record alone where the records name no process`() {
        start(exception = NotedException(processId = 7, time = DAY - 50))
            .take(listOf("a", "b").map { record(it, processId = null, mayBeException = true) })
        assertEquals(1, offers)
    }

    /** Android records an exception as it is thrown, and once more as the process ends, after its dialog is answered. */
    @Test
    fun `an exception answers for every record of the process it ended`() {
        val records = listOf(record("a", mayBeException = true), record("b", time = DAY + 60_000, mayBeException = true))
        start(exception = NotedException(processId = 7, time = DAY - 50)).take(records)
        assertEquals(0, offers)
    }

    @Test
    fun `a crash of another process or in native code is offered beside an exception`() {
        start(exception = NotedException(processId = 8, time = DAY - 50)).take(listOf(record("a", mayBeException = true)))
        assertEquals(1, offers)
        start(exception = NotedException(processId = 7, time = DAY - 50)).take(listOf(record("b")))
        assertEquals(2, offers)
    }

    @Test
    fun `what the system has before there are notes is written and offers nothing`() {
        stored = null
        val intake = start()
        intake.take(listOf(record("old")))
        assertEquals(1, written.size)
        assertEquals(0, offers)
        intake.take(listOf(record("new")))
        assertEquals(1, offers)
    }

    @Test
    fun `notes cut short anywhere ask about nothing answered before`() {
        start().take(listOf(record("a")))
        val whole = stored.orEmpty()
        listOf(0, 3, whole.indexOf('\n') + 1).forEach { length ->
            stored = whole.take(length)
            start().take(listOf(record("a")))
        }
        assertEquals(1, offers)
    }

    @Test
    fun `an error at any step ends no start and is met by one start at most`() {
        listOf("records", "save", "details", "write", "offer").forEach { step ->
            stored = ExitNotes(processId = 0).encoded()
            offers = 0
            var detailsRead = 0
            val records = listOf("a", "b").map {
                record(
                    it,
                    details = {
                        detailsRead++
                        failAt("details")
                        "details of $it"
                    },
                )
            }
            failing = step
            start().take(records)
            val readWhileFailing = detailsRead
            failing = null
            start().take(records)
            start().take(records)
            assertEquals(if (step == "offer") 0 else 1, offers, step)
            assertEquals(if (step == "save") 4 else 2, detailsRead, step)
            assertEquals(if (step == "records") 0 else 2, readWhileFailing, step)
        }
    }

    @Test
    fun `the notes are stored before any details are read`() {
        var isNoted = false
        start().take(listOf(record("a", details = { "".also { isNoted = "seen a" in stored.orEmpty() } })))
        assertTrue(isNoted)
    }

    @Test
    fun `nothing is offered where that it was cannot be remembered`() {
        canSave = false
        start().take(listOf(record("a")))
        assertEquals(1, written.size)
        assertEquals(0, offers)
    }

    @Test
    fun `however many and long the records are the log keeps most of its room`() {
        start().take((0L..<200L).map { record("$it", time = DAY + it, details = { "x".repeat(100_000) }) })
        assertTrue(written.sumOf { it.length } < 32 * 1024)
        assertTrue("headline of 199" in written.last())
        written.clear()
        start().take((0L..<200L).map { record("$it", time = DAY + it) })
        assertEquals(emptyList(), written)
    }

    @Test
    fun `the notes name the process before this one`() {
        start(processId = 41)
        assertEquals(41, start(processId = 42).previousProcessId)
    }

    @Test
    fun `a marker that names no exception is read as none`() {
        listOf("", "\n", "7", "x y").forEach { assertEquals(null, NotedException.decoded(it)) }
        assertEquals(NotedException(7, 9), NotedException.decoded(NotedException(7, 9).encoded()))
    }

    /** Crashes and ends in any order, whose records come at the next start or any later one, some handed over repeatedly. */
    @Test
    fun `every crash is written once and offered once in whatever order the system tells of it`() {
        repeat(300) { seed ->
            val random = Random(seed)
            stored = ExitNotes(processId = 0).encoded()
            written.clear()
            offers = 0
            val known = mutableListOf<ExitRecord>()
            var late = listOf<ExitRecord>()
            repeat(12) { run ->
                val kind = random.nextInt(3)
                val time = DAY + run * 60_000L
                known += late
                val ended = record("$run", isCrash = kind != 0, processId = run.toLong(), time = time, mayBeException = kind == 1)
                late = if (random.nextBoolean()) listOf(ended) else emptyList<ExitRecord>().also { known += ended }
                val offersBefore = offers
                val fresh = known.filter { "headline of ${it.id}" !in written.joinToString("\n") }
                start(exception = if (kind == 1) NotedException(run.toLong(), time - 20) else null).take(known.takeLast(16))
                assertEquals(if (fresh.any { it.isCrash && !it.mayBeException }) 1 else 0, offers - offersBefore, "seed $seed, start $run")
            }
            assertEquals(written.size, written.toSet().size, "seed $seed")
            assertEquals(known.size, written.size, "seed $seed")
        }
        assertFalse(written.isEmpty())
    }

    private companion object {
        const val DAY = 24 * 60 * 60 * 1000L
    }
}
