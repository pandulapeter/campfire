/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.widget

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RenamedSetlistsTest {

    private fun setlist(name: String, songs: List<String>, date: String = "2026-11-24") = WidgetSnapshot.Setlist(
        fileName = "$name.setlist.json",
        title = name,
        date = date,
        formattedDate = "",
        isArchived = false,
        songFileNames = songs.map { "$it.cho" },
        link = "campfire://setlist/$name",
    )

    private fun snapshot(vararg setlists: WidgetSnapshot.Setlist) = WidgetSnapshot(
        songs = listOf("a", "b").map { WidgetSnapshot.Song(fileName = "$it.cho", title = it, artist = "", link = "campfire://song/$it") },
        setlists = setlists.toList(),
        areSongsEnabled = true,
        areSetlistsEnabled = true,
        homeLink = "campfire://",
        setlistsLink = "campfire://setlists",
        strings = WidgetTestStrings.strings,
    )

    /** What a widget pinned to [name] shows after each of these snapshots replaced the one before it. */
    private fun List<WidgetSnapshot>.pinned(name: String) = reduce { previous, next -> next.withRenamesSince(previous) }.pinnedSetlist("$name.setlist.json")?.title

    private val songs = listOf("a", "b")

    @Test
    fun `a pinned setlist is found under its new title and day`() =
        assertEquals("new", listOf(snapshot(setlist("old", songs)), snapshot(setlist("new", songs, date = "2026-12-01"))).pinned("old"))

    @Test
    fun `an empty setlist is found under its new title`() = assertEquals(
        "new",
        listOf(snapshot(setlist("old", emptyList()), setlist("other", songs)), snapshot(setlist("new", emptyList()), setlist("other", songs))).pinned("old"),
    )

    @Test
    fun `a setlist renamed twice is found from each name it had`() {
        val snapshots = listOf("first", "second", "third").map { snapshot(setlist(it, songs)) }
        assertEquals("third", snapshots.pinned("first"))
        assertEquals("third", snapshots.pinned("second"))
    }

    @Test
    fun `a setlist renamed back is itself again`() =
        assertEquals("first", listOf("first", "second", "first").map { snapshot(setlist(it, songs)) }.pinned("first"))

    @Test
    fun `a deleted setlist is gone`() {
        assertNull(listOf(snapshot(setlist("old", songs), setlist("other", listOf("a"))), snapshot(setlist("other", listOf("a")))).pinned("old"))
        assertNull(listOf(snapshot(setlist("old", songs)), snapshot(setlist("unlike", listOf("b")))).pinned("old"))
    }

    @Test
    fun `a like setlist that was there before does not take a deleted one’s place`() =
        assertNull(listOf(snapshot(setlist("old", songs), setlist("copy", songs)), snapshot(setlist("copy", songs))).pinned("old"))

    @Test
    fun `none is guessed where more than one could be it`() {
        assertNull(listOf(snapshot(setlist("old", songs)), snapshot(setlist("one", songs), setlist("two", songs))).pinned("old"))
        assertNull(listOf(snapshot(setlist("old", songs), setlist("older", songs)), snapshot(setlist("one", songs))).pinned("old"))
    }

    @Test
    fun `a renamed setlist deleted and restored is found again`() {
        val renamed = listOf(snapshot(setlist("old", songs)), snapshot(setlist("new", songs)), snapshot())
        assertNull(renamed.pinned("old"))
        assertEquals("new", (renamed + snapshot(setlist("new", songs))).pinned("old"))
    }

    @Test
    fun `a new setlist under the former name is the one shown`() {
        val snapshots = listOf(snapshot(setlist("old", songs)), snapshot(setlist("new", songs)), snapshot(setlist("new", songs), setlist("old", listOf("b"))))
        assertEquals("old", snapshots.pinned("old"))
    }

    @Test
    fun `an emptied library forgets the renames`() {
        val renamed = listOf(snapshot(setlist("old", songs)), snapshot(setlist("new", songs))).reduce { previous, next -> next.withRenamesSince(previous) }
        assertEquals(emptyMap(), snapshot().copy(songs = emptyList()).withRenamesSince(renamed).renamedSetlists)
    }
}
