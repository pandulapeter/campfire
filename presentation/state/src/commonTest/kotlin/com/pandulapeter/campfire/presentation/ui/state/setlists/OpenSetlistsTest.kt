/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.setlists

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.Snapshot
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class OpenSetlistsTest {

    private val gig = setlist("gig", "a.cho", "b.cho")
    private val other = setlist("other", "c.cho")
    private val known = MutableStateFlow(listOf(gig, other))
    private val backStack = mutableStateListOf<CampfireDestination>(CampfireDestination.Setlists)
    private val dialogs = MutableStateFlow(emptyList<DialogType>())
    private val openSetlists = OpenSetlists(known = known, backStack = backStack, dialogs = dialogs)
    private val renames = mutableListOf<Pair<String, String>>()
    private val gone = mutableListOf<String>()

    @Test
    fun `an open setlist renamed elsewhere is followed whichever half of the rename arrives first and however often`() = runTest {
        val renamed = setlist("big gig", "a.cho", "b.cho")
        val again = setlist("last gig", "a.cho", "b.cho")
        listOf(
            listOf(listOf(renamed, other)),
            listOf(listOf(other), listOf(renamed, other)),
            listOf(listOf(gig, renamed, other), listOf(renamed, other)),
        ).forEach { arrivals ->
            open()
            arrivals.forEach { arrive(it) }
            assertEquals(listOf(gig.fileName to renamed.fileName), renames)
            follow(renamed)
            arrive(listOf(other))
            arrive(listOf(other, again))
            assertEquals(listOf(gig.fileName to renamed.fileName, renamed.fileName to again.fileName), renames)
        }
    }

    @Test
    fun `a library read again and a setlist restored are taken for no rename`() = runTest {
        open()
        arrive(emptyList())
        arrive(listOf(gig, other))
        // Not open, so nothing follows it, and it is no more the only one gone with its songs.
        arrive(listOf(gig, setlist("other renamed", "c.cho")))
        assertEquals(emptyList(), renames)
    }

    @Test
    fun `an open setlist gone beside two that appeared with its songs is followed to neither`() = runTest {
        open()
        arrive(listOf(setlist("one", "a.cho", "b.cho"), setlist("two", "a.cho", "b.cho"), other))
        assertEquals(emptyList(), renames)
    }

    @Test
    fun `a copy played in other keys is no rename of the open setlist deleted after it was made`() = runTest {
        open()
        val copy = setlist("saturday", "a.cho", "b.cho", transposition = 4)
        arrive(listOf(gig, copy, other))
        arrive(listOf(copy, other))
        assertEquals(emptyList(), renames)
    }

    @Test
    fun `the setlist of an open dialog is followed too and told gone only once the library had it`() = runTest {
        start()
        val created = setlist("new")
        dialogs.value = listOf(DialogType.SongPicker(created))
        settle()
        assertEquals(emptyList(), gone, "Not in the library yet.")
        arrive(listOf(gig, other, created))
        arrive(listOf(gig, other, setlist("another without songs")))
        assertEquals(emptyList(), renames)
        assertEquals(listOf(created.fileName), gone)

        gone.clear()
        dialogs.value = listOf(DialogType.EditSetlist(gig))
        settle()
        val renamed = setlist("big gig", "a.cho", "b.cho")
        arrive(listOf(renamed, other))
        assertEquals(listOf(gig.fileName to renamed.fileName), renames)
        assertEquals(emptyList(), gone)
    }

    private fun TestScope.start() = openSetlists.start(backgroundScope, onRenamed = { from, to -> renames += from to to }, onGone = { gone += it }).also { settle() }

    /** A song opened from [gig], in a library that has it. */
    private fun TestScope.open() {
        renames.clear()
        close()
        arrive(listOf(gig, other))
        if (watching == null) watching = start()
        settle()
        backStack += CampfireDestination.SongDetails(songFileNames = gig.entries.map { it.songFileName }, setlistFileName = gig.fileName, initialIndex = 0)
        settle()
    }

    private var watching: Job? = null

    /** The open song named after the setlist [renamed], as the view model does once it is told. */
    private fun TestScope.follow(renamed: Setlist) {
        backStack[backStack.lastIndex] = (backStack.last() as CampfireDestination.SongDetails).copy(setlistFileName = renamed.fileName)
        settle()
    }

    private fun TestScope.close() {
        while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
        settle()
    }

    private fun TestScope.arrive(setlists: List<Setlist>) {
        known.value = setlists
        settle()
    }

    private fun TestScope.settle() {
        Snapshot.sendApplyNotifications()
        runCurrent()
    }

    private fun setlist(title: String, vararg songs: String, transposition: Int = 1) = Setlist(
        fileName = "$title.setlist.json",
        title = title,
        description = "",
        date = LocalDate(2026, 12, 31),
        isCountdownShown = false,
        isArchived = false,
        entries = songs.map { Setlist.Entry(songFileName = it, transposition = transposition) },
        size = 0,
    )
}
