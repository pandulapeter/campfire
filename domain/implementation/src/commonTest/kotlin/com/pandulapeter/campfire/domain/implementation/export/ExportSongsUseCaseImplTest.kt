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
import com.pandulapeter.campfire.data.repository.api.FollowedRepository
import com.pandulapeter.campfire.domain.implementation.FakeArchiveRepository
import com.pandulapeter.campfire.domain.implementation.FakeImageRepository
import com.pandulapeter.campfire.domain.implementation.FakeExportFileRepository
import com.pandulapeter.campfire.domain.implementation.FollowedRepositoryStub
import com.pandulapeter.campfire.domain.implementation.SongContentRepositoryStub
import com.pandulapeter.campfire.domain.implementation.SongRepositoryStub
import com.pandulapeter.campfire.data.model.library.ExportedContent
import com.pandulapeter.campfire.data.model.library.ExportedFile
import com.pandulapeter.campfire.data.model.song.SongContent
import com.pandulapeter.campfire.domain.implementation.testFollowedItem
import com.pandulapeter.campfire.domain.implementation.testSong
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** A song leaves under the name its own header gives it, which is the name the import brings it back under. */
class ExportSongsUseCaseImplTest {

    private val archive = FakeArchiveRepository()
    private val images = FakeImageRepository()

    @Test
    fun `a single song is named by its header`() = runTest {
        val exported = useCase(mapOf("old_title" to "new_title.cho"), "old_title.cho" to "{title: New title}\n").invoke(listOf("old_title.cho"), isArchive = false, leftOut = emptySet(), rewrite = asStored)

        assertEquals("new_title.cho", assertNotNull(exported).name)
    }

    @Test
    fun `the stored extension is kept`() = runTest {
        val exported = useCase(mapOf("song" to "song.cho"), "song.crd" to "{title: Song}\n").invoke(listOf("song.crd"), isArchive = false, leftOut = emptySet(), rewrite = asStored)

        assertEquals("song.crd", assertNotNull(exported).name)
    }

    @Test
    fun `several songs keep their library names inside the archive`() = runTest {
        val exported = useCase(emptyMap(), "a.cho" to "{title: A}\n", "b_2.cho" to "{title: B}\n").invoke(listOf("a.cho", "b_2.cho"), isArchive = false, leftOut = emptySet(), rewrite = asStored)

        assertEquals("campfire_songs.zip", assertNotNull(exported).name)
        assertEquals(setOf("a.cho", "b_2.cho"), archive.packed.keys)
    }

    @Test
    fun `an archive of songs knows what an import unpacks it to`() = runTest {
        val exported = useCase(emptyMap(), "a.cho" to "{title: A}\n", "b.cho" to "{title: Bee}\n").invoke(listOf("a.cho", "b.cho"), isArchive = true, leftOut = emptySet(), rewrite = asStored)

        assertEquals(archive.packed.values.sumOf { it.size.toLong() }, assertNotNull(exported).unpackedSize)
    }

    @Test
    fun `songs asked for as an archive are zipped even when one is left`() = runTest {
        val exported = useCase(emptyMap(), "a.cho" to "{title: A}\n").invoke(listOf("a.cho", "gone.cho"), isArchive = true, leftOut = emptySet(), rewrite = asStored)

        assertEquals("campfire_songs.zip", assertNotNull(exported).name)
        assertEquals(setOf("a.cho"), archive.packed.keys)
    }

    @Test
    fun `each song goes out as the rewrite answers it - whether alone or zipped`() = runTest {
        val rewrite = { fileName: String, text: String -> if (fileName == "a.cho") "$text{capo: 2}\n" else text }
        val single = useCase(mapOf("a" to "a.cho"), "a.cho" to "{title: A}\n").invoke(listOf("a.cho"), isArchive = false, leftOut = emptySet(), rewrite = rewrite)
        assertEquals("{title: A}\n{capo: 2}\n", (assertNotNull(single).content as ExportedContent.Bytes).bytes.decodeToString())

        useCase(emptyMap(), "a.cho" to "{title: A}\n", "b.cho" to "{title: B}\n").invoke(listOf("a.cho", "b.cho"), isArchive = true, leftOut = emptySet(), rewrite = rewrite)
        assertEquals("{title: A}\n{capo: 2}\n", archive.packed.getValue("a.cho").decodeToString())
        assertEquals("{title: B}\n", archive.packed.getValue("b.cho").decodeToString())
    }

    @Test
    fun `a song showing a picture the library holds leaves as a zip named after it - holding the song and the picture`() = runTest {
        val picture = FakeImageRepository.picture(1)
        val name = images.store(picture)
        val text = "{title: A}\n{image: src=$name}\n{image: src=gone.png}\n"

        val exported = assertNotNull(useCase(mapOf("a" to "a.cho"), "a.cho" to text).invoke(listOf("a.cho"), isArchive = false, leftOut = emptySet(), rewrite = asStored))

        assertEquals("a.zip", exported.name)
        assertEquals(ExportedFile.ZIP_MIME_TYPE, exported.mimeType)
        assertEquals(listOf("a.cho", "images/$name"), archive.packed.keys.toList())
        assertEquals(text, archive.packed.getValue("a.cho").decodeToString())
        assertEquals(picture.size.toLong(), exported.unpackedImageSize)
    }

