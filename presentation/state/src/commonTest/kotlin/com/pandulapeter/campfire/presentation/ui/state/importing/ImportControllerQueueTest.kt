/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.importing

import com.pandulapeter.campfire.domain.api.follow.CheckFollowedLinksUseCase
import com.pandulapeter.campfire.domain.api.follow.FollowSharedLinkUseCase
import com.pandulapeter.campfire.domain.api.follow.SetOpenFollowedLinksUseCase
import com.pandulapeter.campfire.domain.api.follow.StageFollowedCopyUseCase
import com.pandulapeter.campfire.domain.api.follow.UnfollowLinkUseCase
import com.pandulapeter.campfire.presentation.ui.state.following.FollowedLinksUseCases
import com.pandulapeter.campfire.presentation.ui.state.following.SharedLinkFollowing
import kotlinx.coroutines.flow.emptyFlow
import kotlin.time.Duration.Companion.minutes
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.Snapshot
import com.pandulapeter.campfire.chordpro.convert.PageTitle
import com.pandulapeter.campfire.data.model.importing.ImportBookkeeping
import com.pandulapeter.campfire.data.model.importing.ImportChoices
import com.pandulapeter.campfire.data.model.importing.ImportConflictResolution
import com.pandulapeter.campfire.data.model.importing.ImportDownload
import com.pandulapeter.campfire.data.model.importing.ImportEntryKey
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.data.model.importing.ImportProgress
import com.pandulapeter.campfire.data.model.importing.ImportResult
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.importing.IncomingContent
import com.pandulapeter.campfire.data.model.importing.LoadedPage
import com.pandulapeter.campfire.data.model.importing.PageLineMarks
import com.pandulapeter.campfire.data.model.importing.StatedSong
import com.pandulapeter.campfire.data.model.importing.ReceivedArchive
import com.pandulapeter.campfire.data.model.importing.ReceivingArchive
import com.pandulapeter.campfire.data.model.importing.SkippedFile
import com.pandulapeter.campfire.data.model.importing.StagedFile
import com.pandulapeter.campfire.data.model.importing.StagedFileMissingException
import com.pandulapeter.campfire.data.model.importing.StagingRefusedException
import com.pandulapeter.campfire.data.model.importing.namesOf
import com.pandulapeter.campfire.data.model.importing.sharedLinkSetlistFileNamesWrittenBy
import com.pandulapeter.campfire.data.model.importing.sharedLinkSongFileNamesWrittenBy
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.song.SongContent
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.domain.api.importing.DownloadImportFileUseCase
import com.pandulapeter.campfire.domain.api.importing.DownloadSharedLinkUseCase
import com.pandulapeter.campfire.domain.api.importing.ApplyImportUseCase
import com.pandulapeter.campfire.domain.api.importing.CanLoadPagesUseCase
import com.pandulapeter.campfire.domain.api.importing.LoadPageUseCase
import com.pandulapeter.campfire.domain.api.importing.PageCropper
import com.pandulapeter.campfire.domain.api.importing.PageSongLines
import com.pandulapeter.campfire.domain.api.importing.ClearImportStagingUseCase
import com.pandulapeter.campfire.domain.api.importing.DeleteImportStagingUseCase
import com.pandulapeter.campfire.domain.api.importing.PrepareImportUseCase
import com.pandulapeter.campfire.domain.api.importing.ReceiveImportArchiveUseCase
import com.pandulapeter.campfire.domain.api.library.GetSharedLinkImportUseCase
import com.pandulapeter.campfire.pageSong.PageLine
import com.pandulapeter.campfire.pageSong.PageLineScores
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.ImportPreview
import com.pandulapeter.campfire.presentation.ui.state.SongLookup
import com.pandulapeter.campfire.presentation.ApplicationScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * The import queue's consumer against a result reopened from the snackbar's Details, over small fakes of the use cases. Moved
 * with runCurrent rather than advanceUntilIdle, which stops once only background work is left, and all of it is.
 */
class ImportControllerQueueTest {

    private val backStack = mutableStateListOf<CampfireDestination>(CampfireDestination.Songs)
    private var prepareCount = 0
    private var waitsSaid = 0
    private var importCount = 0
    private val openedSongs = mutableListOf<String>()
    private val openedSetlists = mutableListOf<String>()
    private val loadedSongTexts = mutableListOf<String>()
    private val newSongTexts = mutableListOf<String>()
    private val newSongPictures = mutableListOf<String>()
    private val newSongSuggestions = mutableListOf<PageTitle?>()
    private val library = MutableStateFlow(SongLookup(songsByFileName = emptyMap(), isLibraryRead = true))
    private var isLibraryIndexedAtOnce = true
    private var areSongsEnabled = true
    private var isLeaving = false
    private var onPrepare: () -> Unit = {}
    private var plannedSongs = listOf(songEntry("new.cho"))
    private var plannedSetlists = emptyList<ImportPlan.SetlistEntry>()

    /** What the plans leave out, which makes a batch of one song more than that song, and so reviewed rather than previewed. */
    private var plannedSkipped = emptyList<String>()
    private var plannedImages = emptyList<ImportedFile>()
    private var isImportFailing = false

    /** What a write ends in a result saying it failed for, as one whose disk filled up does, rather than throwing. */
    private var resultFailure: ImportResult.Failure? = null

    /** Whether a write's result names the [plannedSkipped] files, as the real one does. */
    private var isResultSkipping = false
    private var importFailure: (() -> Exception)? = null
    private val deletedStaging = mutableListOf<StagedFile>()

    /** The archives held in memory that the preparation staged before reading them. */
    private val stagedFromMemory = mutableListOf<StagedFile>()
    private val nextPlans = ArrayDeque<List<ImportPlan.SongEntry>>()
    private var download: ImportDownload = ImportDownload.Unreachable
    private val downloadedUrls = mutableListOf<String>()
    private var loadedPage: LoadedPage = LoadedPage.NotRead(LoadedPage.NotRead.Reason.UNREADABLE)
    private val loadedPageAddresses = mutableListOf<String>()

    /** What the page model keeps of a page read by its address: null where it finds no song; it throws where it cannot run. */
    private var pageSongLines: () -> PageSongLines? = { SONG_LINES }
    private val preparedFiles = mutableListOf<List<ImportedFile>>()
    private var sharedLinkImports = mapOf<String, Set<String>>()
    private val rememberedSharedLinkImports = mutableListOf<Pair<String, List<String>>>()
    private lateinit var messageSink: MessageSink
    private lateinit var dialogHost: DialogHost
    private lateinit var controller: ImportController
    private lateinit var reportState: ImportReportState

    private lateinit var work: ImportWork

    /** The device's preferences, which a write cut off by the process ending leaves its mark in. */
    private val storedPreferences = StoredPreferences()

    /** Held open by a test, so that a preparation or a write is still running when it clears the view model. */
    private var prepareGate: CompletableDeferred<Unit>? = null
    private lateinit var useCases: ImportUseCases
    private var writeGate: CompletableDeferred<Unit>? = null

    /** Run as a preparation ends however it ends, as the staging a cancelled one leaves is deleted. */
    private var onPrepareEnded: suspend () -> Unit = {}

    /**
     * The view model's part of the import, on [viewScope] (cancelled to clear it), over the one [ImportWork] of the app,
     * built on the first start and kept by the next. [beforeQueue] runs once the controller is there and before its queue is.
     */
    private fun TestScope.startController(viewScope: CoroutineScope = backgroundScope, beforeQueue: () -> Unit = {}) {
        if (!::work.isInitialized) work = ImportWork(
            scope = ApplicationScope(CoroutineScope(backgroundScope.coroutineContext + SupervisorJob(backgroundScope.coroutineContext[Job]))),
            useCases = ImportUseCases(
                downloadImportFile = object : DownloadImportFileUseCase {
                    override suspend fun invoke(url: String, onProgress: (receivedBytes: Long, totalBytes: Long?) -> Unit) =
                        download.also { downloadedUrls += url }
                },
                downloadSharedLink = object : DownloadSharedLinkUseCase {
                    override suspend fun invoke(link: SharedLink.Readable, onProgress: (receivedBytes: Long, totalBytes: Long?) -> Unit) =
                        download.also { downloadedUrls += link.landingUrl }
                },
                prepareImport = object : PrepareImportUseCase {
                    override suspend fun invoke(files: List<ImportedFile>, onProgress: (ImportProgress) -> Unit): ImportPlan {
                        prepareCount++
                        preparedFiles += files
                        onPrepare()
                        try {
                            prepareGate?.await()
                        } finally {
                            onPrepareEnded()
                        }
                        return ImportPlan(songs = nextPlans.removeFirstOrNull() ?: plannedSongs, setlists = plannedSetlists, skippedFiles = SkippedFile.all(plannedSkipped, SkippedFile.Reason.UNSUPPORTED), imageFiles = plannedImages)
                    }
                },
                applyImport = object : ApplyImportUseCase {
                    override suspend fun invoke(
                        plan: ImportPlan,
                        choices: ImportChoices,
                        bookkeeping: ImportBookkeeping,
                        onProgress: (ImportProgress) -> Unit,
                    ): ImportResult {
                        importCount++
                        writeGate?.await()
                        if (isImportFailing) error("The disk is full.")
                        importFailure?.let { throw it() }
                        // A kept-both conflict lands under a numbered name, as the storage layer writes it.
                        val written = plan.songs.mapIndexed { index, entry ->
                            val isKeptBoth = entry.status == ImportPlan.Status.CONFLICTING &&
                                choices.resolutionOf(ImportEntryKey(ImportEntryKey.Kind.SONG, index)) == ImportConflictResolution.KEEP_BOTH
                            if (isKeptBoth) entry.fileName.replace(".cho", "_2.cho") else entry.fileName
                        }
                        if (isLibraryIndexedAtOnce) library.value = library.value.withSongs(written)
                        val result = ImportResult(
                            importedSongFileNames = written,
                            importedSetlistFileNames = plan.setlists.filter { it.status != ImportPlan.Status.IDENTICAL }.map { it.fileName },
                            skippedFiles = if (isResultSkipping) plan.skippedFiles else emptyList(),
                            failure = resultFailure,
                        )
                        bookkeeping.sharedLinkParts.forEach { part ->
                            val linkPlan = part.of(plan)
                            rememberedSharedLinkImports += part.linkKey to
                                (sharedLinkSongFileNamesWrittenBy(linkPlan, result) + sharedLinkSetlistFileNamesWrittenBy(linkPlan, result))
                        }
                        return result
                    }
                },
                getSharedLinkImport = object : GetSharedLinkImportUseCase {
                    override suspend fun invoke(linkKey: String) = sharedLinkImports[linkKey].orEmpty()
                },
                clearImportStaging = object : ClearImportStagingUseCase {
                    override suspend fun invoke() = Unit
                },
                deleteImportStaging = object : DeleteImportStagingUseCase {
                    override suspend fun invoke(files: Collection<StagedFile>) {
                        deletedStaging += files
                    }
                },
                receiveImportArchive = object : ReceiveImportArchiveUseCase {
                    override suspend fun invoke(announcedSize: Long?) = object : ReceivedArchive {
                        private var size = 0L

                        override suspend fun write(bytes: ByteArray, offset: Int, length: Int) {
                            size += length
                        }

                        override suspend fun take(file: Any, size: Long, onProgress: (receivedBytes: Long) -> Unit) = throw UnsupportedOperationException()

                        override suspend fun finish() = StagedFile(name = "memory-${stagedFromMemory.size}.zip", size = size, sha256Hex = null).also { stagedFromMemory += it }

                        override suspend fun abandon() = Unit
                    }
                },
                loadPage = object : LoadPageUseCase {
                    override suspend fun invoke(address: String) = loadedPage.also { loadedPageAddresses += address }
                },
                canLoadPages = object : CanLoadPagesUseCase {
                    override fun invoke() = true
                },
                pageCropper = object : PageCropper {
                    override suspend fun songLinesOf(lines: List<PageLine>) = pageSongLines()

                    override suspend fun documentScoresOf(lines: List<PageLine>): List<PageLineScores>? = null
                },
            ).also { useCases = it },
            unfinishedImportMark = storedPreferences.unfinishedImportMark(),
        ).also { it.minimumLoading = Duration.ZERO }
        dialogHost = DialogHost(viewScope)
        messageSink = MessageSink(viewScope)
        reportState = ImportReportState(
            scope = viewScope,
            dialogHost = dialogHost,
            backStack = backStack,
            updateBackStack = { update ->
                backStack.update()
                controller.onBackStackChanged()
            },
            songTexts = MutableStateFlow(emptyMap()),
            editorDraft = MutableStateFlow<SongContent?>(null),
            hasUnsavedEditorText = { false },
            onWaitingForEditor = { waitsSaid++ },
        )
        controller = ImportController(
            scope = viewScope,
            dialogHost = dialogHost,
            messageSink = messageSink,
            backStack = backStack,
            reportState = reportState,
            openLibraryItem = { item ->
                when (item) {
                    is LibraryItemToOpen.Song -> openedSongs += item.fileName
                    is LibraryItemToOpen.Setlist -> openedSetlists += item.fileName
                }
            },
            loadSongText = { loadedSongTexts += it },
            openNewSongEditor = { song, suggestion ->
                newSongTexts += song.text
                newSongSuggestions += suggestion
                newSongPictures += song.images.map { it.source }
                backStack.removeAll { it is CampfireDestination.SongEditor || it == CampfireDestination.ImportReport }
                backStack += CampfireDestination.SongEditor.newSong()
                controller.onBackStackChanged()
                true
            },
            areSongsEnabled = { areSongsEnabled },
            songLookup = library,
            launchFileTransfer = { null },
            isLeaving = { isLeaving },
            work = work,
            deleteLibrary = {},
        )
        beforeQueue()
        controller.startQueue(CompletableDeferred(Unit))
    }

