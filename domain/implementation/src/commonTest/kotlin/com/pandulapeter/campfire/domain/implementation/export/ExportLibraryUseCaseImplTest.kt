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
import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingTrack
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.domain.implementation.FakeArchiveRepository
import com.pandulapeter.campfire.domain.implementation.FakeExportFileRepository
import com.pandulapeter.campfire.domain.implementation.FakeStyleRepository
import com.pandulapeter.campfire.domain.implementation.FakeImageRepository
import com.pandulapeter.campfire.domain.implementation.SetlistRepositoryStub
import com.pandulapeter.campfire.domain.implementation.SongContentRepositoryStub
import com.pandulapeter.campfire.domain.implementation.SongRepositoryStub
import com.pandulapeter.campfire.domain.implementation.testSetlist
import com.pandulapeter.campfire.domain.implementation.testSong
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.song.SongContent
import com.pandulapeter.campfire.domain.api.export.ExportLibraryUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * What the library export puts into the archive and what it says it left out: an export is the one copy of the library
 * the user keeps elsewhere, and on the web the only one there is.
 */
class ExportLibraryUseCaseImplTest {

    private val archive = FakeArchiveRepository()
    private val songContents = FakeSongContentRepository()
    private val images = FakeImageRepository()
    private val exportFiles = FakeExportFileRepository()
    private val styles = FakeStyleRepository()

    @Test
    fun `exports nothing when the song scan failed`() = runTest {
        val result = useCase(songs = null, setlists = listOf(setlist("a"), setlist("b"))).invoke(leftOut = emptySet())

        assertNull(result)
    }

    @Test
    fun `exports nothing when the setlist scan failed`() = runTest {
        val result = useCase(songs = listOf(song("a")), setlists = null).invoke(leftOut = emptySet())

        assertNull(result)
    }

    @Test
    fun `exports nothing for an empty library`() = runTest {
        val result = useCase(songs = emptyList(), setlists = emptyList()).invoke(leftOut = emptySet())

        assertNull(result)
    }

    @Test
    fun `exports the styles into a folder of their own`() = runTest {
        styles.files["folk_strum.style"] = STYLE

        val result = useCase(songs = listOf(song("a")), setlists = emptyList()).invoke(leftOut = emptySet())

        assertNotNull(result)
        assertEquals(setOf("songs/a.cho", "styles/folk_strum.style"), archive.packed.keys)
        assertEquals(STYLE, archive.packed.getValue("styles/folk_strum.style").decodeToString())
    }

    @Test
    fun `what is left out goes from every song - and the library’s styles with the backing`() = runTest {
        val name = images.store(FakeImageRepository.picture(1))
        styles.files["folk_strum.style"] = STYLE
        songContents.texts = mapOf(
            "a.cho" to "{title: A}\n{tag: Slow}\n{x_campfire_style: folk_strum}\n{image: src=$name}",
            "b.cho" to "{title: B}\n{tag: Fast}",
        )

        useCase(songs = listOf(song("a"), song("b"))).invoke(leftOut = setOf(ChordProExtra.BACKING, ChordProExtra.IMAGES))

        assertEquals(setOf("songs/a.cho", "songs/b.cho"), archive.packed.keys)
        assertEquals("{title: A}\n{tag: Slow}", archive.packed.getValue("songs/a.cho").decodeToString())
        assertEquals("{title: B}\n{tag: Fast}", archive.packed.getValue("songs/b.cho").decodeToString())
    }

    @Test
    fun `a library of styles alone is exported`() = runTest {
        styles.files["folk_strum.style"] = STYLE

        val result = useCase(songs = emptyList(), setlists = emptyList()).invoke(leftOut = emptySet())

        assertNotNull(result)
        assertEquals(setOf("styles/folk_strum.style"), archive.packed.keys)
    }

    @Test
    fun `the backup knows what an import unpacks it to`() = runTest {
        val result = useCase(songs = listOf(song("a"), song("b")), setlists = listOf(setlist("c"))).invoke(leftOut = emptySet())

        assertEquals(archive.packed.values.sumOf { it.size.toLong() }, assertNotNull(result).file.unpackedSize)
    }

    @Test
    fun `names the songs it could not read`() = runTest {
        val result = useCase(
            songs = listOf(song("a"), song("b"), song("c")),
            unreadable = setOf("b.cho"),
        ).invoke(leftOut = emptySet())

        assertEquals(listOf("b.cho"), assertNotNull(result).skippedFileNames)
        assertEquals(setOf("songs/a.cho", "songs/c.cho"), archive.packed.keys)
    }

    @Test
    fun `names a song in the folder that is too large to be a song`() = runTest {
        val result = useCase(
            songs = listOf(song("a"), song("b"), song("c")),
            folder = mapOf("a.cho" to 10L, "b.cho" to 10L, "c.cho" to 10L, "huge.cho" to ImportLimits.MAX_TEXT_FILE_SIZE + 1),
        ).invoke(leftOut = emptySet())

        assertEquals(listOf("huge.cho"), assertNotNull(result).skippedFileNames)
        assertFalse("huge.cho" in songContents.reads.value)
    }

