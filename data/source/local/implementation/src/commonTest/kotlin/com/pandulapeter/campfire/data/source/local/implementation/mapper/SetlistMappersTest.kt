/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.mapper

import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.source.local.implementation.model.SetlistDocument
import com.pandulapeter.campfire.data.source.local.implementation.model.SetlistDocumentFormat
import com.pandulapeter.campfire.data.source.local.implementation.model.SetlistSongDocument
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * A setlist file is the one thing the user can hand-edit into a shape the screens cannot draw: the rows and the
 * pages are keyed by the song's file name, so a song named twice has to be read as named once, and a date that is
 * not one has to be read as no date, which gives the setlist the day it is read on, rather than as a file that cannot
 * be read.
 */
internal class SetlistMappersTest {

    @Test
    fun `a song named twice is read once with its first transposition`() {
        val document = SetlistDocument(
            title = "Summer",
            songs = listOf(
                SetlistSongDocument(file = "a.cho", transposition = 2, unknownFields = JsonObject(mapOf("note" to JsonPrimitive("x")))),
                SetlistSongDocument(file = ""),
                SetlistSongDocument(file = "b.cho"),
                SetlistSongDocument(file = "a.cho", transposition = -1),
            ),
        )
        assertEquals(
            expected = listOf(
                Setlist.Entry(songFileName = "a.cho", transposition = 2, unknownFields = """{"note":"x"}"""),
                Setlist.Entry(songFileName = "b.cho"),
            ),
            actual = document.toModel("summer.setlist.json", size = 0, undatedDay = DAY).entries,
        )
    }

    @Test
    fun `a song named twice is written once`() {
        val setlist = Setlist(
            fileName = "summer.setlist.json",
            title = "Summer",
            description = "",
            date = LocalDate(2026, 1, 1),
            isArchived = false,
            entries = listOf(
                Setlist.Entry(songFileName = "a.cho", transposition = 2),
                Setlist.Entry(songFileName = "a.cho"),
            ),
            size = 0L,
        )
        assertEquals(
            expected = listOf(SetlistSongDocument(file = "a.cho", transposition = 2)),
            actual = setlist.toDocument().songs,
        )
    }

    @Test
    fun `the date is written as an ISO date and read back`() {
        val setlist = SetlistDocument(title = "Summer", date = "2026-09-28").toModel("summer.setlist.json", size = 0, undatedDay = DAY)

        assertEquals(LocalDate(2026, 9, 28), setlist.date)
        assertEquals("2026-09-28", setlist.toDocument().date)
    }

    @Test
    fun `the countdown is written only where it is shown`() {
        val setlist = SetlistDocumentFormat.decode("""{"title":"Summer","isCountdownShown":true}""").toModel("summer.setlist.json", size = 0, undatedDay = DAY)

        assertTrue(setlist.isCountdownShown)
        assertTrue("isCountdownShown" in SetlistDocumentFormat.encode(setlist.toDocument()))
        assertFalse("isCountdownShown" in SetlistDocumentFormat.encode(setlist.copy(isCountdownShown = false).toDocument()))
    }

    @Test
    fun `a date that is not one is no date and the setlist gets the day it is handed`() {
        (listOf("next friday", "2026-02-30", "", "2026-13-01T10:00", "T", "--02-30", "--13-01", "--12-24T10:00", "-12-24", "--1-1") + null).forEach { text ->
            val document = SetlistDocument(title = "Summer", date = text)

            assertFalse(document.isDated)
            assertEquals(DAY, document.toModel("summer.setlist.json", size = 0, undatedDay = DAY).date)
        }
        assertTrue(SetlistDocument(title = "Summer", date = "2026-09-28").isDated)
    }

    @Test
    fun `the day of a date written with a time is the setlists day`() = listOf("2026-10-06T20:00:00", " 2026-10-06T20:00Z ").forEach { text ->
        val document = SetlistDocument(title = "Summer", date = text)

        assertTrue(document.isDated)
        assertEquals(LocalDate(2026, 10, 6), document.toModel("summer.setlist.json", size = 0, undatedDay = DAY).date)
    }

    @Test
    fun `a date without a year is the first such day from the day the setlist is read on`() {
        listOf(
            LocalDate(2026, 12, 18) to LocalDate(2026, 12, 24),
            LocalDate(2026, 12, 24) to LocalDate(2026, 12, 24),
            LocalDate(2026, 12, 25) to LocalDate(2027, 12, 24),
            LocalDate(2027, 1, 1) to LocalDate(2027, 12, 24),
        ).forEach { (today, expected) ->
            val document = SetlistDocument(title = "Christmas", date = " --12-24 ")

            assertTrue(document.isDated)
            val setlist = document.toModel("christmas.setlist.json", size = 0, undatedDay = today)
            assertEquals(expected, setlist.date)
            assertEquals(expected.toString(), setlist.toDocument().date)
        }
    }

    @Test
    fun `February 29 without a year waits for a leap year`() {
        val document = SetlistDocument(title = "Leap", date = "--02-29")

        assertTrue(document.isDated)
        assertEquals(LocalDate(2028, 2, 29), document.toModel("leap.setlist.json", size = 0, undatedDay = LocalDate(2026, 12, 18)).date)
        assertEquals(LocalDate(2104, 2, 29), document.toModel("leap.setlist.json", size = 0, undatedDay = LocalDate(2096, 3, 1)).date)
    }

    private companion object {
        val DAY = LocalDate(2025, 5, 5)
    }
}