    /**
     * Clears the view model as Android does when its activity finishes while the process goes on, its screens with it,
     * and starts the next one over the same [work].
     */
    private fun TestScope.clearViewModelAndStartAnother(viewScope: CoroutineScope) {
        viewScope.cancel()
        runCurrent()
        backStack.removeAll { it != CampfireDestination.Songs }
        startController(CoroutineScope(backgroundScope.coroutineContext + Job()))
        Snapshot.sendApplyNotifications()
        runCurrent()
    }

    private fun SongLookup.withSongs(fileNames: List<String>) = copy(songsByFileName = songsByFileName + fileNames.associateWith(::song))

    private fun song(fileName: String) = Song(
        fileName = fileName, title = fileName, artist = "", key = null, transpose = 0, tags = emptyList(), languages = emptyList(),
        coverArtUrl = null, hasChords = true, canUpdateFileName = false, lastModified = 0, size = 0,
    )

    private fun TestScope.reopenResult() {
        controller.openImportReport(ImportResult(importedSongFileNames = listOf("a.cho")))
        Snapshot.sendApplyNotifications()
        runCurrent()
        assertIs<ImportReport.Finished>(reportState.importReport.value)
        assertTrue(CampfireDestination.ImportReport in backStack)
    }

    private fun TestScope.leaveImportReport() {
        backStack.remove(CampfireDestination.ImportReport)
        controller.onBackStackChanged()
        Snapshot.sendApplyNotifications()
        runCurrent()
    }

    private fun enqueue() = controller.enqueueImport(ImportSource.Files(listOf(ImportedFile(name = "new.cho", bytes = "{title: New}".encodeToByteArray()))))

    @Test
    fun `the first run’s demo library started before the queue is written once`() = runTest {
        prepareGate = CompletableDeferred()
        startController(
            beforeQueue = {
                backgroundScope.launch {
                    controller.importAhead(
                        ImportRequest(
                            source = ImportSource.Files(listOf(ImportedFile(name = "new.cho", bytes = "{title: New}".encodeToByteArray()))),
                            shouldAnnounceResult = false,
                            shouldOpenSong = false,
                            shouldReview = false,
                            isDemoLibrary = true,
                        ),
                    )
                }
                runCurrent()
            },
        )
        runCurrent()
        assertEquals(1, controller.queuedImportCount.value)
        prepareGate?.complete(Unit)
        runCurrent()

        assertEquals(1, importCount)
        assertFalse(controller.isImporting.value)
        assertEquals(0, controller.queuedImportCount.value)
    }

    @Test
    fun `a batch queued while a reopened result is on screen waits until the screen is left`() = runTest {
        plannedSkipped = listOf("notes.txt")
        startController()
        reopenResult()
        enqueue()
        runCurrent()
        assertIs<ImportReport.Finished>(reportState.importReport.value)
        assertEquals(0, prepareCount)
        leaveImportReport()
        val report = reportState.importReport.value
        assertTrue(report is ImportReport.Loading || report is ImportReport.Review)
        assertEquals(1, prepareCount)
    }

    @Test
    fun `a batch that waited behind a report is not started after an exit that let go of it was called off`() = runTest {
        startController()
        reopenResult()
        val settled = enqueue()
        runCurrent()
        isLeaving = true
        work.settleBeforeExit()
        isLeaving = false
        leaveImportReport()
        assertTrue(settled.isCompleted)
        assertEquals(0, prepareCount)
        enqueue()
        runCurrent()
        assertEquals(1, prepareCount)
    }

    @Test
    fun `leaving a reopened result does not settle a batch queued meanwhile`() = runTest {
        plannedSkipped = listOf("notes.txt")
        startController()
        reopenResult()
        val settled = enqueue()
        runCurrent()
        leaveImportReport()
        assertFalse(settled.isCompleted)
        assertIs<ImportReport.Review>(reportState.importReport.value)
        assertTrue(CampfireDestination.ImportReport in backStack)
        leaveImportReport()
        assertTrue(settled.isCompleted)
    }

    @Test
    fun `a pasted text that is one new song opens the editor on it and writes nothing`() = runTest {
        plannedSongs = listOf(songEntry("new.cho", text = "[G]Hello"))
        startController()
        val settled = enqueuePaste()
        runCurrent()
        assertEquals(listOf("[G]Hello"), newSongTexts)
        assertTrue(backStack.last().let { it is CampfireDestination.SongEditor && it.isNewSong })
        assertTrue(settled.isCompleted)
        assertNull(reportState.importReport.value)
        assertFalse(controller.isImporting.value)
        assertEquals(0, importCount)
    }

    @Test
    fun `a pasted text keeps its loading screen up for half a second before its editor takes its place`() = runTest {
        plannedSongs = listOf(songEntry("new.cho", text = "[G]Hello"))
        startController()
        work.minimumLoading = 500.milliseconds
        enqueuePaste()
        runCurrent()
        assertEquals(ImportReport.Loading(sourceName = null, isText = true), reportState.importReport.value)
        advanceTimeBy(499.milliseconds)
        assertTrue(newSongTexts.isEmpty())
        assertEquals(CampfireDestination.ImportReport, backStack.last())
        advanceTimeBy(2.milliseconds)
        assertEquals(listOf("[G]Hello"), newSongTexts)
        assertNull(reportState.importReport.value)
        assertTrue(CampfireDestination.ImportReport !in backStack)
    }

    @Test
    fun `a review takes the place of its loading stage only once the screen has slid in`() = runTest {
        startController()
        work.minimumLoading = 500.milliseconds
        enqueueTwoSongs()
        settle()
        advanceTimeBy(499.milliseconds)
        assertIs<ImportReport.Loading>(reportState.importReport.value)
        advanceTimeBy(2.milliseconds)
        assertIs<ImportReport.Review>(reportState.importReport.value)
    }

    @Test
    fun `a loading stage cancelled while its screen slides in opens nothing`() = runTest {
        plannedSongs = listOf(songEntry("new.cho", text = "[G]Hello"))
        startController()
        work.minimumLoading = 500.milliseconds
        enqueuePaste()
        settle()
        advanceTimeBy(100.milliseconds)
        controller.cancelImportPreparation()
        advanceTimeBy(500.milliseconds)
        settle()
        assertTrue(newSongTexts.isEmpty())
        assertNull(reportState.importReport.value)
        assertEquals(listOf<CampfireDestination>(CampfireDestination.Songs), backStack.toList())
    }

    @Test
    fun `the import screen of a shared song the library holds stays up until the song opens in its place`() = runTest {
        download = ImportDownload.File(name = "abcdefghijklmnop.zip", bytes = ZIP_BYTES)
        plannedSongs = listOf(songEntry("riverlight.cho", status = ImportPlan.Status.IDENTICAL))
        isLibraryIndexedAtOnce = false
        startController()
        controller.importSharedLink(sharedLink)
        settle()
        assertTrue(openedSongs.isEmpty())
        assertEquals(CampfireDestination.ImportReport, backStack.last())
        library.value = library.value.withSongs(listOf("riverlight.cho"))
        settle()
        assertEquals(listOf("riverlight.cho"), openedSongs)
        assertNull(reportState.importReport.value)
        assertTrue(CampfireDestination.ImportReport !in backStack)
    }

    @Test
    fun `a pasted ABC tune opens the editor and one with no chords is said to keep its notation`() = runTest {
        val tune = "{title: Lantern Reel}\n\n{start_of_abc}\nX:1\nT:Lantern Reel\nK:G\nGABc|\n{end_of_abc}\n"
        plannedSongs = listOf(songEntry("new.cho", text = tune, isConverted = true))
        startController()
        enqueuePaste()
        runCurrent()
        assertEquals(listOf(tune), newSongTexts)
        assertEquals(
            listOf<Message>(Message.NewSongFromText(isConverted = true, hasChords = false, hasNotation = true)),
            messageSink.messageQueue.value.map { it.value },
        )
    }

    @Test
    fun `a pasted song of lyrics alone is not said to keep notation`() = runTest {
        plannedSongs = listOf(songEntry("new.cho", text = "{title: Song}\nHello"))
        startController()
        enqueuePaste()
        runCurrent()
        assertEquals(
            listOf<Message>(Message.NewSongFromText(isConverted = false, hasChords = false, hasNotation = false)),
            messageSink.messageQueue.value.map { it.value },
        )
    }

    @Test
    fun `a new song from a share opens the editor with its suggestion`() = runTest {
        plannedSongs = listOf(songEntry("new.cho", text = "[G]Hello"))
        startController()
        val suggestion = PageTitle(title = "Riverlight", artist = "The Invented Band")
        enqueuePaste(suggestion)
        runCurrent()
        assertEquals(listOf<PageTitle?>(suggestion), newSongSuggestions)
    }

    @Test
    fun `a pasted song that declares its own title and artist opens the editor too`() = runTest {
        plannedSongs = listOf(songEntry("new.cho", text = "{title: Song}\n{artist: Band}\n[G]Hello"))
        startController()
        enqueuePaste()
        runCurrent()
        assertEquals(listOf("{title: Song}\n{artist: Band}\n[G]Hello"), newSongTexts)
        assertEquals(0, importCount)
        assertTrue(openedSongs.isEmpty())
    }

    @Test
    fun `with the songs switched off a pasted song is reviewed and written only once imported`() = runTest {
        areSongsEnabled = false
        plannedSongs = listOf(songEntry("new.cho", text = "[G]Hello"))
        startController()
        val settled = enqueuePaste()
        assertReviewedAndWrittenOnceImported(settled)
    }

    @Test
    fun `with the songs switched off a song handed over is reviewed - written once imported and not opened`() = runTest {
        areSongsEnabled = false
        startController()
        val settled = handOver()
        assertReviewedAndWrittenOnceImported(settled)
    }

