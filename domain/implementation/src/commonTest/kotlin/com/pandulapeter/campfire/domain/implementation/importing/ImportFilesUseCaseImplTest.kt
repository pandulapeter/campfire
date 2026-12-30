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

import com.pandulapeter.campfire.domain.implementation.FakeArchiveRepository
import com.pandulapeter.campfire.domain.implementation.FakeStaging
import com.pandulapeter.campfire.domain.implementation.FakeExportFileRepository
import com.pandulapeter.campfire.domain.implementation.FollowedRepositoryStub
import com.pandulapeter.campfire.domain.implementation.export.ExportSongsUseCaseImpl
import com.pandulapeter.campfire.domain.implementation.FakeImportDownloadRepository
import com.pandulapeter.campfire.domain.implementation.FakeStyleRepository
import com.pandulapeter.campfire.domain.implementation.FakeImageRepository
import com.pandulapeter.campfire.domain.implementation.ImageRepositoryStub
import com.pandulapeter.campfire.domain.implementation.SetlistRepositoryStub
import com.pandulapeter.campfire.domain.implementation.SongContentRepositoryStub
import com.pandulapeter.campfire.domain.implementation.SongRepositoryStub
import com.pandulapeter.campfire.domain.implementation.testSetlist
import com.pandulapeter.campfire.domain.implementation.testSong
import com.pandulapeter.campfire.data.model.importing.DamagedDocumentException
import com.pandulapeter.campfire.data.model.importing.ImportChoices
import com.pandulapeter.campfire.data.model.importing.ImportConflictResolution
import com.pandulapeter.campfire.data.model.importing.ImportEntryKey
import com.pandulapeter.campfire.data.model.importing.ImportProgress
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.data.model.importing.ImportResult
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.OutOfSpaceException
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.song.SongContent
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.importing.ImportedImage
import com.pandulapeter.campfire.data.model.importing.IncomingContent
import com.pandulapeter.campfire.data.model.importing.StagedFile
import com.pandulapeter.campfire.data.model.importing.StagedFileMissingException
import com.pandulapeter.campfire.data.model.image.ImageIntake
import com.pandulapeter.campfire.chordpro.edit.ChordProAttachments
import com.pandulapeter.campfire.chordpro.edit.ChordProImages
import com.pandulapeter.campfire.chordpro.edit.ChordProPrettifier
import com.pandulapeter.campfire.chordpro.convert.ChordSheet
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.importing.ImportIntake
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.data.model.importing.ProtectedDocumentException
import com.pandulapeter.campfire.data.model.importing.SheetMusicException
import com.pandulapeter.campfire.data.model.importing.SkippedFile
import com.pandulapeter.campfire.data.model.importing.namesOf
import com.pandulapeter.campfire.data.repository.api.ArchiveRepository
import com.pandulapeter.campfire.data.repository.api.DocumentRepository
import com.pandulapeter.campfire.data.repository.api.LibraryImageWriter
import com.pandulapeter.campfire.domain.implementation.importing.ImportPlanner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Applying a plan is the one place anything in the library is overwritten, so what it replaces is pinned here as well
 * as in the planner: never a song the same import brings back unchanged.
 */
class ImportFilesUseCaseImplTest {

