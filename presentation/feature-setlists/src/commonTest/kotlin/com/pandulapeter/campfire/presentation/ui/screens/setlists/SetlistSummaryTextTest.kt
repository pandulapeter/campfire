/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.setlists

import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistWithSongs
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

class SetlistSummaryTextTest {

    @Test
    fun `a setlist with nothing to say about it has no summary`() {
        assertFalse(setlistWithSongs().hasSummary(isOpen = true))
        assertFalse(setlistWithSongs(description = "  ").hasSummary(isOpen = true))
        assertFalse(setlistWithSongs(missing = 2).hasSummary(isOpen = true))
        assertFalse(setlistWithSongs(durations = listOf(null, null)).hasSummary(isOpen = true))
    }

    @Test
    fun `a description - a countdown or a single song’s duration is a summary`() {
        assertTrue(setlistWithSongs(description = "For the encore").hasSummary(isOpen = true))
        assertTrue(setlistWithSongs(isCountdownShown = true).hasSummary(isOpen = true))
        assertTrue(setlistWithSongs(durations = listOf(null, 3.minutes), missing = 1).hasSummary(isOpen = true))
    }

    @Test
    fun `a folded setlist keeps its countdown and running time but not its description`() {
        assertFalse(setlistWithSongs(description = "For the encore").hasSummary(isOpen = false))
        assertTrue(setlistWithSongs(description = "For the encore", isCountdownShown = true).hasSummary(isOpen = false))
        assertTrue(setlistWithSongs(durations = listOf(3.minutes)).hasSummary(isOpen = false))
    }

    @Test
    fun `a song writing no duration adds its backing’s length to the running time`() {
        val setlist = setlistWithSongs(durations = listOf(3.minutes, null))
        val withBacking = setlist.copy(
            entries = setlist.entries.map { entry ->
                if (entry is SetlistWithSongs.Entry.Present && entry.song.duration == null) entry.copy(song = entry.song.copy(backingDuration = 2.minutes)) else entry
            },
        )
        assertEquals(SetlistTotalDuration(total = 5.minutes, isMinimum = false), withBacking.totalDuration)
        assertEquals(SetlistTotalDuration(total = 3.minutes, isMinimum = true), setlist.totalDuration)
    }

    @Test
    fun `breaks add their length to the running time and one without a length leaves it exact`() {
        val setlist = setlistWithSongs(durations = listOf(3.minutes, 4.minutes)).withBreaks(beforeSecond = listOf(20.minutes, null), closing = listOf(5.minutes))
        assertEquals(SetlistTotalDuration(total = 32.minutes, isMinimum = false), setlist.totalDuration)
    }

    @Test
    fun `breaks alone make no running time`() =
        assertNull(setlistWithSongs(durations = listOf(null, null)).withBreaks(beforeSecond = listOf(20.minutes)).totalDuration)

    @Test
    fun `each set is timed without the breaks around it`() {
        val setlist = setlistWithSongs(durations = listOf(3.minutes, 4.minutes, null)).withBreaks(beforeSecond = listOf(20.minutes))
        assertEquals(listOf(SetlistTotalDuration(3.minutes, isMinimum = false), SetlistTotalDuration(4.minutes, isMinimum = true)), setlist.setDurations)
    }

    @Test
    fun `a single set and a set of unknown length are not timed`() {
        assertEquals(emptyList(), setlistWithSongs(durations = listOf(3.minutes, 4.minutes)).withBreaks(closing = listOf(20.minutes)).setDurations)
        assertEquals(emptyList(), setlistWithSongs(durations = listOf(3.minutes, null)).withBreaks(beforeSecond = listOf(20.minutes)).setDurations)
    }

    private fun SetlistWithSongs.withBreaks(beforeSecond: List<Duration?> = emptyList(), closing: List<Duration?> = emptyList()) = copy(
        setlist = setlist.copy(
            entries = setlist.entries.mapIndexed { index, entry -> if (index == 1) entry.copy(breaks = beforeSecond.map { Setlist.Break(length = it) }) else entry },
            closingBreaks = closing.map { Setlist.Break(length = it) },
        ),
    )

    private fun setlistWithSongs(
        description: String = "",
        isCountdownShown: Boolean = false,
        durations: List<Duration?> = emptyList(),
        missing: Int = 0,
    ): SetlistWithSongs {
        val present = durations.mapIndexed { index, duration -> SetlistWithSongs.Entry.Present(index = index, song = song("$index.cho", duration)) }
        val absent = List(missing) { SetlistWithSongs.Entry.Missing(index = present.size + it, songFileName = "missing_$it.cho") }
        val entries = present + absent
        return SetlistWithSongs(
            setlist = Setlist(
                fileName = "summer.setlist.json",
                title = "Summer",
                description = description,
                date = LocalDate(2026, 1, 1),
                isCountdownShown = isCountdownShown,
                isArchived = false,
                entries = entries.map { Setlist.Entry(songFileName = it.songFileName) },
                size = 0,
            ),
            entries = entries,
        )
    }

    private fun song(fileName: String, duration: Duration?) = Song(
        fileName = fileName, title = fileName, artist = "", key = null, transpose = 0, tags = emptyList(), languages = emptyList(),
        coverArtUrl = null, hasChords = true, canUpdateFileName = false, lastModified = 0, size = 0, duration = duration,
    )
}