    private fun TestScope.assertReviewedAndWrittenOnceImported(settled: CompletableDeferred<Unit>) {
        runCurrent()
        Snapshot.sendApplyNotifications()
        runCurrent()
        assertIs<ImportReport.Review>(reportState.importReport.value)
        assertEquals(0, importCount)
        assertTrue(newSongTexts.isEmpty())
        controller.confirmImport()
        runCurrent()
        Snapshot.sendApplyNotifications()
        runCurrent()
        assertEquals(1, importCount)
        assertTrue(openedSongs.isEmpty())
        assertFalse(CampfireDestination.ImportReport in backStack)
        assertTrue(settled.isCompleted)
    }

    @Test
    fun `a switch turned on while a songs-off share is read still ends in its review`() = runTest {
        areSongsEnabled = false
        onPrepare = { areSongsEnabled = true }
        plannedSongs = listOf(songEntry("new.cho", text = "[G]Hello"))
        startController()
        enqueuePaste()
        runCurrent()
        Snapshot.sendApplyNotifications()
        runCurrent()
        assertIs<ImportReport.Review>(reportState.importReport.value)
        assertTrue(newSongTexts.isEmpty())
        assertEquals(0, importCount)
        controller.confirmImport()
        runCurrent()
        assertEquals(1, importCount)
        assertFalse(controller.isImporting.value)
    }

    @Test
    fun `a switch turned off while a share is read ends in its review not in the editor`() = runTest {
        onPrepare = { areSongsEnabled = false }
        plannedSongs = listOf(songEntry("new.cho", text = "[G]Hello"))
        startController()
        enqueuePaste()
        runCurrent()
        Snapshot.sendApplyNotifications()
        runCurrent()
        assertIs<ImportReport.Review>(reportState.importReport.value)
        assertTrue(newSongTexts.isEmpty())
        assertTrue(backStack.none { it is CampfireDestination.SongEditor })
        assertEquals(0, importCount)
    }

    @Test
    fun `a song handed over is previewed and nothing is written until it is imported`() = runTest {
        startController()
        val settled = handOver()
        settle()
        val review = assertIs<ImportReport.Review>(reportState.importReport.value)
        assertTrue(review.isSongPreview)
        assertEquals(ImportPreview.singleSong(reviewId = review.id), (backStack.last() as CampfireDestination.SongDetails).importPreview)
        assertFalse(CampfireDestination.ImportReport in backStack)
        assertEquals(0, importCount)
        assertFalse(settled.isCompleted)
    }

    @Test
    fun `a song picked from Import files is previewed as well`() = runTest {
        startController()
        enqueue()
        settle()
        assertTrue(assertIs<ImportReport.Review>(reportState.importReport.value).isSongPreview)
        assertTrue(backStack.last().isSongPreview)
    }

    @Test
    fun `leaving a preview writes nothing and lets the queue go on`() = runTest {
        startController()
        val settled = handOver()
        settle()
        backStack.removeAt(backStack.lastIndex)
        controller.onBackStackChanged()
        settle()
        assertEquals(0, importCount)
        assertNull(reportState.importReport.value)
        assertTrue(settled.isCompleted)
    }

    @Test
    fun `an imported preview becomes the song’s own screen once the library holds the song`() = runTest {
        isLibraryIndexedAtOnce = false
        startController()
        handOver()
        settle()
        val preview = backStack.last() as CampfireDestination.SongDetails
        controller.importFromPreview(ImportPreviewAction.IMPORT)
        settle()
        assertEquals(1, importCount)
        assertSame(ImportReport.Importing, reportState.importReport.value)
        assertSame(preview, backStack.last())
        library.value = library.value.withSongs(listOf("new.cho"))
        settle()
        val song = backStack.last() as CampfireDestination.SongDetails
        assertEquals(listOf("new.cho"), song.songFileNames)
        assertNull(song.importPreview)
        assertEquals(preview.id, song.id)
        assertEquals(listOf("new.cho"), loadedSongTexts)
        assertNull(reportState.importReport.value)
        assertTrue(openedSongs.isEmpty())
        assertEquals(listOf<Message>(Message.PreviewedSongImported), messageSink.messageQueue.value.map { it.value })
    }

    @Test
    fun `a preview left while its song is written is said the short way and opens nothing`() = runTest {
        isLibraryIndexedAtOnce = false
        startController()
        handOver()
        settle()
        controller.importFromPreview(ImportPreviewAction.IMPORT)
        settle()
        backStack.removeAt(backStack.lastIndex)
        controller.onBackStackChanged()
        library.value = library.value.withSongs(listOf("new.cho"))
        settle()
        assertTrue(backStack.none { it is CampfireDestination.SongDetails })
        assertTrue(openedSongs.isEmpty())
        assertIs<Message.ImportFinished>(messageSink.messageQueue.value.single().value)
    }

    @Test
    fun `a preview of a taken name imports as a copy - numbered`() = runTest {
        plannedSongs = listOf(songEntry("new.cho", status = ImportPlan.Status.CONFLICTING))
        startController()
        handOver()
        settle()
        controller.importFromPreview(ImportPreviewAction.IMPORT_AS_COPY)
        settle()
        assertEquals(listOf("new_2.cho"), (backStack.last() as CampfireDestination.SongDetails).songFileNames)
    }

    @Test
    fun `a preview of a taken name replaces only once that is confirmed`() = runTest {
        plannedSongs = listOf(songEntry("new.cho", status = ImportPlan.Status.CONFLICTING))
        startController()
        handOver()
        settle()
        controller.importFromPreview(ImportPreviewAction.REPLACE)
        settle()
        assertIs<DialogType.ConfirmImportReplace>(dialogHost.visibleDialog.value)
        assertEquals(0, importCount)
        controller.resolveImport()
        dialogHost.dismissDialog()
        settle()
        assertEquals(listOf("new.cho"), (backStack.last() as CampfireDestination.SongDetails).songFileNames)
    }

    @Test
    fun `a preview whose song could not be written stays up to be imported again`() = runTest {
        isImportFailing = true
        startController()
        handOver()
        settle()
        controller.importFromPreview(ImportPreviewAction.IMPORT)
        settle()
        assertTrue(assertIs<ImportReport.Review>(reportState.importReport.value).isSongPreview)
        assertTrue(backStack.last().isSongPreview)
        assertEquals(listOf<Message>(Message.ImportFailed), messageSink.messageQueue.value.map { it.value })
        isImportFailing = false
        controller.importFromPreview(ImportPreviewAction.IMPORT)
        settle()
        assertEquals(listOf("new.cho"), (backStack.last() as CampfireDestination.SongDetails).songFileNames)
    }

    @Test
    fun `a preview whose song the full disk refused says there is no space`() = runTest {
        resultFailure = ImportResult.Failure.NO_SPACE
        startController()
        handOver()
        settle()
        controller.importFromPreview(ImportPreviewAction.IMPORT)
        settle()
        assertTrue(assertIs<ImportReport.Review>(reportState.importReport.value).isSongPreview)
        assertEquals(listOf<Message>(Message.StorageFull), messageSink.messageQueue.value.map { it.value })
    }

    @Test
    fun `a batch arriving while a preview is up joins it - putting the import screen in its place`() = runTest {
        startController()
        handOver()
        settle()
        val previewIndex = backStack.lastIndex
        nextPlans += listOf(songEntry("other.cho"))
        val settled = enqueue()
        settle()
        val joined = assertIs<ImportReport.Review>(reportState.importReport.value)
        assertFalse(joined.isSongPreview)
        assertEquals(listOf("new.cho", "other.cho"), joined.plan.songs.map { it.fileName })
        assertEquals(previewIndex, backStack.lastIndex)
        assertEquals(CampfireDestination.ImportReport, backStack.last())
        assertFalse(settled.isCompleted)
        leaveImportReport()
        assertTrue(settled.isCompleted)
    }

    @Test
    fun `a song handed over that the library already holds is opened rather than previewed and said to be there`() = runTest {
        plannedSongs = listOf(songEntry("new.cho", status = ImportPlan.Status.IDENTICAL))
        startController()
        handOver()
        settle()
        assertEquals(listOf("new.cho"), openedSongs)
        assertNull(reportState.importReport.value)
        assertTrue(backStack.none { it.isSongPreview })
        assertEquals(listOf<Message>(Message.AlreadyInLibrary()), messageSink.messageQueue.value.map { it.value })
    }

    @Test
    fun `a library song is opened only once the library lookup holds it`() = runTest {
        plannedSongs = listOf(songEntry("new.cho", status = ImportPlan.Status.IDENTICAL))
        isLibraryIndexedAtOnce = false
        startController()
        handOver()
        settle()
        assertTrue(openedSongs.isEmpty())
        library.value = library.value.withSongs(listOf("new.cho"))
        runCurrent()
        assertEquals(listOf("new.cho"), openedSongs)
    }

    @Test
    fun `a pasted songbook is reviewed like the file it would be - with no editor`() = runTest {
        plannedSongs = listOf(songEntry("one.cho"), songEntry("two.cho"))
        startController()
        enqueuePaste()
        runCurrent()
        Snapshot.sendApplyNotifications()
        runCurrent()
        assertIs<ImportReport.Review>(reportState.importReport.value)
        assertTrue(newSongTexts.isEmpty())
        assertEquals(0, importCount)
    }

    @Test
    fun `a pasted song the library already holds is opened - with no editor and no review`() = runTest {
        plannedSongs = listOf(songEntry("held.cho", status = ImportPlan.Status.IDENTICAL, isConverted = true))
        startController()
        enqueuePaste()
        runCurrent()
        Snapshot.sendApplyNotifications()
        runCurrent()
        assertTrue(newSongTexts.isEmpty())
        assertNull(reportState.importReport.value)
        assertEquals(listOf("held.cho"), openedSongs)
    }

    @Test
    fun `texts arriving together are opened one editor at a time - the next said to wait and opened once the editor is left`() = runTest {
        nextPlans += listOf(songEntry("first.cho", text = "{title: First}\n[G]Hello"))
        nextPlans += listOf(songEntry("second.cho", text = "{title: Second}\n[G]Hello"))
        startController()
        val firstSettled = enqueuePaste()
        runCurrent()
        assertEquals(0, waitsSaid)
        val secondSettled = enqueuePaste()
        runCurrent()
        assertEquals(1, waitsSaid)
        assertEquals(listOf("{title: First}\n[G]Hello"), newSongTexts)
        assertEquals(1, prepareCount)
        assertTrue(firstSettled.isCompleted)
        assertFalse(secondSettled.isCompleted)
        leaveEditor()
        assertEquals(listOf("{title: First}\n[G]Hello", "{title: Second}\n[G]Hello"), newSongTexts)
        assertTrue(secondSettled.isCompleted)
        assertEquals(0, importCount)
    }

    @Test
    fun `a text arriving while a dialog is open waits for it to close`() = runTest {
        plannedSongs = listOf(songEntry("new.cho", text = "[G]Hello"))
        startController()
        dialogHost.showDialog(DialogType.WhatsNew)
        enqueuePaste()
        runCurrent()
        assertTrue(newSongTexts.isEmpty())
        dialogHost.dismissDialog()
        runCurrent()
        assertEquals(listOf("[G]Hello"), newSongTexts)
    }

    @Test
    fun `a text arriving over the onboarding opens the editor only once the onboarding is left`() = runTest {
        plannedSongs = listOf(songEntry("new.cho", text = "[G]Hello"))
        val onboarding = CampfireDestination.Onboarding(isOpenedFromSettings = false)
        backStack += onboarding
        startController()
        enqueuePaste()
        runCurrent()
        assertTrue(newSongTexts.isEmpty())
        backStack.remove(onboarding)
        Snapshot.sendApplyNotifications()
        runCurrent()
        assertEquals(listOf("[G]Hello"), newSongTexts)
    }

