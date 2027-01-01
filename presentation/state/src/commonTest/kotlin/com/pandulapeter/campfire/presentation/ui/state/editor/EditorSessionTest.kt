/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.editor

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.chordpro.convert.PageTitle
import com.pandulapeter.campfire.chordpro.edit.ChordProImages
import com.pandulapeter.campfire.data.model.image.ImageIntake
import com.pandulapeter.campfire.data.model.image.ImageRefusal
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.importing.ImportedImage
import com.pandulapeter.campfire.data.model.importing.IncomingContent
import com.pandulapeter.campfire.data.model.preferences.MatchMode
import com.pandulapeter.campfire.data.model.preferences.UiMode
import com.pandulapeter.campfire.domain.api.images.DownloadPictureUseCase
import com.pandulapeter.campfire.domain.api.images.AddDraftImageUseCase
import com.pandulapeter.campfire.domain.api.images.ExamineImageUseCase
import com.pandulapeter.campfire.domain.api.images.ClearDraftImagesUseCase
import com.pandulapeter.campfire.domain.api.images.HoldEditorImagesUseCase
import com.pandulapeter.campfire.domain.api.images.SaveWithDraftImagesUseCase
import kotlin.test.assertFailsWith
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.library.conflictCopyName
import com.pandulapeter.campfire.data.model.song.EditorDraft
import com.pandulapeter.campfire.data.model.song.SongContent
import com.pandulapeter.campfire.data.model.song.songTextHash
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.data.model.preferences.SetlistSortingMode
import com.pandulapeter.campfire.data.model.preferences.LabelSortingMode
import com.pandulapeter.campfire.data.model.preferences.SortingMode
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.domain.api.songs.CreateSongFromTextUseCase
import com.pandulapeter.campfire.domain.api.songs.DraftSongFromTextUseCase
import com.pandulapeter.campfire.domain.api.songs.GetEditorDraftUseCase
import com.pandulapeter.campfire.domain.api.songs.GetSongContentInvalidationsUseCase
import com.pandulapeter.campfire.domain.api.songs.GetSongContentUseCase
import com.pandulapeter.campfire.domain.api.songs.SaveEditedSongUseCase
import com.pandulapeter.campfire.domain.api.songs.SaveEditorDraftUseCase
import com.pandulapeter.campfire.domain.api.images.SaveSongImageUseCase
import com.pandulapeter.campfire.domain.api.songs.SaveSongContentUseCase
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.followNewSongCreated
import com.pandulapeter.campfire.presentation.ui.navigation.followingSongRename
import com.pandulapeter.campfire.presentation.ui.rendering.testSongRenderer
import com.pandulapeter.campfire.presentation.ui.pictures.PendingMissingImagePick
import com.pandulapeter.campfire.presentation.ui.pictures.PictureFitter
import com.pandulapeter.campfire.domain.api.images.PictureDownload
import com.pandulapeter.campfire.presentation.ui.pictures.PictureLinkDownloader
import com.pandulapeter.campfire.presentation.ui.pictures.PictureWork
import com.pandulapeter.campfire.presentation.ui.state.SavedStateStore
import androidx.lifecycle.SavedStateHandle
import com.pandulapeter.campfire.presentation.ui.dialogs.SongEditTarget
import com.pandulapeter.campfire.presentation.ui.state.songText.InferredSongKeys
import com.pandulapeter.campfire.presentation.ui.state.songText.SongImageAdding
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore
import kotlinx.coroutines.Dispatchers
import com.pandulapeter.campfire.chordpro.model.ChordProAttachment
import com.pandulapeter.campfire.data.model.OutOfSpaceException
import com.pandulapeter.campfire.domain.api.images.AddDraftAttachmentUseCase
import com.pandulapeter.campfire.presentation.ui.pictures.AttachmentIntake
import com.pandulapeter.campfire.presentation.ui.platform.UncaughtErrorWatch
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportReportState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** The editor's session over a library of [files] held in memory, read and written through small stand-ins for the use cases. */
class EditorSessionTest {

    private val files = mutableMapOf<String, String>()
    private val linkedPictures = mutableMapOf<String, PictureDownload>()
    private var storedDraft: EditorDraft? = null
    /** What a save makes of the text on its way to the file, as it does of a picture's name that is taken. */
    private var respelledBySave: (String) -> String = { it }
    private var isWriteFailing = false
    private var writeDuration = Duration.ZERO
    private var readDuration = Duration.ZERO

    /** Every draft written, null for one removed, how long a write takes, and whether the disk has room for none. */
    private val draftWrites = mutableListOf<EditorDraft?>()
    private var draftWriteDuration = Duration.ZERO
    private var isDraftWriteFailing = false
    private var isDraftReadFailing = false
    private val backStack = mutableStateListOf<CampfireDestination>(CampfireDestination.Songs)

    /** The pictures on the draft shelf, the ones Save moved into the library, and what the pruning was last told to hold. */
    private val draftImages = mutableSetOf<String>()
    private val libraryImages = mutableSetOf<String>()
    private var heldImages = emptySet<String>()

    /** What outlives a process of the errors seen in it, told of one by [FakeErrorWatch.onError]. */
    private val errors = FakeErrorWatch()

    private class FakeErrorWatch : UncaughtErrorWatch {
        override var isOn = false
        override var hasSeenError = false
            private set

        override fun forget() {
            hasSeenError = false
        }

        fun onError() {
            if (isOn) hasSeenError = true
        }
    }

    /** The reader's notation as the preferences have it now, and what the system keeps of the process. */
    private var preferredNotation = UserPreferences.Notation.STANDARD
    private val savedState = SavedStateHandle()

    private inner class Fixture(val scope: CoroutineScope) {
        val messageSink = MessageSink(scope)
        val dialogHost = DialogHost(scope)
        private val getSongContent = object : GetSongContentUseCase {
            override suspend fun invoke(fileName: String): SongContent? {
                delay(readDuration)
                return files[fileName]?.let { SongContent(fileName = fileName, text = it) }
            }
        }
        val useCases = EditorUseCases(
            getEditorDraft = object : GetEditorDraftUseCase {
                override suspend fun invoke() = if (isDraftReadFailing) throw IllegalStateException("The disk does not answer.") else storedDraft
            },
            saveEditorDraft = object : SaveEditorDraftUseCase {
                override suspend fun invoke(draft: EditorDraft?) {
                    delay(draftWriteDuration)
                    if (isDraftWriteFailing) throw IllegalStateException("The disk is full.")
                    storedDraft = draft
                    draftWrites += draft
                }
            },
            saveEditedSong = object : SaveEditedSongUseCase {
                override suspend fun invoke(content: SongContent, startingTextHash: String?): String? {
                    delay(writeDuration)
                    if (isWriteFailing) throw IllegalStateException("The disk is full.")
                    val held = files[content.fileName]
                    files[content.fileName] = content.text
                    if (held == null || startingTextHash == null || songTextHash(held) == startingTextHash || held == content.text) return null
                    return conflictCopyName(content.fileName, 2).also { files[it] = held }
                }
            },
            draftSongFromText = object : DraftSongFromTextUseCase {
                override fun invoke(
                    text: String,
                    placeholderTitle: String,
                    placeholderArtist: String,
                    suggestedTitle: String?,
                    suggestedArtist: String?,
                ) = if ("{title" in text) text else "{title: ${suggestedTitle ?: placeholderTitle}}\n{artist: ${suggestedArtist ?: placeholderArtist}}\n$text"
            },
            createSongFromText = object : CreateSongFromTextUseCase {
                override suspend fun invoke(text: String): Song {
                    if (isWriteFailing) throw IllegalStateException("The song could not be written.", OutOfSpaceException())
                    val title = Regex("""\{title: (.*)\}""").find(text)?.groupValues?.get(1).orEmpty()
                    val name = title.lowercase().replace(' ', '_')
                    val fileName = generateSequence(1) { it + 1 }.map { if (it == 1) "$name.cho" else "${name}_$it.cho" }.first { it !in files }
                    files[fileName] = text
                    return Song(
                        fileName = fileName, title = title, artist = "", key = null, transpose = 0, tags = emptyList(), languages = emptyList(),
                        coverArtUrl = null, hasChords = true, canUpdateFileName = false, lastModified = 0, size = 0,
                    )
                }
            },
            addDraftImage = object : AddDraftImageUseCase {
                override suspend fun invoke(bytes: ByteArray): ImageIntake = intakeOf(bytes).also { if (it is ImageIntake.Accepted) draftImages += it.name }
            },
            examineImage = object : ExamineImageUseCase {
                override suspend fun invoke(bytes: ByteArray) = intakeOf(bytes)
            },
            holdEditorImages = object : HoldEditorImagesUseCase {
                override fun invoke(names: Set<String>) {
                    heldImages = names
                }
            },
            clearDraftImages = object : ClearDraftImagesUseCase {
                override suspend fun invoke() = draftImages.clear()
            },
            saveWithDraftImages = object : SaveWithDraftImagesUseCase {
                override suspend fun <T> invoke(text: String, save: suspend (text: String) -> T): T {
                    val names = ChordProImages.referencedSources(text).filter { it in draftImages }
                    libraryImages += names
                    return save(respelledBySave(text))
                }
            },
            downloadPicture = object : DownloadPictureUseCase {
                override suspend fun invoke(url: String) = linkedPictures[url] ?: PictureDownload.Unreachable
            },
            addDraftAttachment = object : AddDraftAttachmentUseCase {
                override suspend fun invoke(bytes: ByteArray, extension: String): ImageIntake =
                    ImageIntake.Accepted("draft-${bytes.first()}.$extension").also { draftImages += it.name }
            },
        )

        /** Shrinks a picture to its last byte alone, as the platform's re-encoder would to a smaller copy. */
        private val pictureFitter = PictureFitter(examine = useCases.examineImage::invoke, reencode = { bytes, _, _ -> byteArrayOf(bytes.last { it !in SCAN }) }, work = PictureWork())

        val session: EditorSession
        val songTextStore = SongTextStore(
            scope = scope,
            backStack = backStack,
            editorDraftFileName = { session.editorDraft.value?.fileName },
            messageSink = messageSink,
            getSongContent = getSongContent,
            saveSongContent = object : SaveSongContentUseCase {
                override suspend fun invoke(content: SongContent, expectedText: String) = throw NotImplementedError()
            },
            getSongContentInvalidations = object : GetSongContentInvalidationsUseCase {
                override fun invoke() = emptyFlow<Long>()
            },
            inferredKeys = InferredSongKeys(inferKey = { null }, dispatcher = Dispatchers.Unconfined),
            readImageSizes = {},
            imageAdding = SongImageAdding(
                fitter = pictureFitter,
                saveSongImage = object : SaveSongImageUseCase {
                    override suspend fun invoke(fileName: String, expectedText: String, missingName: String, bytes: ByteArray) = throw NotImplementedError()
                },
                pendingPick = PendingMissingImagePick(SavedStateStore(SavedStateHandle(), scope)),
                linkDownloader = PictureLinkDownloader(download = { PictureDownload.Unreachable }, work = PictureWork(), messageSink = messageSink),
            ),
            addOnBackStackChanged = {},
            currentSongFileName = { null },
        )

        init {
            session = EditorSession(
                scope = scope,
                dialogHost = dialogHost,
                messageSink = messageSink,
                songTextStore = songTextStore,
                songRenderer = testSongRenderer(),
                backStack = backStack,
                notation = EditorNotation(backStack, SavedStateStore(savedState, scope), MutableStateFlow(true)) { preferences(preferredNotation) },
                useCases = useCases,
                errors = errors,
                images = EditorImages(
                    scope = scope,
                    messageSink = messageSink,
                    addDraftImage = useCases.addDraftImage,
                    pictureFitter = pictureFitter,
                    linkDownloader = PictureLinkDownloader(download = useCases.downloadPicture::invoke, work = PictureWork(), messageSink = messageSink),
                    attachmentIntake = AttachmentIntake(addDraftAttachment = useCases.addDraftAttachment::invoke, messageSink = messageSink, work = PictureWork()),
                    holdEditorImages = useCases.holdEditorImages,
                    clearDraftImages = useCases.clearDraftImages,
                    computation = Dispatchers.Unconfined,
                    work = PictureWork(),
                    requests = EditorRequests(),
                ),
                updateBackStack = { update ->
                    val top = backStack.lastOrNull()
                    backStack.update()
                    session.onBackStackChanged(top)
                },
                isSongShownOnTop = { fileName -> (backStack.lastOrNull() as? CampfireDestination.SongDetails)?.songFileNames?.singleOrNull() == fileName },
                popBackStack = { session.onBackStackChanged(backStack.removeAt(backStack.lastIndex)) },
                takePendingExit = { null },
                requestExit = { _, _ -> },
                followNewSongCreated = { fileName -> backStack.followNewSongCreated(fileName) },
                // The test's own, so that a slow write takes virtual time.
                computation = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher,
            )
        }

        val messages get() = messageSink.messageQueue.value.map { it.value }
    }

    private fun TestScope.fixture(notation: UserPreferences.Notation = UserPreferences.Notation.STANDARD) = run {
        preferredNotation = notation
        Fixture(backgroundScope)
    }

    @Test
    fun `the editor opened from a list has the song’s details screen under it`() = runTest {
        fixture().session.openEditor("a.cho")
        val details = backStack[1] as CampfireDestination.SongDetails
        assertEquals(listOf("a.cho"), details.songFileNames)
        assertEquals(listOf(CampfireDestination.Songs, details, CampfireDestination.SongEditor(fileName = "a.cho")), backStack.toList())
    }

