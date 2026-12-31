/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.library

import com.pandulapeter.campfire.domain.implementation.text.NormalizeTextUseCaseImpl
import com.pandulapeter.campfire.domain.implementation.testSong
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.preferences.SortingMode
import com.pandulapeter.campfire.domain.api.library.SongSection
import com.pandulapeter.campfire.testing.HardName
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** The order of the song list and the headers it is listed under, which the fast scroller and the sections rely on. */
class SongSortingTest {

    @Test
    fun `titles that start with no letter share one section - before the letters`() {
        val sections = sections(SortingMode.BY_TITLE, song("Yesterday"), song("😀 Smile"), song("¿Quién será?"), song("1999"), song("Hey Jude"))

        assertEquals(listOf(SongSection.Header.Symbols, SongSection.Header.Letter('H'), SongSection.Header.Letter('Y')), sections.map { it.header })
        assertEquals(listOf("1999", "¿Quién será?", "😀 Smile"), sections.first().songs.map { it.title })
    }

    @Test
    fun `two lower case letters with one upper case share a header`() {
        val sections = sections(SortingMode.BY_TITLE, song("Imagine"), song("ıhlamur"))

        assertEquals(listOf(SongSection.Header.Letter('I')), sections.map { it.header })
    }

    @Test
    fun `an artist spelled with and without an accent is one section`() {
        val sections = sections(SortingMode.BY_ARTIST, song("Halo", artist = "Beyoncé"), song("Single Ladies", artist = "Beyonce"))

        assertEquals(listOf(listOf("Halo", "Single Ladies")), sections.map { section -> section.songs.map { it.title } })
    }

    @Test
    fun `an artist and a title spelled with either form of a letter or an apostrophe stand together`() {
        val artists = sections(
            SortingMode.BY_ARTIST,
            song("One", artist = "\u0645\u06CC\u06A9"), song("Two", artist = "\u0645\u064A\u0643"),
            song("Three", artist = "Мар\u02BCяна"), song("Four", artist = "Мар’яна"), song("Five", artist = "Мар'яна"),
            song("Six", artist = "Мар‘яна"), song("Seven", artist = "Мар´яна"), song("Eight", artist = "Мар`яна"),
        )
        assertEquals(listOf(listOf("Eight", "Five", "Four", "Seven", "Six", "Three"), listOf("One", "Two")), artists.map { section -> section.songs.map { it.title } })

        val titles = sections(SortingMode.BY_TITLE, song("Паті"), song("П’ять"), song("П\u02BCята"), song("П'ятниця"))
        assertEquals(listOf("П\u02BCята", "П'ятниця", "П’ять", "Паті"), titles.single().songs.map { it.title })
    }

    @Test
    fun `sort names decide the order and the initial while the header names the artist as written`() {
        val songs = arrayOf(
            song("Yesterday", artist = "The Beatles").copy(sortArtist = "Beatles, The"),
            song("The Sound of Silence", artist = "Simon").copy(sortTitle = "Sound of Silence"),
            song("Help!", artist = "The Beatles"),
            song("Roar", artist = "Katy"),
        )
        val byArtist = sections(SortingMode.BY_ARTIST, *songs)

        assertEquals(listOf("The Beatles" to 'B', "Katy" to 'K', "Simon" to 'S'), byArtist.map { (it.header as SongSection.Header.Artist).let { header -> header.name to header.initial } })
        assertEquals(listOf("Help!", "Yesterday"), byArtist.first().songs.map { it.title })
        assertEquals(listOf("Help!", "Roar", "The Sound of Silence", "Yesterday"), sections(SortingMode.BY_TITLE, *songs).flatMap { it.songs }.map { it.title })
    }

    @Test
    fun `an article of any language is part of the name`() {
        val names = listOf("Die Toten Hosen", "Easy", "Los Bravos", "Nena", "The Beatles", "Ugly")

        SortingMode.entries.forEach { mode ->
            assertEquals(names, sections(mode, *names.shuffled(Random(1)).map { song(it, artist = it) }.toTypedArray()).flatMap { it.songs }.map { it.title })
        }
    }