    @Test
    fun `a file batch queued behind a new song’s editor is not read until the editor is left`() = runTest {
        plannedSongs = listOf(songEntry("new.cho", text = "[G]Hello"))
        startController()
        enqueuePaste()
        runCurrent()
        enqueue()
        runCurrent()
        assertEquals(1, prepareCount)
        leaveEditor()
        assertEquals(2, prepareCount)
    }

    @Test
    fun `a shared link’s taken name it wrote before starts on Replace`() = runTest {
        download = ImportDownload.File(name = "abcdefghijklmnop.zip", bytes = ZIP_BYTES)
        plannedSongs = listOf(songEntry("riverlight.cho", status = ImportPlan.Status.CONFLICTING))
        sharedLinkImports = mapOf(sharedLink.importKey to setOf("songs/riverlight.cho"))
        startController()
        controller.importSharedLink(sharedLink)
        settle()
        assertEquals(listOf(sharedLink.landingUrl), downloadedUrls)
        assertEquals(listOf("abcdefghijklmnop.zip"), preparedFiles.single().map { it.name })
        val review = assertIs<ImportReport.Review>(reportState.importReport.value)
        assertEquals(ImportConflictResolution.REPLACE, review.choices.resolutionOf(ImportEntryKey(ImportEntryKey.Kind.SONG, 0)))
        assertEquals(1, review.sharedLinkUpdateCount)
        assertTrue(review.isSharedLink)
        controller.confirmImport()
        assertIs<DialogType.ConfirmImportReplace>(dialogHost.visibleDialog.value)
    }

    @Test
    fun `a shared link’s taken name it never wrote keeps both`() = runTest {
        download = ImportDownload.File(name = "abcdefghijklmnop.zip", bytes = ZIP_BYTES)
        plannedSongs = listOf(songEntry("riverlight.cho", status = ImportPlan.Status.CONFLICTING))
        // A crafted link copies the share id of a link the recipient imported, but serves another file.
        sharedLinkImports = mapOf(sharedLink.importKey to setOf("songs/riverlight.cho"))
        val crafted = assertIs<SharedLink.Readable>(
            ShareLinks.create(
                provider = SyncProviderId.DROPBOX,
                kind = SharedLinkKind.SONG,
                shareId = sharedLink.shareId,
                parts = listOf("craftedfileid", "rlkey"),
                title = "Riverlight",
            ),
        )
        startController()
        controller.importSharedLink(crafted)
        settle()
        val review = assertIs<ImportReport.Review>(reportState.importReport.value)
        assertEquals(ImportConflictResolution.KEEP_BOTH, review.choices.resolutionOf(ImportEntryKey(ImportEntryKey.Kind.SONG, 0)))
        assertEquals(0, review.sharedLinkUpdateCount)
        controller.confirmImport()
        assertNull(dialogHost.visibleDialog.value)
    }

    @Test
    fun `a shared link’s import remembers what it wrote under its own names`() = runTest {
        download = ImportDownload.File(name = "abcdefghijklmnop.zip", bytes = ZIP_BYTES)
        plannedSongs = listOf(
            songEntry("riverlight.cho", status = ImportPlan.Status.CONFLICTING),
            songEntry("mine.cho", status = ImportPlan.Status.CONFLICTING),
        )
        sharedLinkImports = mapOf(sharedLink.importKey to setOf("songs/riverlight.cho"))
        startController()
        controller.importSharedLink(sharedLink)
        settle()
        controller.confirmImport()
        assertIs<DialogType.ConfirmImportReplace>(dialogHost.visibleDialog.value)
        controller.resolveImport()
        settle()
        assertEquals(listOf(sharedLink.importKey to listOf("riverlight.cho")), rememberedSharedLinkImports)
    }

    @Test
    fun `a shared setlist the library holds as it is and songs and all and is opened rather than reviewed and said to be there`() = runTest {
        download = ImportDownload.File(name = "abcdefghijklmnop.zip", bytes = ZIP_BYTES)
        plannedSongs = listOf(songEntry("riverlight.cho", status = ImportPlan.Status.IDENTICAL))
        plannedSetlists = listOf(setlistEntry("gig.setlist.json", status = ImportPlan.Status.IDENTICAL))
        startController()
        controller.importSharedLink(sharedLink)
        settle()
        assertEquals(listOf("gig.setlist.json"), openedSetlists)
        assertTrue(openedSongs.isEmpty())
        assertNull(reportState.importReport.value)
        assertTrue(CampfireDestination.ImportReport !in backStack)
        assertEquals(listOf<Message>(Message.AlreadyInLibrary(sharedLink)), messageSink.messageQueue.value.map { it.value })
    }

    @Test
    fun `following a shared link’s review writes nothing and opens what was followed in its place`() = runTest {
        reviewSharedSetlist()
        val followed = mutableListOf<Pair<SharedLink.CloudCopy, StagedFile>>()
        assertEquals(sharedLink, assertIs<ImportReport.Review>(reportState.importReport.value).followableLink)
        controller.followReview { link, copy ->
            // The copy is there for as long as it takes to keep it.
            assertTrue(deletedStaging.isEmpty())
            followed += link to copy
            FollowOutcome(LibraryItemToOpen.Setlist("followed:key/gig.setlist.json", isArchived = false))
        }
        settle()
        assertEquals(listOf(sharedLink to stagedFromMemory.single()), followed)
        assertEquals(listOf("followed:key/gig.setlist.json"), openedSetlists)
        assertEquals(0, importCount)
        assertNull(reportState.importReport.value)
        assertTrue(CampfireDestination.ImportReport !in backStack)
        assertEquals(stagedFromMemory.toList(), deletedStaging.toList())
    }

    @Test
    fun `a link that could not be followed leaves its review to import from or to follow again`() = runTest {
        reviewSharedSetlist()
        val review = reportState.importReport.value
        controller.followReview { _, _ -> null }
        settle()
        assertEquals(review, reportState.importReport.value)
        assertEquals(listOf<Message>(Message.FollowFailed), messageSink.messageQueue.value.map { it.value })
        assertTrue(deletedStaging.isEmpty())
        controller.confirmImport()
        settle()
        assertEquals(1, importCount)
    }

    @Test
    fun `a link followed is not said to have failed where the lists are slow to hold it`() = runTest {
        reviewSharedSetlist()
        val following = SharedLinkFollowing(
            scope = backgroundScope,
            useCases = FollowedLinksUseCases(
                follow = object : FollowSharedLinkUseCase {
                    override suspend fun invoke(link: SharedLink.CloudCopy, file: StagedFile) = true
                },
                unfollow = object : UnfollowLinkUseCase {
                    override suspend fun invoke(key: String) = Unit
                },
                check = object : CheckFollowedLinksUseCase {
                    override suspend fun invoke(keys: Set<String>?) = Unit
                },
                setOpen = object : SetOpenFollowedLinksUseCase {
                    override suspend fun invoke(keys: Set<String>) = Unit
                },
                stageCopy = object : StageFollowedCopyUseCase {
                    override suspend fun invoke(key: String): StagedFile? = null
                },
            ),
            downloads = useCases,
            userPreferences = emptyFlow(),
            shares = emptyFlow(),
            setlists = MutableStateFlow(emptyList()),
            songsByFileName = MutableStateFlow(emptyMap()),
            importController = controller,
            awaitNothingInTheWay = {},
            openLibraryItem = { error("Nothing is there to open.") },
            showDialog = {},
            messageSink = messageSink,
        )

        following.follow(sharedLink)
        advanceTimeBy(1.minutes)
        assertTrue(messageSink.messageQueue.value.isEmpty())

        following.followReview()
        advanceTimeBy(1.minutes)
        settle()
        assertTrue(messageSink.messageQueue.value.isEmpty())
        assertNull(reportState.importReport.value)
        assertTrue(CampfireDestination.ImportReport !in backStack)
    }

    @Test
    fun `a review another batch joined is of no one link to follow`() = runTest {
        reviewSharedSetlist()
        nextPlans += listOf(songEntry("other.cho"))
        enqueue()
        settle()
        val review = assertIs<ImportReport.Review>(reportState.importReport.value)
        assertEquals(2, review.plan.songs.size)
        assertNull(review.followableLink)
    }

    private fun TestScope.reviewSharedSetlist() {
        download = ImportDownload.File(name = "abcdefghijklmnop.zip", bytes = ZIP_BYTES)
        plannedSongs = listOf(songEntry("riverlight.cho"))
        plannedSetlists = listOf(setlistEntry("gig.setlist.json", status = ImportPlan.Status.NEW))
        startController()
        controller.importSharedLink(sharedLink)
        settle()
    }

    @Test
    fun `a shared setlist the library holds with one of its songs changed is reviewed`() = runTest {
        download = ImportDownload.File(name = "abcdefghijklmnop.zip", bytes = ZIP_BYTES)
        plannedSongs = listOf(songEntry("riverlight.cho", status = ImportPlan.Status.CONFLICTING))
        plannedSetlists = listOf(setlistEntry("gig.setlist.json", status = ImportPlan.Status.IDENTICAL))
        startController()
        controller.importSharedLink(sharedLink)
        settle()
        assertIs<ImportReport.Review>(reportState.importReport.value)
        assertTrue(openedSetlists.isEmpty())
    }

    @Test
    fun `a shared setlist is opened once its review is imported`() = runTest {
        download = ImportDownload.File(name = "abcdefghijklmnop.zip", bytes = ZIP_BYTES)
        plannedSetlists = listOf(setlistEntry("gig.setlist.json", status = ImportPlan.Status.NEW))
        startController()
        controller.importSharedLink(sharedLink)
        settle()
        assertIs<ImportReport.Review>(reportState.importReport.value)
        assertTrue(openedSetlists.isEmpty())
        controller.confirmImport()
        settle()
        assertEquals(listOf("gig.setlist.json"), openedSetlists)
        assertNull(reportState.importReport.value)
        assertTrue(CampfireDestination.ImportReport !in backStack)
    }

    @Test
    fun `a setlist imported from files is opened too and one beside songs of no setlist is not`() = runTest {
        startController()
        plannedSetlists = listOf(setlistEntry("gig.setlist.json", status = ImportPlan.Status.NEW))
        enqueue()
        settle()
        controller.confirmImport()
        settle()
        assertEquals(listOf("gig.setlist.json"), openedSetlists)
        plannedSongs = listOf(songEntry("new.cho"), songEntry("other.cho"))
        enqueue()
        settle()
        controller.confirmImport()
        settle()
        assertEquals(1, openedSetlists.size)
    }

    @Test
    fun `a setlist imported with files left out is opened under the result that lists them`() = runTest {
        startController()
        plannedSetlists = listOf(setlistEntry("gig.setlist.json", status = ImportPlan.Status.NEW))
        plannedSkipped = listOf("notes.xyz")
        isResultSkipping = true
        enqueue()
        settle()
        controller.confirmImport()
        settle()
        assertIs<ImportReport.Finished>(reportState.importReport.value)
        assertEquals(CampfireDestination.ImportReport, backStack.last())
        assertEquals(listOf("gig.setlist.json"), openedSetlists)
    }

    @Test
    fun `the demo library opens no setlist`() = runTest {
        startController()
        plannedSetlists = listOf(setlistEntry("demo.setlist.json", status = ImportPlan.Status.NEW))
        controller.enqueueImport(
            source = ImportSource.Files(listOf(ImportedFile(name = "new.cho", bytes = "{title: New}".encodeToByteArray()))),
            shouldReview = false,
            isDemoLibrary = true,
        )
        settle()
        assertEquals(1, importCount)
        assertTrue(openedSetlists.isEmpty())
    }

