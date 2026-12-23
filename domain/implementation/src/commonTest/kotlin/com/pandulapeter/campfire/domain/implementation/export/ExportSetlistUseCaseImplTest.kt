/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.export

import com.pandulapeter.campfire.chordpro.edit.ChordProExtra
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.library.ExportSink
import com.pandulapeter.campfire.data.repository.api.FollowedRepository
import com.pandulapeter.campfire.domain.implementation.FakeArchiveRepository
import com.pandulapeter.campfire.domain.implementation.FakeExportFileRepository
import com.pandulapeter.campfire.domain.implementation.FakeImageRepository
import com.pandulapeter.campfire.domain.implementation.FollowedRepositoryStub
import com.pandulapeter.campfire.domain.implementation.SetlistRepositoryStub
import com.pandulapeter.campfire.domain.implementation.SongContentRepositoryStub
import com.pandulapeter.campfire.domain.implementation.SongRepositoryStub
import com.pandulapeter.campfire.domain.implementation.testFollowedItem
import com.pandulapeter.campfire.domain.implementation.testSetlist
import com.pandulapeter.campfire.domain.implementation.testSong
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.SongContent
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** A setlist leaves under its title, while the document inside the archive keeps the name its songs are found by. */
class ExportSetlistUseCaseImplTest {

    private val archive = FakeArchiveRepository()
    private val images = FakeImageRepository()

    @Test
    fun `a setlist is named by its title`() = runTest {
        val exported = useCase(testSetlist(fileName = "summer_2.setlist.json", title = "Summer set")).invoke("summer_2.setlist.json", leftOut = emptySet())

        assertEquals("summer_set.zip", assertNotNull(exported).name)
        assertEquals(setOf("summer_2.setlist.json"), archive.packed.keys)
    }

    @Test
    fun `a blank title is still a name`() = runTest {
        val exported = useCase(testSetlist(fileName = "gig.setlist.json", title = "")).invoke("gig.setlist.json", leftOut = emptySet())

        assertEquals("untitled.zip", assertNotNull(exported).name)
    }

    @Test
    fun `every song the setlist names goes in beside it - a missing one left out`() = runTest {
        val setlist = testSetlist(fileName = "gig.setlist.json", title = "Gig", entries = listOf("a.cho", "b.cho", "c.cho"))

        useCase(FakeSetlistRepository(setlist), readable = setOf("a.cho", "c.cho")).invoke("gig.setlist.json", leftOut = emptySet())

        assertEquals(setOf("gig.setlist.json", "a.cho", "c.cho"), archive.packed.keys)
    }

    @Test
    fun `a song the setlist spells differently is read by the library’s spelling and kept under the setlist’s`() = runTest {
        val setlist = testSetlist(fileName = "gig.setlist.json", title = "Gig", entries = listOf("A.cho"))

        val useCase = useCase(FakeSetlistRepository(setlist), readable = setOf("a.cho"), texts = mapOf("a.cho" to "{title: A}"))

        useCase("gig.setlist.json", leftOut = emptySet())

        assertEquals("{title: A}", archive.packed.getValue("A.cho").decodeToString())
        assertEquals(setOf("gig.setlist.json", "A.cho"), archive.packed.keys)
    }

    @Test
    fun `the archive knows what an import unpacks it to`() = runTest {
        val setlist = testSetlist(fileName = "gig.setlist.json", title = "Gig", entries = listOf("a.cho"))

        val exported = useCase(FakeSetlistRepository(setlist), readable = setOf("a.cho")).invoke("gig.setlist.json", leftOut = emptySet())

        assertEquals(archive.packed.values.sumOf { it.size.toLong() }, assertNotNull(exported).unpackedSize)
    }

    @Test
    fun `a followed setlist leaves as the copy it arrived as - and one that cannot be read leaves nothing behind`() = runTest {
        val item = testFollowedItem(songs = emptyList(), setlist = testSetlist(fileName = "gig.setlist.json", title = "Summer set"))
        val fileName = item.bundle!!.setlist!!.fileName
        var isReadable = true
        val followed = object : FollowedRepositoryStub(listOf(item)) {
            override suspend fun writeCopy(key: String, sink: ExportSink): Boolean {
                sink.write(byteArrayOf(1, 2, 3), 0, 3)
                return isReadable && key == item.link.key
            }
        }
        val useCase = useCase(FakeSetlistRepository(testSetlist(fileName = "gig.setlist.json", title = "Own")), followed = followed)

        val exported = assertNotNull(useCase(fileName, leftOut = emptySet()))

        assertEquals("summer_set.zip", exported.name)
        assertEquals(3, exported.content.size)
        isReadable = false
        assertNull(useCase(fileName, leftOut = emptySet()))
    }

