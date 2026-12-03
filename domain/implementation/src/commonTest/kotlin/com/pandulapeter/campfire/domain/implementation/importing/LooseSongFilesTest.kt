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

import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.importing.IncomingContent
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.domain.implementation.FakeImageRepository
import com.pandulapeter.campfire.domain.implementation.SongContentRepositoryStub
import com.pandulapeter.campfire.domain.implementation.SongRepositoryStub
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class LooseSongFilesTest {

    private val coverOfA = IncomingContent.Bytes("picture of A".encodeToByteArray())
    private val coverOfB = IncomingContent.Bytes("picture of B".encodeToByteArray())

    private fun song(name: String, folder: String?, source: String = "cover.jpg") =
        ImportedFile(name = name, bytes = "{title: $name}\n{image: src=$source}\n".encodeToByteArray(), folder = folder)

    private fun cover(content: IncomingContent.Bytes, folder: String?) = ImportedFile(name = "cover.jpg", bytes = content.bytes, folder = folder)

    private suspend fun matched(vararg files: ImportedFile) = LooseSongFiles.of(
        files = files.toList(),
        songRepository = object : SongRepositoryStub() {
            override suspend fun loadSongsIfNeeded() = emptyList<Song>()
        },
        songContentRepository = SongContentRepositoryStub(),
        imageRepository = FakeImageRepository(),
    )

    private fun LooseSongFiles.pictures() = songs.mapValues { (_, song) -> song.images.single().content }

    @Test
    fun `songs in folders of their own each find the cover beside them`() = runTest {
        val files = matched(
            song("a.cho", folder = "/x/Songs/A"),
            cover(coverOfA, folder = "/x/Songs/A"),
            song("b.cho", folder = "/x/Songs/B"),
            cover(coverOfB, folder = "/x/Songs/B"),
        )

        assertEquals(mapOf(0 to coverOfA, 2 to coverOfB), files.pictures())
        assertEquals(setOf(1, 3), files.taken)
    }

    @Test
    fun `a song never takes the cover another song finds beside it`() = runTest {
        val files = matched(
            song("a.cho", folder = "/x/Songs/A"),
            cover(coverOfA, folder = "/x/Songs/A"),
            song("b.cho", folder = "/x/Songs/B"),
        )

        assertEquals(mapOf(0 to coverOfA), files.pictures())
    }

    @Test
    fun `a song finds a cover in the images folder beside it`() = runTest {
        val files = matched(
            song("a.cho", folder = "/x/Songs/A"),
            cover(coverOfA, folder = "/x/Songs/A/images"),
            song("b.cho", folder = "/x/Songs/B"),
            cover(coverOfB, folder = "/x/Songs/B/images"),
        )

        assertEquals(mapOf(0 to coverOfA, 2 to coverOfB), files.pictures())
    }

    @Test
    fun `songs of one folder share the cover beside them`() = runTest {
        val files = matched(
            song("a.cho", folder = "/x/Songs"),
            song("b.cho", folder = "/x/Songs"),
            cover(coverOfA, folder = "/x/Songs"),
        )

        assertEquals(mapOf(0 to coverOfA, 1 to coverOfA), files.pictures())
    }

    @Test
    fun `files without folders are still found by their bare name`() = runTest {
        val one = matched(song("a.cho", folder = null), cover(coverOfA, folder = null))
        val two = matched(song("a.cho", folder = null), cover(coverOfA, folder = null), cover(coverOfB, folder = null))

        assertEquals(mapOf(0 to coverOfA), one.pictures())
        assertEquals(emptyMap(), two.pictures())
    }

    @Test
    fun `a song finds the file beside it by its bare name whatever path it names`() = runTest {
        val files = matched(
            song("a.cho", folder = "/x/Songs/A", source = "images/cover.jpg"),
            cover(coverOfA, folder = "/x/Songs/A"),
            song("b.cho", folder = "/x/Songs/B", source = "images/cover.jpg"),
            cover(coverOfB, folder = "/x/Songs/B"),
        )

        assertEquals(mapOf(0 to coverOfA, 2 to coverOfB), files.pictures())
    }

    @Test
    fun `a song finds another folder’s file by a path climbing to it`() = runTest {
        val files = matched(
            song("a.cho", folder = "/Songs/A"),
            cover(coverOfA, folder = "/Songs/A"),
            song("b.cho", folder = "/Songs/B", source = "../A/cover.jpg"),
        )

        assertEquals(mapOf(0 to coverOfA, 2 to coverOfA), files.pictures())
    }
}