    @Test
    fun `an import screen left while a shared setlist is written is not followed by the setlist`() = runTest {
        download = ImportDownload.File(name = "abcdefghijklmnop.zip", bytes = ZIP_BYTES)
        plannedSetlists = listOf(setlistEntry("gig.setlist.json", status = ImportPlan.Status.NEW))
        startController()
        controller.importSharedLink(sharedLink)
        settle()
        writeGate = CompletableDeferred()
        controller.confirmImport()
        runCurrent()
        leaveImportReport()
        writeGate?.complete(Unit)
        settle()
        assertTrue(openedSetlists.isEmpty())
        assertIs<Message.ImportFinished>(messageSink.messageQueue.value.single().value)
    }

    @Test
    fun `an offer pressed in a dialog is written without a review and its setlist opened once the dialog is gone`() = runTest {
        download = ImportDownload.File(name = "christmas.zip", bytes = ZIP_BYTES)
        plannedSetlists = listOf(setlistEntry("christmas.setlist.json", status = ImportPlan.Status.NEW))
        prepareGate = CompletableDeferred()
        startController()
        dialogHost.showDialog(DialogType.WhatsNew)
        controller.importOffer(offer)
        dialogHost.dismissDialog()
        settle()
        assertIs<ImportReport.Loading>(reportState.importReport.value)
        assertTrue(CampfireDestination.ImportReport in backStack)
        prepareGate?.complete(Unit)
        settle()
        assertEquals(1, importCount)
        assertEquals(listOf("christmas.setlist.json"), openedSetlists)
        assertNull(reportState.importReport.value)
        assertTrue(CampfireDestination.ImportReport !in backStack)
    }

    @Test
    fun `an offer is reviewed where a name is taken and opened once imported`() = runTest {
        download = ImportDownload.File(name = "christmas.zip", bytes = ZIP_BYTES)
        plannedSongs = listOf(songEntry("silent_night.cho", status = ImportPlan.Status.CONFLICTING))
        plannedSetlists = listOf(setlistEntry("christmas.setlist.json", status = ImportPlan.Status.NEW, songFileName = "silent_night.cho"))
        startController()
        controller.importOffer(offer)
        settle()
        val review = assertIs<ImportReport.Review>(reportState.importReport.value)
        assertEquals(ImportConflictResolution.KEEP_BOTH, review.choices.conflictResolution)
        assertEquals(0, importCount)
        controller.confirmImport()
        settle()
        assertEquals(listOf("christmas.setlist.json"), openedSetlists)
    }

    @Test
    fun `an offer that cannot be downloaded can be tried again`() = runTest {
        startController()
        controller.importOffer(offer)
        settle()
        assertTrue(assertIs<ImportReport.Failed>(reportState.importReport.value).canRetry)
        download = ImportDownload.File(name = "christmas.zip", bytes = ZIP_BYTES)
        plannedSetlists = listOf(setlistEntry("christmas.setlist.json", status = ImportPlan.Status.NEW))
        controller.retryImport()
        settle()
        assertEquals(listOf("christmas.setlist.json"), openedSetlists)
    }

    @Test
    fun `an offer is reviewed with the songs switched off and opens nothing`() = runTest {
        areSongsEnabled = false
        download = ImportDownload.File(name = "christmas.zip", bytes = ZIP_BYTES)
        plannedSetlists = listOf(setlistEntry("christmas.setlist.json", status = ImportPlan.Status.NEW))
        startController()
        controller.importOffer(offer)
        settle()
        assertIs<ImportReport.Review>(reportState.importReport.value)
        controller.confirmImport()
        settle()
        assertTrue(openedSetlists.isEmpty())
    }

    @Test
    fun `a file imported any other way keeps both by default`() = runTest {
        plannedSongs = listOf(songEntry("riverlight.cho", status = ImportPlan.Status.CONFLICTING))
        startController()
        enqueue()
        settle()
        val review = assertIs<ImportReport.Review>(reportState.importReport.value)
        assertEquals(ImportConflictResolution.KEEP_BOTH, review.choices.conflictResolution)
        assertFalse(review.isSharedLink)
    }

    @Test
    fun `a shared link answered with a page fails as a link that no longer works and nothing is read`() = runTest {
        download = ImportDownload.File(name = "abcdefghijklmnop.zip", bytes = "<html>Error</html>".encodeToByteArray())
        startController()
        controller.importSharedLink(sharedLink)
        settle()
        val failed = assertIs<ImportReport.Failed>(reportState.importReport.value)
        assertEquals(ImportFailure.LINK_GONE, failed.reason)
        assertEquals("Riverlight", failed.sourceName)
        assertEquals(0, prepareCount)
    }

    @Test
    fun `a preparation refused for space fails naming the space needed and Try again reads the batch again`() = runTest {
        download = ImportDownload.File(name = "abcdefghijklmnop.zip", bytes = ZIP_BYTES)
        onPrepare = { throw StagingRefusedException.NoSpace(neededBytes = 2_400_000_000) }
        startController()
        controller.importSharedLink(sharedLink)
        settle()
        val failed = assertIs<ImportReport.Failed>(reportState.importReport.value)
        assertEquals(ImportFailure.NO_SPACE, failed.reason)
        assertEquals(2_400_000_000, failed.neededBytes)
        assertTrue(failed.canRetry)
        onPrepare = {}
        controller.retryImport()
        settle()
        assertIs<ImportReport.Review>(reportState.importReport.value)
        assertEquals(2, prepareCount)
    }

    @Test
    fun `what a batch staged is deleted once it has been imported and not while it is reviewed or written`() = runTest {
        plannedSkipped = listOf("notes.txt")
        plannedSongs = listOf(songEntry("new.cho").withStagedPicture())
        val gate = CompletableDeferred<Unit>().also { writeGate = it }
        startController()
        controller.enqueueImport(ImportSource.Files(listOf(STAGED_ARCHIVE)))
        settle()
        assertIs<ImportReport.Review>(reportState.importReport.value)
        assertTrue(deletedStaging.isEmpty())
        controller.resolveImport()
        settle()
        assertTrue(deletedStaging.isEmpty())
        gate.complete(Unit)
        settle()
        assertEquals(1, importCount)
        assertEquals(setOf(STAGED_ARCHIVE.staged!!, STAGED_PICTURE), deletedStaging.toSet())
    }

    @Test
    fun `an import stays marked as unfinished on the device from its review through its write and no longer once written`() = runTest {
        val gate = CompletableDeferred<Unit>().also { writeGate = it }
        startController()
        enqueueTwoSongs()
        settle()
        assertTrue(storedPreferences.preferences.value.isImportUnfinished)
        controller.resolveImport()
        settle()
        assertTrue(storedPreferences.preferences.value.isImportUnfinished)
        gate.complete(Unit)
        settle()
        assertFalse(storedPreferences.preferences.value.isImportUnfinished)
    }

    @Test
    fun `an import written to its end after its view model was cleared is not reported as interrupted`() = runTest {
        val gate = CompletableDeferred<Unit>().also { writeGate = it }
        val viewScope = CoroutineScope(backgroundScope.coroutineContext + Job())
        startController(viewScope)
        enqueueTwoSongs()
        settle()
        controller.resolveImport()
        settle()
        viewScope.cancel()
        runCurrent()
        assertTrue(storedPreferences.preferences.value.isImportUnfinished)
        gate.complete(Unit)
        settle()
        assertFalse(storedPreferences.preferences.value.isImportUnfinished)
    }

    @Test
    fun `an import that fails part way after its view model was cleared stays marked as unfinished`() = runTest {
        val gate = CompletableDeferred<Unit>().also { writeGate = it }
        resultFailure = ImportResult.Failure.OTHER
        val viewScope = CoroutineScope(backgroundScope.coroutineContext + Job())
        startController(viewScope)
        enqueueTwoSongs()
        settle()
        controller.resolveImport()
        settle()
        viewScope.cancel()
        runCurrent()
        gate.complete(Unit)
        settle()
        assertTrue(storedPreferences.preferences.value.isImportUnfinished)
        assertFalse(work.isImporting.value)
        startController()
        settle()
        assertEquals(1, messageSink.messageQueue.value.count { it.value == Message.ImportInterrupted })
        assertFalse(storedPreferences.preferences.value.isImportUnfinished)
    }

    @Test
    fun `a new song waiting for its editor is marked as unfinished until the editor has it`() = runTest {
        plannedSongs = listOf(songEntry("new.cho", text = "[G]Hello"))
        startController()
        dialogHost.showDialog(DialogType.ConfirmExit)
        enqueuePaste()
        settle()
        assertEquals(emptyList(), newSongTexts)
        assertNull(reportState.importReport.value)
        assertTrue(storedPreferences.preferences.value.isImportUnfinished)
        dialogHost.dismissDialog()
        settle()
        assertEquals(listOf("[G]Hello"), newSongTexts)
        assertFalse(storedPreferences.preferences.value.isImportUnfinished)
    }

    @Test
    fun `what waits behind a new song’s editor is marked as unfinished until it is taken - the song in the editor not`() = runTest {
        nextPlans += listOf(songEntry("first.cho", text = "{title: First}\n[G]Hello"))
        nextPlans += listOf(songEntry("second.cho", text = "{title: Second}\n[G]Hello"))
        startController()
        enqueuePaste()
        settle()
        assertEquals(1, newSongTexts.size)
        assertFalse(storedPreferences.preferences.value.isImportUnfinished)
        enqueuePaste()
        enqueueTwoSongs()
        settle()
        assertTrue(storedPreferences.preferences.value.isImportUnfinished)
        leaveEditor()
        settle()
        assertEquals(2, newSongTexts.size)
        assertTrue(storedPreferences.preferences.value.isImportUnfinished, "The files are still waiting behind the second text’s editor.")
        leaveEditor()
        settle()
        assertIs<ImportReport.Review>(reportState.importReport.value)
        leaveImportReport()
        assertFalse(storedPreferences.preferences.value.isImportUnfinished)
    }

    @Test
    fun `a share its sender still holds is never marked as unfinished while it waits or is reviewed`() = runTest {
        plannedSongs = listOf(songEntry("new.cho", text = "[G]Hello"))
        startController()
        enqueuePaste()
        settle()
        controller.importFiles(listOf(ImportedFile(name = "held.cho", bytes = byteArrayOf(1))), isHeldBySender = true)
        settle()
        assertFalse(storedPreferences.preferences.value.isImportUnfinished)
        plannedSongs = listOf(songEntry("held.cho"))
        leaveEditor()
        settle()
        assertIs<ImportReport.Review>(reportState.importReport.value)
        assertFalse(storedPreferences.preferences.value.isImportUnfinished)
    }

    @Test
    fun `a failure with Try again on screen is not marked as unfinished and not let go of - and read again it is marked`() = runTest {
        startController()
        val settled = controller.importFromAddress("https://example.com/song.cho")
        settle()
        assertIs<ImportReport.Failed>(reportState.importReport.value)
        assertFalse(storedPreferences.preferences.value.isImportUnfinished)
        assertFalse(settled.isCompleted)
        download = ImportDownload.File(name = "new.cho", bytes = "{title: New}".encodeToByteArray())
        controller.retryImport()
        settle()
        assertIs<ImportReport.Review>(reportState.importReport.value)
        assertTrue(storedPreferences.preferences.value.isImportUnfinished)
    }

    @Test
    fun `a batch is let go of by its sender once it is written though its result is still on screen`() = runTest {
        plannedSkipped = listOf("notes.txt")
        isResultSkipping = true
        startController()
        val settled = enqueue()
        settle()
        assertFalse(settled.isCompleted)
        controller.resolveImport()
        settle()
        assertIs<ImportReport.Finished>(reportState.importReport.value)
        assertTrue(settled.isCompleted)
    }

    @Test
    fun `what waits as its view model is cleared is taken by the next one and not said to be cut off`() = runTest {
        nextPlans += listOf(songEntry("first.cho", text = "{title: First}\n[G]Hello"))
        nextPlans += listOf(songEntry("second.cho", text = "{title: Second}\n[G]Hello"))
        val viewScope = CoroutineScope(backgroundScope.coroutineContext + Job())
        startController(viewScope)
        enqueuePaste()
        enqueuePaste()
        settle()
        clearViewModelAndStartAnother(viewScope)
        assertEquals(2, newSongTexts.size)
        assertTrue(messageSink.messageQueue.value.none { it.value == Message.ImportInterrupted })
        assertFalse(storedPreferences.preferences.value.isImportUnfinished)
    }

