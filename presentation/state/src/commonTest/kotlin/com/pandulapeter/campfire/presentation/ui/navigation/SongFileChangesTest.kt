/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.navigation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class SongFileChangesTest {

    @Test
    fun `a pager follows a renamed song in place and stays on its page`() {
        val pager = CampfireDestination.SongDetails(songFileNames = listOf("a.cho", "b.cho", "c.cho"), setlistFileName = null, initialIndex = 0)
        val renamed = pager.followingSongRename(from = "b.cho", to = "d.cho") as CampfireDestination.SongDetails
        assertEquals(listOf("a.cho", "d.cho", "c.cho"), renamed.songFileNames)
        assertEquals(1, renamed.initialIndex)
        assertEquals(pager.id, renamed.id)
    }

    @Test
    fun `a setlist pager already naming the new file names the song once`() {
        val pager = CampfireDestination.SongDetails(songFileNames = listOf("a.cho", "b.cho", "d.cho"), setlistFileName = "set.setlist.json", initialIndex = 2)
        val renamed = pager.followingSongRename(from = "b.cho", to = "d.cho") as CampfireDestination.SongDetails
        assertEquals(listOf("a.cho", "d.cho"), renamed.songFileNames)
        assertEquals(1, renamed.initialIndex)
        assertEquals("set.setlist.json", renamed.setlistFileName)
    }

    @Test
    fun `a pager follows its renamed setlist in place and no other screen does`() {
        val pager = CampfireDestination.SongDetails(songFileNames = listOf("a.cho", "b.cho"), setlistFileName = "set.setlist.json", initialIndex = 1)
        assertEquals(pager.copy(setlistFileName = "gig.setlist.json"), pager.followingSetlistRename(from = "set.setlist.json", to = "gig.setlist.json"))
        listOf(pager, pager.copy(setlistFileName = null), CampfireDestination.SongEditor("a.cho"), CampfireDestination.Setlists).forEach {
            assertSame(it, it.followingSetlistRename(from = "other.setlist.json", to = "gig.setlist.json"))
        }
    }

    @Test
    fun `an editor follows a renamed song however often and stays the same editor`() {
        val editor = CampfireDestination.SongEditor(fileName = "b.cho", shouldStartInsideFirstSection = true)
        val renamed = editor.followingSongRename(from = "b.cho", to = "d.cho").followingSongRename(from = "d.cho", to = "e.cho")
        assertEquals("e.cho", (renamed as CampfireDestination.SongEditor).fileName)
        assertTrue(renamed.shouldStartInsideFirstSection)
        assertEquals(editor.contentKey, renamed.contentKey)
    }

    @Test
    fun `an editor of the song that has a renamed song’s old name is not taken for that song’s`() {
        val renamed = CampfireDestination.SongEditor(fileName = "b.cho").followingSongRename(from = "b.cho", to = "d.cho") as CampfireDestination.SongEditor
        val other = CampfireDestination.SongEditor(fileName = "b.cho", startLine = 3)
        val pushed = other.keyedApartFrom(listOf(renamed))
        assertEquals(other, pushed.copy(entryKey = null))
        assertNotEquals(renamed.contentKey, pushed.contentKey)
        assertSame(other, other.keyedApartFrom(emptyList()))
    }

    @Test
    fun `a destination that does not name the renamed song is left as it is`() {
        listOf(
            CampfireDestination.Songs,
            CampfireDestination.ImportReport,
            CampfireDestination.SongEditor(fileName = "a.cho"),
            CampfireDestination.SongDetails(songFileNames = listOf("a.cho"), setlistFileName = null, initialIndex = 0),
        ).forEach { destination ->
            assertSame(destination, destination.followingSongRename(from = "b.cho", to = "d.cho"))
        }
    }

    @Test
    fun `the screens showing a deleted song are the editor on it and every pager through it`() {
        assertTrue(CampfireDestination.SongEditor(fileName = "b.cho").isShowingSong("b.cho"))
        assertTrue(CampfireDestination.SongDetails(songFileNames = listOf("a.cho", "b.cho"), setlistFileName = "set.setlist.json", initialIndex = 0).isShowingSong("b.cho"))
        assertFalse(CampfireDestination.SongEditor(fileName = "a.cho").isShowingSong("b.cho"))
        assertFalse(CampfireDestination.Songs.isShowingSong("b.cho"))
        assertFalse(null.isShowingSong("b.cho"))
    }

    @Test
    fun `a new song’s first save puts its details screen under its editor which keeps its key`() {
        val editor = CampfireDestination.SongEditor.newSong()
        val stack = mutableListOf(CampfireDestination.Songs, editor)
        assertTrue(stack.followNewSongCreated("song.cho"))
        val details = stack[1] as CampfireDestination.SongDetails
        assertEquals(listOf("song.cho"), details.songFileNames)
        assertEquals(editor.copy(fileName = "song.cho"), stack.last())
        assertEquals(editor.contentKey, stack.last().contentKey)
    }

    @Test
    fun `a stack with no new song’s editor is left as it is`() {
        val stack = mutableListOf<CampfireDestination>(CampfireDestination.Songs, CampfireDestination.SongEditor(fileName = "a.cho"))
        assertFalse(stack.followNewSongCreated("song.cho"))
        assertEquals(listOf(CampfireDestination.Songs, CampfireDestination.SongEditor(fileName = "a.cho")), stack)
    }
}
