/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.songs

import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.setlist.SetlistItem
import com.pandulapeter.campfire.data.model.setlist.setlistEntriesOf
import com.pandulapeter.campfire.data.model.setlist.setlistItemsOf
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

    @Test
    fun `a deletion undone leaves the breaks around the song as they were wherever it stood`() {
        val pause = Setlist.Break(title = "Break")
        val set = Setlist.Break(title = "Second set")
        val songs = listOf(Setlist.Entry("a.cho", breaks = listOf(set)), Setlist.Entry("b.cho", note = "Sound 4", breaks = listOf(pause, set)), Setlist.Entry("c.cho", breaks = listOf(pause)), Setlist.Entry("d.cho"))
        val items = setlistItemsOf(songs, closingBreaks = listOf(pause))

        songs.forEach { song ->
            val deleted = items.filterNot { it is SetlistItem.Song && it.entry.songFileName == song.songFileName }
            assertEquals(items, deleted.withSongRestored(before = songs, fileName = song.songFileName, restoredFileName = song.songFileName))
        }
    }

    @Test
    fun `neighbouring songs deleted together come back to their own sides of the breaks in any order`() {
        val first = Setlist.Entry("a.cho", breaks = listOf(Setlist.Break(title = "Opening")))
        val second = Setlist.Entry("b.cho", breaks = listOf(Setlist.Break(title = "Interval")))
        val third = Setlist.Entry("c.cho", breaks = listOf(Setlist.Break(title = "Encore")))
        val all = setlistItemsOf(listOf(first, second, third))
        fun List<SetlistItem>.without(song: Setlist.Entry) = filterNot { it is SetlistItem.Song && it.entry.songFileName == song.songFileName }
        fun List<SetlistItem>.restored(song: Setlist.Entry, before: List<SetlistItem>) = withSongRestored(setlistEntriesOf(before), song.songFileName, song.songFileName)

        listOf(first to second, second to first, second to third, third to second).forEach { (one, other) ->
            val withoutOne = all.without(one)
            val withoutBoth = withoutOne.without(other)
            assertEquals(all, withoutBoth.restored(one, before = all)?.restored(other, before = withoutOne))
            assertEquals(all, withoutBoth.restored(other, before = withoutOne)?.restored(one, before = all))
        }
    }

    @Test
    fun `a break taken out or edited since the deletion does not come back with the song`() {
        val before = listOf(Setlist.Entry("a.cho"), Setlist.Entry("x.cho", breaks = listOf(Setlist.Break(title = "Break"))), Setlist.Entry("b.cho"))
        val renamed = Setlist.Break(title = "Pause")

        assertEquals(listOf(Setlist.Entry("a.cho"), Setlist.Entry("x.cho"), Setlist.Entry("b.cho")), entries("a", "b").withSongRestored(before, "x.cho", "x.cho"))
        assertEquals(
            listOf(Setlist.Entry("a.cho"), Setlist.Entry("x.cho"), Setlist.Entry("b.cho", breaks = listOf(renamed))),
            listOf(Setlist.Entry("a.cho"), Setlist.Entry("b.cho", breaks = listOf(renamed))).withSongRestored(before, "x.cho", "x.cho"),
        )
    }

    @Test
    fun `a song stands after the break that is left of the two before it`() {
        val (pause, set) = listOf("Break", "Second set").map { Setlist.Break(title = it) }
        val before = listOf(Setlist.Entry("a.cho"), Setlist.Entry("x.cho", breaks = listOf(pause, set)), Setlist.Entry("b.cho"))

        listOf(pause, set).forEach { left ->
            assertEquals(
                listOf(Setlist.Entry("a.cho"), Setlist.Entry("x.cho", breaks = listOf(left)), Setlist.Entry("b.cho")),
                listOf(Setlist.Entry("a.cho"), Setlist.Entry("b.cho", breaks = listOf(left))).withSongRestored(before, "x.cho", "x.cho"),
            )
        }
    }

    private fun entries(vararg names: String) = names.map { Setlist.Entry("$it.cho") }

    private fun names(entries: List<Setlist.Entry>?) = entries?.map { it.songFileName.removeSuffix(".cho") }

    private fun List<Setlist.Entry>.restored() = withSongRestored(before, fileName = "x.cho", restoredFileName = "x.cho")

    private fun List<Setlist.Entry>.withSongRestored(before: List<Setlist.Entry>, fileName: String, restoredFileName: String) =
        setlistItemsOf(this).withSongRestored(before = before, fileName = fileName, restoredFileName = restoredFileName)?.let(::setlistEntriesOf)
}