    @Test
    fun `a batch arriving in the moment its view model is cleared is taken by the next one`() = runTest {
        val viewScope = CoroutineScope(backgroundScope.coroutineContext + Job())
        startController(viewScope)
        settle()
        enqueueTwoSongs()
        clearViewModelAndStartAnother(viewScope)
        settle()
        assertIs<ImportReport.Review>(reportState.importReport.value)
        leaveImportReport()
        assertEquals(0, controller.queuedImportCount.value)
    }

    @Test
    fun `a batch waiting for Replace to be confirmed as its view model is cleared is taken by the next one`() = runTest {
        plannedSkipped = listOf("notes.txt")
        val viewScope = CoroutineScope(backgroundScope.coroutineContext + Job())
        startController(viewScope)
        enqueue()
        settle()
        dialogHost.showDialog(DialogType.ConfirmImportReplace(1))
        nextPlans += listOf(songEntry("other.cho"))
        enqueue()
        settle()
        clearViewModelAndStartAnother(viewScope)
        settle()
        assertEquals(listOf("other.cho"), assertIs<ImportReport.Review>(reportState.importReport.value).plan.songs.map { it.fileName })
        // The review that was up went with its view model.
        assertEquals(1, messageSink.messageQueue.value.count { it.value == Message.ImportInterrupted })
        leaveImportReport()
        assertEquals(0, controller.queuedImportCount.value)
        assertFalse(storedPreferences.preferences.value.isImportUnfinished)
    }

    @Test
    fun `a write that goes on without its view model keeps what its batch staged until it ends`() = runTest {
        plannedSkipped = listOf("notes.txt")
        plannedSongs = listOf(songEntry("new.cho").withStagedPicture())
        val gate = CompletableDeferred<Unit>().also { writeGate = it }
        val viewScope = CoroutineScope(backgroundScope.coroutineContext + Job())
        startController(viewScope)
        controller.enqueueImport(ImportSource.Files(listOf(STAGED_ARCHIVE)))
        settle()
        controller.resolveImport()
        settle()
        clearViewModelAndStartAnother(viewScope)
        assertTrue(deletedStaging.isEmpty())
        assertEquals(1, controller.queuedImportCount.value)
        gate.complete(Unit)
        settle()
        assertEquals(setOf(STAGED_ARCHIVE.staged!!, STAGED_PICTURE), deletedStaging.toSet())
        assertEquals(0, controller.queuedImportCount.value)
        assertTrue(messageSink.messageQueue.value.none { it.value == Message.ImportInterrupted })
    }

    @Test
    fun `a quit with a review on screen leaves no import marked as unfinished`() = runTest {
        startController()
        enqueueTwoSongs()
        settle()
        assertTrue(storedPreferences.preferences.value.isImportUnfinished)
        work.settleBeforeExit()
        assertFalse(storedPreferences.preferences.value.isImportUnfinished)
    }

    @Test
    fun `what a batch staged is deleted once its review is left unanswered`() = runTest {
        plannedSkipped = listOf("notes.txt")
        plannedSongs = listOf(songEntry("new.cho").withStagedPicture())
        startController()
        controller.enqueueImport(ImportSource.Files(listOf(STAGED_ARCHIVE)))
        settle()
        leaveImportReport()
        settle()
        assertEquals(0, importCount)
        assertEquals(setOf(STAGED_ARCHIVE.staged!!, STAGED_PICTURE), deletedStaging.toSet())
    }

    @Test
    fun `an archive held in memory is prepared from a staged copy deleted once its batch settles`() = runTest {
        plannedSkipped = listOf("notes.txt")
        plannedSongs = listOf(songEntry("new.cho"))
        startController()
        controller.enqueueImport(ImportSource.Files(listOf(ImportedFile(name = "backup.dat", bytes = ZIP_BYTES), ImportedFile(name = "loose.cho", bytes = "{title: Loose}".encodeToByteArray()))))
        settle()
        val prepared = preparedFiles.single()
        assertEquals(listOf("backup.dat", "loose.cho"), prepared.map { it.name })
        assertEquals(stagedFromMemory.single(), prepared.first().staged)
        assertTrue(prepared.first().bytes.isEmpty())
        assertNull(prepared.last().staged)
        leaveImportReport()
        settle()
        assertEquals(stagedFromMemory.toSet(), deletedStaging.toSet())
    }

    @Test
    fun `an Import that finds a staged file gone fails writing nothing and Try again reads the staged batch again`() = runTest {
        plannedSkipped = listOf("notes.txt")
        plannedSongs = listOf(songEntry("new.cho").withStagedPicture())
        importFailure = { StagedFileMissingException(STAGED_PICTURE.name) }
        startController()
        controller.enqueueImport(ImportSource.Files(listOf(STAGED_ARCHIVE)))
        settle()
        controller.resolveImport()
        settle()
        assertEquals(ImportFailure.UNREADABLE, assertIs<ImportReport.Failed>(reportState.importReport.value).reason)
        assertTrue(deletedStaging.isEmpty())
        importFailure = null
        controller.retryImport()
        settle()
        assertEquals(listOf(listOf(STAGED_ARCHIVE), listOf(STAGED_ARCHIVE)), preparedFiles)
        controller.resolveImport()
        settle()
        assertEquals(2, importCount)
        assertEquals(setOf(STAGED_ARCHIVE.staged!!, STAGED_PICTURE), deletedStaging.toSet())
    }

    @Test
    fun `Try again after a staged file was found gone reads again every batch the review held`() = runTest {
        plannedSkipped = listOf("notes.txt")
        nextPlans += listOf(songEntry("new.cho").withStagedPicture())
        nextPlans += listOf(songEntry("other.cho"))
        importFailure = { StagedFileMissingException(STAGED_PICTURE.name) }
        startController()
        controller.enqueueImport(ImportSource.Files(listOf(STAGED_ARCHIVE)))
        settle()
        val joinedSettled = controller.enqueueImport(ImportSource.Files(listOf(OTHER_STAGED_ARCHIVE)))
        settle()
        assertEquals(listOf("new.cho", "other.cho"), assertIs<ImportReport.Review>(reportState.importReport.value).plan.songs.map { it.fileName })
        controller.resolveImport()
        settle()
        assertIs<ImportReport.Failed>(reportState.importReport.value)
        importFailure = null
        nextPlans += listOf(songEntry("new.cho").withStagedPicture())
        nextPlans += listOf(songEntry("other.cho"))
        controller.retryImport()
        settle()
        assertEquals(
            listOf(listOf(STAGED_ARCHIVE), listOf(OTHER_STAGED_ARCHIVE), listOf(STAGED_ARCHIVE), listOf(OTHER_STAGED_ARCHIVE)),
            preparedFiles,
        )
        assertEquals(listOf("new.cho", "other.cho"), assertIs<ImportReport.Review>(reportState.importReport.value).plan.songs.map { it.fileName })
        assertFalse(joinedSettled.isCompleted)
        controller.resolveImport()
        settle()
        assertEquals(2, importCount)
        assertEquals(setOf("new.cho", "other.cho"), library.value.songsByFileName.keys)
        assertTrue(joinedSettled.isCompleted)
        assertEquals(setOf(STAGED_ARCHIVE.staged!!, OTHER_STAGED_ARCHIVE.staged!!, STAGED_PICTURE), deletedStaging.toSet())
    }

    @Test
    fun `a shared link that could not be reached is downloaded again on Try again`() = runTest {
        startController()
        controller.importSharedLink(sharedLink)
        settle()
        assertEquals(ImportFailure.LINK_UNREACHABLE, assertIs<ImportReport.Failed>(reportState.importReport.value).reason)
        download = ImportDownload.File(name = "abcdefghijklmnop.zip", bytes = ZIP_BYTES)
        controller.retryImport()
        settle()
        assertEquals(2, downloadedUrls.size)
        assertIs<ImportReport.Review>(reportState.importReport.value)
    }

    @Test
    fun `a page read by its address opens the editor on its song in place of the loading screen`() = runTest {
        plannedSongs = listOf(songEntry("new.cho", text = "[G]Hello"))
        loadedPage = LoadedPage.Read(text = "Menu\nG\nHello\nComments", title = "Riverlight Chords by The Invented Band", address = PAGE)
        startController()
        val settled = enqueuePage()
        runCurrent()
        assertEquals(listOf(PAGE), loadedPageAddresses)
        val file = preparedFiles.single().single()
        assertEquals("Menu\nG\nHello\nComments", file.bytes.decodeToString())
        assertTrue(file.isPageText)
        assertEquals(listOf("[G]Hello"), newSongTexts)
        assertEquals(listOf<PageTitle?>(PageTitle(title = "Riverlight", artist = "The Invented Band")), newSongSuggestions)
        assertTrue(backStack.last().let { it is CampfireDestination.SongEditor && it.isNewSong })
        assertTrue(backStack.none { it == CampfireDestination.ImportReport })
        assertTrue(settled.isCompleted)
        assertEquals(0, importCount)
    }

    @Test
    fun `a page read with structure marks hands them to the import with its text`() = runTest {
        plannedSongs = listOf(songEntry("new.cho", text = "[G]Hello"))
        val marks = listOf(
            PageLineMarks(size = 1f, isBold = false, isItalic = false, isMonospace = false, isHeading = false, isLink = true, isNewBlock = true, isLandmark = true),
            null,
            null,
        )
        loadedPage = LoadedPage.Read(text = "Menu\nG\nHello", title = "Example", address = PAGE, marks = marks, statedSongs = listOf(StatedSong("Hello", "Dana Levi")))
        startController()
        enqueuePage()
        runCurrent()
        assertEquals(marks, preparedFiles.single().single().pageMarks)
        assertEquals(listOf(StatedSong("Hello", "Dana Levi")), preparedFiles.single().single().statedSongs)
    }

    @Test
    fun `a page that holds no song fails with the sentence and Try again reads it again`() = runTest {
        loadedPage = LoadedPage.Read(text = "Home\nAbout\nContact", title = "Example", address = PAGE)
        pageSongLines = { null }
        startController()
        enqueuePage()
        settle()
        val failed = assertIs<ImportReport.Failed>(reportState.importReport.value)
        assertEquals(ImportFailure.PAGE_NOT_READ, failed.reason)
        assertEquals("example.com", failed.sourceName)
        assertEquals(PAGE, failed.pageAddress)
        assertEquals(0, prepareCount)
        pageSongLines = { SONG_LINES }
        controller.retryImport()
        settle()
        assertEquals(listOf(PAGE, PAGE), loadedPageAddresses)
        assertEquals(1, prepareCount)
        assertOnlyNewSongEditorIsOpen()
    }

    @Test
    fun `a page the page model cannot run on opens the editor on the whole page as a paste would`() = runTest {
        plannedSongs = listOf(songEntry("new.cho", text = "[G]Hello"))
        loadedPage = LoadedPage.Read(text = "Menu\nG\nHello", title = "Example", address = PAGE)
        pageSongLines = { error("The page model is not there") }
        startController()
        enqueuePage()
        settle()
        val file = preparedFiles.single().single()
        assertEquals("Menu\nG\nHello", file.bytes.decodeToString())
        assertTrue(file.isPageText)
        assertEquals(listOf("[G]Hello"), newSongTexts)
        assertTrue(backStack.last().let { it is CampfireDestination.SongEditor && it.isNewSong })
    }

    @Test
    fun `a page that could not be read fails with the same sentence and reads nothing`() = runTest {
        startController()
        enqueuePage()
        settle()
        assertEquals(ImportFailure.PAGE_NOT_READ, assertIs<ImportReport.Failed>(reportState.importReport.value).reason)
        assertEquals(0, prepareCount)
    }