    @Test
    fun `the editor opened from the song’s details screen goes straight on top of it`() = runTest {
        val details = CampfireDestination.SongDetails(songFileNames = listOf("a.cho"), setlistFileName = null, initialIndex = 0)
        backStack += details
        fixture().session.openEditor("a.cho")
        assertEquals(listOf(CampfireDestination.Songs, details, CampfireDestination.SongEditor(fileName = "a.cho")), backStack.toList())
    }

    @Test
    fun `the draft is worked out on another thread while the screens change`() = runTest {
        files["a.cho"] = "One"
        val session = fixture().session
        session.openEditor("a.cho")
        session.onEditorTextChanged(EDITOR, "One and two")
        val storing = launch(Dispatchers.Default) { repeat(20_000) { assertEquals("One and two", session.unsavedDraft()?.text) } }
        while (storing.isActive) {
            backStack += CampfireDestination.Settings
            backStack.removeAt(backStack.lastIndex)
            yield()
        }
    }

    @Test
    fun `a stored draft the file already holds is thrown away rather than reopened`() = runTest {
        files["a.cho"] = "{key: Bb}\n[Bb]One"
        storedDraft = EditorDraft(fileName = "a.cho", text = "{key: Bb}\n[Bb]One")
        val fixture = fixture(UserPreferences.Notation.GERMAN)
        fixture.session.startRecovery()
        assertFalse(fixture.session.editorDraftRecovery.await())
        runCurrent()
        assertEquals(listOf<CampfireDestination>(CampfireDestination.Songs), backStack.toList())
        assertNull(storedDraft)
    }

    @Test
    fun `a stored draft of a file that is gone reopens the editor and says both`() = runTest {
        storedDraft = EditorDraft(fileName = "a.cho", text = "[C]One")
        val fixture = fixture()
        fixture.session.startRecovery()
        assertTrue(fixture.session.editorDraftRecovery.await())
        assertEquals(CampfireDestination.SongEditor(fileName = "a.cho"), backStack.last())
        assertEquals("[C]One", fixture.session.editorDraft.value?.text)
        assertTrue(fixture.session.hasUnsavedEditorText())
        assertEquals(listOf(Message.EditorDraftRestored, Message.EditedSongFileGone), fixture.messages)
    }

    @Test
    fun `a stored draft is not recovered over an editor the stack already has and is set aside`() = runTest {
        files["a.cho"] = "[C]One"
        files["b.cho"] = "[G]Other"
        storedDraft = EditorDraft(fileName = "a.cho", text = "[C]Two")
        backStack += CampfireDestination.SongEditor(fileName = "b.cho")
        val fixture = fixture()
        fixture.session.startRecovery()
        assertFalse(fixture.session.editorDraftRecovery.await())
        assertEquals(CampfireDestination.SongEditor(fileName = "b.cho"), backStack.last())
        assertNull(fixture.session.fields.recovered(CampfireDestination.SongEditor("a.cho").contentKey))
        assertNull(fixture.session.fields.recovered(CampfireDestination.SongEditor("b.cho").contentKey))
        assertEquals(emptyList(), fixture.messages)
        fixture.songTextStore.loadSongContent("b.cho")
        listOf("[G]Other", "[G]Others").forEach { typed ->
            fixture.session.onEditorTextChanged(editorKey, typed)
            fixture.session.storeEditorDraft()
            advanceTimeBy(1.minutes)
            assertEquals("[C]Two", storedDraft?.all?.last()?.text)
        }
        assertEquals(EditorDraft(fileName = "a.cho", text = "[C]Two", isSetAside = true), fixture.session.reopening.setAside.value)
    }

    @Test
    fun `what was typed after a new song’s first save is set aside where its unsaved editor is restored`() = runTest {
        files["a.cho"] = "[C]One"
        storedDraft = EditorDraft(fileName = "a.cho", text = "[C]Two")
        backStack += CampfireDestination.SongEditor.newSong()
        val fixture = fixture()
        fixture.session.startRecovery()
        assertFalse(fixture.session.editorDraftRecovery.await())
        fixture.session.onEditorTextChanged(editorKey, "[C]One")
        fixture.session.storeEditorDraft()
        assertEquals(listOf(CampfireDestination.SongEditor.NEW_SONG_FILE_NAME, "a.cho"), storedDraft?.all?.map { it.fileName }?.toList())
        assertEquals("[C]Two", fixture.session.reopening.setAside.value?.text)
    }

    @Test
    fun `a stored draft is handed to an editor the restored stack has for its file and kept`() = runTest {
        files["a.cho"] = "[C]One"
        storedDraft = EditorDraft(fileName = "a.cho", text = "[C]Two")
        backStack += CampfireDestination.SongEditor(fileName = "a.cho")
        val fixture = fixture()
        fixture.session.startRecovery()
        assertFalse(fixture.session.editorDraftRecovery.await())
        runCurrent()
        assertEquals("[C]Two", fixture.session.fields.recovered(CampfireDestination.SongEditor("a.cho").contentKey)?.text?.toString())
        assertEquals("[C]Two", fixture.session.editorDraft.value?.text)
        assertEquals(EditorDraft(fileName = "a.cho", text = "[C]Two"), storedDraft)
        assertEquals(emptyList(), fixture.messages)
    }

    @Test
    fun `a chord typed in the reader’s notation is not unsaved against the file’s spelling of it`() = runTest {
        files["a.cho"] = "[Bb]One"
        backStack += CampfireDestination.SongEditor(fileName = "a.cho")
        val fixture = fixture(UserPreferences.Notation.GERMAN)
        fixture.songTextStore.loadSongContent("a.cho")
        runCurrent()
        fixture.session.onEditorTextChanged(editorKey = editorKey, text = "[B]One")
        assertFalse(fixture.session.hasUnsavedEditorText())
        fixture.session.onEditorTextChanged(editorKey = editorKey, text = "[H]One")
        assertTrue(fixture.session.hasUnsavedEditorText())
    }

    @Test
    fun `a notation that arrives under an open editor changes neither its text nor what is saved`() = runTest {
        listOf(
            Triple(UserPreferences.Notation.STANDARD, UserPreferences.Notation.GERMAN, "[B]One"),
            Triple(UserPreferences.Notation.GERMAN, UserPreferences.Notation.STANDARD, "[H]One"),
        ).forEach { (opened, arrived, typed) ->
            files["a.cho"] = "[B]One"
            backStack.apply { clear(); add(CampfireDestination.Songs) }
            val fixture = fixture(opened)
            fixture.session.openEditor("a.cho")
            fixture.songTextStore.loadSongContent("a.cho")
            runCurrent()
            fixture.session.onEditorTextChanged(EDITOR, typed)
            preferredNotation = arrived
            assertFalse(fixture.session.hasUnsavedEditorText())
            fixture.session.saveSongContent(EDITOR, typed)
            runCurrent()
            assertEquals("[B]One", files["a.cho"])
        }
    }

    @Test
    fun `an editor opened once the last one is left is in the notation that arrived meanwhile`() = runTest {
        files["a.cho"] = "[B]One"
        val fixture = fixture()
        fixture.session.openEditor("a.cho")
        preferredNotation = UserPreferences.Notation.GERMAN
        assertEquals(UserPreferences.Notation.STANDARD, fixture.session.editorNotation)
        fixture.session.leaveEditorWithoutSaving()
        fixture.session.openEditor("a.cho")
        assertEquals(UserPreferences.Notation.GERMAN, fixture.session.editorNotation)
    }

    @Test
    fun `an editor saved and left after another notation arrived lets go of its draft pictures`() = runTest {
        val text = "[B]One\n{image: src=draft-7.png}"
        val fixture = editorOnSong("[B]One")
        fixture.session.images.pickImages(editorKey, EditorImagePlace.Caret) { listOf(ImportedFile(name = "photo.jpg", bytes = byteArrayOf(7))) }
        runCurrent()
        save(fixture, text)
        runCurrent()
        preferredNotation = UserPreferences.Notation.GERMAN
        backStack.removeAt(backStack.lastIndex).let { fixture.session.onBackStackChanged(it) }
        runCurrent()
        assertEquals(setOf("draft-7.png"), libraryImages)
        assertTrue(draftImages.isEmpty())
    }

    @Test
    fun `an editor restored in a new process keeps the notation it was opened in`() = runTest {
        files["a.cho"] = "[B]One"
        fixture().session.openEditor("a.cho")
        storedDraft = EditorDraft(fileName = "a.cho", text = "[B]Two")
        val restored = fixture(UserPreferences.Notation.GERMAN)
        restored.session.startRecovery()
        restored.session.editorDraftRecovery.await()
        assertEquals(UserPreferences.Notation.STANDARD, restored.session.editorNotation)
        assertEquals("[B]Two", restored.session.editorDraft.value?.text)
    }

    @Test
    fun `a save from the unsaved changes question that fails keeps the editor open with its text`() = runTest {
        files["a.cho"] = "[C]One"
        backStack += CampfireDestination.SongEditor(fileName = "a.cho")
        isWriteFailing = true
        val fixture = fixture()
        fixture.session.onEditorTextChanged(editorKey = editorKey, text = "[C]Two")
        fixture.dialogHost.showDialog(DialogType.UnsavedChanges)
        fixture.session.saveEditorChangesAndLeave()
        runCurrent()
        assertEquals(CampfireDestination.SongEditor(fileName = "a.cho"), backStack.last())
        assertEquals("[C]Two", fixture.session.editorDraft.value?.text)
        assertNull(fixture.dialogHost.visibleDialog.value)
        assertEquals(listOf<Message>(Message.SaveFailed), fixture.messages)
        assertEquals("[C]One", files["a.cho"])
    }

    @Test
    fun `a save from the unsaved changes question that fails late leaves what was opened since alone`() = runTest {
        files["a.cho"] = "[C]One"
        backStack += CampfireDestination.SongEditor(fileName = "a.cho")
        isWriteFailing = true
        val fixture = fixture()
        fixture.session.onEditorTextChanged(editorKey = editorKey, text = "[C]Two")
        fixture.dialogHost.showDialog(DialogType.UnsavedChanges)
        fixture.session.saveEditorChangesAndLeave()
        fixture.dialogHost.showDialog(DialogType.NewSetlist)
        runCurrent()
        assertEquals(listOf<Message>(Message.SaveFailed), fixture.messages)
        assertEquals(DialogType.NewSetlist, fixture.dialogHost.visibleDialog.value)
    }

    @Test
    fun `a new song that does not fit on the device says so and stays in the editor`() = runTest {
        isWriteFailing = true
        val fixture = fixture()
        fixture.session.openNewSongEditor("{title: Song}\n[G]Hello", null)
        fixture.session.saveEditorChangesAndLeave()
        runCurrent()
        assertTrue(backStack.last() is CampfireDestination.SongEditor)
        assertEquals(listOf<Message>(Message.StorageFull), fixture.messages)
    }

    @Test
    fun `a save from the unsaved changes question that succeeds leaves the editor`() = runTest {
        files["a.cho"] = "[C]One"
        backStack += CampfireDestination.SongEditor(fileName = "a.cho")
        val fixture = fixture()
        fixture.session.onEditorTextChanged(editorKey = editorKey, text = "[C]Two")
        fixture.dialogHost.showDialog(DialogType.UnsavedChanges)
        fixture.session.saveEditorChangesAndLeave()
        runCurrent()
        assertEquals(listOf<CampfireDestination>(CampfireDestination.Songs), backStack.toList())
        assertEquals("[C]Two", files["a.cho"])
    }

    @Test
    fun `a way back asked about while a save is being written leaves once it is written`() = runTest {
        files["a.cho"] = "[C]One"
        backStack += CampfireDestination.SongEditor(fileName = "a.cho")
        writeDuration = 1.seconds
        val fixture = fixture()
        fixture.session.onEditorTextChanged(editorKey = editorKey, text = "[C]Two")
        fixture.session.saveSongContent(editorKey, "[C]Two")
        runCurrent()
        fixture.dialogHost.showDialog(DialogType.UnsavedChanges)
        advanceTimeBy(2.seconds)
        assertEquals("[C]Two", files["a.cho"])
        assertNull(fixture.dialogHost.visibleDialog.value)
        assertEquals(listOf<CampfireDestination>(CampfireDestination.Songs), backStack.toList())
    }

    @Test
    fun `a way back asked about while a save is being written still asks about what was typed since or could not be written`() = runTest {
        files["a.cho"] = "[C]One"
        backStack += CampfireDestination.SongEditor(fileName = "a.cho")
        writeDuration = 1.seconds
        val fixture = fixture()
        fixture.session.onEditorTextChanged(editorKey = editorKey, text = "[C]Two")
        fixture.session.saveSongContent(editorKey, "[C]Two")
        runCurrent()
        fixture.session.onEditorTextChanged(editorKey = editorKey, text = "[C]Three")
        fixture.dialogHost.showDialog(DialogType.UnsavedChanges)
        advanceTimeBy(2.seconds)
        assertEquals("[C]Two", files["a.cho"])
        assertEquals(DialogType.UnsavedChanges, fixture.dialogHost.visibleDialog.value)
        isWriteFailing = true
        fixture.session.saveSongContent(editorKey, "[C]Three")
        advanceTimeBy(2.seconds)
        assertEquals(DialogType.UnsavedChanges, fixture.dialogHost.visibleDialog.value)
        assertEquals("[C]Three", fixture.session.editorDraft.value?.text)
        assertEquals(CampfireDestination.SongEditor(fileName = "a.cho"), backStack.last())
    }