    @Test
    fun `exports a song in the folder that the scan has not seen yet`() = runTest {
        val result = useCase(
            songs = listOf(song("a"), song("b")),
            folder = mapOf("a.cho" to 10L, "b.cho" to 10L, "new.cho" to 10L),
        ).invoke(leftOut = emptySet())

        assertEquals(emptyList(), assertNotNull(result).skippedFileNames)
        assertTrue("songs/new.cho" in archive.packed.keys)
    }

    @Test
    fun `names a song in the folder it could not read`() = runTest {
        val result = useCase(
            songs = listOf(song("a")),
            folder = mapOf("a.cho" to 10L, "b.cho" to 10L),
            unreadable = setOf("b.cho"),
        ).invoke(leftOut = emptySet())

        assertEquals(listOf("b.cho"), assertNotNull(result).skippedFileNames)
    }

    @Test
    fun `names a setlist it could not read`() = runTest {
        val result = useCase(
            songs = listOf(song("a")),
            setlists = listOf(setlist("x"), setlist("y")),
            unreadable = setOf("y.setlist.json"),
        ).invoke(leftOut = emptySet())

        assertEquals(listOf("y.setlist.json"), assertNotNull(result).skippedFileNames)
        assertEquals(setOf("songs/a.cho", "setlists/x.setlist.json"), archive.packed.keys)
    }

    @Test
    fun `names a setlist whose read fails and exports the rest`() = runTest {
        val result = useCase(
            songs = listOf(song("a")),
            setlists = listOf(setlist("x"), setlist("y")),
            failing = setOf("x.setlist.json"),
        ).invoke(leftOut = emptySet())

        assertEquals(listOf("x.setlist.json"), assertNotNull(result).skippedFileNames)
        assertEquals(setOf("songs/a.cho", "setlists/y.setlist.json"), archive.packed.keys)
    }

    @Test
    fun `exports a setlist in the folder that the scan could not decode as it is stored`() = runTest {
        val result = useCase(
            songs = listOf(song("a")),
            setlists = emptyList(),
            setlistFolder = mapOf("broken.setlist.json" to 7L),
            setlistDocument = "{broken",
        ).invoke(leftOut = emptySet())

        assertEquals(emptyList(), assertNotNull(result).skippedFileNames)
        assertEquals("{broken", archive.packed.getValue("setlists/broken.setlist.json").decodeToString())
    }

    @Test
    fun `names a setlist in the folder that is too large to be a setlist`() = runTest {
        val result = useCase(
            songs = listOf(song("a")),
            setlistFolder = mapOf("x.setlist.json" to 2L, "huge.setlist.json" to ImportLimits.MAX_TEXT_FILE_SIZE + 1),
        ).invoke(leftOut = emptySet())

        assertEquals(listOf("huge.setlist.json"), assertNotNull(result).skippedFileNames)
        assertEquals(setOf("songs/a.cho", "setlists/x.setlist.json"), archive.packed.keys)
    }

    @Test
    fun `keeps the archive layout`() = runTest {
        val result = useCase(songs = listOf(song("a")), setlists = listOf(setlist("x"))).invoke(leftOut = emptySet())

        assertEquals(emptyList(), assertNotNull(result).skippedFileNames)
        assertEquals(setOf("songs/a.cho", "setlists/x.setlist.json"), archive.packed.keys)
    }

    @Test
    fun `keeps the sorted order whichever song is read first`() = runTest {
        // Every read waits for the one of the song after it, so the reads can only finish the last song first.
        songContents.readAfter = mapOf("a.cho" to "b.cho", "b.cho" to "c.cho", "c.cho" to "d.cho")

        val result = useCase(songs = listOf("a", "b", "c", "d").map(::song), unreadable = setOf("a.cho", "c.cho")).invoke(leftOut = emptySet())

        assertEquals(listOf("d.cho", "c.cho", "b.cho", "a.cho"), songContents.reads.value)
        assertEquals(listOf("a.cho", "c.cho"), assertNotNull(result).skippedFileNames)
        assertEquals(listOf("songs/b.cho", "songs/d.cho"), archive.packed.keys.toList())
    }

    @Test
    fun `the library’s pictures its songs show go in once under images after every song and setlist`() = runTest {
        val shown = FakeImageRepository.picture(1)
        val unshown = FakeImageRepository.picture(2)
        val shownName = images.store(shown)
        images.store(unshown)
        songContents.texts = mapOf(
            "a.cho" to "{title: A}\n{image: src=$shownName}\n{image: src=gone.png}",
            "b.cho" to "{title: B}\n{image: src=$shownName}",
        )

        val result = useCase(songs = listOf("a", "b").map(::song), setlists = listOf(setlist("gig"))).invoke(leftOut = emptySet())

        assertEquals(listOf("songs/a.cho", "songs/b.cho", "setlists/gig.setlist.json", "images/$shownName"), archive.packed.keys.toList())
        assertEquals(shown.size.toLong(), assertNotNull(result).file.unpackedImageSize)
    }