    @Test
    fun `a page that never arrived fails saying so and Try again reads it again`() = runTest {
        loadedPage = LoadedPage.NotRead(LoadedPage.NotRead.Reason.UNREACHABLE)
        startController()
        enqueuePage()
        settle()
        val failed = assertIs<ImportReport.Failed>(reportState.importReport.value)
        assertEquals(ImportFailure.PAGE_UNREACHABLE, failed.reason)
        assertEquals(PAGE, failed.pageAddress)
        assertEquals(0, prepareCount)
        loadedPage = LoadedPage.Read(text = "G\nHello", title = "Example", address = PAGE)
        // Waiting behind the failure, and then behind the editor Try again opens.
        enqueuePaste()
        settle()
        controller.retryImport()
        settle()
        assertEquals(listOf(PAGE, PAGE), loadedPageAddresses)
        assertEquals(1, prepareCount)
        assertOnlyNewSongEditorIsOpen()
        backStack.removeAll { it is CampfireDestination.SongEditor }
        settle()
        assertEquals(2, prepareCount)
        assertEquals(2, newSongTexts.size)
    }

    @Test
    fun `a link from a newer version is answered with a sentence and queues nothing`() = runTest {
        startController()
        val settled = controller.importSharedLink(assertIs<SharedLink.FromNewerVersion>(ShareLinks.parse("campfire://s/2.something.new")))
        settle()
        assertTrue(settled.isCompleted)
        assertTrue(downloadedUrls.isEmpty())
        assertEquals(listOf<Message>(Message.SharedLinkFromNewerVersion), messageSink.messageQueue.value.map { it.value })
    }

    @Test
    fun `a batch arriving during a review is added to it rather than waiting for a screen of its own`() = runTest {
        plannedSkipped = listOf("notes.txt")
        startController()
        enqueue()
        settle()
        reportState.setImportEntriesChosen(listOf(ImportEntryKey(ImportEntryKey.Kind.SONG, 0)), isChosen = false)
        nextPlans += listOf(songEntry("other.cho"))
        val settled = enqueue()
        settle()
        val joined = assertIs<ImportReport.Review>(reportState.importReport.value)
        assertEquals(listOf("new.cho", "other.cho"), joined.plan.songs.map { it.fileName })
        assertEquals(setOf(ImportEntryKey(ImportEntryKey.Kind.SONG, 0)), joined.choices.leftOut)
        assertEquals(1, backStack.count { it == CampfireDestination.ImportReport })
        assertFalse(settled.isCompleted)
        assertFalse(controller.isAddingToReview.value)
        leaveImportReport()
        assertTrue(settled.isCompleted)
        assertNull(reportState.importReport.value)
    }

    @Test
    fun `the same files dropped twice during a review leave it as it was`() = runTest {
        plannedSkipped = listOf("notes.txt")
        startController()
        enqueue()
        settle()
        val review = assertIs<ImportReport.Review>(reportState.importReport.value)
        enqueue()
        settle()
        assertEquals(2, prepareCount)
        assertSame(review, reportState.importReport.value)
        assertEquals(0, messageSink.messageQueue.value.size)
    }

    @Test
    fun `a batch added to a review is written with it`() = runTest {
        plannedSkipped = listOf("notes.txt")
        startController()
        enqueue()
        settle()
        nextPlans += listOf(songEntry("other.cho"))
        enqueue()
        settle()
        controller.confirmImport()
        settle()
        assertEquals(1, importCount)
        assertEquals(setOf("new.cho", "other.cho"), library.value.songsByFileName.keys)
    }

    @Test
    fun `a pasted song arriving during a review waits for it rather than joining it`() = runTest {
        plannedSkipped = listOf("notes.txt")
        startController()
        enqueue()
        settle()
        nextPlans += listOf(songEntry("pasted.cho", text = "[G]Hello"))
        plannedSkipped = emptyList()
        enqueuePaste()
        settle()
        assertEquals(1, prepareCount)
        assertEquals(listOf("new.cho"), assertIs<ImportReport.Review>(reportState.importReport.value).plan.songs.map { it.fileName })
        leaveImportReport()
        assertEquals(listOf("[G]Hello"), newSongTexts)
    }

    @Test
    fun `a batch arriving while Replace is being confirmed joins the review once the confirmation is cancelled`() = runTest {
        plannedSkipped = listOf("notes.txt")
        startController()
        enqueue()
        settle()
        dialogHost.showDialog(DialogType.ConfirmImportReplace(1))
        nextPlans += listOf(songEntry("other.cho"))
        enqueue()
        settle()
        assertEquals(listOf("new.cho"), assertIs<ImportReport.Review>(reportState.importReport.value).plan.songs.map { it.fileName })
        assertEquals(1, prepareCount)
        assertFalse(controller.isAddingToReview.value)
        dialogHost.dismissDialog()
        settle()
        assertEquals(listOf("new.cho", "other.cho"), assertIs<ImportReport.Review>(reportState.importReport.value).plan.songs.map { it.fileName })
    }

    @Test
    fun `a batch arriving while Replace is being confirmed is not written by it and is imported after it`() = runTest {
        plannedSkipped = listOf("notes.txt")
        startController()
        enqueue()
        settle()
        dialogHost.showDialog(DialogType.ConfirmImportReplace(1))
        nextPlans += listOf(songEntry("other.cho"))
        enqueue()
        settle()
        controller.resolveImport()
        dialogHost.dismissDialog()
        settle()
        assertEquals(1, importCount)
        assertEquals(setOf("new.cho"), library.value.songsByFileName.keys)
        if (reportState.importReport.value !is ImportReport.Review) leaveImportReport()
        settle()
        assertEquals(listOf("other.cho"), assertIs<ImportReport.Review>(reportState.importReport.value).plan.songs.map { it.fileName })
    }

    private val offer = assertIs<SharedLink.WebsiteFile>(ShareLinks.parse("campfire://s/2.site.setlist.christmas.Christmas"))

    private val sharedLink = assertIs<SharedLink.CloudCopy>(
        ShareLinks.create(
            provider = SyncProviderId.DROPBOX,
            kind = SharedLinkKind.SONG,
            shareId = "abcdefghijklmnop",
            parts = listOf("fileid", "rlkey"),
            title = "Riverlight",
        ),
    )

    private fun TestScope.settle() {
        runCurrent()
        Snapshot.sendApplyNotifications()
        runCurrent()
    }

    private fun TestScope.leaveEditor() {
        backStack.removeAll { it is CampfireDestination.SongEditor }
        Snapshot.sendApplyNotifications()
        runCurrent()
    }

    private fun handOver() = controller.importFiles(listOf(ImportedFile(name = "new.cho", bytes = "{title: New}".encodeToByteArray())))

    @Test
    fun `pictures dropped alone open the editor on one new song showing them and write nothing`() = runTest {
        val pictures = listOf(ImportedFile(name = "page 1.jpg", bytes = byteArrayOf(1)), ImportedFile(name = "page 2.png", bytes = byteArrayOf(2)))
        plannedSongs = emptyList()
        plannedImages = pictures
        startController()
        val settled = controller.enqueueImport(ImportSource.Files(pictures), shouldOpenSong = true)
        runCurrent()
        assertEquals(listOf("page 1.jpg", "page 2.png"), newSongPictures)
        assertTrue(backStack.last().let { it is CampfireDestination.SongEditor && it.isNewSong })
        assertTrue(settled.isCompleted)
        assertNull(reportState.importReport.value)
        assertEquals(0, importCount)
        // Nothing was converted from a text, so nothing is said about how one was read.
        assertTrue(messageSink.messageQueue.value.isEmpty())
    }

    @Test
    fun `a picture dropped beside a song is reported as skipped in the review`() = runTest {
        plannedImages = listOf(ImportedFile(name = "photo.jpg", bytes = byteArrayOf(1)))
        startController()
        controller.enqueueImport(ImportSource.Files(listOf(ImportedFile(name = "new.cho", bytes = byteArrayOf(1)), plannedImages.single())))
        runCurrent()
        assertTrue(newSongPictures.isEmpty())
        assertEquals(listOf("photo.jpg"), assertIs<ImportReport.Review>(reportState.importReport.value).plan.skippedFiles.namesOf(SkippedFile.Reason.UNSUPPORTED))
    }

    @Test
    fun `a preparation outlives a cleared view model and opens its review in the next one`() = runTest {
        val gate = CompletableDeferred<Unit>().also { prepareGate = it }
        val viewScope = CoroutineScope(backgroundScope.coroutineContext + Job())
        startController(viewScope)
        val settled = enqueueTwoSongs()
        settle()
        assertIs<ImportReport.Loading>(reportState.importReport.value)
        assertEquals(ImportWorkState.UNPACKING, work.state.value)
        clearViewModelAndStartAnother(viewScope)
        assertEquals(ImportWorkState.UNPACKING, work.state.value)
        assertIs<ImportReport.Loading>(reportState.importReport.value)
        assertTrue(CampfireDestination.ImportReport in backStack)
        assertTrue(controller.isImporting.value)
        assertFalse(settled.isCompleted)
        assertEquals(1, controller.queuedImportCount.value)
        gate.complete(Unit)
        settle()
        assertEquals(1, prepareCount)
        assertEquals(ImportWorkState.IDLE, work.state.value)
        assertIs<ImportReport.Review>(reportState.importReport.value)
        controller.confirmImport()
        settle()
        assertEquals(1, importCount)
        leaveImportReport()
        assertTrue(settled.isCompleted)
        assertEquals(0, controller.queuedImportCount.value)
    }

    @Test
    fun `a preparation that finished while nobody watched opens its review when the next view model starts`() = runTest {
        val gate = CompletableDeferred<Unit>().also { prepareGate = it }
        val viewScope = CoroutineScope(backgroundScope.coroutineContext + Job())
        startController(viewScope)
        val settled = enqueueTwoSongs()
        settle()
        viewScope.cancel()
        gate.complete(Unit)
        settle()
        assertEquals(ImportWorkState.IDLE, work.state.value)
        assertFalse(settled.isCompleted)
        backStack.removeAll { it != CampfireDestination.Songs }
        startController(CoroutineScope(backgroundScope.coroutineContext + Job()))
        settle()
        assertEquals(1, prepareCount)
        assertIs<ImportReport.Review>(reportState.importReport.value)
        assertTrue(CampfireDestination.ImportReport in backStack)
        // Nothing was lost, so nothing is said to have been.
        assertTrue(messageSink.messageQueue.value.isEmpty())
        leaveImportReport()
        assertTrue(settled.isCompleted)
        assertEquals(0, importCount)
    }

    @Test
    fun `a write outlives a cleared view model and keeps the next one’s queue waiting until it ends`() = runTest {
        plannedSkipped = listOf("notes.txt")
        val viewScope = CoroutineScope(backgroundScope.coroutineContext + Job())
        startController(viewScope)
        enqueue()
        settle()
        assertIs<ImportReport.Review>(reportState.importReport.value)
        val gate = CompletableDeferred<Unit>().also { writeGate = it }
        controller.confirmImport()
        settle()
        assertEquals(ImportWorkState.WRITING, work.state.value)
        clearViewModelAndStartAnother(viewScope)
        assertEquals(ImportWorkState.WRITING, work.state.value)
        assertTrue(controller.isImporting.value)
        enqueue()
        settle()
        assertEquals(1, prepareCount)
        gate.complete(Unit)
        settle()
        assertEquals(1, importCount)
        assertEquals(2, prepareCount)
        assertIs<ImportReport.Review>(reportState.importReport.value)
    }

