/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.songs

import com.pandulapeter.campfire.data.model.setlist.Setlist
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Where an undone deletion puts the song in a setlist that may have changed since. */
class RestoredSetlistEntriesTest {

    private val before = listOf(Setlist.Entry("a.cho"), Setlist.Entry("x.cho", transposition = 2, tempo = 90, capo = 0, unknownFields = "{}"), Setlist.Entry("b.cho"))

    @Test
    fun `an unchanged setlist is as it was with the song’s own key and tempo and capo`() {
        assertEquals(before, entries("a", "b").restored())
    }

    @Test
    fun `a setlist put in another order has the song after the one it followed`() {
        assertEquals(listOf("c", "b", "a", "x"), names(entries("c", "b", "a").restored()))
    }

    @Test
    fun `a song whose predecessor is gone stands before the one that followed it`() {
        assertEquals(listOf("c", "x", "b"), names(entries("c", "b").restored()))
    }

    @Test
    fun `a setlist that held no other song has it at the end`() {
        val alone = before.filter { it.songFileName == "x.cho" }
        assertEquals(listOf("c", "x"), names(entries("c").withSongRestored(alone, fileName = "x.cho", restoredFileName = "x.cho")))
        assertEquals(listOf("x"), names(entries().withSongRestored(alone, fileName = "x.cho", restoredFileName = "x.cho")))
    }

    @Test
    fun `a setlist with none of the songs it held is another one the song has no place in`() {
        assertNull(entries("c", "d").restored())
    }

    @Test
    fun `a setlist whose songs were all deleted takes each of them back`() {
        assertEquals(listOf("x"), names(entries().restored()))
    }

    @Test
    fun `a setlist that holds the song again is left alone`() {
        assertEquals(entries("X", "a"), entries("X", "a").restored())
    }

    @Test
    fun `a song that came back under another name is named by it`() {
        assertEquals(listOf("a", "x_(2)", "b"), names(entries("a", "b").withSongRestored(before, fileName = "x.cho", restoredFileName = "x_(2).cho")))
    }

    @Test
    fun `a song that came back under the name of another one deleted beside it keeps its own settings and place`() {
        val besideAnother = listOf(Setlist.Entry("x_(2).cho", transposition = -3)) + before
        assertEquals(before.map { if (it.songFileName == "x.cho") it.copy(songFileName = "x_(2).cho") else it }, entries("a", "b").withSongRestored(besideAnother, fileName = "x.cho", restoredFileName = "x_(2).cho"))
    }

    private fun entries(vararg names: String) = names.map { Setlist.Entry("$it.cho") }

    private fun names(entries: List<Setlist.Entry>?) = entries?.map { it.songFileName.removeSuffix(".cho") }

    private fun List<Setlist.Entry>.restored() = withSongRestored(before, fileName = "x.cho", restoredFileName = "x.cho")
}
