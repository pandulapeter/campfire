/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.importing

import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.data.model.importing.ImportPlan.Status
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.domain.implementation.importing.ImportPlanner.withSongFileNames
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

/** A song played twice in a set is a copy of its file, which an import of the set has to keep. */
class SongCopiesTest {

    /** A library as files by name, and its one setlist's songs. */
    private data class Library(val songs: Map<String, String> = emptyMap(), val setlists: List<List<String>> = emptyList())

    private val archive = Library(songs = mapOf("x.cho" to X, "x_2.cho" to X), setlists = listOf(listOf("x.cho", "x_2.cho")))

    @Test
    fun `an encore arrives in an empty library and a second import adds nothing`() = runTest {
        assertEquals(archive, archive.importedInto(Library()))
        assertAddsNothing(archive, archive)
    }

    @Test
    fun `an encore arrives where the library has the song already`() = runTest {
        val imported = archive.importedInto(Library(songs = mapOf("x.cho" to X)))
        assertEquals(archive, imported)
        assertAddsNothing(archive, imported)
    }

    @Test
    fun `copies numbered otherwise where they come from are found again`() = runTest {
        val numbered = Library(songs = mapOf("x_2.cho" to X, "x_3.cho" to X), setlists = listOf(listOf("x_3.cho", "x_2.cho")))
        listOf(Library(), Library(songs = mapOf("x.cho" to OTHER)), Library(songs = mapOf("x.cho" to X)), Library(songs = mapOf("x_2.cho" to OTHER))).forEach { library ->
            val imported = numbered.importedInto(library)
            assertEquals(2, imported.setlists.single().distinct().size)
            assertAddsNothing(numbered, imported)
        }
    }

    @Test
    fun `copies the library holds under a number above a free one are found again`() = runTest {
        val three = Library(songs = mapOf("x.cho" to X, "x_2.cho" to X, "x_3.cho" to X), setlists = listOf(listOf("x.cho", "x_2.cho", "x_3.cho")))
        listOf(Library(songs = mapOf("x.cho" to OTHER, "x_3.cho" to X)), Library(songs = mapOf("x_3.cho" to X))).forEach { library ->
            listOf(archive, three).forEach { sets ->
                val imported = sets.importedInto(library)
                assertEquals(sets.setlists.single().size, imported.setlists.single().distinct().size)
                assertAddsNothing(sets, imported)
            }
        }
    }

    @Test
    fun `a song under an outdated name and its copy come back as the library has them`() = runTest {
        listOf(listOf("old.cho"), listOf("x.cho"), listOf("old.cho", "x.cho"), listOf("x.cho", "old.cho")).forEach { setlist ->
            val library = Library(songs = mapOf("old.cho" to X, "x.cho" to X), setlists = listOf(setlist))
            assertAddsNothing(library, library)
            val imported = library.importedInto(Library())
            assertEquals(setlist.size, imported.setlists.single().size)
            assertAddsNothing(library, imported)
            val restored = library.importedInto(Library(songs = mapOf("old.cho" to X)))
            assertEquals(setlist.size, restored.setlists.single().size)
            assertAddsNothing(library, restored)
        }
    }

    @Test
    fun `a copy played in another setlist than an encore is found again too`() = runTest {
        val sets = Library(
            songs = mapOf("x.cho" to X, "x_2.cho" to X, "x_3.cho" to X),
            setlists = listOf(listOf("x.cho", "x_3.cho"), listOf("x_2.cho")),
        )
        assertAddsNothing(sets, sets.importedInto(Library()))
    }

    @Test
    fun `copies no setlist names together are one song`() = runTest {
        val apart = archive.copy(setlists = listOf(listOf("x.cho"), listOf("x_2.cho")))
        assertEquals(setOf("x.cho"), apart.importedInto(Library()).songs.keys)
    }

    @Test
    fun `loose files of one text are one song though a setlist names both`() = runTest {
        assertEquals(setOf("x.cho"), archive.importedInto(Library(), origins = listOf(null)).songs.keys)
    }

    @Test
    fun `the same archive picked twice brings its copies once`() = runTest {
        val imported = archive.importedInto(Library(), origins = listOf(0, 1))
        assertEquals(archive, imported)
    }

    private suspend fun assertAddsNothing(archive: Library, library: Library) = archive.planned(library).let { plan ->
        assertEquals(emptyList(), plan.songs.filter { it.status != Status.IDENTICAL }.map { it.fileName to it.status }, "$archive into $library")
        assertEquals(emptyList(), plan.setlists.filter { it.status != Status.IDENTICAL }.map { it.fileName to it.status }, "$archive into $library")
    }

    private suspend fun Library.planned(library: Library, origins: List<Int?> = listOf(0)): ImportPlan {
        val plannedSongs = ImportPlanner.planSongs(
            incoming = origins.flatMap { origin ->
                songs.map { (name, text) -> ImportPlanner.IncomingSong(fileName = "x.cho", text = text, sourceFileName = name, origin = origin) }
            },
            libraryFileNames = library.songs.keys,
            setlistSongs = origins.filterNotNull().associateWith { setlists.map { it.toSet() } },
            readLibraryText = { library.songs[it] },
        )
        return ImportPlan(
            songs = plannedSongs,
            setlists = ImportPlanner.planSetlists(
                incoming = origins.flatMap { origin -> setlistsOf(this).map { ImportPlanner.IncomingSetlist(it, it.fileName, origin) } },
                librarySetlists = setlistsOf(library),
                songFileNames = ImportPlanner.plannedSongFileNames(plannedSongs),
            ),
        )
    }

    /** [library] with everything new written into it, a taken name numbered as the storage numbers it. */
    private suspend fun Library.importedInto(library: Library, origins: List<Int?> = listOf(0)): Library {
        val plan = planned(library, origins)
        val songs = library.songs.toMutableMap()
        val stored = mutableListOf<String>()
        val names = mutableMapOf<Int?, MutableMap<String, String>>()
        plan.songs.forEach { entry ->
            val name = entry.repeatedEntryIndex?.let(stored::get) ?: if (entry.status == Status.IDENTICAL) {
                entry.fileName
            } else {
                generateSequence(1) { it + 1 }.map { if (it == 1) "x.cho" else "x_$it.cho" }.first { it !in songs }
            }
            if (entry.status != Status.IDENTICAL) songs[name] = entry.text
            stored += name
            names.getOrPut(entry.origin) { mutableMapOf() }[entry.sourceFileName!!] = name
        }
        val songFileNames = ImportPlanner.SongFileNames(names)
        val setlists = ImportPlanner.replanSetlists(plan.setlists, setlistsOf(library), songFileNames)
            .filter { it.status != Status.IDENTICAL }
            .map { entry -> entry.setlist.withSongFileNames(songFileNames.forOrigin(entry.origin)).entries.map { it.songFileName } }
        return Library(songs = songs, setlists = library.setlists + setlists)
    }

    private fun setlistsOf(library: Library) = library.setlists.mapIndexed { index, songs ->
        Setlist(
            fileName = "set$index.setlist.json",
            title = "Set $index",
            description = "",
            date = LocalDate(2026, 1, 1),
            isArchived = false,
            entries = songs.mapIndexed { place, name -> Setlist.Entry(songFileName = name, transposition = place) },
            size = 0L,
        )
    }

    private companion object {
        const val X = "{title: X}\nX\n"
        const val OTHER = "{title: X}\nAnother arrangement\n"
    }
}