    private fun useCase(setlist: Setlist) = useCase(FakeSetlistRepository(setlist))

    @Test
    fun `the pictures its songs show go in once after them`() = runTest {
        val picture = FakeImageRepository.picture(1)
        val name = images.store(picture)
        val setlist = testSetlist(fileName = "gig.setlist.json", title = "Gig", entries = listOf("a.cho", "b.cho"))
        val texts = mapOf("a.cho" to "{title: A}\n{image: src=$name}", "b.cho" to "{title: B}\n{image: src=$name}")

        val exported = useCase(FakeSetlistRepository(setlist), readable = texts.keys, texts = texts).invoke("gig.setlist.json", leftOut = emptySet())

        assertEquals(listOf("gig.setlist.json", "a.cho", "b.cho", "images/$name"), archive.packed.keys.toList())
        assertEquals(picture.size.toLong(), assertNotNull(exported).unpackedImageSize)
    }

    @Test
    fun `what is left out goes from its songs with the files only it names - and its document stays`() = runTest {
        val name = images.store(FakeImageRepository.picture(1))
        val texts = mapOf("a.cho" to "{title: A}\n{tag: Slow}\n{image: src=$name}")
        val useCase = useCase(
            FakeSetlistRepository(testSetlist(fileName = "gig.setlist.json", title = "Gig", entries = listOf("a.cho"))),
            readable = texts.keys,
            texts = texts,
        )

        useCase("gig.setlist.json", leftOut = setOf(ChordProExtra.IMAGES))

        assertEquals(listOf("gig.setlist.json", "a.cho"), archive.packed.keys.toList())
        assertEquals("{}", archive.packed.getValue("gig.setlist.json").decodeToString())
        assertEquals("{title: A}\n{tag: Slow}", archive.packed.getValue("a.cho").decodeToString())
    }

    @Test
    fun `a followed setlist is packed anew without what is left out`() = runTest {
        val item = testFollowedItem(songs = listOf(testSong(fileName = "a.cho").copy(imageNames = setOf("0123456789abcdef.png"))), setlist = testSetlist(fileName = "gig.setlist.json", title = "Summer set"))
        val followed = object : FollowedRepositoryStub(listOf(item)) {
            override suspend fun loadSongText(name: FollowedName) = "{title: A}\n{tag: Slow}\n{image: src=0123456789abcdef.png}".takeIf { name.fileName == "a.cho" }
            override suspend fun loadSetlistDocument(name: FollowedName) = "{\"title\":\"Summer set\"}".takeIf { name.fileName == "gig.setlist.json" }
            override suspend fun loadLibraryFile(fileName: String) = byteArrayOf(1, 2, 3)
        }
        val useCase = useCase(FakeSetlistRepository(testSetlist(fileName = "gig.setlist.json", title = "Own")), followed = followed)

        val exported = useCase(item.bundle!!.setlist!!.fileName, leftOut = setOf(ChordProExtra.TAGS))

        assertEquals("summer_set.zip", assertNotNull(exported).name)
        assertEquals(listOf("gig.setlist.json", "a.cho", "images/0123456789abcdef.png"), archive.packed.keys.toList())
        assertEquals("{\"title\":\"Summer set\"}", archive.packed.getValue("gig.setlist.json").decodeToString())
        assertEquals("{title: A}\n{image: src=0123456789abcdef.png}", archive.packed.getValue("a.cho").decodeToString())
    }

    private fun useCase(
        setlistRepository: FakeSetlistRepository,
        readable: Set<String> = emptySet(),
        texts: Map<String, String> = emptyMap(),
        followed: FollowedRepository = FollowedRepositoryStub(),
    ) = ExportSetlistUseCaseImpl(
        setlistRepository = setlistRepository,
        // The library's songs: the readable ones, a name only found exactly, as on Android and Linux.
        songRepository = object : SongRepositoryStub() {
            override suspend fun loadSongsIfNeeded() = readable.map { testSong(fileName = it) }
        },
        songContentRepository = object : SongContentRepositoryStub() {
            override suspend fun loadSongContent(fileName: String, useCache: Boolean) =
                if (fileName in readable) SongContent(fileName, texts[fileName] ?: "{title: $fileName}") else null
        },
        archiveRepository = archive,
        exportFileRepository = FakeExportFileRepository(),
        imageRepository = images,
        followedRepository = followed,
    )

    /** Holds the one setlist. */
    private class FakeSetlistRepository(private val setlist: Setlist) : SetlistRepositoryStub() {

        override suspend fun loadSetlistsIfNeeded() = listOf(setlist)

        override suspend fun loadSetlistDocument(fileName: String) = if (fileName == setlist.fileName) "{}" else null
    }
}