    @Test
    fun `a song with Windows line breaks is edited with plain ones and saved with its own`() = runTest {
        files["a.cho"] = "{title: A}\r\n[Bb]One\r\n"
        backStack += CampfireDestination.SongEditor(fileName = "a.cho")
        val fixture = fixture(UserPreferences.Notation.GERMAN)
        fixture.songTextStore.loadSongContent("a.cho")
        runCurrent()
        fixture.session.onEditorTextChanged(editorKey = editorKey, text = "{title: A}\n[B]One\n")
        assertFalse(fixture.session.hasUnsavedEditorText())
        fixture.session.onEditorTextChanged(editorKey = editorKey, text = "{title: A}\n[B]One\n[H]Two\n")
        fixture.session.saveSongContent(editorKey = editorKey, text = "{title: A}\n[B]One\n[H]Two\n")
        runCurrent()
        assertEquals("{title: A}\r\n[Bb]One\r\n[B]Two\r\n", files["a.cho"])
        assertEquals(listOf<Message>(Message.SongSaved), fixture.messages)
        assertFalse(fixture.session.hasUnsavedEditorText())
    }

    @Test
    fun `a stored draft of a song with Windows line breaks is saved with them`() = runTest {
        files["a.cho"] = "[C]One\r\n"
        storedDraft = EditorDraft(fileName = "a.cho", text = "[C]One\n[C]Two\n")
        val fixture = fixture()
        fixture.session.startRecovery()
        assertTrue(fixture.session.editorDraftRecovery.await())
        fixture.session.saveSongContent(editorKey = editorKey, text = checkNotNull(fixture.session.editorDraft.value).text)
        runCurrent()
        assertEquals("[C]One\r\n[C]Two\r\n", files["a.cho"])
    }

    @Test
    fun `a new song opens its editor alone and with a placeholder title and unsaved and its draft on disk at once`() = runTest {
        val fixture = fixture()
        fixture.session.openNewSongEditor("[G]Hello", null)
        val editor = backStack.last() as CampfireDestination.SongEditor
        assertTrue(editor.isNewSong)
        assertEquals(listOf(CampfireDestination.Songs, editor), backStack.toList())
        assertEquals("{title: New song}\n{artist: Unknown artist}\n{key: G}\n[G]Hello", fixture.session.editorDraft.value?.text)
        assertTrue(fixture.session.hasUnsavedEditorText())
        assertEquals(fixture.session.editorDraft.value, storedDraft?.let { SongContent(fileName = it.fileName, text = it.text) })
        assertTrue(files.isEmpty())
    }

    @Test
    fun `a new song naming no key opens with the key its chords are in under its title and artist and so does its whole page`() = runTest {
        val fixture = fixture()
        val song = ImportPlan.SongEntry(
            fileName = "new.cho",
            text = "[G]one [C]two [D]three [G]four",
            status = ImportPlan.Status.NEW,
            sourceFileName = "Pasted.txt",
            wholePageText = "Menu\n[G]one [C]two [D]three [G]four",
        )
        fixture.session.openNewSongEditor(song, null)
        runCurrent()
        assertEquals("{title: New song}\n{artist: Unknown artist}\n{key: G}\n[G]one [C]two [D]three [G]four", fixture.session.editorDraft.value?.text)
        assertEquals("{title: New song}\n{artist: Unknown artist}\n{key: G}\nMenu\n[G]one [C]two [D]three [G]four", fixture.session.wholePage.wholePageDraft.value)
        assertTrue(files.isEmpty())
    }

    @Test
    fun `a cropped page offers its whole page through typing and saving until its editor is left`() = runTest {
        val fixture = fixture()
        fixture.session.openNewSongEditor(croppedPage(), null)
        runCurrent()
        assertEquals("{title: New song}\n{artist: Unknown artist}\n{key: G}\nMenu\n[G]Hello", fixture.session.wholePage.wholePageDraft.value)
        val typed = "{title: Riverlight}\n{artist: Unknown artist}\n{key: G}\n[G]Hello"
        fixture.session.onEditorTextChanged(editorKey, typed)
        fixture.session.saveSongContent(editorKey, typed)
        runCurrent()
        assertNotNull(fixture.session.wholePage.wholePageDraft.value)
        assertEquals(listOf(Message.SongSaved, Message.PageCropped(cutAfterLines = null)), fixture.messages)
        assertFalse(fixture.session.wholePage.isAsRead(typed))
        val edits = answered<EditorTextEdit>(fixture)
        fixture.session.wholePage.use()
        runCurrent()
        assertEquals("{title: New song}\n{artist: Unknown artist}\n{key: G}\nMenu\n[G]Hello", edits.single().edit(typed))
    }

    @Test
    fun `a page saved as its editor closes says nothing of an offer that closes with it`() = runTest {
        val fixture = fixture()
        fixture.session.openNewSongEditor(croppedPage(), null)
        runCurrent()
        fixture.dialogHost.showDialog(DialogType.UnsavedChanges)
        fixture.session.saveEditorChangesAndLeave()
        runCurrent()
        assertEquals(1, files.size)
        assertEquals(emptyList(), fixture.messages)
    }

    @Test
    fun `a page saved from the unsaved changes question that is dismissed meanwhile says that it was cropped`() = runTest {
        val fixture = fixture()
        fixture.session.openNewSongEditor(croppedPage(), null)
        runCurrent()
        fixture.dialogHost.showDialog(DialogType.UnsavedChanges)
        fixture.session.saveEditorChangesAndLeave()
        fixture.dialogHost.dismissDialog()
        runCurrent()
        assertEquals(1, files.size)
        assertEquals(listOf(Message.SongSaved, Message.PageCropped(cutAfterLines = null)), fixture.messages)
    }

    @Test
    fun `a cropped page that saving alone respelled is still as it was read`() = runTest {
        val fixture = fixture()
        respelledBySave = { it.replace("[G]", "[A]") }
        fixture.session.openNewSongEditor(croppedPage(), null)
        runCurrent()
        val opened = assertNotNull(fixture.session.editorDraft.value).text
        val edits = answered<EditorTextEdit>(fixture)
        fixture.session.saveSongContent(editorKey, opened)
        runCurrent()
        val saved = edits.single().edit(opened)
        assertNotEquals(opened, saved)
        assertTrue(fixture.session.wholePage.isAsRead(saved))
    }

    @Test
    fun `the whole page is no longer offered once its editor is left`() = runTest {
        val fixture = fixture()
        fixture.session.openNewSongEditor(croppedPage(), null)
        runCurrent()
        val editor = backStack.removeAt(backStack.lastIndex)
        fixture.session.onBackStackChanged(previousTop = editor)
        runCurrent()
        assertNull(fixture.session.wholePage.wholePageDraft.value)
    }

    @Test
    fun `a page cut at the model’s cap says so while its whole page is offered`() = runTest {
        val fixture = fixture()
        fixture.session.openNewSongEditor(croppedPage().copy(cutAfterLines = 1500), null)
        runCurrent()
        assertNotNull(fixture.session.wholePage.wholePageDraft.value)
        assertEquals(1500, fixture.session.wholePage.cutAfterLines.value)
        fixture.session.wholePage.dismiss()
        runCurrent()
        assertNull(fixture.session.wholePage.wholePageDraft.value)
        fixture.session.openNewSongEditor(croppedPage(), null)
        runCurrent()
        assertNull(fixture.session.wholePage.cutAfterLines.value)
    }

    @Test
    fun `using the whole page hands it to the editor and ends the offer`() = runTest {
        val fixture = fixture()
        fixture.session.openNewSongEditor(croppedPage(), null)
        val edits = answered<EditorTextEdit>(fixture)
        runCurrent()
        fixture.session.wholePage.use()
        runCurrent()
        val draft = fixture.session.editorDraft.value?.text.orEmpty()
        assertEquals("{title: New song}\n{artist: Unknown artist}\n{key: G}\nMenu\n[G]Hello", edits.single().edit(draft))
        assertNull(fixture.session.wholePage.wholePageDraft.value)
    }

    @Test
    fun `a dismissed offer is gone and a page that was not cropped offers nothing`() = runTest {
        val fixture = fixture()
        fixture.session.openNewSongEditor(croppedPage(), null)
        runCurrent()
        fixture.session.wholePage.dismiss()
        runCurrent()
        assertNull(fixture.session.wholePage.wholePageDraft.value)
        fixture.session.onEditorClosed()
        fixture.session.openNewSongEditor("[G]Hello", null)
        runCurrent()
        assertNull(fixture.session.wholePage.wholePageDraft.value)
    }

    @Test
    fun `a suggested title is selected in a new song’s editor`() = runTest {
        val fixture = fixture()
        fixture.session.openNewSongEditor("[G]Hello", PageTitle(title = "Riverlight", artist = "The Invented Band"))
        assertEquals("{title: Riverlight}\n{artist: The Invented Band}\n{key: G}\n[G]Hello", fixture.session.editorDraft.value?.text)
        val field = fixture.session.fields.retained(editorKey)
        assertEquals(TextRange(8, 18), field?.selection)
    }

    @Test
    fun `the title a page’s header names comes before the subject’s and is selected while its whole page keeps the subject’s`() = runTest {
        val fixture = fixture()
        val song = ImportPlan.SongEntry(
            fileName = "new.cho",
            text = "[G]Hello",
            status = ImportPlan.Status.NEW,
            sourceFileName = "Pasted.txt",
            wholePageText = "Riverlight Chords\n[G]Hello",
            pageTitle = "Riverlight",
        )
        fixture.session.openNewSongEditor(song, PageTitle(title = "Riverlight Chords @ Site", artist = "The Invented Band"))
        runCurrent()
        assertEquals("{title: Riverlight}\n{artist: The Invented Band}\n{key: G}\n[G]Hello", fixture.session.editorDraft.value?.text)
        assertEquals(TextRange(8, 18), fixture.session.fields.retained(editorKey)?.selection)
        assertEquals(true, fixture.session.wholePage.wholePageDraft.value?.startsWith("{title: Riverlight Chords @ Site}"))
    }

    @Test
    fun `a new song replaces an editor on top that has nothing unsaved`() = runTest {
        files["a.cho"] = "[C]One"
        backStack += CampfireDestination.SongDetails(songFileNames = listOf("a.cho"), setlistFileName = null, initialIndex = 0)
        backStack += CampfireDestination.SongEditor(fileName = "a.cho")
        fixture().session.openNewSongEditor("[G]Hello", null)
        assertEquals(3, backStack.size)
        assertTrue((backStack.last() as CampfireDestination.SongEditor).isNewSong)
    }

    @Test
    fun `a new song with no title is not saved`() = runTest {
        val fixture = fixture()
        fixture.session.openNewSongEditor("[G]Hello", null)
        fixture.session.saveSongContent(editorKey, "{title: }\n[G]Hello")
        runCurrent()
        assertTrue(files.isEmpty())
        assertEquals(listOf<Message>(Message.NewSongUntitled), fixture.messages)
        assertTrue((backStack.last() as CampfireDestination.SongEditor).isNewSong)
    }

    @Test
    fun `a new song’s first save writes it and its editor goes on over the song’s details screen`() = runTest {
        val fixture = fixture()
        fixture.session.openNewSongEditor("[G]Hello", null)
        val entryKey = (backStack.last() as CampfireDestination.SongEditor).entryKey
        val text = "{title: Song}\n[G]Hello"
        fixture.session.onEditorTextChanged(editorKey, text)
        fixture.session.saveSongContent(editorKey, text)
        runCurrent()
        assertEquals(text, files["song.cho"])
        val details = backStack[1] as CampfireDestination.SongDetails
        assertEquals(listOf("song.cho"), details.songFileNames)
        assertEquals(CampfireDestination.SongEditor(fileName = "song.cho", entryKey = entryKey), backStack.last())
        assertEquals("song.cho", fixture.session.editorDraft.value?.fileName)
        assertFalse(fixture.session.hasUnsavedEditorText())
    }

    @Test
    fun `a new song saved again while its first save is written is one file`() = runTest {
        val fixture = fixture()
        val text = "{title: Song}\n[G]Hello"
        fixture.session.openNewSongEditor(text, null)
        fixture.session.saveSongContent(editorKey, text)
        fixture.session.saveSongContent(editorKey, text)
        fixture.dialogHost.showDialog(DialogType.UnsavedChanges)
        fixture.session.saveEditorChangesAndLeave()
        runCurrent()
        assertEquals(setOf("song.cho"), files.keys)
        assertEquals(listOf("song.cho"), (backStack.last() as CampfireDestination.SongDetails).songFileNames)
    }

    @Test
    fun `what is typed into a new song while its first save is written is saved by the next press into the same file`() = runTest {
        val fixture = fixture()
        val text = "{title: Song}\n[G]Hello"
        fixture.session.openNewSongEditor(text, null)
        fixture.session.saveSongContent(editorKey, text)
        fixture.session.onEditorTextChanged(editorKey, "$text there")
        fixture.session.saveSongContent(editorKey, "$text there")
        runCurrent()
        assertEquals(mapOf("song.cho" to "$text there"), files.toMap())
        assertFalse(fixture.session.hasUnsavedEditorText())
    }

    @Test
    fun `what was asked of a new song’s editor before its first save still reaches it and a picture then goes into the library`() = runTest {
        val fixture = fixture()
        val text = "{title: Song}\n[G]Hello"
        val picked = CompletableDeferred<List<ImportedFile>>()
        fixture.session.openNewSongEditor(text, null)
        val newSongKey = editorKey
        val insertions = answered<EditorImageInsertion>(fixture)
        fixture.session.images.pickImages(newSongKey, EditorImagePlace.Caret) { picked.await() }
        val field = fixture.session.fields.retained(newSongKey)
        fixture.session.saveSongContent(newSongKey, text)
        runCurrent()
        picked.complete(listOf(ImportedFile(name = "photo.jpg", bytes = byteArrayOf(7))))
        runCurrent()
        assertEquals(listOf("draft-7.png"), insertions.single().names)
        assertEquals(newSongKey, editorKey)
        assertSame(field, fixture.session.fields.retained(newSongKey))
        val withPicture = "$text\n{image: src=draft-7.png}"
        fixture.session.onEditorTextChanged(editorKey, withPicture)
        fixture.session.saveSongContent(editorKey, withPicture)
        runCurrent()
        assertEquals(withPicture, files["song.cho"])
        assertEquals(setOf("draft-7.png"), libraryImages)
    }