    @Test
    fun `ChordPro text and archives are prettified before they are written`() = runTest {
        val raw = "{tag: Folk}\r\n{artist: Singer}\r\n{title: Song}\r\n{soc}\r\n[G]Sing\r\n{eoc}\r\n{sov}\r\n[C]Words\r\n{eov}"
        val expected = "{title: Song}\n{artist: Singer}\n{tag: Folk}\n\n{soc}\n[G]Sing\n{eoc}\n\n{sov}\n[C]Words\n{eov}\n"
        val staging = FakeStaging()
        val archive = FakeArchiveRepository(staging = staging) { _, _ -> listOf(ImportedFile("source.cho", raw.encodeToByteArray())) }
        for (source in listOf("source.cho", "source.txt", "source.zip")) {
            val songs = FakeSongRepository(mutableMapOf())
            val file = ImportedFile(source, raw.encodeToByteArray())
            val plan = prepare(songs, archive = archive)(listOf(if (source.endsWith(".zip")) staging.received(file) else file))
            assertEquals(expected, plan.songs.single().text)
            assertFalse(plan.songs.single().isConverted)
            ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan, ImportChoices())
            assertEquals(expected, songs.files["song.cho"])
        }
    }

    @Test
    fun `formatted imports match older library files and repeated batch entries`() = runTest {
        val raw = "{artist: Singer}\n{title: Song}\n{soc}\n[G]Sing\n{eoc}\n{sov}\n[C]Words\n{eov}"
        val formatted = "{title: Song}\n{artist: Singer}\n\n{soc}\n[G]Sing\n{eoc}\n\n{sov}\n[C]Words\n{eov}\n"
        val files = listOf(ImportedFile("source.cho", raw.encodeToByteArray()), ImportedFile("copy.cho", formatted.encodeToByteArray()))
        val existing = prepare(FakeSongRepository(mutableMapOf("song.cho" to raw)))(files)
        assertTrue(existing.songs.all { it.status == ImportPlan.Status.IDENTICAL })
        assertFalse(existing.hasConflicts)
        val batch = prepare(FakeSongRepository(mutableMapOf()))(files)
        assertEquals(listOf(ImportPlan.Status.NEW, ImportPlan.Status.IDENTICAL), batch.songs.map { it.status })
    }

    @Test
    fun `converted documents are prettified too`() = runTest {
        val source = object : DocumentRepository {
            override suspend fun extract(file: ImportedFile) = ChordSheet(listOf(ChordSheet.Page(listOf(
                ChordSheet.Line(listOf(ChordSheet.Span("Song", 0.0, 80.0, 20.0)), isHeading = true),
                ChordSheet.Line(listOf(ChordSheet.Span("Am", 0.0, 12.0, 10.0), ChordSheet.Span("C", 42.0, 48.0, 10.0))),
                ChordSheet.Line(listOf(ChordSheet.Span("Hello world", 0.0, 66.0, 10.0))),
            ))))
        }
        for (name in listOf("source.pdf", "source.docx")) {
            val plan = prepare(FakeSongRepository(mutableMapOf()), source)(listOf(ImportedFile(name, byteArrayOf(1))))
            assertEquals("{title: Song}\n\n[Am]Hello [C]world\n", plan.songs.single().text)
            assertTrue(plan.songs.single().isConverted)
        }
    }

    @Test
    fun `text conversion joins the ordinary planner and a second import is a duplicate`() = runTest {
        val songs = FakeSongRepository(mutableMapOf())
        val prepare = prepare(songs)
        val plain = ImportedFile("sheet.txt", "Am     C\nHello world".encodeToByteArray())
        val plan = prepare(listOf(plain))
        assertEquals("{title: sheet}\n\n[Am]Hello [C]world\n", plan.songs.single().text)
        assertTrue(plan.songs.single().isConverted)
        val result = ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan, ImportChoices())
        assertEquals(listOf("sheet.cho"), result.convertedSongFileNames)
        assertEquals(ImportPlan.Status.IDENTICAL, prepare(listOf(plain)).songs.single().status)
        val chordPro = ImportedFile("sheet.cho", "Am     C\nHello world".encodeToByteArray())
        assertEquals("Am     C\nHello world\n", prepare(listOf(chordPro)).songs.single().text)
        assertFalse(prepare(listOf(chordPro)).songs.single().isConverted)
        val collection = "{title: A}\r\n[A]hello\r\n{new_song}\r\n{title: B}\r\n[B]hello\r\n"
        assertTrue(prepare(listOf(ImportedFile("backup.txt", collection.encodeToByteArray()))).songs.all { !it.isConverted })
    }

    @Test
    fun `the songs an import creates are announced in one go before the first is written`() = runTest {
        val songs = FakeSongRepository(mutableMapOf("taken.cho" to "{title: Taken}\nHere\n"))
        val files = listOf("One", "Two", "Three", "Taken").map { ImportedFile("$it.cho", "{title: $it}\nWords\n".encodeToByteArray()) }
        val plan = prepare(songs)(files)
        val choices = ImportChoices(leftOut = setOf(ImportEntryKey(ImportEntryKey.Kind.SONG, plan.songs.indexOfFirst { it.fileName == "three.cho" })))

        ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan, choices)

        assertEquals(listOf(listOf("one.cho", "two.cho") to 0), songs.noted)
    }

    @Test
    fun `archives that could not be opened are reported in the result as the review listed them`() = runTest {
        val plan = ImportPlan(skippedFiles = SkippedFile.all(listOf("broken.zip"), SkippedFile.Reason.UNOPENED_ARCHIVE))

        val result = ImportFilesUseCaseImpl(
            FakeSongRepository(mutableMapOf()),
            FakeSetlistRepository(),
            Logger.Standard,
            FakeImageRepository(),
            importStagingRepository = FakeStaging(),
        ).invoke(plan, ImportChoices())

        assertEquals(listOf("broken.zip"), result.skippedFiles.namesOf(SkippedFile.Reason.UNOPENED_ARCHIVE))
    }

    @Test
    fun `documents use headers preserve source names and report unreadable ones separately`() = runTest {
        val songs = FakeSongRepository(mutableMapOf())
        val document = ChordSheet(listOf(ChordSheet.Page(listOf(
            ChordSheet.Line(listOf(ChordSheet.Span("Title", 0.0, 80.0, 20.0)), isHeading = true),
            ChordSheet.Line(listOf(ChordSheet.Span("Am", 0.0, 12.0, 10.0), ChordSheet.Span("C", 42.0, 48.0, 10.0))),
            ChordSheet.Line(listOf(ChordSheet.Span("Hello world", 0.0, 66.0, 10.0))),
        ))))
        val source = object : DocumentRepository {
            override suspend fun extract(file: ImportedFile) = document.takeIf { file.bytes.isNotEmpty() }
        }
        val files = listOf(ImportedFile("original.PDF", byteArrayOf(1)), ImportedFile.unread("scan.pdf"), ImportedFile.unread("old.doc"))
        val plan = prepare(songs, source)(files)
        assertEquals("title.cho", plan.songs.single().fileName)
        assertEquals("original.PDF", plan.songs.single().sourceFileName)
        assertEquals(listOf("scan.pdf", "old.doc"), plan.skippedFiles.namesOf(SkippedFile.Reason.UNREADABLE_DOCUMENT))
        assertTrue(plan.skippedFiles.namesOf(SkippedFile.Reason.UNSUPPORTED).isEmpty())
        val result = ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan, ImportChoices())
        assertEquals(listOf("title.cho"), result.convertedSongFileNames)
        assertEquals(plan.skippedFiles.namesOf(SkippedFile.Reason.UNREADABLE_DOCUMENT), result.skippedFiles.namesOf(SkippedFile.Reason.UNREADABLE_DOCUMENT))
        assertEquals(listOf("oversized.pdf"), prepare(songs, source)(listOf(ImportedFile.unread("oversized.pdf", ImportedFile.UnreadReason.TOO_LARGE))).skippedFiles.namesOf(SkippedFile.Reason.OVERSIZED))
    }

    @Test
    fun `a protected document is reported as such`() = runTest {
        val source = object : DocumentRepository {
            override suspend fun extract(file: ImportedFile) = throw ProtectedDocumentException()
        }

        val plan = prepare(FakeSongRepository(mutableMapOf()), source)(listOf(ImportedFile("locked.pdf", byteArrayOf(1))))

        assertEquals(listOf("locked.pdf"), plan.skippedFiles.namesOf(SkippedFile.Reason.PROTECTED_DOCUMENT))
        assertTrue(plan.songs.isEmpty())
    }

    @Test
    fun `a document of sheet music is reported as such`() = runTest {
        val source = object : DocumentRepository {
            override suspend fun extract(file: ImportedFile) = throw SheetMusicException()
        }

        val plan = prepare(FakeSongRepository(mutableMapOf()), source)(listOf(ImportedFile("waltz.pdf", byteArrayOf(1))))

        assertEquals(listOf("waltz.pdf"), plan.skippedFiles.namesOf(SkippedFile.Reason.SHEET_MUSIC))
        assertTrue(plan.songs.isEmpty())
    }

    @Test
    fun `a damaged document is reported as a file that could not be read`() = runTest {
        val source = object : DocumentRepository {
            override suspend fun extract(file: ImportedFile) = throw DamagedDocumentException()
        }

        val plan = prepare(FakeSongRepository(mutableMapOf()), source)(listOf(ImportedFile("song.docx", byteArrayOf(1))))

        assertEquals(listOf(SkippedFile("song.docx", SkippedFile.Reason.UNREADABLE_FILE)), plan.skippedFiles)
        assertTrue(plan.songs.isEmpty())
    }

    @Test
    fun `archive documents and text take the same conversion path and left-out conflicts are not counted as converted`() = runTest {
        val songs = FakeSongRepository(mutableMapOf("sheet.cho" to "old text\n"))
        val staging = FakeStaging()
        val archive = FakeArchiveRepository(staging = staging) { _, maxSize ->
            assertEquals(ImportLimits.MAX_IMPORT_SIZE, maxSize)
            listOf(ImportedFile("sheet.txt", "Am C\nNew words".encodeToByteArray()), ImportedFile.unread("scan.docx"))
        }
        val plan = prepare(songs, archive = archive)(listOf(staging.received(ImportedFile("archive.zip", byteArrayOf(1)))))
        assertTrue(plan.hasConflicts)
        assertEquals(listOf("scan.docx"), plan.skippedFiles.namesOf(SkippedFile.Reason.UNREADABLE_DOCUMENT))
        val result = ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan, plan.leavingOutConflicts())
        assertTrue(result.convertedSongFileNames.isEmpty())
    }

    @Test
    fun `a file of an unknown type is unpacked by its content and a document is never`() = runTest {
        val unpacked = mutableListOf<Int>()
        val staging = FakeStaging()
        val archive = FakeArchiveRepository(staging = staging) { bytes, _ ->
            unpacked += bytes.size
            listOf(ImportedFile("a.cho", "{title: A}".encodeToByteArray()))
        }
        val zip = byteArrayOf(0x50, 0x4B, 3, 4, 0)
        // Staged as the intake stages an archive: by its name, or by its bytes under any name but a picture's or a document's.
        fun arrived(file: ImportedFile) = if (ImportIntake.decide(file.name, file.bytes.size.toLong(), file.bytes) == ImportIntake.Decision.Stage) staging.received(file) else file
        val plan = prepare(FakeSongRepository(mutableMapOf()), archive = archive)(
            listOf(ImportedFile("library.backup", zip), ImportedFile("set.sbp", byteArrayOf(1, 2)), ImportedFile("notes.bin", byteArrayOf(1))).map(::arrived),
        )
        assertEquals(listOf(5, 2), unpacked)
        assertEquals(listOf("notes.bin"), plan.skippedFiles.namesOf(SkippedFile.Reason.UNSUPPORTED))
        assertEquals(listOf("a.cho", "a.cho"), plan.songs.map { it.sourceFileName })
        // A backup renamed to a text file's extension on its way over is still the archive its bytes say it is.
        val renamed = prepare(FakeSongRepository(mutableMapOf()), archive = archive)(
            listOf(ImportedFile("library.txt", zip), ImportedFile("songs.cho", zip), ImportedFile("backup.json", zip)).map(::arrived),
        )
        assertEquals(listOf(5, 2, 5, 5, 5), unpacked)
        assertEquals(listOf("a.cho", "a.cho", "a.cho"), renamed.songs.map { it.sourceFileName })
        // A Word document is a zip archive too, and is read as the document it says it is.
        prepare(FakeSongRepository(mutableMapOf()), archive = archive)(listOf(arrived(ImportedFile("sheet.docx", zip))))
        assertEquals(listOf(5, 2, 5, 5, 5), unpacked)
    }

    @Test
    fun `a file of an unknown type that holds nothing an import reads is reported under its own name`() = runTest {
        var entries = emptyList<ImportedFile>()
        val staging = FakeStaging()
        val archive = FakeArchiveRepository(staging = staging) { _, _ -> entries }
        val zip = byteArrayOf(0x50, 0x4B, 3, 4, 0)
        val prepareStaged = prepare(FakeSongRepository(mutableMapOf()), archive = archive)
        val prepare: suspend (List<ImportedFile>) -> ImportPlan = { files -> prepareStaged(files.map(staging::received)) }
        val document = listOf(ImportedFile.unread("mimetype"), ImportedFile("content.xml", "<office/>".encodeToByteArray()), ImportedFile.unread("thumbnail.png"))

        entries = document
        val plan = prepare(listOf(ImportedFile("sheet.odt", zip)))
        assertEquals(listOf("sheet.odt"), plan.skippedFiles.namesOf(SkippedFile.Reason.UNSUPPORTED))
        assertTrue(plan.songs.isEmpty())
        entries = listOf(ImportedFile.unread("dataFile.txt"))
        assertEquals(listOf("library.backup"), prepare(listOf(ImportedFile("library.backup", zip))).skippedFiles.namesOf(SkippedFile.Reason.UNSUPPORTED))
        entries = emptyList()
        assertEquals(listOf("empty.backup"), prepare(listOf(ImportedFile("empty.backup", zip))).skippedFiles.namesOf(SkippedFile.Reason.UNSUPPORTED))
        // A file picked as an archive by its name is reported by what it holds, as it always was.
        entries = document
        assertEquals(listOf("mimetype", "content.xml", "thumbnail.png"), prepare(listOf(ImportedFile("songs.zip", zip))).skippedFiles.namesOf(SkippedFile.Reason.UNSUPPORTED))
    }

    @Test
    fun `converted replacements are counted and already imported conversions are not`() = runTest {
        val songs = FakeSongRepository(mutableMapOf("sheet.cho" to "old words\n"))
        val plain = ImportedFile("sheet.txt", "Am     C\nHello world".encodeToByteArray())
        val prepare = prepare(songs)
        val result = ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(prepare(listOf(plain)), choosing(ImportConflictResolution.REPLACE))
        assertEquals(listOf("sheet.cho"), result.convertedSongFileNames)
        assertEquals("{title: sheet}\n\n[Am]Hello [C]world\n", songs.files["sheet.cho"])
        val repeated = ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(prepare(listOf(plain)), choosing(ImportConflictResolution.REPLACE))
        assertEquals(listOf("sheet.cho"), repeated.duplicateFileNames)
        assertTrue(repeated.convertedSongFileNames.isEmpty())
    }

    @Test
    fun `multi song documents name each header and offer no single song open action`() = runTest {
        val songs = FakeSongRepository(mutableMapOf())
        val documents = object : DocumentRepository {
            override suspend fun extract(file: ImportedFile) = ChordSheet(listOf("First", "Second").map { title ->
                ChordSheet.Page(listOf(
                    ChordSheet.Line(listOf(ChordSheet.Span(title, 0.0, 80.0, 20.0)), isHeading = true),
                    ChordSheet.Line(listOf(ChordSheet.Span("Am", 0.0, 12.0, 10.0), ChordSheet.Span("C", 42.0, 48.0, 10.0))),
                    ChordSheet.Line(listOf(ChordSheet.Span("Hello world", 0.0, 66.0, 10.0))),
                ))
            })
        }
        val plan = prepare(songs, documents)(listOf(ImportedFile("songbook.pdf", byteArrayOf(1))))
        assertEquals(listOf("first.cho", "second.cho"), plan.songs.map { it.fileName })
        assertTrue(plan.songs.all { it.sourceFileName == null && it.isConverted })
        val result = ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan, ImportChoices())
        assertEquals(listOf("first.cho", "second.cho"), result.convertedSongFileNames)
    }

    private fun prepare(
        songs: FakeSongRepository,
        documents: DocumentRepository = object : DocumentRepository {
            override suspend fun extract(file: ImportedFile): ChordSheet? = null
        },
        archive: ArchiveRepository = FakeArchiveRepository(),
        setlists: FakeSetlistRepository = FakeSetlistRepository(),
        images: FakeImageRepository = FakeImageRepository(),
        downloads: FakeImportDownloadRepository = FakeImportDownloadRepository(),
        styles: FakeStyleRepository = FakeStyleRepository(),
    ) = PrepareImportUseCaseImpl(
        archiveRepository = archive,
        songRepository = songs,
        songContentRepository = object : SongContentRepositoryStub() {
            override suspend fun loadSongContent(fileName: String, useCache: Boolean) = songs.files[fileName]?.let { SongContent(fileName, it) }
        },
        setlistRepository = setlists,
        styleRepository = styles,
        documentRepository = documents,
        imageRepository = images,
        pictureLinks = incomingPictureLinks(downloads = downloads, images = images),
        pageCropper = FakePageCropper(),
        logger = Logger.Standard,
    )

    @Test
    fun `replace never overwrites a song the import brings back`() = runTest {
        ImportConflictResolution.entries.forEach { resolution ->
            val songs = FakeSongRepository(files = mutableMapOf("foo.cho" to A))
            val setlists = FakeSetlistRepository()
            val songEntries = ImportPlanner.planSongs(
                incoming = listOf(
                    ImportPlanner.IncomingSong(fileName = "foo.cho", text = A, sourceFileName = "foo.cho"),
                    ImportPlanner.IncomingSong(fileName = "foo.cho", text = B, sourceFileName = "foo_2.cho"),
                ),
                libraryFileNames = songs.files.keys.toList(),
                readLibraryText = songs.files::get,
            )
            val setlistEntries = ImportPlanner.planSetlists(
                incoming = listOf(ImportPlanner.IncomingSetlist(setlist(entries = listOf("foo.cho", "foo_2.cho")), "set.setlist.json")),
                librarySetlists = emptyList(),
                songFileNames = ImportPlanner.plannedSongFileNames(songEntries),
            )
            val plan = ImportPlan(songs = songEntries, setlists = setlistEntries)
            assertFalse(plan.hasConflicts)

            ImportFilesUseCaseImpl(songRepository = songs, setlistRepository = setlists, logger = Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan, choosing(resolution))

            assertEquals(mapOf("foo.cho" to A, "foo_2.cho" to B), songs.files, "$resolution")
            assertEquals(listOf("foo.cho", "foo_2.cho"), setlists.files.values.single().entries.map { it.songFileName }, "$resolution")
        }
    }

    @Test
    fun `a backup restored with replace goes back onto the numbered siblings it came from`() = runTest {
        // Two arrangements under one header, exported and then both edited in the library.
        val songs = FakeSongRepository(files = mutableMapOf("twice.cho" to "{title: Twice}\nedited one\n", "twice_2.cho" to "{title: Twice}\nedited two\n"))
        val exported = listOf("{title: Twice}\none\n", "{title: Twice}\ntwo\n")
        val plan = ImportPlan(
            songs = ImportPlanner.planSongs(
                incoming = listOf(
                    ImportPlanner.IncomingSong(fileName = "twice.cho", text = exported[0], sourceFileName = "twice.cho"),
                    ImportPlanner.IncomingSong(fileName = "twice.cho", text = exported[1], sourceFileName = "twice_2.cho"),
                ),
                libraryFileNames = songs.files.keys.toList(),
                readLibraryText = songs.files::get,
            ),
        )

        ImportFilesUseCaseImpl(songRepository = songs, setlistRepository = FakeSetlistRepository(), logger = Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging())
            .invoke(plan, choosing(ImportConflictResolution.REPLACE))

        assertEquals(mapOf("twice.cho" to exported[0], "twice_2.cho" to exported[1]), songs.files)
    }

    @Test
    fun `a setlist is written pointing at the song of its own archive where two arrived under one name`() = runTest {
        val songs = FakeSongRepository(files = mutableMapOf())
        val setlists = FakeSetlistRepository()
        val songEntries = ImportPlanner.planSongs(
            incoming = listOf(
                ImportPlanner.IncomingSong(fileName = "a-song.cho", text = A, sourceFileName = "Song.cho", origin = 0),
                ImportPlanner.IncomingSong(fileName = "b-song.cho", text = B, sourceFileName = "Song.cho", origin = 1),
            ),
            libraryFileNames = emptyList(),
            readLibraryText = { null },
        )
        val setlistEntries = ImportPlanner.planSetlists(
            incoming = listOf("one", "two").mapIndexed { origin, name ->
                ImportPlanner.IncomingSetlist(setlist(entries = listOf("Song.cho")).copy(fileName = "$name.setlist.json", title = name), "$name.setlist.json", origin)
            },
            librarySetlists = emptyList(),
            songFileNames = ImportPlanner.plannedSongFileNames(songEntries),
        )

        ImportFilesUseCaseImpl(songRepository = songs, setlistRepository = setlists, logger = Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(ImportPlan(songs = songEntries, setlists = setlistEntries), ImportChoices())

        assertEquals(
            mapOf("one" to listOf("a-song.cho"), "two" to listOf("b-song.cho")),
            setlists.files.values.associate { setlist -> setlist.title to setlist.entries.map { it.songFileName } },
        )
    }

    @Test
    fun `a repeat of a left-out conflicting song is left out with it rather than a duplicate of the library song`() = runTest {
        fun plan() = ImportPlan(
            songs = listOf(
                ImportPlan.SongEntry(fileName = "x.cho", text = B, status = ImportPlan.Status.CONFLICTING, sourceFileName = "first.cho"),
                ImportPlan.SongEntry(
                    fileName = "x.cho",
                    text = B,
                    status = ImportPlan.Status.IDENTICAL,
                    sourceFileName = "second.cho",
                    repeatedEntryIndex = 0,
                ),
            ),
        )
        val skipped = FakeSongRepository(files = mutableMapOf("x.cho" to A))
        val skippedResult = ImportFilesUseCaseImpl(skipped, FakeSetlistRepository(), Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan(), plan().leavingOutConflicts())
        assertEquals(listOf("first.cho"), skippedResult.leftOutFileNames)
        assertTrue(skippedResult.duplicateFileNames.isEmpty())
        assertEquals(mapOf("x.cho" to A), skipped.files)

        val kept = FakeSongRepository(files = mutableMapOf("x.cho" to A))
        val keptResult = ImportFilesUseCaseImpl(kept, FakeSetlistRepository(), Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan(), ImportChoices())
        assertEquals(listOf("x_2.cho"), keptResult.importedSongFileNames)
        assertTrue(keptResult.duplicateFileNames.isEmpty())
        assertTrue(keptResult.leftOutFileNames.isEmpty())
    }

    @Test
    fun `a song the batch brings twice is listed once as already in the library`() = runTest {
        val songs = FakeSongRepository(files = mutableMapOf("x.cho" to A))
        val plan = ImportPlan(
            songs = listOf(
                ImportPlan.SongEntry(fileName = "x.cho", text = A, status = ImportPlan.Status.IDENTICAL, sourceFileName = "a/x.cho"),
                ImportPlan.SongEntry(fileName = "x.cho", text = A, status = ImportPlan.Status.IDENTICAL, sourceFileName = "b/x.cho"),
            ),
        )

        val result = ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan, ImportChoices())

        assertEquals(listOf("x.cho"), result.duplicateFileNames)
    }

    @Test
    fun `a setlist the batch brings twice is listed once as already in the library`() = runTest {
        val setlists = FakeSetlistRepository().apply { files["set.setlist.json"] = setlist(emptyList()) }
        val plan = ImportPlan(
            setlists = listOf(
                ImportPlan.SetlistEntry("set.setlist.json", setlist(emptyList()), ImportPlan.Status.IDENTICAL, "a/set.setlist.json"),
                ImportPlan.SetlistEntry("set.setlist.json", setlist(emptyList()), ImportPlan.Status.IDENTICAL, "b/set.setlist.json"),
            ),
        )

        val result = ImportFilesUseCaseImpl(FakeSongRepository(mutableMapOf()), setlists, Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan, ImportChoices())

        assertEquals(listOf("set.setlist.json"), result.duplicateFileNames)
        assertEquals(listOf("set.setlist.json"), setlists.files.keys.toList())
    }

    @Test
    fun `a setlist the batch writes and then brings again is not also listed as already in the library`() = runTest {
        val setlists = FakeSetlistRepository()
        val plan = ImportPlan(
            setlists = listOf(
                ImportPlan.SetlistEntry("set.setlist.json", setlist(emptyList()), ImportPlan.Status.NEW, "a/set.setlist.json"),
                ImportPlan.SetlistEntry("set.setlist.json", setlist(emptyList()), ImportPlan.Status.IDENTICAL, "b/set.setlist.json"),
            ),
        )

        val result = ImportFilesUseCaseImpl(FakeSongRepository(mutableMapOf()), setlists, Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan, ImportChoices())

        assertEquals(listOf("set.setlist.json"), result.importedSetlistFileNames)
        assertEquals(emptyList(), result.duplicateFileNames)
    }

    @Test
    fun `the songs written or already there that come without files they name are reported with what they lack`() = runTest {
        val songs = FakeSongRepository(files = mutableMapOf("kept.cho" to A))
        fun missing(source: String, isAttachment: Boolean = false) =
            ImportPlan.SongImage(source = source, name = null, content = null, problem = ImportedImage.Problem.MISSING, isAttachment = isAttachment)
        val plan = ImportPlan(
            songs = listOf(
                ImportPlan.SongEntry(
                    fileName = "new.cho",
                    text = B,
                    status = ImportPlan.Status.NEW,
                    sourceFileName = "new.cho",
                    images = listOf(missing("a.png"), missing("b.png"), missing("take.mp3", isAttachment = true)),
                ),
                ImportPlan.SongEntry(
                    fileName = "kept.cho",
                    text = A,
                    status = ImportPlan.Status.IDENTICAL,
                    sourceFileName = "kept.cho",
                    images = listOf(missing("sheet.pdf", isAttachment = true)),
                ),
                // A repeat of the song already there is the same file, reported once.
                ImportPlan.SongEntry(
                    fileName = "kept.cho",
                    text = A,
                    status = ImportPlan.Status.IDENTICAL,
                    sourceFileName = "again/kept.cho",
                    repeatedEntryIndex = 1,
                    images = listOf(missing("sheet.pdf", isAttachment = true)),
                ),
            ),
        )

        val result = ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan, ImportChoices())

        assertEquals(
            listOf(
                ImportResult.SongWithFilesLeftOut(fileName = "new.cho", pictureCount = 2, attachmentCount = 1),
                ImportResult.SongWithFilesLeftOut(fileName = "kept.cho", pictureCount = 0, attachmentCount = 1),
            ),
            result.songsWithFilesLeftOut,
        )
    }

    @Test
    fun `a left-out conflict points the batch’s setlists at the library’s spelling`() = runTest {
        val songs = FakeSongRepository(files = mutableMapOf("Beatles-Yesterday.cho" to A))
        val setlists = FakeSetlistRepository()
        val plan = ImportPlan(
            songs = listOf(
                ImportPlan.SongEntry(
                    fileName = "beatles-yesterday.cho",
                    text = B,
                    status = ImportPlan.Status.CONFLICTING,
                    sourceFileName = "beatles-yesterday.cho",
                    replacesFileName = "Beatles-Yesterday.cho",
                ),
            ),
            setlists = listOf(
                ImportPlan.SetlistEntry("set.setlist.json", setlist(listOf("beatles-yesterday.cho")), ImportPlan.Status.NEW, "set.setlist.json"),
            ),
        )

        val result = ImportFilesUseCaseImpl(songs, setlists, Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan, plan.leavingOutConflicts())

        assertEquals(listOf("Beatles-Yesterday.cho"), setlists.files.values.single().entries.map { it.songFileName })
        assertEquals(listOf("beatles-yesterday.cho"), result.leftOutFileNames)
        assertEquals(mapOf("Beatles-Yesterday.cho" to A), songs.files)
    }

    @Test
    fun `an identical song whose library file is gone by the answer is written under its own name`() = runTest {
        val text = "{title: Song}\n"
        fun plan() = ImportPlan(
            songs = listOf(ImportPlan.SongEntry(fileName = "song_2.cho", text = text, status = ImportPlan.Status.IDENTICAL, sourceFileName = "song_2.cho")),
        )
        val gone = FakeSongRepository(files = mutableMapOf())
        val goneResult = ImportFilesUseCaseImpl(gone, FakeSetlistRepository(), Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan(), plan().leavingOutConflicts())
        assertEquals(listOf("song.cho" to false), gone.importCalls)
        assertEquals(listOf("song.cho"), goneResult.importedSongFileNames)
        assertTrue(goneResult.duplicateFileNames.isEmpty())

        for (libraryName in listOf("song_2.cho", "Song_2.cho")) {
            val there = FakeSongRepository(files = mutableMapOf(libraryName to text))
            val thereResult = ImportFilesUseCaseImpl(there, FakeSetlistRepository(), Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan(), plan().leavingOutConflicts())
            assertTrue(there.importCalls.isEmpty(), libraryName)
            assertEquals(listOf("song_2.cho"), thereResult.duplicateFileNames, libraryName)
        }
    }

    @Test
    fun `a song getting its files back that is gone by the answer stays gone`() = runTest {
        val plan = ImportPlan(
            songs = listOf(
                ImportPlan.SongEntry(fileName = "song.cho", text = "{title: Song}\n", status = ImportPlan.Status.IDENTICAL, sourceFileName = null, isRestoringFiles = true),
            ),
        )
        val songs = FakeSongRepository(files = mutableMapOf())

        val result = ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan, plan.leavingOutConflicts())

        assertTrue(songs.importCalls.isEmpty())
        assertTrue(songs.files.isEmpty())
        assertTrue(result.importedSongFileNames.isEmpty())
        assertTrue(result.duplicateFileNames.isEmpty())
    }

    @Test
    fun `the applier refuses to replace a kept name even if the plan asks`() = runTest {
        val songs = FakeSongRepository(files = mutableMapOf("foo.cho" to A))
        val plan = ImportPlan(
            songs = listOf(
                ImportPlan.SongEntry(fileName = "foo.cho", text = A, status = ImportPlan.Status.IDENTICAL, sourceFileName = "foo.cho"),
                ImportPlan.SongEntry(fileName = "foo.cho", text = B, status = ImportPlan.Status.CONFLICTING, sourceFileName = "foo_2.cho"),
            ),
        )

        ImportFilesUseCaseImpl(songRepository = songs, setlistRepository = FakeSetlistRepository(), logger = Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan, choosing(ImportConflictResolution.REPLACE))

        assertEquals(mapOf("foo.cho" to A, "foo_2.cho" to B), songs.files)
    }

    @Test
    fun `a song never replaces one the import has just written under the name of a library song gone meanwhile`() = runTest {
        val songs = FakeSongRepository(files = mutableMapOf())
        val plan = ImportPlan(
            songs = listOf(
                ImportPlan.SongEntry(fileName = "Foo.cho", text = A, status = ImportPlan.Status.NEW, sourceFileName = "a.cho"),
                ImportPlan.SongEntry(fileName = "foo.cho", text = B, status = ImportPlan.Status.CONFLICTING, sourceFileName = "b.cho", replacesFileName = "Foo.cho"),
            ),
        )

        ImportFilesUseCaseImpl(songRepository = songs, setlistRepository = FakeSetlistRepository(), logger = Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan, choosing(ImportConflictResolution.REPLACE))

        assertEquals(setOf(A, B), songs.files.values.toSet())
    }

    @Test
    fun `the review’s tags go onto every song written and leave the ones already there alone`() = runTest {
        val songs = FakeSongRepository(files = mutableMapOf("same.cho" to "{title: Same}\n", "taken.cho" to "{title: Taken}\n"))
        val plan = ImportPlan(
            songs = listOf(
                ImportPlan.SongEntry(fileName = "new.cho", text = "{title: New}\n{tag: christmas}\n", status = ImportPlan.Status.NEW, sourceFileName = "new.cho"),
                ImportPlan.SongEntry(fileName = "same.cho", text = "{title: Same}\n", status = ImportPlan.Status.IDENTICAL, sourceFileName = "same.cho"),
                ImportPlan.SongEntry(fileName = "taken.cho", text = "{title: Other}\n", status = ImportPlan.Status.CONFLICTING, sourceFileName = "taken.cho"),
            ),
        )

        ImportFilesUseCaseImpl(songRepository = songs, setlistRepository = FakeSetlistRepository(), logger = Logger.Standard, imageRepository = FakeImageRepository(), importStagingRepository = FakeStaging())
            .invoke(plan, ImportChoices(tags = listOf("Christmas", "Choir")))

        assertEquals("{title: New}\n{tag: christmas}\n{tag: Choir}\n", songs.files["new.cho"])
        assertEquals("{title: Same}\n", songs.files["same.cho"])
        assertEquals("{title: Taken}\n", songs.files["taken.cho"])
        assertEquals("{title: Other}\n{tag: Christmas}\n{tag: Choir}\n", songs.files["taken_2.cho"])
    }

    @Test
    fun `a replacement goes over the spelling the library lists and keeping both under the derived name`() = runTest {
        val plan = ImportPlan(
            songs = listOf(
                ImportPlan.SongEntry(
                    fileName = "wonderwall.cho",
                    text = B,
                    status = ImportPlan.Status.CONFLICTING,
                    sourceFileName = null,
                    replacesFileName = "Wonderwall.cho",
                ),
            ),
        )
        val expectedCalls = mapOf(
            ImportConflictResolution.REPLACE to ("Wonderwall.cho" to true),
            ImportConflictResolution.KEEP_BOTH to ("wonderwall.cho" to false),
        )

        expectedCalls.forEach { (resolution, expectedCall) ->
            val songs = FakeSongRepository(files = mutableMapOf("Wonderwall.cho" to A))

            ImportFilesUseCaseImpl(songRepository = songs, setlistRepository = FakeSetlistRepository(), logger = Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan, choosing(resolution))

            assertEquals(listOf(expectedCall), songs.importCalls, "$resolution")
        }
    }

    @Test
    fun `an import puts what it wrote into the lists without rescanning them`() = runTest {
        val songs = FakeSongRepository(files = mutableMapOf("foo.cho" to A))
        val setlists = FakeSetlistRepository()
        val plan = ImportPlan(
            songs = listOf(
                ImportPlan.SongEntry(fileName = "foo.cho", text = B, status = ImportPlan.Status.CONFLICTING, sourceFileName = null),
                ImportPlan.SongEntry(fileName = "bar.cho", text = A, status = ImportPlan.Status.NEW, sourceFileName = null),
            ),
            setlists = ImportPlanner.planSetlists(
                incoming = listOf(ImportPlanner.IncomingSetlist(setlist(entries = listOf("bar.cho")), "set.setlist.json")),
                librarySetlists = emptyList(),
                songFileNames = mapOf("bar.cho" to "bar.cho"),
            ),
        )

        ImportFilesUseCaseImpl(songRepository = songs, setlistRepository = setlists, logger = Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan, choosing(ImportConflictResolution.REPLACE))

        assertEquals(listOf("foo.cho", "bar.cho"), songs.adopted)
        assertEquals(listOf("set.setlist.json"), setlists.adopted)
        assertEquals(0, songs.rescanCount)
    }

    @Test
    fun `every song of a batch is named against the library and the songs written before it`() = runTest {
        val songs = FakeSongRepository(files = mutableMapOf("Song.cho" to A))
        val plan = ImportPlan(
            songs = listOf(
                ImportPlan.SongEntry(fileName = "first.cho", text = A, status = ImportPlan.Status.NEW, sourceFileName = null),
                ImportPlan.SongEntry(fileName = "second.cho", text = B, status = ImportPlan.Status.NEW, sourceFileName = null),
            ),
            setlists = emptyList(),
        )

        ImportFilesUseCaseImpl(songRepository = songs, setlistRepository = FakeSetlistRepository(), logger = Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan, ImportChoices())

        val (first, second) = songs.takenNamesPerCall.map { checkNotNull(it) }
        assertTrue(LibraryFiles.identityKey("Song.cho") in first)
        assertTrue(LibraryFiles.identityKey("Song.cho") in second)
        assertTrue(LibraryFiles.identityKey("first.cho") in second)
    }

    /** The library holding [library] after a plan made against it, or against [plannedAgainst], is imported on Replace. */
    private suspend fun replacingSetlists(library: List<Setlist>, vararg incoming: Pair<String, Setlist>, plannedAgainst: List<Setlist> = library): Map<String, Setlist> {
        val setlists = FakeSetlistRepository().also { repository -> library.forEach { repository.files[it.fileName] = it } }
        val plan = ImportPlan(
            setlists = ImportPlanner.planSetlists(
                incoming = incoming.map { (sourceFileName, setlist) -> ImportPlanner.IncomingSetlist(setlist = setlist, sourceFileName = sourceFileName) },
                librarySetlists = plannedAgainst,
                songFileNames = emptyMap(),
            ),
        )
        ImportFilesUseCaseImpl(songRepository = FakeSongRepository(files = mutableMapOf()), setlistRepository = setlists, logger = Logger.Standard, imageRepository = FakeImageRepository(), importStagingRepository = FakeStaging())
            .invoke(plan, choosing(ImportConflictResolution.REPLACE))
        return setlists.files
    }

    @Test
    fun `a backup restored with replace goes back onto the numbered setlists it came from`() = runTest {
        val first = setlist(entries = listOf("a.cho")).copy(fileName = "gig.setlist.json", title = "Gig")
        val library = listOf(first.copy(description = "edited one"), first.copy(fileName = "gig_2.setlist.json", description = "edited two"))

        // Both as the backup has them, where they differ, and where they were still the same.
        listOf("two", first.description).forEach { second ->
            val files = replacingSetlists(library, "gig.setlist.json" to first, "gig_2.setlist.json" to first.copy(description = second))
            assertEquals(mapOf("gig.setlist.json" to first.description, "gig_2.setlist.json" to second), files.mapValues { it.value.description })
        }
        // And the second on its own leaves the first alone.
        assertEquals(
            mapOf("gig.setlist.json" to "edited one", "gig_2.setlist.json" to "two"),
            replacingSetlists(library, "gig_2.setlist.json" to first.copy(description = "two")).mapValues { it.value.description },
        )
    }

    @Test
    fun `a setlist replaces the library one it was asked about even where the batch brings it twice`() = runTest {
        val library = setlist(entries = listOf("a.cho")).copy(fileName = "gig.setlist.json", title = "Gig")
        val edited = library.copy(description = "edited")

        assertEquals(mapOf(library.fileName to edited), replacingSetlists(listOf(library), library.fileName to edited, library.fileName to edited))
    }

    @Test
    fun `a replacement confirmed for a setlist deleted meanwhile does not go over another one`() = runTest {
        val first = setlist(entries = listOf("a.cho")).copy(fileName = "gig.setlist.json", title = "Gig")
        val second = first.copy(fileName = "gig_2.setlist.json", description = "two")
        val files = replacingSetlists(listOf(first), "gig_2.setlist.json" to first.copy(description = "edited"), plannedAgainst = listOf(first, second))

        assertEquals(mapOf("gig.setlist.json" to first.description, "gig_2.setlist.json" to "edited"), files.mapValues { it.value.description })
    }

    @Test
    fun `an undated setlist that replaces a library one keeps its date and one kept next to it keeps the import’s`() = runTest {
        val planned = LocalDate(2026, 1, 10)
        // What parsing gives a file that names no day: the day it is imported on.
        val today = LocalDate(2026, 10, 6)
        val library = setlist(entries = listOf("a.cho")).copy(fileName = "gig.setlist.json", title = "Gig", date = planned)
        fun incoming(vararg entries: List<String>) = entries.map {
            ImportPlanner.IncomingSetlist(
                setlist = library.copy(date = today, entries = it.map(Setlist::Entry)),
                sourceFileName = library.fileName,
                isDated = false,
            )
        }
        suspend fun importing(incoming: List<ImportPlanner.IncomingSetlist>, resolution: ImportConflictResolution) = FakeSetlistRepository().also { setlists ->
            setlists.files[library.fileName] = library
            val plan = ImportPlan(
                setlists = ImportPlanner.planSetlists(incoming = incoming, librarySetlists = listOf(library), songFileNames = emptyMap()),
            )
            ImportFilesUseCaseImpl(songRepository = FakeSongRepository(files = mutableMapOf()), setlistRepository = setlists, logger = Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan, choosing(resolution))
        }

        assertEquals(planned, importing(incoming(listOf("b.cho")), ImportConflictResolution.REPLACE).files.getValue("gig.setlist.json").date)
        assertEquals(today, importing(incoming(listOf("b.cho")), ImportConflictResolution.KEEP_BOTH).files.getValue("gig_2.setlist.json").date)
        importing(incoming(listOf("b.cho"), listOf("c.cho")), ImportConflictResolution.REPLACE).files.let { files ->
            assertEquals(listOf(Setlist.Entry("b.cho")), files.getValue("gig.setlist.json").entries)
            assertEquals(planned, files.getValue("gig.setlist.json").date)
            assertEquals(listOf(Setlist.Entry("c.cho")), files.getValue("gig_2.setlist.json").entries)
            assertEquals(today, files.getValue("gig_2.setlist.json").date)
        }
    }

    @Test
    fun `an undated setlist that replaces a library one keeps its countdown and a dated one brings its own`() = runTest {
        val library = setlist(entries = listOf("a.cho")).copy(
            fileName = "gig.setlist.json",
            title = "Gig",
            date = LocalDate(2026, 1, 10),
            isCountdownShown = true,
        )
        suspend fun replacing(incoming: Setlist, isDated: Boolean = true) = FakeSetlistRepository().let { setlists ->
            setlists.files[library.fileName] = library
            val plan = ImportPlan(
                setlists = ImportPlanner.planSetlists(
                    incoming = listOf(ImportPlanner.IncomingSetlist(setlist = incoming, sourceFileName = library.fileName, isDated = isDated)),
                    librarySetlists = listOf(library),
                    songFileNames = emptyMap(),
                ),
            )
            assertEquals(listOf(ImportPlan.Status.CONFLICTING), plan.setlists.map { it.status })
            ImportFilesUseCaseImpl(songRepository = FakeSongRepository(files = mutableMapOf()), setlistRepository = setlists, logger = Logger.Standard, imageRepository = FakeImageRepository(), importStagingRepository = FakeStaging())
                .invoke(plan, choosing(ImportConflictResolution.REPLACE))
            setlists.files.getValue(library.fileName)
        }

        replacing(library.copy(date = LocalDate(2026, 10, 6), isCountdownShown = false, description = "Changed"), isDated = false).let { written ->
            assertEquals("Changed", written.description)
            assertEquals(library.date, written.date)
            assertEquals(true, written.isCountdownShown)
        }
        assertEquals(false, replacing(library.copy(isCountdownShown = false)).isCountdownShown)
    }

    @Test
    fun `an import that fails halfway still puts what it wrote into the list`() = runTest {
        val songs = FakeSongRepository(files = mutableMapOf(), failingImport = 2)
        val plan = ImportPlan(
            songs = listOf("one.cho", "two.cho", "three.cho").map {
                ImportPlan.SongEntry(fileName = it, text = A, status = ImportPlan.Status.NEW, sourceFileName = null)
            },
        )

        val result = ImportFilesUseCaseImpl(songRepository = songs, setlistRepository = FakeSetlistRepository(), logger = Logger.Standard, imageRepository = FakeImageRepository(), importStagingRepository = FakeStaging())
            .invoke(plan, ImportChoices())

        assertTrue(result.isFailed)
        assertEquals(listOf("one.cho", "two.cho"), result.importedSongFileNames)
        assertEquals(listOf("three.cho"), result.failedFileNames)
        assertTrue(result.unprocessedFileNames.isEmpty())
        assertEquals(listOf("one.cho", "two.cho"), songs.adopted)
        assertEquals(0, songs.rescanCount)
    }

    @Test
    fun `a stopped bulk import reports the failed source and every unprocessed entry`() = runTest {
        val songs = FakeSongRepository(mutableMapOf(), failingImport = 1)
        val setlists = FakeSetlistRepository()
        val plan = ImportPlan(
            songs = (1..4).map {
                ImportPlan.SongEntry("$it.cho", A, ImportPlan.Status.NEW, "source$it.txt", isConverted = true)
            },
            setlists = listOf(ImportPlan.SetlistEntry("set.setlist.json", setlist(listOf("source1.txt")), ImportPlan.Status.NEW, "source.json")),
        )
        val result = ImportFilesUseCaseImpl(songs, setlists, Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan, ImportChoices())
        assertTrue(result.isFailed)
        assertEquals(listOf("1.cho"), result.importedSongFileNames)
        assertEquals(listOf("1.cho"), result.convertedSongFileNames)
        assertEquals(listOf("source2.txt"), result.failedFileNames)
        assertEquals(listOf("source3.txt", "source4.txt", "source.json"), result.unprocessedFileNames)
        assertTrue(setlists.files.isEmpty())
    }

    @Test
    fun `an import stopped by a full disk says so and any other failure does not`() = runTest {
        val plan = ImportPlan(songs = listOf(ImportPlan.SongEntry("one.cho", A, ImportPlan.Status.NEW, null)))
        val failureFor = { exception: Exception ->
            FakeSongRepository(mutableMapOf(), failingImport = 0, importFailure = exception).let { songs ->
                ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging())
            }
        }
        assertEquals(ImportResult.Failure.NO_SPACE, failureFor(IllegalStateException("Could not write.", OutOfSpaceException()))(plan, ImportChoices()).failure)
        assertEquals(ImportResult.Failure.OTHER, failureFor(IllegalStateException("Permission denied"))(plan, ImportChoices()).failure)
    }

    @Test
    fun `progress counts duplicates and left-out conflicts without counting them as imported`() = runTest {
        val songs = FakeSongRepository(mutableMapOf("duplicate.cho" to A, "conflict.cho" to B))
        val events = mutableListOf<ImportProgress>()
        val plan = ImportPlan(songs = listOf(
            ImportPlan.SongEntry("new.cho", A, ImportPlan.Status.NEW, null),
            ImportPlan.SongEntry("duplicate.cho", A, ImportPlan.Status.IDENTICAL, null),
            ImportPlan.SongEntry("conflict.cho", A, ImportPlan.Status.CONFLICTING, null),
        ))
        val result = ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan, plan.leavingOutConflicts(), onProgress = events::add)
        val importing = events.filter { it.phase == ImportProgress.Phase.IMPORTING }
        assertEquals(listOf(0, 1, 2, 3), importing.map { it.completed })
        assertTrue(importing.all { it.total == 3 })
        assertEquals(ImportProgress.Phase.FINISHING, events.last().phase)
        assertEquals(listOf("new.cho"), result.importedSongFileNames)
        assertEquals(listOf("duplicate.cho"), result.duplicateFileNames)
        assertEquals(listOf("conflict.cho"), result.leftOutFileNames)
        assertTrue(result.skippedFiles.namesOf(SkippedFile.Reason.UNSUPPORTED).isEmpty())
        assertFalse(result.isFailed)
    }

    @Test
    fun `preparation reports expanded archive files and compares before writing`() = runTest {
        val songs = FakeSongRepository(mutableMapOf())
        val events = mutableListOf<ImportProgress>()
        val staging = FakeStaging()
        val archive = FakeArchiveRepository(staging = staging) { _, _ ->
            listOf(ImportedFile("one.cho", A.encodeToByteArray()), ImportedFile("two.cho", B.encodeToByteArray()))
        }
        val plan = prepare(songs, archive = archive).invoke(listOf(staging.received(ImportedFile("bulk.zip", byteArrayOf(1)))), events::add)
        assertEquals(2, plan.songs.size)
        assertEquals("bulk.zip", events.first().fileName)
        assertEquals(1, events.first().total)
        val reading = events.filter { it.phase == ImportProgress.Phase.READING }
        assertEquals(listOf(0, 1, 2), reading.map { it.completed })
        assertTrue(reading.all { it.total == 2 })
        assertEquals(ImportProgress.Phase.COMPARING, events.last().phase)
        assertTrue(songs.importCalls.isEmpty())
    }

    @Test
    fun `a setlist failure reports completed songs and setlists without attempting the remainder`() = runTest {
        val songs = FakeSongRepository(mutableMapOf())
        val setlists = FakeSetlistRepository(failingImport = 1)
        val plan = ImportPlan(
            songs = listOf(ImportPlan.SongEntry("song.cho", A, ImportPlan.Status.NEW, "source.cho")),
            setlists = (1..3).map { index ->
                val incoming = setlist(listOf("source.cho")).copy(fileName = "set$index.setlist.json", title = "Set $index")
                ImportPlan.SetlistEntry(incoming.fileName, incoming, ImportPlan.Status.NEW, "source$index.json")
            },
        )
        val result = ImportFilesUseCaseImpl(songs, setlists, Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan, ImportChoices())
        assertTrue(result.isFailed)
        assertEquals(listOf("song.cho"), result.importedSongFileNames)
        assertEquals(listOf("set1.setlist.json"), result.importedSetlistFileNames)
        assertEquals(listOf("source2.json"), result.failedFileNames)
        assertEquals(listOf("source3.json"), result.unprocessedFileNames)
        assertEquals(listOf("set1.setlist.json"), setlists.adopted)
        assertEquals("song.cho", setlists.files.values.single().entries.single().songFileName)
    }

    @Test
    fun `cancellation still propagates and adopts the files already written`() = runTest {
        val songs = FakeSongRepository(mutableMapOf(), failingImport = 1, importFailure = CancellationException())
        val plan = ImportPlan(songs = listOf("one.cho", "two.cho").map {
            ImportPlan.SongEntry(it, A, ImportPlan.Status.NEW, null)
        })
        assertFailsWith<CancellationException> {
            ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan, ImportChoices())
        }
        assertEquals(listOf("one.cho"), songs.adopted)
    }

    @Test
    fun `a new song left out is not written and is named as left out`() = runTest {
        val songs = FakeSongRepository(files = mutableMapOf())
        val plan = ImportPlan(
            songs = listOf(
                ImportPlan.SongEntry(fileName = "a.cho", text = A, status = ImportPlan.Status.NEW, sourceFileName = "a.cho"),
                ImportPlan.SongEntry(fileName = "b.cho", text = B, status = ImportPlan.Status.NEW, sourceFileName = "b.cho"),
            ),
        )

        val result = ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging())
            .invoke(plan, ImportChoices(leftOut = setOf(ImportEntryKey(ImportEntryKey.Kind.SONG, 0))))

        assertEquals(mapOf("b.cho" to B), songs.files)
        assertEquals(listOf("b.cho"), result.importedSongFileNames)
        assertEquals(listOf("a.cho"), result.leftOutFileNames)
    }

    @Test
    fun `a new song left out is reported by the file it arrived in`() = runTest {
        val setlists = FakeSetlistRepository()
        val plan = ImportPlan(
            songs = listOf(
                ImportPlan.SongEntry(fileName = "artist-title.cho", text = A, status = ImportPlan.Status.NEW, sourceFileName = "title.cho"),
            ),
            setlists = listOf(
                ImportPlan.SetlistEntry("set.setlist.json", setlist(listOf("title.cho")), ImportPlan.Status.NEW, "set.setlist.json"),
            ),
        )

        val result = ImportFilesUseCaseImpl(FakeSongRepository(files = mutableMapOf()), setlists, Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging())
            .invoke(plan, ImportChoices(leftOut = setOf(ImportEntryKey(ImportEntryKey.Kind.SONG, 0))))

        assertEquals(listOf("title.cho"), result.leftOutFileNames)
        assertEquals(listOf("title.cho"), setlists.files.values.single().entries.map { it.songFileName })
    }

    @Test
    fun `a setlist whose one song was left out is written naming the file it arrived as`() = runTest {
        val songs = FakeSongRepository(files = mutableMapOf())
        val setlists = FakeSetlistRepository()
        val plan = ImportPlan(
            songs = listOf(ImportPlan.SongEntry(fileName = "foo.cho", text = A, status = ImportPlan.Status.NEW, sourceFileName = "Foo.cho")),
            setlists = listOf(
                ImportPlan.SetlistEntry(
                    fileName = "set.setlist.json",
                    setlist = setlist(entries = listOf("Foo.cho")),
                    status = ImportPlan.Status.NEW,
                    sourceFileName = "set.setlist.json",
                ),
            ),
        )

        ImportFilesUseCaseImpl(songs, setlists, Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan, ImportChoices(leftOut = setOf(ImportEntryKey(ImportEntryKey.Kind.SONG, 0))))

        assertTrue(songs.files.isEmpty())
        assertEquals(listOf("Foo.cho"), setlists.files.values.single().entries.map { it.songFileName })
    }

    @Test
    fun `one conflict is replaced and another kept next to its library song in one batch`() = runTest {
        val songs = FakeSongRepository(files = mutableMapOf("a.cho" to A, "b.cho" to A))
        val plan = ImportPlan(
            songs = listOf(
                ImportPlan.SongEntry(fileName = "a.cho", text = B, status = ImportPlan.Status.CONFLICTING, sourceFileName = "a.cho"),
                ImportPlan.SongEntry(fileName = "b.cho", text = B, status = ImportPlan.Status.CONFLICTING, sourceFileName = "b.cho"),
            ),
        )
        val choices = ImportChoices(conflictResolutions = mapOf(ImportEntryKey(ImportEntryKey.Kind.SONG, 0) to ImportConflictResolution.REPLACE))

        ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging()).invoke(plan, choices)

        assertEquals(mapOf("a.cho" to B, "b.cho" to A, "b_2.cho" to B), songs.files)
    }

    @Test
    fun `a left-out conflicting setlist is not written - even where the songs made it a conflict`() = runTest {
        val setlists = FakeSetlistRepository()
        setlists.files["set.setlist.json"] = setlist(entries = listOf("a.cho"))
        val plan = ImportPlan(
            setlists = listOf(
                ImportPlan.SetlistEntry(
                    fileName = "set.setlist.json",
                    setlist = setlist(entries = listOf("b.cho")),
                    status = ImportPlan.Status.NEW,
                    sourceFileName = "set.setlist.json",
                ),
            ),
        )

        val result = ImportFilesUseCaseImpl(FakeSongRepository(files = mutableMapOf()), setlists, Logger.Standard, FakeImageRepository(), importStagingRepository = FakeStaging())
            .invoke(plan, ImportChoices(leftOut = setOf(ImportEntryKey(ImportEntryKey.Kind.SETLIST, 0))))

        assertEquals(listOf("set.setlist.json"), setlists.files.keys.toList())
        assertEquals(listOf("set.setlist.json"), result.leftOutFileNames)
    }

    @Test
    fun `a song names the pictures it brings by their library names which is the one change to its text`() = runTest {
        val songs = FakeSongRepository(mutableMapOf())
        val images = FakeImageRepository()
        val chart = FakeImageRepository.picture(1)
        val archive = FakeArchiveRepository(staging = images.staging) { _, _ ->
            listOf(
                ImportedFile(
                    name = "a.cho",
                    bytes = "{title: A}\n{image: src=chart.png}\n{image: src=gone.png}\n{image: src=photo.heic}\n{image: src=notes.png}\n".encodeToByteArray(),
                    images = listOf(
                        ImportedImage("chart.png", IncomingContent.Bytes(chart), null),
                        ImportedImage("gone.png", null, ImportedImage.Problem.MISSING),
                        ImportedImage("photo.heic", IncomingContent.Bytes(FakeImageRepository.HEIC), null),
                        ImportedImage("notes.png", IncomingContent.Bytes("{title: B}".encodeToByteArray()), null),
                    ),
                ),
            )
        }

        val plan = prepare(songs, archive = archive, images = images)(listOf(images.staging.received(ImportedFile("songs.zip", byteArrayOf(1)))))
        val name = (images.libraryNameOf(chart) as ImageIntake.Accepted).name
        val entry = plan.songs.single()

        assertEquals(
            listOf(name to null, null to ImportedImage.Problem.MISSING, null to ImportedImage.Problem.UNSUPPORTED_FORMAT, null to ImportedImage.Problem.NOT_AN_IMAGE),
            entry.images.map { it.name to it.problem },
        )
        assertEquals(setOf(name, "gone.png", "photo.heic", "notes.png"), ChordProImages.referencedSources(entry.text))
        assertEquals(entry.text.replace(name, "chart.png"), ChordProPrettifier.prettify("{title: A}\n{image: src=chart.png}\n{image: src=gone.png}\n{image: src=photo.heic}\n{image: src=notes.png}\n"))
        assertTrue(images.library.isEmpty())

        ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, images, importStagingRepository = images.staging).invoke(plan, ImportChoices())

        assertEquals(listOf(name), images.added)
        assertEquals(entry.text, songs.files.getValue("a.cho"))
    }

    @Test
    fun `a pasted song brings the pictures it names by their addresses - written on Import under their library names`() = runTest {
        val songs = FakeSongRepository(mutableMapOf())
        val images = FakeImageRepository()
        val chart = FakeImageRepository.picture(1)
        val downloads = FakeImportDownloadRepository(mapOf(CHART_LINK to chart, PAGE_LINK to "<html></html>".encodeToByteArray()))
        val text = "{title: A}\n{image: src=$CHART_LINK}\n{image: src=$GONE_LINK}\n{image: src=$PAGE_LINK}\n{image: src=$CHART_LINK}\n"

        val plan = prepare(songs, images = images, downloads = downloads)(listOf(ImportedFile("pasted.txt", text.encodeToByteArray())))
        val name = (images.libraryNameOf(chart) as ImageIntake.Accepted).name
        val entry = plan.songs.single()

        assertEquals(listOf(CHART_LINK, GONE_LINK, PAGE_LINK).sorted(), downloads.asked.sorted())
        assertEquals(listOf(name to null, null to ImportedImage.Problem.NOT_AN_IMAGE), entry.images.map { it.name to it.problem })
        assertEquals(setOf(name, GONE_LINK, PAGE_LINK), ChordProImages.referencedSources(entry.text))
        assertTrue(images.library.isEmpty())

        ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, images, importStagingRepository = images.staging).invoke(plan, ImportChoices())

        assertEquals(listOf(name), images.added)
        assertEquals(entry.text, songs.files.getValue("a.cho"))
    }

    @Test
    fun `with the Features switch off - no address a song names is asked`() = runTest {
        val downloads = FakeImportDownloadRepository(mapOf(CHART_LINK to FakeImageRepository.picture(1)))
        val images = FakeImageRepository()
        val text = "{title: A}\n{image: src=$CHART_LINK}\n"
        val plan = PrepareImportUseCaseImpl(
            archiveRepository = FakeArchiveRepository(),
            songRepository = FakeSongRepository(mutableMapOf()),
            songContentRepository = object : SongContentRepositoryStub() {
                override suspend fun loadSongContent(fileName: String, useCache: Boolean): SongContent? = null
            },
            setlistRepository = FakeSetlistRepository(),
            styleRepository = FakeStyleRepository(),
            documentRepository = object : DocumentRepository {
                override suspend fun extract(file: ImportedFile): ChordSheet? = null
            },
            imageRepository = images,
            pictureLinks = incomingPictureLinks(downloads = downloads, images = images, isEnabled = false),
            pageCropper = FakePageCropper(),
            logger = Logger.Standard,
        )(listOf(ImportedFile("a.cho", text.encodeToByteArray())))

        assertTrue(downloads.asked.isEmpty())
        assertEquals(setOf(CHART_LINK), ChordProImages.referencedSources(plan.songs.single().text))
        assertTrue(plan.songs.single().images.isEmpty())
    }

    @Test
    fun `a song identical but for what the archive called its pictures is already there and brings back a picture the library lost`() = runTest {
        val chart = FakeImageRepository.picture(1)
        val images = FakeImageRepository()
        val name = (images.libraryNameOf(chart) as ImageIntake.Accepted).name
        val library = ChordProPrettifier.prettify("{title: A}\n{image: src=$name}\n")
        val songs = FakeSongRepository(mutableMapOf("a.cho" to library))
        val asExported = ImportedFile("a.cho", library.encodeToByteArray(), images = listOf(ImportedImage(name, IncomingContent.Bytes(chart), null)))
        val renamed = ImportedFile("b.cho", "{title: A}\n{image: src=\"My chart.png\"}\n".encodeToByteArray(), images = listOf(ImportedImage("My chart.png", IncomingContent.Bytes(chart), null)))

        listOf(asExported, renamed).forEach { file ->
            val archive = FakeArchiveRepository(staging = images.staging) { _, _ -> listOf(file) }
            val plan = prepare(songs, archive = archive, images = images)(listOf(images.staging.received(ImportedFile("songs.zip", byteArrayOf(1)))))
            assertEquals(ImportPlan.Status.IDENTICAL, plan.songs.single().status)

            val result = ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, images, importStagingRepository = images.staging).invoke(plan, ImportChoices())

            assertEquals(listOf("a.cho"), result.duplicateFileNames)
            assertEquals(mapOf("a.cho" to library), songs.files)
            assertTrue(chart.contentEquals(images.library[name]))
        }
        assertEquals(listOf(name, name), images.added)
    }

    @Test
    fun `a picture whose planned name another picture took meanwhile is named by the name it was stored under`() = runTest {
        val songs = FakeSongRepository(mutableMapOf())
        val images = FakeImageRepository()
        val chart = FakeImageRepository.picture(1)
        val file = ImportedFile("a.cho", "{title: A}\n{image: src=chart.png}\n".encodeToByteArray(), images = listOf(ImportedImage("chart.png", IncomingContent.Bytes(chart), null)))
        val archive = FakeArchiveRepository(staging = images.staging) { _, _ -> listOf(file) }
        val plan = prepare(songs, archive = archive, images = images)(listOf(images.staging.received(ImportedFile("songs.zip", byteArrayOf(1)))))
        val planned = plan.songs.single().images.single().name!!
        images.library[planned] = FakeImageRepository.picture(2)

        ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, images, importStagingRepository = images.staging).invoke(plan, ImportChoices())

        val stored = images.added.single()
        assertEquals(planned.length + 1, stored.length)
        assertEquals(setOf(stored), ChordProImages.referencedSources(songs.files.getValue("a.cho")))
    }

    @Test
    fun `a song exported with its pictures imports into another library with its pictures under the same names and its text unchanged`() = runTest {
        val source = FakeImageRepository()
        val name = source.store(FakeImageRepository.picture(1))
        val text = ChordProPrettifier.prettify("{title: A}\n{image: src=$name}\n")
        val archive = FakeArchiveRepository()
        ExportSongsUseCaseImpl(
            songRepository = object : SongRepositoryStub() {
                override fun importFileName(fallbackTitle: String, text: String) = "a.cho"
            },
            songContentRepository = object : SongContentRepositoryStub() {
                override suspend fun loadSongContent(fileName: String, useCache: Boolean) = SongContent(fileName, text)
            },
            archiveRepository = archive,
            exportFileRepository = FakeExportFileRepository(),
            imageRepository = source,
            followedRepository = FollowedRepositoryStub(),
        ).invoke(listOf("a.cho"), isArchive = false, leftOut = emptySet()) { _, text -> text }
        // What unpacking finds for the song: the picture its directive names, in the archive's images/ folder.
        val exported = ImportedFile(
            name = "a.cho",
            bytes = archive.packed.getValue("a.cho"),
            images = listOf(ImportedImage(name, IncomingContent.Bytes(archive.packed.getValue("images/$name")), null)),
        )
        val songs = FakeSongRepository(mutableMapOf())
        val target = FakeImageRepository()

        val unpacking = FakeArchiveRepository(staging = target.staging) { _, _ -> listOf(exported) }
        val plan = prepare(songs, archive = unpacking, images = target)(listOf(target.staging.received(ImportedFile("a.zip", byteArrayOf(1)))))
        ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, target, importStagingRepository = target.staging).invoke(plan, ImportChoices())

        assertEquals(text, songs.files.getValue("a.cho"))
        assertEquals(source.library.keys, target.library.keys)
        assertTrue(source.library.getValue(name).contentEquals(target.library.getValue(name)))
    }

    @Test
    fun `a song brings the files attached to it under their library names and names those it cannot bring as they arrived`() = runTest {
        val songs = FakeSongRepository(mutableMapOf())
        val images = FakeImageRepository()
        val sheet = "%PDF sheet".encodeToByteArray()
        val text = "{title: A}\n{meta: attachment sheet.pdf Sheet.pdf}\n{meta: attachment gone.mp3 Take}\n{meta: attachment run.exe Tool}\n"
        val archive = FakeArchiveRepository(staging = images.staging) { _, _ ->
            listOf(
                ImportedFile(
                    name = "a.cho",
                    bytes = text.encodeToByteArray(),
                    images = listOf(
                        ImportedImage("sheet.pdf", IncomingContent.Bytes(sheet), null, isAttachment = true),
                        ImportedImage("gone.mp3", null, ImportedImage.Problem.MISSING, isAttachment = true),
                        ImportedImage("run.exe", IncomingContent.Bytes(byteArrayOf(1)), null, isAttachment = true),
                    ),
                ),
            )
        }

        val plan = prepare(songs, archive = archive, images = images)(listOf(images.staging.received(ImportedFile("songs.zip", byteArrayOf(1)))))
        val name = (images.libraryNameOfAttachment(sheet, "pdf") as ImageIntake.Accepted).name
        val entry = plan.songs.single()

        assertEquals(
            listOf(name to null, null to ImportedImage.Problem.MISSING, null to ImportedImage.Problem.UNSUPPORTED_FORMAT),
            entry.images.map { it.name to it.problem },
        )
        assertTrue(entry.images.all { it.isAttachment })
        assertEquals(setOf(name, "gone.mp3", "run.exe"), ChordProAttachments.referencedSources(entry.text))

        ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, images, importStagingRepository = images.staging).invoke(plan, ImportChoices())

        assertEquals(listOf(name), images.added)
        assertTrue(images.library.getValue(name).contentEquals(sheet))
        assertEquals(entry.text, songs.files.getValue("a.cho"))
    }

    @Test
    fun `a song left out of the import leaves its pictures out too`() = runTest {
        val songs = FakeSongRepository(mutableMapOf())
        val images = FakeImageRepository()
        val file = ImportedFile("a.cho", "{title: A}\n{image: src=chart.png}\n".encodeToByteArray(), images = listOf(ImportedImage("chart.png", IncomingContent.Bytes(FakeImageRepository.picture(1)), null)))
        val archive = FakeArchiveRepository(staging = images.staging) { _, _ -> listOf(file) }
        val plan = prepare(songs, archive = archive, images = images)(listOf(images.staging.received(ImportedFile("songs.zip", byteArrayOf(1)))))

        ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, images, importStagingRepository = images.staging).invoke(plan, ImportChoices(leftOut = setOf(ImportEntryKey(ImportEntryKey.Kind.SONG, 0))))

        assertTrue(images.added.isEmpty())
        assertTrue(songs.files.isEmpty())
    }

    @Test
    fun `an archive’s pictures and attachments leave the staging once imported`() = runTest {
        val songs = FakeSongRepository(mutableMapOf("b.cho" to "{title: B}\n"))
        val images = FakeImageRepository()
        val plan = prepare(songs, archive = picturesArchive(images), images = images)(listOf(images.staging.received(ImportedFile("songs.zip", byteArrayOf(1)))))

        ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, images, importStagingRepository = images.staging).invoke(plan, plan.leavingOutConflicts())

        assertTrue(images.staging.files.keys.none { it.endsWith(".png") || it.endsWith(".pdf") }, "Left in the staging: ${images.staging.files.keys}")
    }

    @Test
    fun `a move failing midway leaves its song unwritten and what it moved before to the prune`() = runTest {
        val songs = FakeSongRepository(mutableMapOf())
        val images = FakeImageRepository()
        val plan = prepare(songs, archive = picturesArchive(images), images = images)(listOf(images.staging.received(ImportedFile("songs.zip", byteArrayOf(1)))))
        val moved = mutableListOf<String>()
        images.staging.beforeMove = { file -> if (moved.size == 1) throw IllegalStateException("The disk went away.") else moved += file.name }

        val result = ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, images, importStagingRepository = images.staging).invoke(plan, ImportChoices())

        assertTrue(result.isFailed)
        assertEquals(emptyMap(), songs.files)
        val written = images.added.single()
        // Named by no song the library holds, which is what the prune deletes once the kept block ends.
        assertTrue(images.library.containsKey(written))
        assertTrue(songs.files.values.none { written in it })
    }

    @Test
    fun `a staged file gone between the plan and the write fails the import before anything is written`() = runTest {
        val songs = FakeSongRepository(mutableMapOf())
        val images = FakeImageRepository()
        val plan = prepare(songs, archive = picturesArchive(images), images = images)(listOf(images.staging.received(ImportedFile("songs.zip", byteArrayOf(1)))))
        images.staging.files.keys.removeAll { it.endsWith(".pdf") }

        assertFailsWith<StagedFileMissingException> {
            ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, images, importStagingRepository = images.staging).invoke(plan, ImportChoices())
        }

        assertEquals(emptyMap(), songs.files)
        assertTrue(songs.adopted.isEmpty())
        assertTrue(images.library.isEmpty())
    }

    @Test
    fun `a large staged import lets go of the kept pictures between shares - with the songs written so far adopted first`() = runTest {
        val songs = FakeSongRepository(mutableMapOf())
        val adoptedAtEachRelease = mutableListOf<List<String>>()
        val images = object : ImageRepositoryStub() {
            override suspend fun <T> withImagesKept(block: suspend (LibraryImageWriter) -> T): T = block(
                object : LibraryImageWriter {
                    override val heldNames = emptySet<String>()

                    override suspend fun addImage(content: IncomingContent) = ImageIntake.Accepted((content as IncomingContent.Staged).file.name)

                    override suspend fun addAttachment(content: IncomingContent, extension: String): ImageIntake = error("Not expected.")

                    override suspend fun moveDraftImages(names: Set<String>): Map<String, String> = error("Not expected.")
                },
            ).also { adoptedAtEachRelease += songs.adopted.toList() }
        }
        val half = ImportFilesUseCaseImpl.MAX_STAGED_BYTES_PER_HOLD / 2
        val plan = ImportPlan(
            songs = listOf("a", "b", "c").map { title ->
                val picture = StagedFile(name = "$title.png", size = half, sha256Hex = title)
                ImportPlan.SongEntry(
                    fileName = "$title.cho",
                    text = "{title: $title}\n{image: src=$title.png}\n",
                    status = ImportPlan.Status.NEW,
                    sourceFileName = "$title.cho",
                    images = listOf(ImportPlan.SongImage(source = "$title.png", name = "$title.png", content = IncomingContent.Staged(picture), problem = null)),
                )
            },
        )
        val staging = object : FakeStaging() {
            override suspend fun isIntact(file: StagedFile) = true
        }

        val result = ImportFilesUseCaseImpl(songs, FakeSetlistRepository(), Logger.Standard, images, importStagingRepository = staging).invoke(plan, ImportChoices())

        assertEquals(listOf("a.cho", "b.cho", "c.cho"), result.importedSongFileNames)
        assertEquals(listOf(listOf("a.cho", "b.cho"), listOf("a.cho", "b.cho", "c.cho")), adoptedAtEachRelease)
    }

    /** An archive of a song naming two pictures and an attachment, and a song of the library brought again with one of them. */
    private fun picturesArchive(images: FakeImageRepository) = FakeArchiveRepository(staging = images.staging) { _, _ ->
        val chart = ImportedImage("chart.png", IncomingContent.Bytes(FakeImageRepository.picture(1)), null)
        listOf(
            ImportedFile(
                name = "a.cho",
                bytes = "{title: A}\n{image: src=chart.png}\n{image: src=photo.png}\n{meta: attachment sheet.pdf Sheet}\n".encodeToByteArray(),
                images = listOf(
                    chart,
                    ImportedImage("photo.png", IncomingContent.Bytes(FakeImageRepository.picture(2)), null),
                    ImportedImage("sheet.pdf", IncomingContent.Bytes("%PDF sheet".encodeToByteArray()), null, isAttachment = true),
                ),
            ),
            ImportedFile(name = "b.cho", bytes = "{title: B}\n{image: src=chart.png}\n".encodeToByteArray(), images = listOf(chart)),
        )
    }

    @Test
    fun `a picture chosen on its own is handed over as one and a file only named like one is skipped`() = runTest {
        val photo = ImportedFile("Photo.png", FakeImageRepository.picture(1))
        val heic = ImportedFile("scan.heic", FakeImageRepository.HEIC)
        val fake = ImportedFile("notes.png", "{title: B}".encodeToByteArray())

        val plan = prepare(FakeSongRepository(mutableMapOf()))(listOf(photo, heic, fake))

        assertEquals(listOf(photo, heic), plan.imageFiles)
        assertEquals(listOf("notes.png"), plan.skippedFiles.namesOf(SkippedFile.Reason.UNSUPPORTED))
        assertTrue(plan.songs.isEmpty())
    }

    @Test
    fun `a picture chosen on its own and left unread for its size is reported as too large`() = runTest {
        val plan = prepare(FakeSongRepository(mutableMapOf()))(listOf(ImportedFile.unread("huge.jpg", ImportedFile.UnreadReason.TOO_LARGE)))

        assertEquals(listOf("huge.jpg"), plan.skippedFiles.namesOf(SkippedFile.Reason.OVERSIZED))
        assertTrue(plan.skippedFiles.namesOf(SkippedFile.Reason.UNSUPPORTED).isEmpty())
        assertTrue(plan.imageFiles.isEmpty())
    }

    @Test
    fun `an archive that was not staged is never unpacked and is oversized past what a selection reads whole`() = runTest {
        var unpacked = 0
        val archive = FakeArchiveRepository { _, _ -> emptyList<ImportedFile>().also { unpacked++ } }

        val plan = prepare(FakeSongRepository(mutableMapOf()), archive = archive)(
            listOf(ImportedFile("big.zip", ByteArray(ImportLimits.MAX_ARCHIVE_SIZE.toInt())), ImportedFile("bigger.zip", ByteArray(ImportLimits.MAX_ARCHIVE_SIZE.toInt() + 1))),
        )

        assertEquals(0, unpacked)
        assertEquals(listOf("bigger.zip"), plan.skippedFiles.namesOf(SkippedFile.Reason.OVERSIZED))
        assertEquals(listOf("big.zip"), plan.skippedFiles.namesOf(SkippedFile.Reason.UNREADABLE_FILE))
    }

    /** Numbers a taken name the way the storage layer does, `x_2`, `x_3`…, unless told to replace it. */
    private fun MutableMap<String, *>.freeName(fileName: String, extension: String): String {
        val name = fileName.removeSuffix(extension)
        return generateSequence(1) { it + 1 }
            .map { if (it == 1) fileName else "${name}_$it$extension" }
            .first { it !in this }
    }

    private inner class FakeSongRepository(
        val files: MutableMap<String, String>,
        private val failingImport: Int? = null,
        private val importFailure: Exception = IllegalStateException("Full"),
    ) : SongRepositoryStub() {
        val importCalls = mutableListOf<Pair<String, Boolean>>()
        val takenNamesPerCall = mutableListOf<Set<String>?>()
        val adopted = mutableListOf<String>()
        /** Every announcement of songs to come, with how many were written before it. */
        val noted = mutableListOf<Pair<List<String>, Int>>()
        var rescanCount = 0

        override suspend fun noteImporting(fileNames: Collection<String>) {
            noted += fileNames.toList() to importCalls.size
        }

        override suspend fun loadSongsIfNeeded() = files.keys.map { testSong(it) }

        override suspend fun rescan() {
            rescanCount++
        }

        override fun importFileName(fallbackTitle: String, text: String) = LibraryFiles.normalizedName(ChordProParser.parseMetadata(text).title ?: fallbackTitle) + ".cho"

        override suspend fun importSong(fileName: String, text: String, shouldReplace: Boolean, takenNames: Set<String>?): Song {
            if (importCalls.size == failingImport) throw importFailure
            importCalls += fileName to shouldReplace
            takenNamesPerCall += takenNames?.toSet()
            val storedName = if (shouldReplace) fileName else files.freeName(fileName, ".cho")
            files[storedName] = text
            return testSong(storedName)
        }

        override suspend fun adoptImported(songs: Collection<Song>) {
            adopted += songs.map { it.fileName }
        }
    }

    private open inner class FakeSetlistRepository(private val failingImport: Int? = null) : SetlistRepositoryStub() {
        val files = mutableMapOf<String, Setlist>()
        val adopted = mutableListOf<String>()

        override suspend fun loadSetlistsIfNeeded() = files.values.toList()

        override suspend fun importSetlist(setlist: Setlist, shouldReplace: Boolean): Setlist {
            if (files.size == failingImport) throw IllegalStateException("Full")
            val storedName = if (shouldReplace) setlist.fileName else files.freeName(setlist.fileName, ".setlist.json")
            return setlist.copy(fileName = storedName).also { files[storedName] = it }
        }

        override suspend fun adoptImported(setlists: Collection<Setlist>) {
            adopted += setlists.map { it.fileName }
        }
    }

    private fun choosing(resolution: ImportConflictResolution) = ImportChoices(conflictResolution = resolution)

    /** What Skip was before the review: every entry whose name is taken left unticked. */
    private fun ImportPlan.leavingOutConflicts() = ImportChoices(
        leftOut = songs.indices.filter { songs[it].status == ImportPlan.Status.CONFLICTING }.map { ImportEntryKey(ImportEntryKey.Kind.SONG, it) }.toSet() +
            setlists.indices.filter { setlists[it].status == ImportPlan.Status.CONFLICTING }.map { ImportEntryKey(ImportEntryKey.Kind.SETLIST, it) },
    )

    private companion object {
        const val A = "{title: Foo}\nA\n"
        const val B = "{title: Foo}\nB\n"
        const val CHART_LINK = "https://example.com/chart.png"
        const val GONE_LINK = "https://example.com/gone.png"
        const val PAGE_LINK = "https://example.com/chart"

        fun setlist(entries: List<String>) = testSetlist(fileName = "set.setlist.json", title = "Set", entries = entries)
    }
}