    @Test
    fun `a song naming only pictures the library lacks stays a lone file`() = runTest {
        images.store(FakeImageRepository.picture(1))
        val text = "{title: A}\n{image: src=gone.png}\n{image: src=0123456789abcdef.png}\n"

        val exported = assertNotNull(useCase(mapOf("a" to "a.cho"), "a.cho" to text).invoke(listOf("a.cho"), isArchive = false, leftOut = emptySet(), rewrite = asStored))

        assertEquals("a.cho", exported.name)
        assertEquals(ExportedFile.TEXT_MIME_TYPE, exported.mimeType)
        assertEquals(text, (exported.content as ExportedContent.Bytes).bytes.decodeToString())
    }

    @Test
    fun `songs zipped together carry each picture once - after the songs and in the order of their names`() = runTest {
        val names = listOf(images.store(FakeImageRepository.picture(1)), images.store(FakeImageRepository.picture(2))).sorted()
        val unused = images.store(FakeImageRepository.picture(3))

        useCase(
            emptyMap(),
            "a.cho" to "{title: A}\n{image: src=${names[1]}}\n{image: src=${names[0]}}",
            "b.cho" to "{title: B}\n{image: src=${names[1]}}",
        ).invoke(listOf("a.cho", "b.cho"), isArchive = true, leftOut = emptySet(), rewrite = asStored)

        assertEquals(listOf("a.cho", "b.cho") + names.map { "images/$it" }, archive.packed.keys.toList())
        assertEquals(false, "images/$unused" in archive.packed)
    }

    @Test
    fun `a song’s attachment goes under images beside its pictures - counted apart from them`() = runTest {
        val picture = FakeImageRepository.picture(1)
        val pictureName = images.store(picture)
        val recording = ByteArray(300) { 7 }
        images.library["0123456789abcdef.mp3"] = recording
        val text = "{title: A}\n{image: src=$pictureName}\n{meta: attachment 0123456789abcdef.mp3 Take.mp3}\n"

        val exported = assertNotNull(useCase(mapOf("a" to "a.cho"), "a.cho" to text).invoke(listOf("a.cho"), isArchive = false, leftOut = emptySet(), rewrite = asStored))

        assertEquals("a.zip", exported.name)
        assertEquals(setOf("a.cho", "images/$pictureName", "images/0123456789abcdef.mp3"), archive.packed.keys)
        assertEquals(picture.size.toLong(), exported.unpackedImageSize)
        assertEquals(recording.size.toLong(), exported.unpackedAttachmentSize)
    }

    @Test
    fun `a followed song leaves as a song of the library would - with the pictures its link brought`() = runTest {
        val picture = "0123456789abcdef.png"
        val text = "{title: A}\n{image: src=$picture}\n"
        val item = testFollowedItem(songs = listOf(testSong(fileName = "a.cho").copy(imageNames = setOf(picture))))
        val followed = object : FollowedRepositoryStub() {
            override suspend fun loadIfNeeded() = listOf(item)
            override suspend fun loadSongText(name: FollowedName) = text.takeIf { name.fileName == "a.cho" }
            override suspend fun loadLibraryFile(fileName: String) = byteArrayOf(1, 2, 3).takeIf { fileName == picture }
        }

        val exported = assertNotNull(useCase(mapOf("a" to "a.cho"), followed = followed).invoke(listOf(item.bundle!!.songs.single().fileName), isArchive = false, leftOut = emptySet(), rewrite = asStored))

        assertEquals("a.zip", exported.name)
        assertEquals(listOf("a.cho", "images/$picture"), archive.packed.keys.toList())
        assertEquals(text, archive.packed.getValue("a.cho").decodeToString())
    }

    @Test
    fun `a song whose pictures and attachments are left out is a lone file again`() = runTest {
        val name = images.store(FakeImageRepository.picture(1))
        images.library["0123456789abcdef.mp3"] = ByteArray(300) { 7 }
        val useCase = useCase(mapOf("a" to "a.cho"), "a.cho" to "{title: A}\n{image: src=$name}\n{meta: attachment 0123456789abcdef.mp3 Take.mp3}\n")

        val withAttachment = useCase(listOf("a.cho"), isArchive = false, leftOut = setOf(ChordProExtra.IMAGES), rewrite = asStored)
        assertEquals("a.zip", assertNotNull(withAttachment).name)
        assertEquals(listOf("a.cho", "images/0123456789abcdef.mp3"), archive.packed.keys.toList())

        val alone = assertNotNull(useCase(listOf("a.cho"), isArchive = false, leftOut = setOf(ChordProExtra.IMAGES, ChordProExtra.ATTACHMENTS), rewrite = asStored))
        assertEquals("a.cho", alone.name)
        assertEquals("{title: A}\n", (alone.content as ExportedContent.Bytes).bytes.decodeToString())
    }

    private val asStored = { _: String, text: String -> text }

    /** @param names What the import would name a song, by the fallback title it is asked with. */
    private fun useCase(names: Map<String, String>, vararg files: Pair<String, String>, followed: FollowedRepository = FollowedRepositoryStub()) = ExportSongsUseCaseImpl(
        songRepository = object : SongRepositoryStub() {
            override fun importFileName(fallbackTitle: String, text: String) = names.getValue(fallbackTitle)
        },
        songContentRepository = object : SongContentRepositoryStub() {
            override suspend fun loadSongContent(fileName: String, useCache: Boolean) = files.toMap()[fileName]?.let { SongContent(fileName = fileName, text = it) }
        },
        archiveRepository = archive,
        exportFileRepository = FakeExportFileRepository(),
        imageRepository = images,
        followedRepository = followed,
    )
}