    @Test
    fun `an edit asked for while a new song’s first save is written reaches its editor`() = runTest {
        val fixture = fixture()
        val text = "{title: Song}\n[G]Hello"
        fixture.session.openNewSongEditor(text, null)
        val sheet = SongEditTarget.EditorDraft(CampfireDestination.SongEditor.NEW_SONG_FILE_NAME, editorKey)
        val edits = answered<EditorTextEdit>(fixture)
        fixture.session.saveSongContent(editorKey, text)
        runCurrent()
        assertTrue(edits.isEmpty())
        // The details sheet opened before the Save, whose own Save is pressed after it.
        fixture.session.requests.ask(EditorTextEdit(sheet.editorKey) { "$it\n[C]more" })
        runCurrent()
        assertEquals("$text\n[C]more", edits.single().edit(text))
    }

    @Test
    fun `what is typed and saved right after a new song’s first save goes into its file`() = runTest {
        val fixture = fixture()
        val text = "{title: Song}\n[G]Hello"
        fixture.session.openNewSongEditor(text, null)
        val keyOnScreen = editorKey
        fixture.session.saveSongContent(keyOnScreen, text)
        runCurrent()
        fixture.session.onEditorTextChanged(keyOnScreen, "$text there")
        assertEquals(SongContent(fileName = "song.cho", text = "$text there"), fixture.session.editorDraft.value)
        fixture.session.saveSongContent(keyOnScreen, "$text there")
        runCurrent()
        assertEquals(mapOf("song.cho" to "$text there"), files.toMap())
    }

    @Test
    fun `a revert puts the file’s text back through the editor`() = runTest {
        files["a.cho"] = "[C]One"
        val fixture = fixture()
        fixture.openEditor("a.cho")
        fixture.songTextStore.loadSongContent("a.cho")
        val edits = answered<EditorTextEdit>(fixture)
        fixture.session.revertEditorChanges()
        runCurrent()
        assertEquals("[C]One", edits.single().edit("[C]Two"))
        assertFalse(edits.single().isSelectionMapped)
    }

    @Test
    fun `nothing asked of a saved new song reaches the next new song’s editor`() = runTest {
        val fixture = fixture()
        val text = "{title: Song}\n[G]Hello"
        fixture.session.openNewSongEditor(text, null)
        fixture.session.saveSongContent(editorKey, text)
        runCurrent()
        fixture.session.requests.ask(EditorTextEdit(editorKey) { "{title: Song}" })
        fixture.session.openNewSongEditor("{title: Other}", null)
        assertTrue(answered<EditorTextEdit>(fixture).isEmpty())
        assertEquals("{title: Other}", fixture.session.fields.retained(editorKey)?.text?.lines()?.first())
    }

    @Test
    fun `a deleted song takes its own draft and never the one of the song open by then`() = runTest {
        val fixture = fixture()
        fixture.session.openNewSongEditor("{title: Shared}", null)
        runCurrent()
        fixture.session.clearEditorDraft("gone.cho")
        runCurrent()
        assertTrue(fixture.session.hasUnsavedEditorText())
        assertEquals("{title: Shared}", storedDraft?.text)
        files["gone.cho"] = "{title: Gone}"
        fixture.openEditor("gone.cho")
        fixture.session.clearEditorDraft("gone.cho")
        assertNull(fixture.session.editorDraft.value)
    }

    @Test
    fun `a new song saved from the unsaved changes question leaves for its details screen`() = runTest {
        val fixture = fixture()
        fixture.session.openNewSongEditor("{title: Song}\n[G]Hello", null)
        fixture.dialogHost.showDialog(DialogType.UnsavedChanges)
        fixture.session.saveEditorChangesAndLeave()
        runCurrent()
        assertEquals(CampfireDestination.Songs, backStack.first())
        assertEquals(listOf("song.cho"), (backStack.last() as CampfireDestination.SongDetails).songFileNames)
        assertEquals(2, backStack.size)
    }

    @Test
    fun `a new song left after its first save hands its caret line to its details screen`() = runTest {
        val fixture = fixture()
        fixture.session.openNewSongEditor("[G]Hello", null)
        val text = "{title: Song}\n[G]Hello"
        fixture.session.onEditorTextChanged(editorKey, text)
        fixture.session.saveSongContent(editorKey, text)
        runCurrent()
        fixture.session.onBackStackChanged(backStack.removeAt(backStack.lastIndex))
        assertNotNull(fixture.session.editorReturn.take("song.cho"))
    }

    @Test
    fun `a new song discarded leaves nothing behind`() = runTest {
        val fixture = fixture()
        // What lets go of the stored draft once nothing is unsaved, as every start does.
        fixture.session.startRecovery()
        fixture.session.editorDraftRecovery.await()
        fixture.session.openNewSongEditor("[G]Hello", null)
        runCurrent()
        assertTrue(storedDraft != null)
        fixture.session.leaveEditorWithoutSaving()
        runCurrent()
        assertEquals(listOf<CampfireDestination>(CampfireDestination.Songs), backStack.toList())
        assertTrue(files.isEmpty())
        assertNull(storedDraft)
    }

    @Test
    fun `a stored draft of a new song reopens its editor alone - with no word of a missing file`() = runTest {
        storedDraft = EditorDraft(fileName = CampfireDestination.SongEditor.NEW_SONG_FILE_NAME, text = "{title: Song}\n[G]Hello")
        val fixture = fixture()
        fixture.session.startRecovery()
        assertTrue(fixture.session.editorDraftRecovery.await())
        assertEquals(2, backStack.size)
        assertTrue((backStack.last() as CampfireDestination.SongEditor).isNewSong)
        assertEquals(listOf<Message>(Message.EditorDraftRestored), fixture.messages)
    }

    @Test
    fun `a picked picture is kept as a draft picture and inserted and Save moves it into the library before the draft shelf is emptied`() = runTest {
        files["a.cho"] = "{title: A}"
        val fixture = fixture()
        // Where the holding starts following the editor, once no stored draft is left to reopen.
        fixture.session.startRecovery()
        fixture.session.editorDraftRecovery.await()
        fixture.openEditor("a.cho")
        val insertions = answered<EditorImageInsertion>(fixture)
        fixture.session.images.pickImages(editorKey, EditorImagePlace.Caret) { listOf(ImportedFile(name = "photo.jpg", bytes = byteArrayOf(7))) }
        runCurrent()
        assertEquals(listOf(listOf("draft-7.png")), insertions.map { it.names })
        assertEquals(setOf("draft-7.png"), draftImages)
        val text = "{title: A}\n{image: src=draft-7.png}"
        fixture.session.onEditorTextChanged(editorKey, text)
        advanceTimeBy(1_000)
        assertEquals(setOf("draft-7.png"), heldImages)
        fixture.session.saveSongContent(editorKey, text)
        runCurrent()
        assertEquals(text, files["a.cho"])
        assertEquals(setOf("draft-7.png"), libraryImages)
        // Still there while the editor is: an undo may bring back a line naming one.
        assertEquals(setOf("draft-7.png"), draftImages)
        backStack.removeAt(backStack.lastIndex).let { fixture.session.onBackStackChanged(it) }
        runCurrent()
        assertTrue(draftImages.isEmpty())
        assertEquals(emptySet(), heldImages)
    }

    @Test
    fun `a picture picked into an editor that is then discarded reaches neither the library nor the draft shelf`() = runTest {
        files["a.cho"] = "{title: A}"
        val fixture = fixture()
        fixture.openEditor("a.cho")
        fixture.session.images.pickImages(editorKey, EditorImagePlace.Caret) { listOf(ImportedFile(name = "photo.jpg", bytes = byteArrayOf(7))) }
        runCurrent()
        fixture.session.onEditorTextChanged(editorKey, "{title: A}\n{image: src=draft-7.png}")
        fixture.session.leaveEditorWithoutSaving()
        runCurrent()
        assertEquals(listOf<CampfireDestination>(CampfireDestination.Songs), backStack.toList())
        assertTrue(libraryImages.isEmpty())
        assertTrue(draftImages.isEmpty())
        assertEquals("{title: A}", files["a.cho"])
    }

    @Test
    fun `a picture from a link is kept as a draft picture and written where it was asked for and one that does not arrive is said why`() = runTest {
        files["a.cho"] = "{title: A}"
        linkedPictures["https://example.com/chart.png"] = PictureDownload.Picture(byteArrayOf(7))
        val fixture = fixture()
        fixture.openEditor("a.cho")
        val insertions = answered<EditorImageInsertion>(fixture)
        fixture.session.images.downloadImage(editorKey, "https://example.com/chart.png", EditorImagePlace.Replacing(3))
        fixture.session.images.downloadImage(editorKey, "https://example.com/gone.png", EditorImagePlace.Caret)
        runCurrent()
        assertEquals(listOf(listOf("draft-7.png")), insertions.map { it.names })
        assertEquals(listOf<EditorImagePlace>(EditorImagePlace.Replacing(3)), insertions.map { it.place })
        assertEquals(setOf("draft-7.png"), draftImages)
        assertEquals(listOf<Message>(Message.PictureLinkUnreachable), fixture.messages)
    }