    @Test
    fun `songs that tie on everything else are in the order of their file names`() {
        val sorted = listOf(song("Yesterday", fileName = "yesterday_2.cho"), song("Yesterday", fileName = "yesterday.cho"))
            .sortedFor(SortingMode.BY_TITLE, NormalizeTextUseCaseImpl()::invoke)

        assertEquals(listOf("yesterday.cho", "yesterday_2.cho"), sorted.songs.map { it.fileName })
    }

    @Test
    fun `a pointed and an unpointed title sort together`() {
        val sorted = listOf(song("שלומית"), song("שלום", fileName = "b.cho"), song("שלוה"), song("שָׁלוֹם", fileName = "a.cho"))
            .sortedFor(SortingMode.BY_TITLE, NormalizeTextUseCaseImpl()::invoke)

        assertEquals(listOf("שלוה", "שָׁלוֹם", "שלום", "שלומית"), sorted.songs.map { it.title })
    }

    @Test
    fun `a sort name in a song that names no artist leaves the songs without an artist where they are`() {
        val sections = sections(SortingMode.BY_ARTIST, song("Roar", artist = "Katy"), song("Traditional").copy(sortArtist = "Zappa"), song("Anonymous"))

        assertEquals(listOf(listOf("Anonymous", "Traditional"), listOf("Roar")), sections.map { section -> section.songs.map { it.title } })
    }

    @Test
    fun `numbers in titles sort by value`() {
        val sections = sections(SortingMode.BY_TITLE, song("Ohio 10"), song("Ohio 2"), song("Ohio 1"))

        assertEquals(listOf(listOf("Ohio 1", "Ohio 2", "Ohio 10")), sections.map { section -> section.songs.map { it.title } })
    }

    @Test
    fun `numbers in artists sort by value`() {
        val sections = sections(SortingMode.BY_ARTIST, song("Loud", artist = "Band 10"), song("Quiet", artist = "Band 9"))

        assertEquals(listOf("Band 9", "Band 10"), sections.map { (it.header as SongSection.Header.Artist).name })
    }

    @Test
    fun `songs of any name are each listed once under headers of their own and in one order whatever order they are read in`() {
        val written = HardName.entries.flatMap { name ->
            listOf(song(name.text, artist = name.text, fileName = "${name.name}.cho"), song(name.text, fileName = "${name.name}_2.cho"))
        }
        // Every artist sorted by one name, which each has a song disagreeing with.
        val sharing = written.map { it.copy(sortTitle = "One", sortArtist = "One") } +
            written.map { it.copy(fileName = "3_${it.fileName}", sortArtist = "Two") }
        listOf(written, sharing).forEach { songs ->
            SortingMode.entries.forEach { sortingMode ->
                val sections = sections(sortingMode, *songs.toTypedArray())
                assertEquals(songs.map { it.fileName }.sorted(), sections.flatMap { it.songs }.map { it.fileName }.sorted())
                assertEquals(sections.size, sections.map { it.header }.distinct().size, "$sortingMode: ${sections.map { it.header }}")
                repeat(5) { assertEquals(sections, sections(sortingMode, *songs.shuffled(Random(it)).toTypedArray())) }
            }
        }
    }

    /** The sections of [songs], checked to be one run of the sorted library each. */
    private fun sections(sortingMode: SortingMode, vararg songs: Song): List<SongSection> {
        val sorted = songs.toList().sortedFor(sortingMode, NormalizeTextUseCaseImpl()::invoke)
        return sorted.songs.map { sorted.byFileName.getValue(it.fileName) }.cutIntoSections(sortingMode)
            .also { sections -> assertEquals(sorted.songs, sections.flatMap { it.songs }, "A section is not one run.") }
    }

    private fun song(title: String, artist: String = "", fileName: String = "$title.cho") = testSong(fileName = fileName, title = title, artist = artist)
}