    @Test
    fun `the work reads downloading and unpacking and idle while the review waits and writing while it is imported`() = runTest {
        download = ImportDownload.File(name = "abcdefghijklmnop.zip", bytes = ZIP_BYTES)
        val states = mutableListOf<ImportWorkState>()
        startController()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { work.state.collect { states += it } }
        controller.importSharedLink(sharedLink)
        settle()
        assertIs<ImportReport.Review>(reportState.importReport.value)
        controller.confirmImport()
        settle()
        assertEquals(1, importCount)
        assertEquals(
            listOf(
                ImportWorkState.IDLE,
                ImportWorkState.DOWNLOADING,
                ImportWorkState.UNPACKING,
                ImportWorkState.IDLE,
                ImportWorkState.WRITING,
                ImportWorkState.IDLE,
            ),
            states,
        )
    }

    @Test
    fun `Cancel leaves the loading screen only once the cancelled preparation has cleaned up after itself`() = runTest {
        prepareGate = CompletableDeferred()
        val cleanupGate = CompletableDeferred<Unit>()
        var isCleanedUp = false
        onPrepareEnded = {
            withContext(NonCancellable) {
                cleanupGate.await()
                isCleanedUp = true
            }
        }
        startController()
        val settled = enqueueTwoSongs()
        settle()
        controller.cancelImportPreparation()
        settle()
        assertIs<ImportReport.Loading>(reportState.importReport.value)
        assertTrue(CampfireDestination.ImportReport in backStack)
        assertFalse(settled.isCompleted)
        cleanupGate.complete(Unit)
        settle()
        assertTrue(isCleanedUp)
        assertNull(reportState.importReport.value)
        assertFalse(CampfireDestination.ImportReport in backStack)
        assertTrue(settled.isCompleted)
        assertEquals(0, importCount)
    }

    @Test
    fun `the work’s cancel ends a preparation as the screen’s Cancel does`() = runTest {
        prepareGate = CompletableDeferred()
        startController()
        val settled = enqueueTwoSongs()
        settle()
        assertEquals(ImportWorkState.UNPACKING, work.state.value)
        work.cancel()
        settle()
        assertEquals(ImportWorkState.IDLE, work.state.value)
        assertNull(reportState.importReport.value)
        assertFalse(CampfireDestination.ImportReport in backStack)
        assertFalse(controller.isImporting.value)
        assertTrue(settled.isCompleted)
        assertEquals(0, importCount)
        assertTrue(messageSink.messageQueue.value.isEmpty())
    }

    @Test
    fun `an interrupted preparation cleans up and fails with Try again and Try again reads the batch again`() = runTest {
        prepareGate = CompletableDeferred()
        val cleanupGate = CompletableDeferred<Unit>()
        onPrepareEnded = { withContext(NonCancellable) { cleanupGate.await() } }
        startController()
        enqueueTwoSongs()
        settle()
        work.interrupt()
        settle()
        assertIs<ImportReport.Loading>(reportState.importReport.value)
        cleanupGate.complete(Unit)
        settle()
        assertEquals(ImportWorkState.IDLE, work.state.value)
        assertEquals(ImportFailure.INTERRUPTED, assertIs<ImportReport.Failed>(reportState.importReport.value).reason)
        prepareGate = null
        onPrepareEnded = {}
        controller.retryImport()
        settle()
        assertEquals(2, prepareCount)
        assertIs<ImportReport.Review>(reportState.importReport.value)
    }

    @Test
    fun `an interruption once the plan is ready leaves the review alone`() = runTest {
        startController()
        enqueueTwoSongs()
        settle()
        work.interrupt()
        settle()
        assertIs<ImportReport.Review>(reportState.importReport.value)
        controller.confirmImport()
        settle()
        assertEquals(1, importCount)
    }

    @Test
    fun `an archive being received is awaited with its bytes as progress and read as its staged copy`() = runTest {
        plannedSkipped = listOf("notes.txt")
        val reception = FakeReception(announcedSize = 10)
        startController()
        controller.enqueueImport(ImportSource.Files(listOf(ImportedFile(name = "library.zip", bytes = ByteArray(0), receiving = reception))))
        settle()
        assertEquals(ImportWorkState.RECEIVING, work.state.value)
        assertIs<ImportReport.Loading>(reportState.importReport.value)
        // The whole of a known total passes the progress throttle at once.
        reception.receivedBytes.value = 10
        settle()
        assertEquals(ImportProgress(ImportProgress.Phase.RECEIVING, fileName = "library.zip", completedBytes = 10, totalBytes = 10), controller.importProgress.value)
        assertEquals(0, prepareCount)
        reception.result.complete(STAGED_ARCHIVE.staged!!)
        settle()
        assertEquals(listOf(listOf(STAGED_ARCHIVE)), preparedFiles)
        assertIs<ImportReport.Review>(reportState.importReport.value)
        leaveImportReport()
        settle()
        assertEquals(setOf(STAGED_ARCHIVE.staged!!), deletedStaging.toSet())
        assertFalse(reception.isDiscarded)
    }

    @Test
    fun `Cancel while an archive is received discards it before the loading screen leaves`() = runTest {
        val reception = FakeReception()
        startController()
        val settled = controller.enqueueImport(ImportSource.Files(listOf(ImportedFile(name = "library.zip", bytes = ByteArray(0), receiving = reception))))
        settle()
        controller.cancelImportPreparation()
        settle()
        assertTrue(reception.isDiscarded)
        assertNull(reportState.importReport.value)
        assertTrue(settled.isCompleted)
        assertEquals(0, prepareCount)
        assertEquals(ImportWorkState.IDLE, work.state.value)
    }

    @Test
    fun `a received archive too large or unreadable is that file unread and a disk too full fails the batch`() = runTest {
        plannedSkipped = listOf("notes.txt")
        val tooLarge = FakeReception().apply { result.completeExceptionally(StagingRefusedException.TooLarge(1)) }
        val unreadable = FakeReception().apply { result.completeExceptionally(IllegalStateException("The pipe broke.")) }
        startController()
        controller.enqueueImport(
            ImportSource.Files(
                listOf(
                    ImportedFile(name = "huge.zip", bytes = ByteArray(0), receiving = tooLarge),
                    ImportedFile(name = "broken.zip", bytes = ByteArray(0), receiving = unreadable),
                ),
            ),
        )
        settle()
        assertEquals(listOf(listOf(ImportedFile.unread("huge.zip", ImportedFile.UnreadReason.TOO_LARGE), ImportedFile.unread("broken.zip", ImportedFile.UnreadReason.COULD_NOT_READ))), preparedFiles)
        leaveImportReport()
        settle()
        val full = FakeReception().apply { result.completeExceptionally(StagingRefusedException.NoSpace(neededBytes = 100)) }
        controller.enqueueImport(ImportSource.Files(listOf(ImportedFile(name = "library.zip", bytes = ByteArray(0), receiving = full))))
        settle()
        val failed = assertIs<ImportReport.Failed>(reportState.importReport.value)
        assertEquals(ImportFailure.NO_SPACE, failed.reason)
        assertEquals(100, failed.neededBytes)
        // What the archive was read from is gone, so there is nothing for Try again to read.
        assertFalse(failed.canRetry)
        val prepared = prepareCount
        controller.retryImport()
        settle()
        assertSame(failed, reportState.importReport.value)
        assertEquals(prepared, prepareCount)
        leaveImportReport()
        settle()
        assertTrue(full.isDiscarded)
    }

    /**
     * Two song files, which the import screen is put up for while they are read (see [isReportedWhileRead]), planned as
     * two songs, which it reviews rather than previews.
     */
    private fun enqueueTwoSongs(): CompletableDeferred<Unit> {
        plannedSongs = listOf(songEntry("a.cho"), songEntry("b.cho"))
        return controller.enqueueImport(
            ImportSource.Files(listOf(ImportedFile(name = "a.cho", bytes = byteArrayOf(1)), ImportedFile(name = "b.cho", bytes = byteArrayOf(2)))),
        )
    }

    private fun assertOnlyNewSongEditorIsOpen() {
        assertEquals(1, newSongTexts.size)
        assertNull(reportState.importReport.value)
        assertFalse(controller.isImporting.value)
        assertTrue(backStack.last().let { it is CampfireDestination.SongEditor && it.isNewSong })
    }

    private fun enqueuePage() = controller.enqueueImport(source = ImportSource.Page(PAGE), isNewSongFromText = true)

    private fun enqueuePaste(suggestion: PageTitle? = null) = controller.enqueueImport(
        source = ImportSource.Files(listOf(ImportedFile(name = "Pasted.txt", bytes = "Pasted".encodeToByteArray()))),
        isNewSongFromText = true,
        suggestion = suggestion,
    )
}

/** An archive whose copy into the staging folder ends as its [result] says, discarded once [isDiscarded]. */
private class FakeReception(override val announcedSize: Long? = null) : ReceivingArchive {

    val result = CompletableDeferred<StagedFile>()
    override val receivedBytes = MutableStateFlow(0L)
    var isDiscarded = false

    override suspend fun await() = result.await()

    override suspend fun discard() {
        isDiscarded = true
        result.cancel()
    }
}

private val CampfireDestination.isSongPreview get() = this is CampfireDestination.SongDetails && importPreview?.isReviewPager == false

private val STAGED_PICTURE = StagedFile(name = "0123456789abcdef-1-${"a".repeat(64)}.png", size = 3, sha256Hex = "a".repeat(64))
private val STAGED_ARCHIVE = ImportedFile(
    name = "library.zip",
    bytes = ByteArray(0),
    staged = StagedFile(name = "0123456789abcdef-1-1.zip", size = 10, sha256Hex = null),
)

private val OTHER_STAGED_ARCHIVE = ImportedFile(
    name = "other.zip",
    bytes = ByteArray(0),
    staged = StagedFile(name = "0123456789abcdef-2-1.zip", size = 10, sha256Hex = null),
)

/** The entry with a picture its archive staged, as a staged archive's plan brings one. */
private fun ImportPlan.SongEntry.withStagedPicture() = copy(
    images = listOf(ImportPlan.SongImage(source = "chart.png", name = "aaaaaaaaaaaaaaaa.png", content = IncomingContent.Staged(STAGED_PICTURE), problem = null)),
)

private fun songEntry(
    fileName: String,
    status: ImportPlan.Status = ImportPlan.Status.NEW,
    isConverted: Boolean = false,
    text: String = "{title: $fileName}",
) = ImportPlan.SongEntry(
    fileName = fileName,
    text = text,
    status = status,
    sourceFileName = fileName,
    isConverted = isConverted,
)

private fun setlistEntry(fileName: String, status: ImportPlan.Status, songFileName: String = "new.cho") = ImportPlan.SetlistEntry(
    fileName = fileName,
    setlist = Setlist(
        fileName = fileName,
        title = fileName,
        description = "",
        date = LocalDate(2026, 11, 4),
        isArchived = false,
        entries = listOf(Setlist.Entry(songFileName = songFileName)),
        size = 0,
    ),
    status = status,
    sourceFileName = fileName,
)

private const val PAGE = "https://example.com/riverlight"

private val SONG_LINES = PageSongLines(keptLines = listOf(0), titleLine = null, artistLine = null, headerLines = emptyList())

private val ZIP_BYTES = byteArrayOf(0x50, 0x4b, 3, 4, 20, 0)

private fun ImportController.enqueueImport(
    source: ImportSource,
    shouldAnnounceResult: Boolean = true,
    shouldOpenSong: Boolean = false,
    shouldReview: Boolean = true,
    isDemoLibrary: Boolean = false,
    isNewSongFromText: Boolean = false,
    suggestion: PageTitle? = null,
) = enqueueImport(
    ImportRequest(
        source = source,
        shouldAnnounceResult = shouldAnnounceResult,
        shouldOpenSong = shouldOpenSong,
        shouldReview = shouldReview,
        isDemoLibrary = isDemoLibrary,
        isNewSongFromText = isNewSongFromText,
        suggestion = suggestion,
    ),
)