    @Test
    fun `a picture picked or opened alone loses the place it was taken at and one from a link or a pasted text stays as it is`() = runTest {
        files["a.cho"] = "{title: A}"
        linkedPictures["https://example.com/photo.jpg"] = PictureDownload.Picture(PHOTO_WITH_PLACE)
        val fixture = fixture()
        fixture.openEditor("a.cho")
        val insertions = answered<EditorImageInsertion>(fixture)
        fixture.session.images.pickImages(editorKey, EditorImagePlace.Caret) { listOf(ImportedFile(name = "photo.jpg", bytes = PHOTO_WITH_PLACE)) }
        fixture.session.images.downloadImage(editorKey, "https://example.com/photo.jpg", EditorImagePlace.Caret)
        runCurrent()
        // Both are too large for this test's library, and named by the last byte before their scan, which is the place's closing quote.
        assertEquals(listOf(listOf("draft-${' '.code}.png"), listOf("draft-${'"'.code}.png")), insertions.map { it.names })
        val picture = ImportPlan.SongImage(source = "photo.jpg", name = "photo.jpg", content = IncomingContent.Bytes(PHOTO_WITH_PLACE), problem = null)
        assertEquals("{image: src=draft-${' '.code}.png}", fixture.session.images.pictureSongText(listOf(picture)))
        draftImages.clear()
        fixture.session.images.keepBrought(listOf(picture))
        assertEquals(setOf("draft-${'"'.code}.png"), draftImages)
    }

    @Test
    fun `the address of a picture that does not arrive is kept for a retry and forgotten once one arrives`() = runTest {
        files["a.cho"] = "{title: A}"
        val fixture = fixture()
        fixture.openEditor("a.cho")
        fixture.session.images.downloadImage(editorKey, "https://example.com/chart.png", EditorImagePlace.Caret)
        runCurrent()
        assertEquals("https://example.com/chart.png", fixture.session.images.failedLinkAddress)
        linkedPictures["https://example.com/chart.png"] = PictureDownload.Picture(byteArrayOf(7))
        fixture.session.images.downloadImage(editorKey, "https://example.com/chart.png", EditorImagePlace.Caret)
        runCurrent()
        assertEquals(null, fixture.session.images.failedLinkAddress)
    }

    @Test
    fun `a refused picture is said why and inserts nothing`() = runTest {
        files["a.cho"] = "{title: A}"
        val fixture = fixture()
        fixture.openEditor("a.cho")
        val insertions = answered<EditorImageInsertion>(fixture)
        fixture.session.images.pickImages(editorKey, EditorImagePlace.Caret) { listOf(ImportedFile(name = "photo.heic", bytes = byteArrayOf(HEIC))) }
        fixture.session.images.pickImages(editorKey, EditorImagePlace.Caret) { listOf(ImportedFile.unread("huge.jpg", ImportedFile.UnreadReason.TOO_LARGE)) }
        runCurrent()
        assertTrue(insertions.isEmpty())
        assertEquals(
            listOf<Message>(Message.ImageNotAdded(ImageRefusal.UNSUPPORTED_FORMAT), Message.ImageTooLargeToRead),
            fixture.messages,
        )
    }

    @Test
    fun `an attached file is kept on the draft shelf under its own extension and named as it was picked`() = runTest {
        files["a.cho"] = "{title: A}"
        val fixture = fixture()
        fixture.openEditor("a.cho")
        val insertions = answered<EditorAttachmentInsertion>(fixture)
        fixture.session.images.attach(editorKey) { ImportedFile(name = "Rehearsal take.M4A", bytes = byteArrayOf(7)) }
        runCurrent()
        assertEquals(listOf(ChordProAttachment(source = "draft-7.m4a", name = "Rehearsal take.M4A")), insertions.map { it.attachment })
        assertEquals(setOf("draft-7.m4a"), draftImages)
    }

    @Test
    fun `a file too large or of a type no song takes is said why and attaches nothing`() = runTest {
        files["a.cho"] = "{title: A}"
        val fixture = fixture()
        fixture.openEditor("a.cho")
        val insertions = answered<EditorAttachmentInsertion>(fixture)
        fixture.session.images.attach(editorKey) { ImportedFile.unread("concert.mp4", ImportedFile.UnreadReason.TOO_LARGE) }
        fixture.session.images.attach(editorKey) { ImportedFile.unread("setup.exe") }
        runCurrent()
        assertTrue(insertions.isEmpty())
        assertTrue(draftImages.isEmpty())
        assertEquals(
            listOf<Message>(Message.AttachmentNotAdded(ImageRefusal.TOO_LARGE), Message.AttachmentNotAdded(ImageRefusal.UNSUPPORTED_FORMAT)),
            fixture.messages,
        )
    }

    @Test
    fun `a picture too large for a song is kept as a smaller copy which a snackbar says`() = runTest {
        files["a.cho"] = "{title: A}"
        val fixture = fixture()
        fixture.openEditor("a.cho")
        val insertions = answered<EditorImageInsertion>(fixture)
        fixture.session.images.pickImages(editorKey, EditorImagePlace.Caret) { listOf(ImportedFile(name = "photo.jpg", bytes = LARGE_PHOTO)) }
        runCurrent()
        assertEquals(listOf(listOf("draft-5.png")), insertions.map { it.names })
        assertEquals(listOf<Message>(Message.ImageShrunk), fixture.messages)
    }

    @Test
    fun `a refusal is said rather than a smaller copy among pictures picked together`() = runTest {
        files["a.cho"] = "{title: A}"
        val fixture = fixture()
        fixture.openEditor("a.cho")
        val insertions = answered<EditorImageInsertion>(fixture)
        fixture.session.images.pickImages(editorKey, EditorImagePlace.Caret) {
            listOf(ImportedFile(name = "photo.jpg", bytes = LARGE_PHOTO), ImportedFile(name = "photo.heic", bytes = byteArrayOf(HEIC)))
        }
        runCurrent()
        assertEquals(listOf(listOf("draft-5.png")), insertions.map { it.names })
        assertEquals(listOf<Message>(Message.ImageNotAdded(ImageRefusal.UNSUPPORTED_FORMAT)), fixture.messages)
    }

    @Test
    fun `a picture picked for an editor that closed meanwhile is not kept`() = runTest {
        files["a.cho"] = "{title: A}"
        val fixture = fixture()
        fixture.openEditor("a.cho")
        val picked = CompletableDeferred<List<ImportedFile>>()
        fixture.session.images.pickImages(editorKey, EditorImagePlace.Caret) { picked.await() }
        runCurrent()
        fixture.session.leaveEditorWithoutSaving()
        runCurrent()
        picked.complete(listOf(ImportedFile(name = "photo.jpg", bytes = byteArrayOf(7))))
        runCurrent()
        assertTrue(draftImages.isEmpty())
    }

    @Test
    fun `pictures that arrived alone open a new song titled by the first one - showing each one kept`() = runTest {
        val fixture = fixture()
        val isOpened = fixture.session.openNewSongEditor(pictureSong(byteArrayOf(1), byteArrayOf(HEIC), byteArrayOf(2)), null)
        assertTrue(isOpened)
        assertEquals(
            "{title: page 1}\n{artist: Unknown artist}\n{image: src=draft-1.png}\n{image: src=draft-2.png}",
            fixture.session.editorDraft.value?.text,
        )
        assertEquals(fixture.session.editorDraft.value, storedDraft?.let { SongContent(fileName = it.fileName, text = it.text) })
        assertEquals(listOf<Message>(Message.ImageNotAdded(ImageRefusal.UNSUPPORTED_FORMAT)), fixture.messages)
        assertTrue(files.isEmpty())
        assertTrue(libraryImages.isEmpty())
    }

    @Test
    fun `a pasted text that brings pictures from its links opens as it is - its pictures kept as draft pictures`() = runTest {
        val fixture = fixture()
        val text = "{title: A}\n{artist: B}\n{image: src=draft-3.png}\n{image: src=https://example.com/gone.png}"
        val song = ImportPlan.SongEntry(
            fileName = "a.cho",
            text = text,
            status = ImportPlan.Status.NEW,
            sourceFileName = "Pasted.txt",
            images = listOf(ImportPlan.SongImage(source = "https://example.com/chart.png", name = "draft-3.png", content = IncomingContent.Bytes(byteArrayOf(3)), problem = null)),
        )
        assertTrue(fixture.session.openNewSongEditor(song, null))
        assertEquals(text, fixture.session.editorDraft.value?.text)
        assertEquals(setOf("draft-3.png"), draftImages)
    }

    @Test
    fun `pictures that are all refused open no editor`() = runTest {
        val fixture = fixture()
        assertFalse(fixture.session.openNewSongEditor(pictureSong(byteArrayOf(HEIC)), null))
        assertEquals(listOf<CampfireDestination>(CampfireDestination.Songs), backStack.toList())
        assertNull(fixture.session.editorDraft.value)
    }

    @Test
    fun `a picture too large to read that arrived alone opens no editor and is said to be too large`() = runTest {
        val fixture = fixture()
        val song = ImportPlan.SongEntry(
            fileName = "photo.webp",
            text = "",
            status = ImportPlan.Status.NEW,
            sourceFileName = "photo.webp",
            title = "photo",
            images = listOf(ImportPlan.SongImage(source = "photo.webp", name = null, content = null, problem = ImportedImage.Problem.TOO_LARGE)),
        )
        assertFalse(fixture.session.openNewSongEditor(song, null))
        assertEquals(listOf<Message>(Message.ImageTooLargeToRead), fixture.messages)
        assertNull(fixture.session.editorDraft.value)
    }

    @Test
    fun `a new song made of a picture moves it into the library at its first save`() = runTest {
        val fixture = fixture()
        fixture.session.openNewSongEditor(pictureSong(byteArrayOf(1)), null)
        val text = fixture.session.editorDraft.value!!.text
        fixture.session.saveSongContent(editorKey, text)
        runCurrent()
        assertEquals(text, files["page_1.cho"])
        assertEquals(setOf("draft-1.png"), libraryImages)
    }

    @Test
    fun `what is typed is stored once typing rests without a pause and the next start reopens the editor on it`() = runTest {
        files["a.cho"] = "[C]One"
        val fixture = followedEditor("a.cho")
        advanceTimeBy(1.minutes)
        assertEquals(emptyList(), draftWrites)
        fixture.session.onEditorTextChanged(editorKey, "[C]Two")
        advanceTimeBy(300)
        fixture.session.onEditorTextChanged(editorKey, "[C]Three")
        advanceTimeBy(300)
        assertEquals(emptyList(), draftWrites)
        advanceTimeBy(1.minutes)
        assertEquals(listOf<EditorDraft?>(EditorDraft(fileName = "a.cho", text = "[C]Three", startingTextHash = songTextHash("[C]One"))), draftWrites)
        assertEquals("[C]One", files["a.cho"])

        // The process is gone without a pause, and so is its back stack.
        backStack.retainAll { it == CampfireDestination.Songs }
        val next = fixture()
        next.session.startRecovery()
        assertTrue(next.session.editorDraftRecovery.await())
        assertEquals("[C]Three", next.session.editorDraft.value?.text)
        assertEquals(listOf<Message>(Message.EditorDraftRestored), next.messages)
    }

    @Test
    fun `what is typed without a break is never more than about a second from being stored`() = runTest {
        files["a.cho"] = "[C]One"
        val fixture = followedEditor("a.cho")
        repeat(100) { index ->
            fixture.session.onEditorTextChanged(editorKey, "[C]One $index")
            advanceTimeBy(200)
            val stored = storedDraft?.text?.substringAfterLast(' ')?.toInt() ?: -1
            assertTrue(index - stored <= 6, "Of the letters typed to $index, those to $stored are stored.")
        }
        assertTrue(draftWrites.size <= 20, "Stored ${draftWrites.size} times.")
        advanceTimeBy(1.seconds)
        assertEquals("[C]One 99", storedDraft?.text)
    }

    @Test
    fun `a draft being written as its text is saved or discarded or reverted or deleted does not come back`() = runTest {
        draftWriteDuration = 5.seconds
        val endings = listOf<Fixture.() -> Unit>(
            { session.saveSongContent(editorKey, "[C]Two") },
            { session.leaveEditorWithoutSaving() },
            { session.onEditorTextChanged(editorKey, "[C]One") },
            { session.clearEditorDraft("a.cho") },
        )
        endings.forEach { end ->
            files["a.cho"] = "[C]One"
            draftWrites.clear()
            val fixture = followedEditor("a.cho")
            fixture.session.onEditorTextChanged(editorKey, "[C]Two")
            advanceTimeBy(3.seconds)
            assertEquals(emptyList(), draftWrites)
            fixture.end()
            advanceTimeBy(1.minutes)
            assertEquals(listOf(EditorDraft(fileName = "a.cho", text = "[C]Two", startingTextHash = songTextHash("[C]One")), null), draftWrites)
            assertNull(storedDraft)
            backStack.retainAll { it == CampfireDestination.Songs }
        }
    }

    @Test
    fun `a pause asked for while a draft is written and then saved stores nothing after it`() = runTest {
        files["a.cho"] = "[C]One"
        draftWriteDuration = 5.seconds
        val fixture = followedEditor("a.cho")
        fixture.session.onEditorTextChanged(editorKey, "[C]Two")
        advanceTimeBy(3.seconds)
        fixture.session.onEditorTextChanged(editorKey, "[C]Three")
        val pause = launch { fixture.session.storeEditorDraft() }
        runCurrent()
        fixture.session.saveSongContent(editorKey, "[C]Three")
        pause.join()
        advanceTimeBy(1.minutes)
        assertEquals(listOf(EditorDraft(fileName = "a.cho", text = "[C]Two", startingTextHash = songTextHash("[C]One")), null), draftWrites)
    }

    @Test
    fun `a song opened while the draft of another is written never has its text stored as its own`() = runTest {
        files["a.cho"] = "[C]One"
        files["b.cho"] = "[G]Other"
        draftWriteDuration = 5.seconds
        val fixture = followedEditor("a.cho")
        fixture.session.onEditorTextChanged(editorKey, "[C]Two")
        advanceTimeBy(3.seconds)
        fixture.session.leaveEditorWithoutSaving()
        fixture.songTextStore.loadSongContent("b.cho")
        fixture.openEditor("b.cho")
        fixture.session.onEditorTextChanged(editorKey, "[G]Others")
        advanceTimeBy(1.minutes)
        assertEquals(EditorDraft(fileName = "b.cho", text = "[G]Others"), storedDraft)
        assertTrue(draftWrites.filterNotNull().all { it.text == if (it.fileName == "a.cho") "[C]Two" else "[G]Others" })
    }

    @Test
    fun `a new song’s draft being written as it is first saved becomes its file’s with what was typed meanwhile`() = runTest {
        val fixture = fixture()
        fixture.session.startRecovery()
        val text = "{title: Song}\n[G]Hello"
        fixture.session.openNewSongEditor(text, null)
        runCurrent()
        draftWriteDuration = 5.seconds
        fixture.session.onEditorTextChanged(editorKey, "$text there")
        advanceTimeBy(3.seconds)
        fixture.session.saveSongContent(editorKey, "$text there")
        fixture.session.onEditorTextChanged(editorKey, "$text there again")
        runCurrent()
        // As soon as the write under way is over, or the new song’s copy would be saved as a second song after a crash.
        advanceTimeBy(4.seconds)
        assertTrue(draftWrites.last()?.fileName == CampfireDestination.SongEditor.NEW_SONG_FILE_NAME)
        advanceTimeBy(6.seconds)
        assertEquals(EditorDraft(fileName = "song.cho", text = "$text there again", startingTextHash = songTextHash("$text there")), storedDraft)
        fixture.session.saveSongContent(editorKey, "$text there again")
        advanceTimeBy(1.minutes)
        assertNull(storedDraft)
        assertEquals(mapOf("song.cho" to "$text there again"), files.toMap())
    }

    @Test
    fun `a draft the full disk refused says nothing on screen and is stored with the next change once there is room`() = runTest {
        files["a.cho"] = "[C]One"
        isDraftWriteFailing = true
        val fixture = followedEditor("a.cho")
        fixture.session.onEditorTextChanged(editorKey, "[C]Two")
        advanceTimeBy(1.minutes)
        assertNull(storedDraft)
        assertEquals(emptyList(), fixture.messages)
        isDraftWriteFailing = false
        fixture.session.onEditorTextChanged(editorKey, "[C]Three")
        advanceTimeBy(3.seconds)
        assertEquals("[C]Three", storedDraft?.text)
    }

    @Test
    fun `a restored editor is given the draft only where it was written after the screen’s state was saved`() = runTest {
        files["a.cho"] = "[C]One"
        val fixture = followedEditor("a.cho")
        fixture.session.onEditorTextChanged(editorKey, "[C]Two")
        advanceTimeBy(3.seconds)
        val markAtSave = fixture.session.storedDraftMark
        val restored = fixture()
        restored.session.startRecovery()
        restored.session.editorDraftRecovery.await()
        assertNull(restored.session.fields.recovered(editorKey, markAtSave))

        fixture.session.onEditorTextChanged(editorKey, "[C]Three")
        advanceTimeBy(3.seconds)
        val restoredAfterTyping = fixture()
        restoredAfterTyping.session.startRecovery()
        restoredAfterTyping.session.editorDraftRecovery.await()
        assertEquals("[C]Three", restoredAfterTyping.session.fields.recovered(editorKey, markAtSave)?.text?.toString())
    }

    /**
     * A run of the app over what the ones before it left on the device, from its start to its end, which nothing of the app's
     * answers.
     */
    private suspend fun TestScope.start(use: suspend Fixture.() -> Unit) {
        val process = Job()
        Fixture(CoroutineScope(backgroundScope.coroutineContext + process)).apply {
            session.startRecovery()
            session.editorDraftRecovery.await()
            runCurrent()
            use()
        }
        process.cancel()
        errors.isOn = false
        backStack.retainAll { it == CampfireDestination.Songs }
    }

    private val isEditorOpen get() = backStack.last() is CampfireDestination.SongEditor

    @Test
    fun `a text the reopened editor fails on is asked about from the next start on whether the app ends or goes on`() = runTest {
        files["a.cho"] = "[C]One"
        val endings = listOf<suspend Fixture.() -> Unit>(
            { },
            { session.storeEditorDraft() },
            {
                advanceTimeBy(1.minutes)
                session.onEditorTextChanged(editorKey, "[C]Two")
                session.storeEditorDraft()
                advanceTimeBy(1.minutes)
            },
        )
        listOf("a.cho", CampfireDestination.SongEditor.NEW_SONG_FILE_NAME).forEach { fileName ->
            endings.forEach { goOn ->
                storedDraft = EditorDraft(fileName = fileName, text = "[C]Two")
                start {
                    assertTrue(isEditorOpen)
                    errors.onError()
                    goOn()
                }
                repeat(3) {
                    start {
                        assertFalse(isEditorOpen)
                        assertEquals("[C]Two", session.reopening.setAside.value?.text)
                        session.storeEditorDraft()
                        advanceTimeBy(1.minutes)
                    }
                    assertEquals("[C]Two", storedDraft?.text)
                }
            }
        }
    }

    @Test
    fun `an ending without an error reopens the editor however soon and often it comes and on a full disk too`() = runTest {
        files["a.cho"] = "[C]One"
        storedDraft = EditorDraft(fileName = "a.cho", text = "[C]Two")
        listOf(false, true).forEach { isFull ->
            isDraftWriteFailing = isFull
            repeat(3) { start { assertEquals("[C]Two", session.editorDraft.value?.text) } }
            start { session.storeEditorDraft() }
            start { assertTrue(isEditorOpen) }
        }
    }

    @Test
    fun `a text saved or discarded after the screen’s state was is not brought back over the file`() = runTest {
        val endings = listOf<Fixture.() -> Unit>(
            { session.saveSongContent(editorKey, "[H]Two") },
            { session.leaveEditorWithoutSaving() },
            {
                session.onEditorTextChanged(editorKey, "[H]Three")
                session.saveSongContent(editorKey, "[H]Three")
            },
        )
        preferredNotation = UserPreferences.Notation.GERMAN
        endings.forEach { end ->
            files["a.cho"] = "[B]One"
            var mark = 0
            startEditing("[H]Two") {
                advanceTimeBy(3.seconds)
                mark = session.storedDraftMark
                end()
                advanceTimeBy(3.seconds)
            }
            assertTrue(isSettledOnReturn("[H]Two", mark))
        }
    }

    @Test
    fun `a text not certain to have been saved or discarded is kept on the return`() = runTest {
        files["a.cho"] = "[C]One"
        var mark = 0
        // Not written yet as the state is saved, nor at all: the mark is of no draft.
        startEditing("[C]Two") { mark = session.storedDraftMark }
        assertFalse(isSettledOnReturn("[C]Two", mark))
        isDraftWriteFailing = true
        startEditing("[C]Two") {
            advanceTimeBy(3.seconds)
            mark = session.storedDraftMark
        }
        assertFalse(isSettledOnReturn("[C]Two", mark))
        isDraftWriteFailing = false
        // Typed on after the draft the mark is of.
        startEditing("[C]Two") {
            advanceTimeBy(3.seconds)
            session.onEditorTextChanged(editorKey, "[C]Three")
            mark = session.storedDraftMark
            session.onEditorTextChanged(editorKey, "[C]One")
            advanceTimeBy(3.seconds)
        }
        assertNull(storedDraft)
        assertFalse(isSettledOnReturn("[C]Three", mark))
        // The draft still there, another one in its place, and one that cannot be read.
        startEditing("[C]Two") {
            advanceTimeBy(3.seconds)
            mark = session.storedDraftMark
        }
        assertFalse(isSettledOnReturn("[C]Two", mark))
        storedDraft = EditorDraft(fileName = "b.cho", text = "[G]Other")
        assertFalse(isSettledOnReturn("[C]Two", mark))
        isDraftReadFailing = true
        storedDraft = null
        assertFalse(isSettledOnReturn("[C]Two", mark))
        isDraftReadFailing = false
        // No file to show in its place.
        files.remove("a.cho")
        assertFalse(isSettledOnReturn("[C]Two", mark))
    }

    @Test
    fun `a new song’s text is kept on the return as no file says what became of it`() = runTest {
        var text = ""
        var mark = 0
        start {
            session.openNewSongEditor("{title: Song}\n[G]Hello", null)
            text = session.editorDraft.value?.text.orEmpty()
            advanceTimeBy(3.seconds)
            mark = session.storedDraftMark
            session.saveSongContent(editorKey, text)
            advanceTimeBy(3.seconds)
        }
        assertNull(storedDraft)
        assertFalse(isSettledOnReturn(text, mark, CampfireDestination.SongEditor.newSong()))
    }

    @Test
    fun `a text nothing was typed in gives way to its file on the return but not to a file that is gone`() = runTest {
        files["a.cho"] = "[C]One"
        val isUnsaved = mutableListOf<Boolean>()
        startEditing("[C]Two") {
            isUnsaved += session.fields.isUnsaved(editorKey, "[C]One")
            isUnsaved += session.fields.isUnsaved(editorKey, "[C]Two")
            session.saveSongContent(editorKey, "[C]Two")
            advanceTimeBy(3.seconds)
            isUnsaved += session.fields.isUnsaved(editorKey, "[C]Two")
        }
        assertEquals(listOf(false, true, false), isUnsaved)
        assertTrue(isSettledOnReturn("[C]One", mark = 0, wasUnsaved = false))
        files.remove("a.cho")
        assertFalse(isSettledOnReturn("[C]One", mark = 0, wasUnsaved = false))
    }

    /** A run in which a.cho is opened and has [text] typed into it. */
    private suspend fun TestScope.startEditing(text: String, goOn: suspend Fixture.() -> Unit) {
        storedDraft = null
        start {
            songTextStore.loadSongContent("a.cho")
            runCurrent()
            openEditor("a.cho")
            runCurrent()
            session.onEditorTextChanged(editorKey, text)
            goOn()
        }
    }

    /** Whether a process brought back on [editor] shows the file over the [text] its screen saved beside [mark]. */
    private suspend fun TestScope.isSettledOnReturn(text: String, mark: Int, editor: CampfireDestination.SongEditor = CampfireDestination.SongEditor(fileName = "a.cho"), wasUnsaved: Boolean = true): Boolean {
        var isSettled = false
        backStack += editor
        start {
            songTextStore.loadSongContent(editor.fileName)
            runCurrent()
            isSettled = session.isSettled(editor.contentKey, text, mark, wasUnsaved)
        }
        return isSettled
    }

    @Test
    fun `an error says nothing of a text that was not reopened or whose editor was left`() = runTest {
        files["a.cho"] = "[C]One"
        start {
            songTextStore.loadSongContent("a.cho")
            runCurrent()
            openEditor("a.cho")
            session.onEditorTextChanged(editorKey, "[C]Two")
            advanceTimeBy(2.seconds)
            errors.onError()
        }
        start {
            assertTrue(isEditorOpen)
            session.leaveEditorWithoutSaving()
            errors.onError()
        }
        assertFalse(errors.hasSeenError)
    }

    @Test
    fun `an editor an ended process is restored on keeps its text on a full disk and after an error`() = runTest {
        files["a.cho"] = "[C]One"
        listOf(false, true).forEach { hasFailed ->
            storedDraft = EditorDraft(fileName = "a.cho", text = "[C]Two", isSetAside = hasFailed)
            if (hasFailed) {
                errors.isOn = true
                errors.onError()
            }
            isDraftWriteFailing = true
            backStack += CampfireDestination.SongEditor(fileName = "a.cho")
            start {
                assertTrue(isEditorOpen)
                assertNull(session.reopening.setAside.value)
                session.onEditorTextChanged(editorKey, "[C]Newer")
                isDraftWriteFailing = false
                session.storeEditorDraft()
            }
            assertEquals("[C]Newer", storedDraft?.text)
        }
    }

    @Test
    fun `an error on a full disk is not forgotten before the text is set aside on the device`() = runTest {
        storedDraft = EditorDraft(fileName = "a.cho", text = "[C]Two")
        start { errors.onError() }
        isDraftWriteFailing = true
        repeat(2) { start { assertEquals("[C]Two", session.reopening.setAside.value?.text) } }
        isDraftWriteFailing = false
        start { assertFalse(isEditorOpen) }
        assertFalse(errors.hasSeenError)
        assertEquals(true, storedDraft?.isSetAside)
    }

    @Test
    fun `an error in reading the text keeps it as one set aside`() = runTest {
        val draft = EditorDraft(fileName = "a.cho", text = "[C]Two")
        val reopening = EditorReopening(scope = backgroundScope, errors = errors, store = { null })
        assertTrue(reopening.mayReopen(draft, isEditorOpen = false))
        reopening.onReopening(draft)
        errors.onError()
        assertTrue(errors.hasSeenError)
        assertEquals(draft.copy(isSetAside = true), reopening.draftToStore(unsaved = null))
    }

    @Test
    fun `a text set aside is opened when asked and asked about again after another error and gone once deleted`() = runTest {
        files["a.cho"] = "[C]One"
        storedDraft = EditorDraft(fileName = "a.cho", text = "[C]Two", isSetAside = true)
        start {
            dialogHost.showDialog(DialogType.SetAsideDraft)
            session.openSetAsideDraft()
            runCurrent()
            assertEquals("[C]Two", session.editorDraft.value?.text)
            assertNull(session.reopening.setAside.value)
            session.onEditorTextChanged(editorKey, "[C]Three")
            advanceTimeBy(2.seconds)
        }
        assertEquals("[C]Three", storedDraft?.text)
        start {
            assertEquals("[C]Three", session.editorDraft.value?.text)
            errors.onError()
        }
        start {
            assertEquals("[C]Three", session.reopening.setAside.value?.text)
            session.reopening.delete()
            runCurrent()
        }
        assertNull(storedDraft)
        assertEquals("[C]One", files["a.cho"])
    }

    @Test
    fun `the editor of a song whose text is set aside asks about it rather than showing the file`() = runTest {
        files["a.cho"] = "[C]One"
        storedDraft = EditorDraft(fileName = "b.cho", text = "[G]Two", isSetAside = true, setAside = EditorDraft(fileName = "a.cho", text = "[C]Two", isSetAside = true))
        start {
            session.openEditor("a.cho")
            assertFalse(isEditorOpen)
            assertEquals(DialogType.SetAsideDraft, dialogHost.visibleDialog.value)
            session.openSetAsideDraft()
            runCurrent()
            assertEquals("[C]Two", session.editorDraft.value?.text)
            assertEquals("[G]Two", session.reopening.setAside.value?.text)
            session.leaveEditorWithoutSaving()
            session.openEditor("c.cho")
            assertTrue(isEditorOpen)
        }
    }

    @Test
    fun `a shared song waits for the text set aside to be opened and left`() = runTest {
        files["a.cho"] = "[C]One"
        storedDraft = EditorDraft(fileName = "a.cho", text = "[C]Two", isSetAside = true)
        start {
            dialogHost.showDialog(DialogType.SetAsideDraft)
            settle()
            val sharedSong = backgroundScope.launch {
                importReportState().awaitNothingInTheWay()
                session.openNewSongEditor("{title: Shared}", null)
            }
            settle()
            readDuration = 1.seconds
            session.openSetAsideDraft()
            session.openSetAsideDraft()
            settle()
            assertEquals(DialogType.SetAsideDraft, dialogHost.visibleDialog.value)
            advanceTimeBy(2.seconds)
            settle()
            assertNull(dialogHost.visibleDialog.value)
            assertEquals("[C]Two", session.editorDraft.value?.text)
            assertEquals(1, backStack.count { it is CampfireDestination.SongEditor })
            assertTrue(errors.isOn)
            assertFalse(sharedSong.isCompleted)
            session.leaveEditorWithoutSaving()
            settle()
            sharedSong.join()
            assertTrue("{title: Shared}" in session.editorDraft.value?.text.orEmpty())
        }
    }

    @Test
    fun `a question closed while its text is being read keeps the text set aside`() = runTest {
        files["a.cho"] = "[C]One"
        storedDraft = EditorDraft(fileName = "a.cho", text = "[C]Two", isSetAside = true)
        start {
            dialogHost.showDialog(DialogType.SetAsideDraft)
            readDuration = 1.seconds
            session.openSetAsideDraft()
            runCurrent()
            dialogHost.dismissDialog()
            advanceTimeBy(2.seconds)
            assertFalse(isEditorOpen)
            assertFalse(errors.isOn)
            assertEquals("[C]Two", session.reopening.setAside.value?.text)
        }
        assertEquals("[C]Two", storedDraft?.text)
    }

    private fun TestScope.settle() {
        Snapshot.sendApplyNotifications()
        runCurrent()
    }

    /** What an import waits behind, over the same dialogs, editor, and back stack. */
    private fun Fixture.importReportState() = ImportReportState(
        scope = scope,
        dialogHost = dialogHost,
        backStack = backStack,
        updateBackStack = { backStack.it() },
        songTexts = songTextStore.songTexts,
        editorDraft = session.editorDraft,
        hasUnsavedEditorText = session::hasUnsavedEditorText,
        onWaitingForEditor = {},
    )

    @Test
    fun `a text set aside follows its song’s rename and goes with its deletion`() = runTest {
        storedDraft = EditorDraft(fileName = "b.cho", text = "[G]Two", isSetAside = true, setAside = EditorDraft(fileName = "a.cho", text = "[C]Two", isSetAside = true))
        start {
            session.reopening.followSongRename("a.cho", "c.cho")
            runCurrent()
            assertEquals(listOf("b.cho", "c.cho"), storedDraft?.all?.map { it.fileName }?.toList())
            session.openEditor("c.cho")
            assertFalse(isEditorOpen)
            session.reopening.onSongDeleted("c.cho")
            runCurrent()
        }
        assertEquals(listOf("b.cho"), storedDraft?.all?.map { it.fileName }?.toList())
    }

    @Test
    fun `the texts typed in a deleted song come back set aside with it - once however often they are handed back`() = runTest {
        storedDraft = EditorDraft(fileName = "b.cho", text = "[G]Two", isSetAside = true, setAside = EditorDraft(fileName = "a.cho", text = "[C]Two", isSetAside = true))
        start {
            val texts = session.unsavedTextsOf("a.cho")
            assertEquals(listOf("[C]Two"), texts.map { it.text })
            session.reopening.onSongDeleted("a.cho")
            isDraftWriteFailing = true
            assertFailsWith<IllegalStateException> { session.reopening.takeBack(texts.map { it.copy(fileName = "a_(2).cho") }) }
            isDraftWriteFailing = false
            repeat(2) { session.reopening.takeBack(texts.map { it.copy(fileName = "a_(2).cho") }) }
            assertEquals(listOf("b.cho", "a_(2).cho"), storedDraft?.all?.map { it.fileName }?.toList())
            session.openEditor("a_(2).cho")
            assertFalse(isEditorOpen)
            assertEquals(DialogType.SetAsideDraft, dialogHost.visibleDialog.value)
        }
    }

    @Test
    fun `what is typed in the open editor is kept with the deletion of its song`() = runTest {
        storedDraft = EditorDraft(fileName = "a.cho", text = "[C]Two")
        start { assertEquals(listOf("[C]Two"), session.unsavedTextsOf("a.cho").map { it.text }) }
    }

    @Test
    fun `every text set aside goes with the library`() = runTest {
        storedDraft = EditorDraft(fileName = "b.cho", text = "[G]Two", isSetAside = true, setAside = EditorDraft(fileName = "a.cho", text = "[C]Two", isSetAside = true))
        start { session.reopening.deleteAll() }
        assertNull(storedDraft)
    }

    @Test
    fun `strokes the disk refused go with the deletion of their song alone or of the library`() = runTest {
        val refused = EditorDraft(fileName = "a.cho", text = "[C]Drawn", startingTextHash = "0", isSetAside = true, isDrawing = true)
        listOf("b.cho" to refused, "a.cho" to null, null to null).forEach { (deleted, expected) ->
            start {
                session.drawing.end(this, refused)
                assertEquals(refused, storedDraft)
                session.drawing.onDeleted(deleted)
                advanceTimeBy(1.seconds)
            }
            assertEquals(expected, storedDraft)
            storedDraft = null
        }
    }

    @Test
    fun `an editor an ended process is restored on is not given the strokes drawn on its song`() = runTest {
        files["a.cho"] = "[C]One"
        val drawn = EditorDraft(fileName = "a.cho", text = "[C]Drawn", startingTextHash = "0", isSetAside = true, isDrawing = true)
        storedDraft = drawn
        backStack += CampfireDestination.SongEditor(fileName = "a.cho")
        start {
            assertNull(session.editorDraft.value)
            assertEquals(drawn, session.reopening.setAside.value)
        }
        assertEquals(drawn, storedDraft)
    }

    @Test
    fun `what is typed in another song keeps the text set aside and the pictures of both`() = runTest {
        files["b.cho"] = "[G]Other"
        storedDraft = EditorDraft(fileName = "a.cho", text = "[C]Two\n{image: draft-1.png}", isSetAside = true)
        draftImages += "draft-1.png"
        start {
            songTextStore.loadSongContent("b.cho")
            runCurrent()
            openEditor("b.cho")
            session.onEditorTextChanged(editorKey, "[G]Others\n{image: draft-2.png}")
            advanceTimeBy(1.minutes)
            assertEquals(setOf("draft-1.png", "draft-2.png"), heldImages)
            assertEquals(listOf("b.cho", "a.cho"), storedDraft?.all?.map { it.fileName }?.toList())
        }
        start {
            assertEquals("b.cho", session.editorDraft.value?.fileName)
            session.leaveEditorWithoutSaving()
            advanceTimeBy(1.minutes)
            assertTrue("draft-1.png" in draftImages)
        }
        assertEquals(listOf("a.cho" to true), storedDraft?.all?.map { it.fileName to it.isSetAside }?.toList())
    }

    /** The editor on [fileName], loaded, with the stored draft following it as it does from every start on. */
    private suspend fun TestScope.followedEditor(fileName: String) = fixture().also {
        it.session.startRecovery()
        it.session.editorDraftRecovery.await()
        it.songTextStore.loadSongContent(fileName)
        runCurrent()
        it.openEditor(fileName)
        runCurrent()
    }

    private fun Fixture.openEditor(fileName: String) {
        backStack += CampfireDestination.SongEditor(fileName = fileName)
        session.onBackStackChanged(CampfireDestination.Songs)
        session.onEditorTextChanged(editorKey, files.getValue(fileName))
    }

    /** What the editor on top goes by, its first Save included. */
    private val editorKey get() = backStack.last().contentKey

    /** Every [R] the editor on top is asked for from now on, as its screen takes them. */
    private inline fun <reified R : EditorRequest> TestScope.answered(fixture: Fixture): List<R> {
        val requests = mutableListOf<R>()
        val key = editorKey
        backgroundScope.launch { fixture.session.requests.collectFor(key) { if (it is R) requests += it } }
        runCurrent()
        return requests
    }

    private fun pictureSong(vararg pictures: ByteArray) = ImportPlan.SongEntry(
        fileName = "page 1.jpg",
        text = "",
        status = ImportPlan.Status.NEW,
        sourceFileName = "page 1.jpg",
        title = "page 1",
        images = pictures.mapIndexed { index, bytes -> ImportPlan.SongImage(source = "page ${index + 1}.jpg", name = null, content = IncomingContent.Bytes(bytes), problem = null) },
    )

    /** A page whose clutter the import cropped, as it hands it over. */
    private fun croppedPage() = ImportPlan.SongEntry(
        fileName = "new.cho",
        text = "[G]Hello",
        status = ImportPlan.Status.NEW,
        sourceFileName = "Pasted.txt",
        wholePageText = "Menu\n[G]Hello",
    )

    /** A pasted [text], as the import hands it over. */
    private suspend fun EditorSession.openNewSongEditor(text: String, suggestion: PageTitle?) =
        openNewSongEditor(ImportPlan.SongEntry(fileName = "new.cho", text = text, status = ImportPlan.Status.NEW, sourceFileName = "Pasted.txt"), suggestion)

    private fun preferences(notation: UserPreferences.Notation) = UserPreferences(
        isPerformanceModeEnabled = false,
        shouldShowArchivedSetlists = false,
        areChordsEnabled = true,
        areSetlistsEnabled = true,
        isMetronomeEnabled = true,
        fontScale = UserPreferences.DEFAULT_FONT_SCALE,
        sortingMode = SortingMode.BY_TITLE,
        setlistSortingMode = SetlistSortingMode.BY_DATE,
        uiMode = UiMode.SYSTEM_DEFAULT,
        themeColor = UserPreferences.ThemeColor.CAMPFIRE,
        isAppIconThemed = true,
        isCoverArtEnabled = true,
        shouldNumberSections = true,
        language = AppLanguage.SYSTEM_DEFAULT,
        chordSpelling = UserPreferences.ChordSpelling(accidentals = UserPreferences.Accidentals.ORIGINAL, notation = notation),
        transpositions = emptyMap(),
        foldedSections = emptyMap(),
        tagMatchMode = MatchMode.ANY,
        languageMatchMode = MatchMode.ANY,
        tagSortingMode = LabelSortingMode.BY_USAGE,
        languageSortingMode = LabelSortingMode.BY_USAGE,
    )

    /** Refused as [addDraftImage] refuses: nothing, an unsupported format ([HEIC] first), over three bytes, else kept. */
    private fun intakeOf(bytes: ByteArray): ImageIntake = when {
        bytes.isEmpty() -> ImageIntake.Refused(ImageRefusal.NOT_AN_IMAGE)
        bytes.first() == HEIC -> ImageIntake.Refused(ImageRefusal.UNSUPPORTED_FORMAT)
        bytes.size > 3 -> ImageIntake.Refused(ImageRefusal.TOO_LARGE)
        else -> ImageIntake.Accepted("draft-${bytes.first()}.png")
    }

    /** An editor opened on the one song, its file read and its field reported as the screen does. */
    private suspend fun TestScope.editorOnSong(text: String = "opened"): Fixture {
        files["a.cho"] = text
        val fixture = fixture()
        fixture.session.openEditor("a.cho")
        fixture.songTextStore.updateSongTexts { mapOf("a.cho" to text) }
        fixture.session.onEditorTextChanged(EDITOR, text)
        return fixture
    }

    private fun TestScope.save(fixture: Fixture, text: String) {
        fixture.session.onEditorTextChanged(EDITOR, text)
        fixture.session.saveSongContent(EDITOR, text)
    }

    @Test
    fun `a version written elsewhere while the song is edited is kept by every way of saving and said once`() = runTest {
        val ways = listOf<Fixture.() -> Unit>(
            { session.saveSongContent(EDITOR, "typed") },
            {
                dialogHost.showDialog(DialogType.UnsavedChanges)
                session.saveEditorChangesAndLeave()
            },
        )
        ways.forEach { save ->
            // Whether or not the app has read the new version, which the editor with typed text does not take.
            listOf(false, true).forEach { isReread ->
                files.clear()
                backStack.removeRange(1, backStack.size)
                val fixture = editorOnSong()
                fixture.session.onEditorTextChanged(EDITOR, "type")
                files["a.cho"] = "synced"
                if (isReread) fixture.songTextStore.updateSongTexts { mapOf("a.cho" to "synced") }
                fixture.session.onEditorTextChanged(EDITOR, "typed")

                fixture.save()
                runCurrent()

                assertEquals(mapOf("a.cho" to "typed", "a (2).cho" to "synced"), files.toMap())
                assertEquals(listOf<Message>(Message.OtherVersionKept("a (2).cho")), fixture.messages - Message.SongSaved)
            }
        }
    }

    @Test
    fun `the editor’s own saves and what it took in from the file are never kept as another version`() = runTest {
        val fixture = editorOnSong()
        writeDuration = 1.seconds
        // The second pressed while the first is still written.
        save(fixture, "first")
        runCurrent()
        save(fixture, "second")
        delay(3.seconds)
        save(fixture, "third")
        delay(2.seconds)
        // A version the untouched editor follows, and then a text typed and taken back.
        files["a.cho"] = "synced"
        fixture.songTextStore.updateSongTexts { mapOf("a.cho" to "synced") }
        fixture.session.onEditorTextChanged(EDITOR, "synced")
        fixture.session.onEditorTextChanged(EDITOR, "synced, typed")
        fixture.session.onEditorTextChanged(EDITOR, "synced")
        save(fixture, "fourth")
        delay(2.seconds)
        assertEquals(mapOf("a.cho" to "fourth"), files.toMap())
        // Said once, however many saves are made before it has been shown.
        assertEquals(listOf<Message>(Message.SongSaved), fixture.messages)
    }

    @Test
    fun `a song opened again is edited from what its file holds by then`() = runTest {
        val fixture = editorOnSong()
        fixture.session.onEditorTextChanged(EDITOR, "typed")
        fixture.session.leaveEditorWithoutSaving()
        files["a.cho"] = "synced"
        fixture.songTextStore.updateSongTexts { mapOf("a.cho" to "synced") }
        fixture.session.openEditor("a.cho")
        // Its first report may already be a change.
        save(fixture, "typed over it")
        runCurrent()
        assertEquals(mapOf("a.cho" to "typed over it"), files.toMap())
    }

    @Test
    fun `a save still waiting as its song is opened again keeps the version written elsewhere meanwhile`() = runTest {
        val fixture = editorOnSong()
        fixture.songTextStore.songWriteMutex.lock()
        save(fixture, "second")
        runCurrent()
        fixture.session.leaveEditorWithoutSaving()
        files["a.cho"] = "synced"
        fixture.songTextStore.updateSongTexts { mapOf("a.cho" to "synced") }
        fixture.session.openEditor("a.cho")
        fixture.session.onEditorTextChanged(EDITOR, "synced")
        fixture.songTextStore.songWriteMutex.unlock()
        runCurrent()
        assertEquals(mapOf("a.cho" to "second", "a (2).cho" to "synced"), files.toMap())
    }

    @Test
    fun `what is typed and saved while the file is renamed is the renamed song’s`() = runTest {
        val fixture = editorOnSong()
        fixture.session.startRecovery()
        fixture.songTextStore.songWriteMutex.lock()
        save(fixture, "saved")
        runCurrent()
        fixture.session.onEditorTextChanged(EDITOR, "saved, typed")
        runCurrent()
        files["b.cho"] = checkNotNull(files.remove("a.cho"))
        fixture.followRename()
        fixture.songTextStore.songWriteMutex.unlock()
        runCurrent()
        assertEquals(mapOf("b.cho" to "saved"), files.toMap())
        assertEquals(SongContent("b.cho", "saved, typed"), fixture.session.editorDraft.value)
        fixture.session.saveSongContent(EDITOR, "saved, typed and saved")
        runCurrent()
        assertEquals(mapOf("b.cho" to "saved, typed and saved"), files.toMap())
    }

    @Test
    fun `a song deleted before a save has its turn is not brought back by it`() = runTest {
        val fixture = editorOnSong()
        fixture.songTextStore.songWriteMutex.lock()
        save(fixture, "saved")
        runCurrent()
        files.remove("a.cho")
        fixture.songTextStore.followFileName(from = "a.cho", to = null)
        fixture.songTextStore.songWriteMutex.unlock()
        runCurrent()
        assertTrue(files.isEmpty())
        assertEquals(emptyList(), fixture.messages)
    }

    /** An editor on a.cho with nothing typed in its text, "opened", and its song's details screen over it. */
    private suspend fun TestScope.coveredEditor() = editorOnSong().also {
        it.session.startRecovery()
        runCurrent()
        it.coverWith("a.cho")
    }

    /** The song [fileName] opened from outside the app over the editor, which has nothing unsaved and leaves the composition. */
    private fun Fixture.coverWith(fileName: String) {
        backStack += CampfireDestination.SongDetails(songFileNames = listOf(fileName), setlistFileName = null, initialIndex = 0)
        session.onEditorClosed()
    }

    /** Everything that names a.cho in memory names b.cho, as once its file is renamed. */
    private fun Fixture.followRename() {
        songTextStore.followFileName(from = "a.cho", to = "b.cho")
        session.followSongRename("a.cho", "b.cho") { backStack.indices.forEach { backStack[it] = backStack[it].followingSongRename("a.cho", "b.cho") } }
    }

    /** The editor on top shown with [text] in its field, which then takes what is asked of it; answers what the field holds. */
    private fun Fixture.show(text: String): () -> String {
        val editorKey = backStack.last().contentKey
        var held = text
        session.onEditorTextChanged(editorKey, held)
        scope.launch {
            session.requests.collectFor(editorKey) { request ->
                held = (request as EditorTextEdit).edit(held)
                session.onEditorTextChanged(editorKey, held)
            }
        }
        return { held }
    }

    @Test
    fun `a covered editor nothing was typed in takes the text its file has by the time it is shown again`() = runTest {
        val fixture = editorOnSong()
        fixture.session.startRecovery()
        runCurrent()
        fixture.coverWith("b.cho")
        listOf("synced", "synced again").forEach { text ->
            files["a.cho"] = text
            fixture.songTextStore.updateSongTexts { it + ("a.cho" to text) }
            runCurrent()
        }
        assertFalse(fixture.session.hasUnsavedEditorText())
        backStack.removeAt(backStack.lastIndex)
        val field = fixture.show("opened")
        runCurrent()
        assertEquals("synced again", field())
        save(fixture, "synced again, typed")
        runCurrent()
        assertEquals(mapOf("a.cho" to "synced again, typed"), files.toMap())
    }

    @Test
    fun `a covered editor whose song is changed and then renamed takes that song’s text rather than the one of its old name’s next song`() = runTest {
        val fixture = editorOnSong()
        fixture.session.startRecovery()
        runCurrent()
        fixture.coverWith("a.cho")
        fixture.songTextStore.updateSongTexts { mapOf("a.cho" to "retitled") }
        runCurrent()
        fixture.followRename()
        fixture.songTextStore.updateSongTexts { mapOf("b.cho" to "retitled", "a.cho" to "another song") }
        backStack.removeAt(backStack.lastIndex)
        val field = fixture.show("opened")
        runCurrent()
        assertEquals("retitled", field())
    }

    @Test
    fun `a covered editor whose song is changed and then deleted elsewhere holds the last text the file had`() = runTest {
        listOf(
            listOf(mapOf("a.cho" to "retitled"), emptyMap()) to "retitled",
            listOf(mapOf("a.cho" to "retitled"), mapOf("a.cho" to "retitled again"), emptyMap()) to "retitled again",
            listOf(mapOf("a.cho" to "retitled"), mapOf("a.cho" to "opened"), emptyMap()) to "opened",
            listOf(mapOf("a.cho" to "retitled"), emptyMap(), mapOf("a.cho" to "restored")) to "restored",
            listOf(emptyMap<String, String>()) to "opened",
        ).forEach { (changes, expected) ->
            backStack.retainAll { it == CampfireDestination.Songs }
            val fixture = coveredEditor()
            changes.forEach { texts ->
                fixture.songTextStore.updateSongTexts { texts }
                runCurrent()
            }
            fixture.session.storeEditorDraft()
            assertEquals(expected.takeUnless { "a.cho" in changes.last() }, storedDraft?.text, "$changes stored")
            backStack.removeAt(backStack.lastIndex)
            val field = fixture.show("opened")
            runCurrent()
            assertEquals(expected, field(), "$changes")
            assertEquals("a.cho" !in changes.last(), fixture.session.hasUnsavedEditorText(), "$changes")
            fixture.songTextStore.updateSongTexts { mapOf("a.cho" to "restored later") }
            runCurrent()
            assertEquals("restored later", field(), "$changes, then restored")
        }
    }

    @Test
    fun `a covered editor nothing was typed in has nothing unsaved once its song is changed and renamed`() = runTest(UnconfinedTestDispatcher()) {
        listOf(false, true).forEach { isChanged ->
            backStack.retainAll { it == CampfireDestination.Songs }
            val fixture = coveredEditor()
            if (isChanged) fixture.songTextStore.updateSongTexts { mapOf("a.cho" to "retitled") }
            fixture.followRename()
            fixture.session.reopening.followSongRename("a.cho", "b.cho")
            assertFalse(fixture.session.hasUnsavedEditorChanges.value, "changed: $isChanged")
            assertNull(storedDraft, "changed: $isChanged")
        }
    }

    @Test
    fun `a covered editor whose song is changed and renamed and then deleted elsewhere holds that song’s last text`() = runTest {
        val fixture = coveredEditor()
        fixture.songTextStore.updateSongTexts { mapOf("a.cho" to "retitled") }
        runCurrent()
        fixture.followRename()
        fixture.songTextStore.updateSongTexts { mapOf("b.cho" to "retitled", "a.cho" to "another song") }
        runCurrent()
        fixture.songTextStore.updateSongTexts { mapOf("a.cho" to "another song") }
        runCurrent()
        backStack.removeAt(backStack.lastIndex)
        val field = fixture.show("opened")
        runCurrent()
        assertEquals("retitled", field())
    }

    @Test
    fun `what is typed in an editor before it takes the last text of its deleted file stays`() = runTest {
        val fixture = coveredEditor()
        fixture.songTextStore.updateSongTexts { mapOf("a.cho" to "retitled") }
        runCurrent()
        fixture.songTextStore.updateSongTexts { emptyMap() }
        runCurrent()
        backStack.removeAt(backStack.lastIndex)
        val field = fixture.show("opened, typed")
        runCurrent()
        assertEquals("opened, typed", field())
        fixture.session.storeEditorDraft()
        assertEquals("opened, typed", storedDraft?.text)
    }

    @Test
    fun `what is typed before an uncovered editor has taken its file’s new text is saved beside that`() = runTest {
        val fixture = editorOnSong()
        fixture.coverWith("b.cho")
        files["a.cho"] = "synced"
        fixture.songTextStore.updateSongTexts { mapOf("a.cho" to "synced") }
        backStack.removeAt(backStack.lastIndex)
        fixture.session.onEditorTextChanged(EDITOR, "opened")
        save(fixture, "opened, typed")
        runCurrent()
        assertEquals(mapOf("a.cho" to "opened, typed", "a (2).cho" to "synced"), files.toMap())
    }

    @Test
    fun `an editor opened over another is the only one left - of the same song renamed since too`() = runTest {
        val fixture = editorOnSong("old header")
        fixture.coverWith("a.cho")
        files.remove("a.cho")
        files["b.cho"] = "new header"
        fixture.songTextStore.updateSongTexts { mapOf("b.cho" to "new header") }
        fixture.followRename()

        fixture.session.openEditor("b.cho")
        val editorKey = backStack.filterIsInstance<CampfireDestination.SongEditor>().single().contentKey
        assertNotEquals(EDITOR, editorKey)
        fixture.session.onEditorTextChanged(editorKey, "new header")
        fixture.session.onEditorTextChanged(editorKey, "new header, typed")
        fixture.session.saveSongContent(editorKey, "new header, typed")
        runCurrent()
        assertEquals(mapOf("b.cho" to "new header, typed"), files.toMap())
        assertEquals(listOf<Message>(Message.SongSaved), fixture.messages)

        fixture.coverWith("c.cho")
        fixture.session.openEditor("c.cho")
        assertEquals("c.cho", backStack.filterIsInstance<CampfireDestination.SongEditor>().single().fileName)
    }

    @Test
    fun `the text of a covered editor whose file has gone is set aside as another song’s editor takes its place`() = runTest {
        val fixture = editorOnSong()
        fixture.session.startRecovery()
        runCurrent()
        fixture.coverWith("b.cho")
        files.remove("a.cho")
        fixture.songTextStore.updateSongTexts { mapOf("b.cho" to "other") }
        fixture.session.openEditor("b.cho")
        fixture.session.onEditorTextChanged(backStack.last().contentKey, "other")
        fixture.session.storeEditorDraft()
        assertEquals(listOf(EditorDraft("a.cho", "opened", isSetAside = true, startingTextHash = songTextHash("opened"))), storedDraft?.all?.toList())
        assertFalse(fixture.session.hasUnsavedEditorText())
    }

    @Test
    fun `a change made to the song of a covered editor is set aside with it once its file has gone`() = runTest {
        val fixture = coveredEditor()
        fixture.songTextStore.updateSongTexts { mapOf("a.cho" to "retitled") }
        runCurrent()
        fixture.songTextStore.updateSongTexts { mapOf("b.cho" to "other") }
        runCurrent()
        fixture.session.openEditor("b.cho")
        fixture.session.storeEditorDraft()
        assertEquals("retitled", storedDraft?.text)
    }

    @Test
    fun `a covered editor that leaves with the screens over it has nothing unsaved once its song is changed or deleted elsewhere`() = runTest {
        listOf(mapOf("a.cho" to "changed"), emptyMap()).forEach { texts ->
            backStack.retainAll { it == CampfireDestination.Songs }
            val fixture = coveredEditor()
            val previousTop = backStack.last()
            backStack.retainAll { it == CampfireDestination.Songs }
            fixture.session.onBackStackChanged(previousTop)
            fixture.songTextStore.updateSongTexts { texts }
            runCurrent()
            assertFalse(fixture.session.hasUnsavedEditorText(), "$texts")
            fixture.session.storeEditorDraft()
            assertNull(storedDraft, "$texts")
        }
    }

    @Test
    fun `a new song changed elsewhere after its first save keeps that version`() = runTest {
        val fixture = fixture()
        backStack += CampfireDestination.SongEditor.newSong()
        val editorKey = backStack.last().contentKey
        fixture.session.onEditorTextChanged(editorKey, "{title: One}")
        fixture.session.saveSongContent(editorKey, "{title: One}")
        runCurrent()
        files["one.cho"] = "synced"
        fixture.session.onEditorTextChanged(editorKey, "{title: One}\ntyped")
        fixture.session.saveSongContent(editorKey, "{title: One}\ntyped")
        runCurrent()
        assertEquals(mapOf("one.cho" to "{title: One}\ntyped", "one (2).cho" to "synced"), files.toMap())
    }

    @Test
    fun `a draft remembers what it was typed over and one that does not is saved as older versions did`() = runTest {
        val before = editorOnSong()
        before.session.startRecovery()
        runCurrent()
        before.session.onEditorTextChanged(EDITOR, "typed")
        before.session.storeEditorDraft()
        assertEquals(EditorDraft(fileName = "a.cho", text = "typed", startingTextHash = songTextHash("opened")), storedDraft)

        listOf(storedDraft to setOf("a.cho", "a (2).cho"), EditorDraft(fileName = "a.cho", text = "typed") to setOf("a.cho")).forEach { (draft, expected) ->
            storedDraft = draft
            backStack.removeRange(1, backStack.size)
            files.clear()
            files["a.cho"] = "synced"
            val after = fixture()
            after.session.startRecovery()
            assertTrue(after.session.editorDraftRecovery.await())
            save(after, "typed")
            runCurrent()
            assertEquals(expected, files.keys.toSet())
            assertEquals("typed", files["a.cho"])
        }
    }

    private companion object {
        val EDITOR = CampfireDestination.SongEditor("a.cho").contentKey
        const val HEIC: Byte = 99

        /** The start of a JPEG's data, without which it is cut off. */
        val SCAN = byteArrayOf(0xFF.toByte(), 0xDA.toByte(), 0, 2, 0)

        /** Too large, a JPEG of nothing but a comment, and shrunk to the last byte before its [SCAN]. */
        val LARGE_PHOTO = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xFE.toByte(), 0, 3, 5) + SCAN

        /** A JPEG of nothing but the metadata saying where it was taken, shrunk as [LARGE_PHOTO] is. */
        val PHOTO_WITH_PLACE = "http://ns.adobe.com/xap/1.0/\u0000<a exif:GPSLatitude=\"47N\"".encodeToByteArray().let { metadata ->
            byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE1.toByte(), 0, (metadata.size + 2).toByte()) + metadata + SCAN
        }
    }
}
