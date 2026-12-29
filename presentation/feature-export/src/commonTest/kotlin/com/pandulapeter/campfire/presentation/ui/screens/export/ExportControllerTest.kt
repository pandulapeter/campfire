/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.export

import com.pandulapeter.campfire.chordpro.edit.ChordProExtra
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.library.ExportFileWriter
import com.pandulapeter.campfire.data.model.library.ExportedFile
import com.pandulapeter.campfire.data.model.preferences.PrintSettings
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.domain.api.export.ClearExportFilesUseCase
import com.pandulapeter.campfire.domain.api.export.CreateExportFileUseCase
import com.pandulapeter.campfire.domain.api.export.DiscardExportedFileUseCase
import com.pandulapeter.campfire.domain.api.export.ExportLibraryUseCase
import com.pandulapeter.campfire.domain.api.export.ExportSetlistUseCase
import com.pandulapeter.campfire.domain.api.export.ExportSongsUseCase
import com.pandulapeter.campfire.domain.api.export.FindLibraryExtrasUseCase
import com.pandulapeter.campfire.domain.api.export.IsExportedWithPicturesUseCase
import com.pandulapeter.campfire.domain.api.preferences.UpdateUserPreferencesUseCase
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.platform.FilePicker
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveCapo
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveTempo
import com.pandulapeter.campfire.presentation.ui.playing.Transpositions
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import com.pandulapeter.campfire.presentation.ui.print.PdfExportProgress
import com.pandulapeter.campfire.presentation.ui.rendering.testSongRenderer
import com.pandulapeter.campfire.presentation.ui.share.ShareTarget
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.state.PendingWrites
import com.pandulapeter.campfire.presentation.ui.state.songText.FakeSongFiles
import com.pandulapeter.campfire.presentation.ui.tabs.TabNoticeLabels
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import com.pandulapeter.campfire.presentation.ui.print.PrintSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExportControllerTest {

    private val setlist = Setlist(
        fileName = "gig.setlist.json", title = "Gig", description = "", date = LocalDate(2026, 1, 1), isArchived = false,
        entries = listOf(Setlist.Entry("a.cho"), Setlist.Entry("b.cho")), size = 0L,
    )
    private val setlistExport = DialogType.Export(setlist = setlist)
    private val songsExport = DialogType.Export(songs = listOf(song("a.cho"), song("b.cho"), song("c.cho")))

    /** What the export use cases were asked for, by what they hand out. */
    private val requests = mutableListOf<String>()
    private var libraryExport: ExportLibraryUseCase.Result? = null
    private var libraryExportFailure: Exception? = null

    /** What the library's search finds that an export could leave out. */
    private var libraryExtras = emptySet<ChordProExtra>()

    /** Where set, what a setlist's archive waits for before it is finished. */
    private var setlistExportGate: CompletableDeferred<Unit>? = null

    /** The exports discarded, by name. */
    private val discarded = mutableListOf<String>()
    private val picker = RecordingFilePicker()
    private var storedPreferences = testPreferences()

    private val asStored = { _: String, text: String -> text }

    @Test
    fun `a setlist’s files are saved whole and confirmed and the screen closes`() = runTest {
        val (controller, dialogHost, messageSink) = controller(visibleDialog = setlistExport)
        controller.exportFiles(picker, setlistExport, isShare = false, leftOut = emptySet(), rewrite = asStored)
        runCurrent()
        assertEquals(listOf("setlist gig.setlist.json"), requests)
        assertEquals(listOf("gig.zip"), picker.saved.map { it.name })
        assertEquals(listOf<Message>(Message.SetlistExported), messageSink.messages())
        assertNull(dialogHost.visibleDialog.value)
    }

    @Test
    fun `several songs are exported as an archive of them all`() = runTest {
        val (controller, _, messageSink) = controller(visibleDialog = songsExport)
        controller.exportFiles(picker, songsExport, isShare = false, leftOut = emptySet(), rewrite = asStored)
        runCurrent()
        assertEquals(listOf("songs [a.cho, b.cho, c.cho] archive: true"), requests)
        assertEquals(listOf<Message>(Message.SongsExported), messageSink.messages())
    }

    @Test
    fun `nothing is exported for a screen that is no longer shown`() = runTest {
        val (controller, _, _) = controller(visibleDialog = null)
        controller.exportFiles(picker, setlistExport, isShare = false, leftOut = emptySet(), rewrite = asStored)
        runCurrent()
        assertTrue(requests.isEmpty())
        assertTrue(picker.saved.isEmpty())
    }

    @Test
    fun `an archive finished for a screen that has gone is discarded rather than saved`() = runTest {
        val gate = CompletableDeferred<Unit>().also { setlistExportGate = it }
        val (controller, dialogHost, _) = controller(visibleDialog = setlistExport)
        controller.exportFiles(picker, setlistExport, isShare = false, leftOut = emptySet(), rewrite = asStored)
        runCurrent()
        dialogHost.setVisibleDialog(null)
        gate.complete(Unit)
        runCurrent()
        assertTrue(picker.saved.isEmpty())
        assertEquals(listOf("gig.zip"), discarded)
    }

    @Test
    fun `a share is not confirmed and leaves the screen open`() = runTest {
        val (controller, dialogHost, messageSink) = controller(visibleDialog = setlistExport)
        controller.exportFiles(picker, setlistExport, isShare = true, leftOut = emptySet(), rewrite = asStored)
        runCurrent()
        assertEquals(listOf("gig.zip"), picker.shared.map { it.name })
        assertTrue(messageSink.messages().isEmpty())
        assertEquals(setlistExport, dialogHost.visibleDialog.value)
    }

    @Test
    fun `a dismissed picker says nothing and leaves the screen open`() = runTest {
        picker.isSaved = false
        val (controller, dialogHost, messageSink) = controller(visibleDialog = setlistExport)
        controller.exportFiles(picker, setlistExport, isShare = false, leftOut = emptySet(), rewrite = asStored)
        runCurrent()
        assertTrue(messageSink.messages().isEmpty())
        assertEquals(setlistExport, dialogHost.visibleDialog.value)
    }

    @Test
    fun `an empty library is an export that failed`() = runTest {
        val (controller, _, messageSink) = controller(visibleDialog = null)
        controller.exportLibrary(picker)
        runCurrent()
        assertTrue(picker.saved.isEmpty())
        assertEquals(listOf<Message>(Message.ExportFailed), messageSink.messages())
    }

    @Test
    fun `a library too large to export says so rather than that the export failed`() = runTest {
        libraryExportFailure = ExportLibraryUseCase.TooLargeException(fileCount = 20_000, largestFileSize = 50L * 1024 * 1024)
        val (controller, _, messageSink) = controller(visibleDialog = null)
        controller.exportLibrary(picker)
        runCurrent()
        assertTrue(picker.saved.isEmpty())
        assertEquals(listOf<Message>(Message.LibraryTooLargeToExport), messageSink.messages())
    }

    @Test
    fun `a backup missing files says which instead of confirming`() = runTest {
        libraryExport = ExportLibraryUseCase.Result(file = zip("campfire.zip", size = 1), skippedFileNames = listOf("broken.cho"))
        val (controller, _, messageSink) = controller(visibleDialog = null)
        controller.exportLibrary(picker)
        runCurrent()
        assertEquals(listOf<Message>(Message.ExportSkippedFiles(listOf("broken.cho"))), messageSink.messages())
    }

    @Test
    fun `a backup too large to import back is saved with a warning`() = runTest {
        libraryExport = ExportLibraryUseCase.Result(file = zip("campfire.zip", size = ImportLimits.MAX_IMPORT_SIZE.toInt() + 1), skippedFileNames = emptyList())
        val (controller, _, messageSink) = controller(visibleDialog = null)
        controller.exportLibrary(picker)
        runCurrent()
        assertEquals(listOf("campfire.zip"), picker.saved.map { it.name })
        assertEquals(listOf<Message>(Message.ExportTooLargeToImport), messageSink.messages())
    }

    @Test
    fun `a backup compressed under the import limit that unpacks past it is saved with a warning`() = runTest {
        val file = zip("campfire.zip", size = 1_000).copy(unpackedSize = ImportLimits.MAX_IMPORT_SIZE + 1)
        libraryExport = ExportLibraryUseCase.Result(file = file, skippedFileNames = emptyList())
        val (controller, _, messageSink) = controller(visibleDialog = null)
        controller.exportLibrary(picker)
        runCurrent()
        assertEquals(listOf("campfire.zip"), picker.saved.map { it.name })
        assertEquals(listOf<Message>(Message.ExportTooLargeToImport), messageSink.messages())
    }

    @Test
    fun `a library holding anything to leave out is asked about before it is exported without it`() = runTest {
        libraryExtras = setOf(ChordProExtra.TAGS, ChordProExtra.BACKING)
        libraryExport = ExportLibraryUseCase.Result(file = zip("campfire.zip", size = 1), skippedFileNames = emptyList())
        val (controller, dialogHost, messageSink) = controller(visibleDialog = null)
        controller.exportLibrary(picker)
        runCurrent()
        assertTrue(requests.isEmpty())
        assertEquals<DialogType?>(DialogType.ExportLibrary(libraryExtras), dialogHost.visibleDialog.value)

        controller.exportLibrary(picker, leftOut = setOf(ChordProExtra.TAGS))
        runCurrent()
        assertEquals(listOf("library without: TAGS"), requests)
        assertEquals(listOf<Message>(Message.LibraryExported), messageSink.messages())
    }

    @Test
    fun `what is left out reaches the files of a setlist and of songs`() = runTest {
        val leftOut = setOf(ChordProExtra.DRAWINGS)
        val (setlistController, _, _) = controller(visibleDialog = setlistExport)
        setlistController.exportFiles(picker, setlistExport, isShare = true, leftOut = leftOut, rewrite = asStored)
        runCurrent()
        val (songsController, _, _) = controller(visibleDialog = songsExport)
        songsController.exportFiles(picker, songsExport, isShare = true, leftOut = leftOut, rewrite = asStored)
        runCurrent()
        assertEquals(listOf("setlist gig.setlist.json without: DRAWINGS", "songs [a.cho, b.cho, c.cho] archive: true without: DRAWINGS"), requests)
    }

    @Test
    fun `a second transfer is ignored while the first one runs`() = runTest {
        val (controller, _, _) = controller(visibleDialog = null)
        val gate = CompletableDeferred<Unit>()
        assertTrue(controller.launchFileTransfer { gate.await() } != null)
        runCurrent()
        assertTrue(controller.isFileTransferActive.value)
        assertNull(controller.launchFileTransfer { })
        gate.complete(Unit)
        runCurrent()
        assertFalse(controller.isFileTransferActive.value)
        assertTrue(controller.launchFileTransfer { } != null)
    }

    @Test
    fun `a link the platform refuses to share is reported as a failed export`() = runTest {
        picker.shareTextFailure = IllegalStateException("refused")
        val (controller, _, messageSink) = controller(visibleDialog = null)
        controller.shareLink(picker, link = "https://example.com", subject = "Campfire")
        runCurrent()
        assertEquals(listOf<Message>(Message.ExportFailed), messageSink.messages())
    }

    @Test
    fun `a dismissed link share says nothing`() = runTest {
        val (controller, _, messageSink) = controller(visibleDialog = null)
        controller.shareLink(picker, link = "https://example.com", subject = "Campfire")
        runCurrent()
        assertEquals(listOf("https://example.com"), picker.sharedTexts)
        assertTrue(messageSink.messages().isEmpty())
    }

    @Test
    fun `the export screen going flushes its options and cancels its PDF`() = runTest {
        val (controller, dialogHost, _) = controller(visibleDialog = setlistExport)
        val forgotten = mutableListOf<ShareTarget>()
        controller.setPrintSettings(PrintSettings(fontSize = 16))
        controller.exportPdf(picker, "gig.pdf", setlistExport, pageCount = 2, isShare = false) { _, _ -> CompletableDeferred<Unit>().await() }
        runCurrent()
        assertEquals(PdfExportProgress(done = 0, total = 2), controller.pdfExportProgress.value)
        dialogHost.setVisibleDialog(null)
        controller.onBeforeDialogChange(setlistExport, null, forgetShareCreation = { forgotten += it })
        runCurrent()
        assertEquals(16, storedPreferences.printSettings.fontSize)
        // The pages are drawn on another dispatcher, whose cancellation reaches the export a hop later.
        controller.isFileTransferActive.first { !it }
        assertNull(controller.pdfExportProgress.value)
        assertTrue(picker.saved.isEmpty())
        assertEquals(listOf(ShareTarget(SharedLinkKind.SETLIST, "gig.setlist.json")), forgotten)
    }

    @Test
    fun `a capo written in the file prints the key of the shapes and engraves the tune as it sounds`() = runTest {
        val song = song("a.cho").copy(key = "Em")
        val text = "{key: Em}\n{capo: 2}\n[Em]Home, [C]home on the [D]range\n{start_of_abc}\nK:Em\n\"Em\"E2\n{end_of_abc}"
        val (controller, _, _) = controller(
            visibleDialog = null,
            capo = EffectiveCapo(fret = 2, songFret = 2),
            songFiles = FakeSongFiles(mapOf("a.cho" to text)),
        )
        val printed = DialogType.Export(song = song).let { controller.printSources.analysed(controller.printSources.read(it), it, tabNoticeLabels, sectionLabels) }.songs.single()
        assertEquals("Em", printed.shapesKey)
        assertEquals(2, printed.song?.metadata?.capo)
        // The notes are moved to the pitch that sounds, the chord symbols named back by the capo, as the lyrics' are.
        assertEquals(2, printed.notationChords.semitones)
        assertEquals(0, printed.notationChords.namingSemitones)
    }

    @Test
    fun `a PDF for another instrument reads the directives written for its players`() = runTest {
        val text = "{key-guitar: C}\n{key-ukulele: G}\n{capo-ukulele: 2}\n[C]Home\n{start_of_verse-ukulele}\n[G]Only [D]here\n{end_of_verse-ukulele}"
        val (controller, _, _) = controller(
            visibleDialog = null,
            songFiles = FakeSongFiles(mapOf("a.cho" to text)),
            preferences = testPreferences().copy(instrument = UserPreferences.Instrument.GUITAR),
        )
        val dialog = DialogType.Export(song = song("a.cho").copy(key = "C"))
        val read = controller.printSources.read(dialog)
        suspend fun printedFor(player: PrintPlayer) = controller.printSources.analysed(read, dialog, tabNoticeLabels, sectionLabels, player)
        fun PrintSource.chords() = songs.single().chords.map { it.name }
        val own = printedFor(PrintPlayer())
        assertEquals(listOf(null, listOf("C")), listOf(own.songs.single().song?.metadata?.capo, own.chords()))
        val ukulele = printedFor(PrintPlayer(instrument = UserPreferences.Instrument.UKULELE))
        assertEquals(listOf(2, listOf("C", "G", "D"), "G"), listOf(ukulele.songs.single().song?.metadata?.capo, ukulele.chords(), ukulele.songs.single().shapesKey))
        assertEquals(UserPreferences.Instrument.UKULELE, ukulele.instrument)
        // The files are still the reader's.
        assertEquals(UserPreferences.Instrument.GUITAR, read.instrument)
    }

    @Test
    fun `a song naming a picture the library holds is offered as the zip it is exported as`() = runTest {
        val (controller, _, _) = controller(
            visibleDialog = null,
            songFiles = FakeSongFiles(mapOf("a.cho" to "{title: A}\n{image: src=$LIBRARY_PICTURE}", "b.cho" to "{title: B}\n[G]Hello")),
        )
        assertTrue(controller.printSources.read(DialogType.Export(song = song("a.cho"))).isSongWithPictures)
        assertFalse(controller.printSources.read(DialogType.Export(song = song("b.cho"))).isSongWithPictures)
    }

    @Test
    fun `the songs’ files are offered without what any of them holds - and a lone song is a file again without its picture`() = runTest {
        val (controller, _, _) = controller(
            visibleDialog = null,
            songFiles = FakeSongFiles(mapOf("a.cho" to "{title: A}\n{tag: Slow}\n{image: src=$LIBRARY_PICTURE}", "b.cho" to "{title: B}\n{x_campfire_style: folk}")),
        )
        val lone = controller.printSources.read(DialogType.Export(song = song("a.cho")))
        assertEquals(setOf(ChordProExtra.TAGS, ChordProExtra.IMAGES), lone.extras)
        assertTrue(lone.without(setOf(ChordProExtra.TAGS)).isSongWithPictures)
        assertFalse(lone.without(setOf(ChordProExtra.IMAGES)).isSongWithPictures)

        val several = controller.printSources.read(DialogType.Export(songs = listOf(song("a.cho"), song("b.cho"))))
        assertEquals(setOf(ChordProExtra.TAGS, ChordProExtra.IMAGES, ChordProExtra.BACKING), several.extras)
    }

    @Test
    fun `the options and the files are answered before the songs are analysed - and the pages are of the same texts`() = runTest {
        val songFiles = FakeSongFiles(mapOf("a.cho" to "{title: A}\n{tag: Slow}\n[Em]Home"))
        val (controller, _, _) = controller(
            visibleDialog = null,
            capo = EffectiveCapo(fret = 2, songFret = 0),
            songFiles = songFiles,
        )
        val dialog = DialogType.Export(songs = listOf(song("a.cho"), song("b.cho")))
        val read = controller.printSources.read(dialog)
        assertFalse(read.isAnalysed)
        assertEquals(setOf(ChordProExtra.TAGS), read.extras)
        assertEquals(listOf(true, false), read.songs.map { it.text != null })
        assertEquals(2, read.songs.first().asPlayed?.capo)

        songFiles.files["a.cho"] = "{title: A}\n[C]Changed meanwhile"
        val analysed = controller.printSources.analysed(read, dialog, tabNoticeLabels, sectionLabels)
        assertTrue(analysed.isAnalysed)
        assertEquals(read.songs.map { it.text }, analysed.songs.map { it.text })
        val lines = analysed.songs.first().song?.blocks.orEmpty().filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }
        assertEquals(listOf("Home"), lines.filterIsInstance<ChordProLine.Lyrics>().map { it.text })
        assertNull(analysed.songs.last().song)
    }

    private val tabNoticeLabels = TabNoticeLabels(
        octaveUp = "", octaveDown = "", otherInstrument = "", notMoved = "", notMovedInstrument = "", hidden = "", hiddenInstrument = "",
        instruments = emptyMap(),
        svgNotShown = "SVG not shown",
    )

    private val sectionLabels = DefaultSectionLabels(
        verse = "Verse", chorus = "Chorus", bridge = "Bridge", tab = "Tab", grid = "Grid", intro = "Intro", preChorus = "Pre-chorus",
        solo = "Solo", outro = "Outro", abc = "ABC notation", lilyPond = "LilyPond", svg = "SVG", shouldNumberSections = false,
    )

    /** How a request of the use cases names what it leaves out: nothing where it leaves out nothing. */
    private fun Set<ChordProExtra>.asRequest() = if (isEmpty()) "" else " without: " + joinToString()

    private fun MessageSink.messages() = messageQueue.value.map { it.value }

    private fun song(fileName: String) = Song(
        fileName = fileName, title = fileName, artist = "", key = null, transpose = 0,
        tags = emptyList(), languages = emptyList(), coverArtUrl = null, hasChords = false,
        canUpdateFileName = false, lastModified = 0L, size = 0L,
    )

    private fun zip(name: String, size: Int) = ExportedFile(name, ExportedFile.ZIP_MIME_TYPE, ByteArray(size))

    private fun TestScope.controller(
        visibleDialog: DialogType?,
        capo: EffectiveCapo = EffectiveCapo(fret = 0, songFret = 0),
        songFiles: FakeSongFiles = FakeSongFiles(),
        preferences: UserPreferences? = null,
    ): Triple<ExportController, DialogHost, MessageSink> {
        val dialogHost = DialogHost(backgroundScope).apply { setVisibleDialog(visibleDialog) }
        val messageSink = MessageSink(backgroundScope)
        val controller = ExportController(
            scope = backgroundScope,
            dialogHost = dialogHost,
            messageSink = messageSink,
            screenData = MutableStateFlow(DataState.Loading(null)),
            userPreferencesState = MutableStateFlow(DataState.Loading(preferences)),
            transpositions = MutableStateFlow(Transpositions()),
            effectiveTempoOf = { _, _, _ -> EffectiveTempo(bpm = 120, source = EffectiveTempo.Source.DEFAULT, songBpm = 120) },
            effectiveCapoOf = { _, _, reading -> reading?.capo?.let { EffectiveCapo(fret = it, songFret = it) } ?: capo },
            songRenderer = testSongRenderer(),
            getSongContent = songFiles,
            useCases = ExportUseCases(
                exportSongs = object : ExportSongsUseCase {
                    override suspend fun invoke(
                        fileNames: List<String>,
                        isArchive: Boolean,
                        leftOut: Set<ChordProExtra>,
                        rewrite: (fileName: String, text: String) -> String,
                    ): ExportedFile {
                        requests += "songs $fileNames archive: $isArchive" + leftOut.asRequest()
                        return zip("songs.zip", size = 1)
                    }
                },
                exportSetlist = object : ExportSetlistUseCase {
                    override suspend fun invoke(setlistFileName: String, leftOut: Set<ChordProExtra>): ExportedFile {
                        setlistExportGate?.await()
                        requests += "setlist $setlistFileName" + leftOut.asRequest()
                        return zip("gig.zip", size = 1)
                    }
                },
                exportLibrary = object : ExportLibraryUseCase {
                    override suspend fun invoke(leftOut: Set<ChordProExtra>): ExportLibraryUseCase.Result? {
                        requests += "library" + leftOut.asRequest()
                        return libraryExportFailure?.let { throw it } ?: libraryExport
                    }
                },
                findLibraryExtras = object : FindLibraryExtrasUseCase {
                    override suspend fun invoke() = libraryExtras
                },
                // A writer that takes the pages and is never finished: an export failing here would end on another
                // dispatcher, clearing its progress before a test reads it.
                createExportFile = object : CreateExportFileUseCase {
                    override suspend fun invoke(name: String) = object : ExportFileWriter {
                        override val name = name
                        override var position = 0L

                        override suspend fun write(bytes: ByteArray, offset: Int, length: Int) {
                            position += length
                        }

                        override suspend fun finish() = error("No PDF is finished here.")

                        override suspend fun abandon() = Unit
                    }
                },
                discardExportedFile = object : DiscardExportedFileUseCase {
                    override suspend fun invoke(file: ExportedFile) {
                        discarded += file.name
                    }
                },
                clearExportFiles = object : ClearExportFilesUseCase {
                    override suspend fun invoke() = Unit
                },
                isExportedWithPictures = object : IsExportedWithPicturesUseCase {
                    override suspend fun invoke(text: String) = "{image: src=$LIBRARY_PICTURE}" in text
                },
            ),
            updateUserPreferences = object : UpdateUserPreferencesUseCase {
                override suspend fun invoke(update: (UserPreferences) -> UserPreferences) {
                    storedPreferences = update(storedPreferences)
                }
            },
            pendingWrites = PendingWrites(backgroundScope, delayMillis = 0L, writePreferences = { storedPreferences = it(storedPreferences) }, storePreferences = {}, awaitLaunchedWrites = {}),
        )
        return Triple(controller, dialogHost, messageSink)
    }

    private class RecordingFilePicker : FilePicker {
        var isSaved = true
        val saved = mutableListOf<ExportedFile>()
        val shared = mutableListOf<ExportedFile>()
        val sharedTexts = mutableListOf<String>()
        var shareTextFailure: Exception? = null

        override suspend fun pickFiles() = emptyList<ImportedFile>()

        override suspend fun saveFile(file: ExportedFile): Boolean {
            if (isSaved) saved += file
            return isSaved
        }

        override suspend fun shareFile(file: ExportedFile): Boolean {
            shared += file
            return true
        }

        override suspend fun shareText(text: String, subject: String): Boolean {
            shareTextFailure?.let { throw it }
            sharedTexts += text
            return false
        }
    }
}

private const val LIBRARY_PICTURE = "3f9a0c1d2e4b5a69.jpg"
