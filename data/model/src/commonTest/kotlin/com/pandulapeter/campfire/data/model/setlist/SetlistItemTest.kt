/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.setlist

import kotlinx.datetime.LocalDate
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes

class SetlistItemTest {

    private val a = Setlist.Entry(songFileName = "a.cho", transposition = 2)
    private val b = Setlist.Entry(songFileName = "b.cho", tempo = 90)
    private val c = Setlist.Entry(songFileName = "c.cho", capo = 3)

    @Test
    fun `a dragged order is written with every entry keeping its own transposition - tempo and capo`() {
        assertEquals(listOf(c, a, b), setlist(a, b, c).withItemOrder(names(c, a, b)).entries)
    }

    @Test
    fun `an entry a sync run appended during the drag stays last`() {
        val appended = Setlist.Entry(songFileName = "d.cho")
        assertEquals(listOf(c, a, b, appended), setlist(a, b, c, appended).withItemOrder(names(c, a, b)).entries)
    }

    @Test
    fun `an entry a sync run removed during the drag does not come back`() {
        assertEquals(listOf(c, a), setlist(a, c).withItemOrder(names(c, a, b)).entries)
    }

    @Test
    fun `a name the setlist does not hold is ignored`() {
        assertEquals(listOf(c, a, b), setlist(a, b, c).withItemOrder(listOf("c.cho", "unknown.cho", "a.cho", "b.cho")).entries)
    }

    @Test
    fun `an entry spelt differently from the library is moved and keeps its spelling`() {
        val spelt = Setlist.Entry(songFileName = "B.cho", tempo = 90)
        assertEquals(listOf(c, a, spelt), setlist(a, spelt, c).withItemOrder(listOf("c.cho", "a.cho", "b.cho")).entries)
    }

    @Test
    fun `breaks are items where they stand and the same setlist comes back of them`() {
        val setlist = setlist(a.copy(breaks = listOf(first)), b, c.copy(breaks = listOf(pause, second))).copy(closingBreaks = listOf(pause))

        assertEquals(listOf("First set", "a.cho", "b.cho", "", "Second set", "c.cho", ""), setlist.items.map { if (it is SetlistItem.Break) it.setlistBreak.title else it.id })
        assertEquals(setlist, setlist.withItems(setlist.items))
        assertEquals(setlist.items.size, setlist.items.distinctBy { it.id }.size)
    }

    @Test
    fun `a break is dragged past songs and a song past breaks`() {
        val setlist = setlist(a, b.copy(breaks = listOf(pause)), c)
        val ids = setlist.items.map { it.id }

        val later = setlist.withItemOrder(listOf(ids[0], ids[2], ids[3], ids[1]))
        assertEquals(listOf(a, b, c), later.entries)
        assertEquals(listOf(pause), later.closingBreaks)
        assertEquals(listOf(b, a.copy(breaks = listOf(pause)), c), setlist.withItemOrder(listOf(ids[2], ids[1], ids[0], ids[3])).entries)
    }

    @Test
    fun `a break another device edited during the drag is neither lost nor doubled`() {
        val dragged = setlist(a, b.copy(breaks = listOf(pause)), c).items.map { it.id }.reversed()

        val edited = setlist(a, b.copy(breaks = listOf(second)), c).withItemOrder(dragged)

        assertEquals(listOf(second), edited.entries.flatMap { it.breaks } + edited.closingBreaks)
        assertEquals(setOf("a.cho", "b.cho", "c.cho"), edited.entries.mapTo(mutableSetOf()) { it.songFileName })
    }

    @Test
    fun `a break holding members of a later version is found by what it says`() {
        val annotated = pause.copy(unknownFields = """{"color":"red"}""")
        val setlist = setlist(a, b.copy(breaks = listOf(annotated))).copy(closingBreaks = listOf(pause))

        assertEquals(3, setlist.withItemOrder(setlist.items.map { it.id }.reversed()).items.take(3).distinctBy { it.id }.size)
        assertEquals(setlist, setlist.withItemOrder(setlist.items.map { it.id }))
    }

    @Test
    fun `a song taken out leaves its breaks to the next song and the last one to the end`() {
        val setlist = setlist(a, b.copy(breaks = listOf(pause)), c.copy(breaks = listOf(second)))

        assertEquals(listOf(a, c.copy(breaks = listOf(pause, second))), setlist.keepingSongs { it.songFileName != "b.cho" }.entries)
        val without = setlist.keepingSongs { false }
        assertEquals(emptyList(), without.entries)
        assertEquals(listOf(pause, second), without.closingBreaks)
    }

    @Test
    fun `songs added go after the closing breaks`() {
        val setlist = setlist(a).copy(closingBreaks = listOf(pause)).withSongsAtEnd(listOf(b, c))

        assertEquals(listOf(a, b.copy(breaks = listOf(pause)), c), setlist.entries)
        assertEquals(emptyList(), setlist.closingBreaks)
    }

    @Test
    fun `no edit of the songs loses or doubles a break or moves it past another`() = repeat(500) { seed ->
        val random = Random(seed)
        fun breaks() = List(random.nextInt(3)) { Setlist.Break(title = listOf("", "Break", "Set").random(random), length = listOf(null, 5.minutes).random(random)) }
        val before = setlist(*List(random.nextInt(6)) { Setlist.Entry("${'a' + random.nextInt(4)}.cho", breaks = breaks()) }.toTypedArray()).copy(closingBreaks = breaks())
        fun Setlist.allBreaks() = items.filterIsInstance<SetlistItem.Break>().map { it.setlistBreak }

        assertEquals(before.allBreaks(), before.withDistinctSongs().allBreaks())
        assertEquals(before.allBreaks(), before.keepingSongs { random.nextBoolean() }.allBreaks())
        val distinct = before.withDistinctSongs()
        assertEquals(before.items + SetlistItem.Song(Setlist.Entry("new.cho")), before.withSongsAtEnd(listOf(Setlist.Entry("new.cho"))).items)
        val shuffled = distinct.withItemOrder(distinct.items.map { it.id }.shuffled(random).drop(random.nextInt(2)))
        assertEquals(distinct.allBreaks().groupingBy { it }.eachCount(), shuffled.allBreaks().groupingBy { it }.eachCount())
        assertEquals(distinct.entries.map { it.songFileName }.sorted(), shuffled.entries.map { it.songFileName }.sorted())
    }

    private val first = Setlist.Break(title = "First set")
    private val pause = Setlist.Break(length = 20.minutes)
    private val second = Setlist.Break(title = "Second set")

    private fun names(vararg entries: Setlist.Entry) = entries.map { it.songFileName }

    private fun setlist(vararg entries: Setlist.Entry) = Setlist(
        fileName = "set.setlist.json",
        title = "Set",
        description = "",
        date = LocalDate(2026, 1, 1),
        isArchived = false,
        entries = entries.toList(),
        size = 0L,
    )
}