    @Test
    fun `a library whose export would not fit its memory is refused before anything is read or written`() = runTest {
        images.store(FakeImageRepository.picture(1))

        val refused = assertFailsWith<ExportLibraryUseCase.TooLargeException> {
            useCase(songs = listOf(song("a"), song("b")), setlists = listOf(setlist("x")), memoryBudget = budgetFor(fileCount = 4) - 1).invoke(leftOut = emptySet())
        }

        assertEquals(4, refused.fileCount)
        assertEquals(emptyList(), songContents.reads.value)
        assertEquals(emptyMap(), exportFiles.files)
        assertEquals(emptyList(), exportFiles.discarded)
    }

    @Test
    fun `a library whose export just fits its memory is exported`() = runTest {
        val name = images.store(FakeImageRepository.picture(1))
        songContents.texts = mapOf("a.cho" to "{title: A}\n{image: src=$name}")

        val result = useCase(songs = listOf(song("a"), song("b")), setlists = listOf(setlist("x")), memoryBudget = budgetFor(fileCount = 4)).invoke(leftOut = emptySet())

        assertNotNull(result)
        assertEquals(setOf("songs/a.cho", "songs/b.cho", "setlists/x.setlist.json", "images/$name"), archive.packed.keys)
    }

    @Test
    fun `many small files export where the same count beside a large attachment would not`() {
        val attachment = 50L * 1024 * 1024

        assertTrue(ExportLibraryUseCase.fits(fileCount = 100_000, largestFileSize = 20_000))
        assertTrue(ExportLibraryUseCase.fits(fileCount = 10_000, largestFileSize = attachment))
        assertFalse(ExportLibraryUseCase.fits(fileCount = 20_000, largestFileSize = attachment))
    }

    private fun useCase(
        songs: List<Song>?,
        setlists: List<Setlist>? = emptyList(),
        folder: Map<String, Long> = songs.orEmpty().associate { it.fileName to 10L },
        unreadable: Set<String> = emptySet(),
        failing: Set<String> = emptySet(),
        setlistFolder: Map<String, Long> = setlists.orEmpty().associate { it.fileName to 2L },
        setlistDocument: String = "{}",
        memoryBudget: Long = ExportLibraryUseCase.MEMORY_BUDGET,
    ) = ExportLibraryUseCaseImpl(
        songRepository = object : SongRepositoryStub() {
            override suspend fun loadSongsIfNeeded() = songs
            override suspend fun loadSongFileSizes() = folder
        },
        songContentRepository = songContents.also { it.unreadable = unreadable },
        setlistRepository = object : SetlistRepositoryStub() {
            override suspend fun loadSetlistsIfNeeded() = setlists
            override suspend fun loadSetlistFileSizes() = setlistFolder
            override suspend fun loadSetlistDocument(fileName: String) = when (fileName) {
                in failing -> throw IllegalStateException("Damaged")
                in unreadable -> null
                else -> setlistDocument
            }
        },
        styleRepository = styles,
        archiveRepository = archive,
        exportFileRepository = exportFiles,
        imageRepository = images,
        memoryBudget = memoryBudget,
    )

    /** The budget a library of [fileCount] files exactly fits, the largest of them a song of [useCase]'s 10 bytes or the stored picture. */
    private fun budgetFor(fileCount: Int) =
        fileCount * ExportLibraryUseCase.BYTES_PER_FILE + 2 * maxOf(10L, FakeImageRepository.picture(1).size.toLong())

    /** Read from several threads at once, since the export reads its songs in parallel on `Dispatchers.Default`. */
    private class FakeSongContentRepository : SongContentRepositoryStub() {
        var unreadable = emptySet<String>()

        /** What a song holds where it is not its title alone. */
        var texts = emptyMap<String, String>()

        /** A read of a key waits until its value has been read, which puts the reads into an order of the test's choosing. */
        var readAfter = emptyMap<String, String>()
        val reads = MutableStateFlow(emptyList<String>())

        override suspend fun loadSongContent(fileName: String, useCache: Boolean): SongContent? {
            readAfter[fileName]?.let { previous -> reads.first { previous in it } }
            reads.update { it + fileName }
            return if (fileName in unreadable) null else SongContent(fileName = fileName, text = texts[fileName] ?: "{title: $fileName}")
        }
    }

    private companion object {

        fun song(name: String) = testSong(fileName = "$name.cho")

        fun setlist(name: String) = testSetlist(fileName = "$name.setlist.json")

        val STYLE = ChordProBacking.linesOf(
            BackingStyle(
                name = "Folk strum",
                tracks = listOf(BackingTrack(name = null, instrument = "kick", pattern = BackingPattern.Steps(emptyList()))),
            ),
        ).joinToString(separator = "\n", postfix = "\n")
    }
}
