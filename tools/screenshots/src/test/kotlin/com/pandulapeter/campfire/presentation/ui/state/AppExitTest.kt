/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.data.model.preferences.PrintSettings
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.model.sync.SyncProgress
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.data.repository.api.SyncRepository
import com.pandulapeter.campfire.data.source.local.api.ImportStagingLocalSource
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLock
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.cancel
import com.pandulapeter.campfire.presentation.resources.confirm_exit_title
import com.pandulapeter.campfire.presentation.resources.error_operation_failed
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_editor_discard
import com.pandulapeter.campfire.presentation.resources.song_editor_unsaved_changes
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.handleKeyEvent
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportReport
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.ConnectingSyncRepository
import com.pandulapeter.campfire.screenshots.HOME_ON_THE_RANGE
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.screenshots.textLayout
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.koin.core.context.GlobalContext
import org.koin.dsl.module

@OptIn(ExperimentalTestApi::class)
internal class AppExitTest {

    /** What the audience screen's window hands over is asked as well, wherever whoever presses it is looking. */
    @OptIn(InternalComposeUiApi::class)
    @Test
    fun `Escape at the root asks whether to close the app and a key pressed meanwhile does not answer it`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        var exits = 0
        val escape = { runOnIdle { viewModel.handleKeyEvent(KeyEvent(key = Key.Escape, type = KeyEventType.KeyDown), onExit = { exits++ }) } }
        assertTrue(escape())
        val question = hasText(string(Res.string.confirm_exit_title))
        waitUntil(timeoutMillis = 10_000) { onAllNodes(question).fetchSemanticsNodes().isNotEmpty() }
        listOf(Key.Enter, Key.Spacebar, Key.PageDown, Key.Delete).forEach { key -> onNode(isDialog()).performKeyInput { pressKey(key) } }
        waitForIdle()
        assertEquals(DialogType.ConfirmExit, viewModel.dialogHost.visibleDialog.value)
        assertFalse(escape())
        pressBack()
        waitUntil(timeoutMillis = 10_000) { onAllNodes(question).fetchSemanticsNodes().isEmpty() }
        assertEquals(0, exits)
    }

    @Test
    fun `the exit writes the text size, metronome, tuner, and export settings that were still waiting`() = runAppTest {
        setWaitingPreferences()
        runBlocking { viewModel.settleSynchronizationBeforeExit() }
        assertWaitingPreferencesWritten(storedPreferences())
    }

    @Test
    fun `going to the background writes the values that were still waiting`() = runAppTest {
        setWaitingPreferences()
        runOnIdle { viewModel.appExitController.onAppPaused() }
        waitForLibrary { storedPreferences()["fontScale"]?.jsonPrimitive?.float == FONT_SCALE }
        assertWaitingPreferencesWritten(storedPreferences())
    }

    @Test
    fun `a preference the storage refused is said and written as the app leaves the front, and as it comes back`() = runAppTest {
        listOf<Pair<Boolean, () -> Unit>>(
            true to { viewModel.appExitController.onAppPaused() },
            false to { viewModel.pendingWrites.onAppStarted() },
        ).forEach { (value, tryAgain) ->
            val document = File(dataDirectory, "preferences/preferences.json")
            // A folder that holds something cannot be replaced by a file, on any system.
            document.delete()
            File(document, "in the way").mkdirs()
            runOnIdle { viewModel.preferencesController.setPerformanceModeEnabled(value) }
            waitForLibrary { viewModel.preferencesController.userPreferencesState.value.let { it is DataState.Failure && it.data?.isPerformanceModeEnabled == value } }
            waitForLibrary { onAllNodesWithText(string(Res.string.error_operation_failed)).fetchSemanticsNodes().isNotEmpty() }
            document.deleteRecursively()
            runOnIdle { tryAgain() }
            waitForLibrary { document.isFile }
            // A default is not written.
            assertEquals(value, storedPreferences()["isPerformanceModeEnabled"]?.jsonPrimitive?.booleanOrNull ?: false)
        }
    }

    @Test
    fun `clearing the view model writes the values that were still waiting`() = runAppTest {
        setWaitingPreferences()
        runOnIdle { viewModel.appExitController.onCleared() }
        waitForLibrary { storedPreferences()["fontScale"]?.jsonPrimitive?.float == FONT_SCALE }
        assertWaitingPreferencesWritten(storedPreferences())
    }

    @Test
    fun `the exit writes a tempo and a capo still waiting, a library song's to the preferences and a setlist song's to the setlist`() =
        runAppTest(setlists = listOf(SETLIST)) {
            // The house song names no capo, and the other one the second fret.
            runOnIdle {
                viewModel.overrides.setTempo(songFileName = HOUSE_OF_THE_RISING_SUN, setlistFileName = null, bpm = LIBRARY_TEMPO)
                viewModel.overrides.stepCapo(songFileName = HOUSE_OF_THE_RISING_SUN, setlistFileName = null, delta = 2)
                viewModel.overrides.setTempo(songFileName = HOME_ON_THE_RANGE, setlistFileName = SETLIST, bpm = SETLIST_TEMPO)
                viewModel.overrides.stepCapo(songFileName = HOME_ON_THE_RANGE, setlistFileName = SETLIST, delta = 1)
            }
            runBlocking { viewModel.settleSynchronizationBeforeExit() }
            val preferences = storedPreferences()
            assertEquals(LIBRARY_TEMPO, preferences.overrideOf("tempos", HOUSE_OF_THE_RISING_SUN))
            assertEquals(2, preferences.overrideOf("capos", HOUSE_OF_THE_RISING_SUN))
            assertEquals(null, preferences.overrideOf("tempos", HOME_ON_THE_RANGE))
            val entry = storedSetlist(SETLIST).getValue("songs").jsonArray.map { it.jsonObject }
                .single { it.getValue("file").jsonPrimitive.content == HOME_ON_THE_RANGE }
            assertEquals(SETLIST_TEMPO, entry["tempo"]?.jsonPrimitive?.intOrNull)
            assertEquals(3, entry["capo"]?.jsonPrimitive?.intOrNull)
        }

    @Test
    fun `going to the background stores the editor's unsaved text and removes it once there is none`() = runAppTest {
        openEditor()
        typeLine()
        runOnIdle { viewModel.appExitController.onAppPaused() }
        waitForLibrary { editorDraft().let { it.isFile && TYPED_TEXT in it.readText() } }
        onNodeWithContentDescription(string(Res.string.save)).performClick()
        waitForLibrary { TYPED_TEXT in File(songsFolder, HOUSE_OF_THE_RISING_SUN).readText() }
        waitForEditorSaved()
        waitForIdle()
        runOnIdle { viewModel.appExitController.onAppPaused() }
        waitForLibrary { !editorDraft().exists() }
    }

    @Test
    fun `an exit with unsaved editor text asks first and runs only after Discard`() = runAppTest {
        openEditor()
        typeLine()
        var exits = 0
        var cancellations = 0
        runOnIdle { viewModel.appExitController.requestExit(onExit = { exits++ }, onCancelled = { cancellations++ }) }
        waitForIdle()
        onNodeWithText(string(Res.string.song_editor_unsaved_changes)).assertExists()
        assertEquals(0, exits)
        tap(hasText(string(Res.string.song_editor_discard)) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitForIdle()
        assertEquals(1, exits)
        assertEquals(0, cancellations)
    }

    @Test
    fun `the answers about unsaved text break inside no word on the smallest phone at the largest text`() =
        listOf(AppLanguage.GERMAN, AppLanguage.HUNGARIAN, AppLanguage.GREEK).forEach { language ->
            runAppTest(appearance = TestAppearance(language = language, textScale = 2f)) {
                openEditor()
                typeLine()
                runOnIdle { viewModel.appExitController.requestExit(onExit = {}, onCancelled = {}) }
                waitForIdle()
                listOf(Res.string.cancel, Res.string.song_editor_discard, Res.string.save).map { string(it) }.forEach { label ->
                    val lines = textLayout(hasText(label) and hasAnyAncestor(hasClickAction()) and hasAnyAncestor(isDialog())).lineCount
                    assertEquals(1, lines, "${language.id}: \"$label\" is broken onto $lines lines.")
                }
            }
        }

    @Test
    fun `an exit with unsaved editor text runs after Save once the file holds the text`() = runAppTest {
        openEditor()
        typeLine()
        var exits = 0
        var cancellations = 0
        runOnIdle { viewModel.appExitController.requestExit(onExit = { exits++ }, onCancelled = { cancellations++ }) }
        waitForIdle()
        tap(hasText(string(Res.string.save)) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitForLibrary { TYPED_TEXT in File(songsFolder, HOUSE_OF_THE_RISING_SUN).readText() }
        waitUntil(timeoutMillis = 10_000) { exits == 1 }
        onAllNodesWithText(string(Res.string.song_editor_unsaved_changes)).assertCountEquals(0)
        assertEquals(0, cancellations)
    }

    @Test
    fun `staying, or a second exit request, cancels the exit that asked`() = runAppTest {
        openEditor()
        typeLine()
        var exits = 0
        var cancellations = 0
        runOnIdle { viewModel.appExitController.requestExit(onExit = { exits++ }, onCancelled = { cancellations++ }) }
        waitForIdle()
        tap(hasText(string(Res.string.cancel)) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitForIdle()
        assertEquals(0, exits)
        assertEquals(1, cancellations)
        var secondExits = 0
        runOnIdle { viewModel.appExitController.requestExit(onExit = { exits++ }, onCancelled = { cancellations++ }) }
        waitForIdle()
        runOnIdle { viewModel.appExitController.requestExit(onExit = { secondExits++ }, onCancelled = {}) }
        waitForIdle()
        assertEquals(0, exits)
        assertEquals(2, cancellations)
        onNodeWithText(string(Res.string.song_editor_unsaved_changes)).assertExists()
        tap(hasText(string(Res.string.song_editor_discard)) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitForIdle()
        assertEquals(1, secondExits)
        assertEquals(0, exits)
    }

    @Test
    fun `the exit deletes what an import left in the staging folder, a review that is up included`() = runAppTest {
        val archive = twoSongArchive()
        val staged = runBlocking {
            GlobalContext.get().get<ImportStagingLocalSource>().receiveArchive(announcedSize = archive.size.toLong()).run {
                write(archive, 0, archive.size)
                finish()
            }
        }
        runOnIdle { viewModel.importController.importFiles(listOf(ImportedFile(name = "songs.zip", bytes = ByteArray(0), staged = staged))) }
        waitForLibrary { viewModel.importReportState.importReport.value is ImportReport.Review }
        assertTrue(stagingFolder().list().orEmpty().isNotEmpty(), "The archive was not staged.")
        runBlocking { viewModel.settleSynchronizationBeforeExit() }
        assertEquals(emptyList(), stagingFolder().list().orEmpty().toList())
    }

    @Test
    fun `a page starting again by itself stores the unsaved text and leaves an import to be told of as cut off`() = runAppTest {
        openEditor()
        typeLine()
        runOnIdle { viewModel.importController.importFiles(listOf(ImportedFile(name = "songs.zip", bytes = twoSongArchive()))) }
        waitForLibrary { isImportMarkedUnfinished() }
        // Waiting behind the first, which a desktop quit drops on purpose as well.
        runOnIdle { viewModel.importController.importFiles(listOf(ImportedFile(name = "more.zip", bytes = twoSongArchive()))) }
        runBlocking { viewModel.appExitController.settleBeforeRestart() }
        assertTrue(TYPED_TEXT in editorDraft().readText())
        assertTrue(isImportMarkedUnfinished(), "The next start would not say that the import was lost.")
    }

    @Test
    fun `an exit called off by a file opened meanwhile drops the review that was up and imports the file`() = runAppTest {
        runOnIdle { viewModel.importController.importFiles(listOf(ImportedFile(name = "songs.zip", bytes = twoSongArchive()))) }
        waitForLibrary { viewModel.importReportState.importReport.value is ImportReport.Review }
        assertEquals(false, runBlocking { viewModel.settleSynchronizationBeforeExit(isCalledOff = { true }) })
        waitForLibrary { viewModel.importReportState.importReport.value == null }
        runOnIdle { viewModel.importController.importFiles(listOf(ImportedFile(name = "opened.zip", bytes = twoSongArchive()))) }
        waitForLibrary { viewModel.importReportState.importReport.value is ImportReport.Review }
        assertEquals(true, runBlocking { viewModel.settleSynchronizationBeforeExit() })
    }

    @Test
    fun `a sync run stopped by an exit that is then called off is started again`() {
        val repository = EndlessRunSyncRepository()
        runAppTest(extraFakes = listOf(module { single<SyncRepository> { repository } })) {
            // The run the app starts with.
            repository.events.clear()
            // In virtual time, since the exit gives the run fifteen seconds.
            runTest { viewModel.settleSynchronizationBeforeExit(isCalledOff = { true }) }
            assertEquals(listOf("stopped", "started"), repository.events)
        }
    }

    @Test
    fun `a song ticked into a setlist right before the exit is in it at the next start`() = runAppTest(setlists = listOf(FIRE_SETLIST)) {
        quitDuring { viewModel.setlistsController.setSetlistSong(FIRE_SETLIST, HOME_ON_THE_RANGE, isTicked = true) }
        assertEquals(listOf(HOUSE_OF_THE_RISING_SUN, HOME_ON_THE_RANGE), storedSongs(FIRE_SETLIST))
    }

    @Test
    fun `a setlist reordered right before the exit keeps the new order`() = runAppTest(setlists = listOf(SETLIST)) {
        quitDuring { viewModel.setlistsController.reorderSetlist(SETLIST, listOf(HOUSE_OF_THE_RISING_SUN, HOME_ON_THE_RANGE)) }
        assertEquals(listOf(HOUSE_OF_THE_RISING_SUN, HOME_ON_THE_RANGE), storedSongs(SETLIST))
    }

    @Test
    fun `a tempo reset right before the exit stays reset`() = runAppTest(setlists = listOf(SETLIST)) {
        runOnIdle { viewModel.overrides.setTempo(songFileName = HOME_ON_THE_RANGE, setlistFileName = SETLIST, bpm = SETLIST_TEMPO) }
        waitForLibrary { storedEntry(HOME_ON_THE_RANGE)["tempo"]?.jsonPrimitive?.intOrNull == SETLIST_TEMPO }
        quitDuring { viewModel.overrides.resetTempo(songFileName = HOME_ON_THE_RANGE, setlistFileName = SETLIST) }
        assertEquals(null, storedEntry(HOME_ON_THE_RANGE)["tempo"]?.jsonPrimitive?.intOrNull)
    }

    @Test
    fun `a transposition stepped right before the exit is kept`() = runAppTest(setlists = listOf(SETLIST)) {
        quitDuring {
            viewModel.overrides.stepTransposition(songFileName = HOUSE_OF_THE_RISING_SUN, setlistFileName = SETLIST, semitones = 2)
        }
        assertEquals(2, storedEntry(HOUSE_OF_THE_RISING_SUN)["transposition"]?.jsonPrimitive?.intOrNull)
    }

    @Test
    fun `a tag set right before the exit is kept`() = runAppTest {
        quitDuring {
            viewModel.selectionEditing.setSelectionTags(fileNames = listOf(HOUSE_OF_THE_RISING_SUN), added = listOf(TAG), removed = emptySet())
        }
        assertTrue(TAG in File(songsFolder, HOUSE_OF_THE_RISING_SUN).readText())
    }

    @Test
    fun `a song deleted right before the exit is gone from the library and from its setlist`() = runAppTest(setlists = listOf(SETLIST)) {
        quitDuring { viewModel.songDeletionController.deleteSong(fileName = HOUSE_OF_THE_RISING_SUN, title = RISING_SUN_TITLE) }
        assertTrue(HOUSE_OF_THE_RISING_SUN !in songFileNames())
        assertEquals(listOf(HOME_ON_THE_RANGE), storedSongs(SETLIST))
    }

    @Test
    fun `a song file renamed right before the exit has its new name, and so has what named it`() =
        runAppTest(libraryFiles = mapOf("songs/$OLD_NAME" to "{title: Renamed}\n{artist: Campfire Tests}\n".encodeToByteArray())) {
            val song = viewModel.libraryState.songsByFileName.value.getValue(OLD_NAME)
            runOnIdle { viewModel.overrides.stepCapo(songFileName = OLD_NAME, setlistFileName = null, delta = 2) }
            waitForLibrary { storedPreferences().overrideOf("capos", OLD_NAME) == 2 }
            quitDuring { viewModel.songFilesController.updateSongFileName(song) }
            assertTrue(OLD_NAME !in songFileNames() && NEW_NAME in songFileNames(), "The library holds ${songFileNames()}.")
            assertEquals(2, storedPreferences().overrideOf("capos", NEW_NAME))
        }

    @Test
    fun `a style saved as new right before the exit is in the library`() = runAppTest {
        waitForLibrary { runOnIdle { viewModel.backingStyles.saveAsNew() }.let { viewModel.backingStyles.saving.value != null } }
        quitDuring { viewModel.backingStyles.named(STYLE_NAME) }
        assertTrue(File(library, "styles").listFiles().orEmpty().any { STYLE_NAME in it.readText() })
    }

    @Test
    fun `a write that never ends does not keep the app open`() = runAppTest(setlists = listOf(FIRE_SETLIST)) {
        val release = holdLibrary()
        runOnIdle { viewModel.setlistsController.setSetlistSong(FIRE_SETLIST, HOME_ON_THE_RANGE, isTicked = true) }
        // In virtual time, since the exit gives the write some seconds.
        runTest { assertTrue(viewModel.settleSynchronizationBeforeExit()) }
        release()
    }

    @Test
    fun `the draft and the waiting values are stored only once a write under way is over`() = runAppTest {
        openEditor()
        typeLine()
        waitForLibrary { editorDraft().isFile }
        val stored = mutableListOf<String>()
        val letGo = viewModel.pendingWrites.hold(isUnwritten = { true }) { stored += "waiting values" }
        runOnIdle {
            viewModel.messageSink.launch {
                delay(LIBRARY_BUSY_MILLIS)
                viewModel.editorSession.clearEditorDraft(HOUSE_OF_THE_RISING_SUN)
                stored += "write"
            }
        }
        runBlocking { viewModel.settleSynchronizationBeforeExit() }
        letGo()
        assertEquals(listOf("write", "waiting values"), stored)
        // What follows the editor would take it away only half a second later.
        assertTrue(!editorDraft().exists())
    }

    @Test
    fun `a waiting value that cannot be stored does not keep the app open`() = runAppTest {
        val release = CompletableDeferred<Unit>()
        val letGo = viewModel.pendingWrites.hold(isUnwritten = { true }) { withContext(NonCancellable) { release.await() } }
        // In virtual time, since the exit gives it some seconds.
        runTest { assertTrue(viewModel.settleSynchronizationBeforeExit()) }
        letGo()
        release.complete(Unit)
    }

    /** Does [act] while the library's files are busy, quits at once, and starts again from what the disk held as the exit was over. */
    private fun AppTestScope.quitDuring(act: () -> Unit) {
        val release = holdLibrary()
        runOnIdle(act)
        release()
        restart()
    }

    /** Holds the lock every library write takes, as a sync run writing a file does, until a moment after the function returned is called. */
    private fun holdLibrary(): () -> Unit {
        val isHeld = CompletableDeferred<Unit>()
        val isReleased = CompletableDeferred<Unit>()
        val lock = GlobalContext.get().get<LibraryFileLock>()
        CoroutineScope(Dispatchers.Default).launch {
            lock.withLock {
                isHeld.complete(Unit)
                isReleased.await()
                delay(LIBRARY_BUSY_MILLIS)
            }
        }
        runBlocking { isHeld.await() }
        return { isReleased.complete(Unit) }
    }

    private fun AppTestScope.storedSongs(setlist: String) =
        storedSetlist(setlist).getValue("songs").jsonArray.map { it.jsonObject.getValue("file").jsonPrimitive.content }

    private fun AppTestScope.storedEntry(song: String) =
        storedSetlist(SETLIST).getValue("songs").jsonArray.map { it.jsonObject }.single { it.getValue("file").jsonPrimitive.content == song }

    /** Connected, with a waiting run that never ends by itself once the exit starts it. */
    private class EndlessRunSyncRepository(
        private val connected: ConnectingSyncRepository = ConnectingSyncRepository(isConnected = true),
    ) : SyncRepository by connected {

        val events = mutableListOf<String>()

        override fun startScheduledSynchronization() = SyncProgress().also(::showProgress)

        override fun cancelSynchronization() {
            events += "stopped"
            showProgress(null)
        }

        override fun synchronize(deletionPolicy: SyncDeletionPolicy): Boolean {
            events += "started"
            return true
        }

        private fun showProgress(progress: SyncProgress?) = connected.syncState.update { (it as SyncState.Connected).copy(progress = progress) }
    }

    /** A zip of two songs, which the import reviews rather than previews. */
    private fun twoSongArchive() = ByteArrayOutputStream().also { bytes ->
        ZipOutputStream(bytes).use { zip ->
            listOf("first", "second").forEach { name ->
                zip.putNextEntry(ZipEntry("$name.cho"))
                zip.write("{title: The $name song}\n{artist: Campfire Tests}\n".encodeToByteArray())
                zip.closeEntry()
            }
        }
    }.toByteArray()

    private fun AppTestScope.isImportMarkedUnfinished() = storedPreferences()["isImportUnfinished"]?.jsonPrimitive?.booleanOrNull == true

    private fun AppTestScope.stagingFolder() = File(dataDirectory, "imports")

    /** Sets a value of each debounced preference through the setter its screen calls, none of them written yet. */
    private fun AppTestScope.setWaitingPreferences() = runOnIdle {
        viewModel.fontScaleController.setFontScale(FONT_SCALE)
        viewModel.metronomeController.updateMetronomeSettings { copy(bpm = METRONOME_TEMPO) }
        viewModel.tunerController.updateTunerSettings { copy(referencePitch = REFERENCE_PITCH) }
        viewModel.exportController.setPrintSettings(PrintSettings(fontSize = PRINT_FONT_SIZE))
    }

    private fun assertWaitingPreferencesWritten(preferences: JsonObject) {
        assertEquals(FONT_SCALE, preferences.getValue("fontScale").jsonPrimitive.float)
        assertEquals(METRONOME_TEMPO, preferences.getValue("metronomeSettings").jsonObject.getValue("bpm").jsonPrimitive.int)
        assertEquals(REFERENCE_PITCH, preferences.getValue("tunerSettings").jsonObject.getValue("referencePitch").jsonPrimitive.int)
        assertEquals(PRINT_FONT_SIZE, preferences.getValue("printSettings").jsonObject.getValue("fontSize").jsonPrimitive.int)
    }

    private fun JsonObject.overrideOf(key: String, songFileName: String) = get(key)?.jsonObject?.get(songFileName)?.jsonPrimitive?.intOrNull

    /** Opens the house song's editor from Songs, through its details screen's actions. */
    private fun AppTestScope.openEditor() {
        tap(hasText(RISING_SUN_TITLE) and hasClickAction())
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
    }

    private fun AppTestScope.typeLine() {
        onNode(hasSetTextAction()).performTextInput("\n$TYPED_TEXT")
        waitForIdle()
        assertTrue(runOnIdle { viewModel.editorSession.hasUnsavedEditorText() }, "The typed line left nothing unsaved.")
    }

    private fun AppTestScope.editorDraft() = File(dataDirectory, "preferences/editor-draft.json")
}

private const val SETLIST = "campfire_tests-two_songs.setlist.json"
private const val FIRE_SETLIST = "campfire_tests-an_evening_by_the_fire.setlist.json"
private const val OLD_NAME = "an_old_name.cho"
private const val NEW_NAME = "campfire_tests-renamed.cho"
private const val STYLE_NAME = "Style of a test"
private const val TAG = "Tagged by a test"
private const val LIBRARY_BUSY_MILLIS = 300L
private const val RISING_SUN_TITLE = "House of the Rising Sun"
private const val TYPED_TEXT = "A line typed by a test"
private const val FONT_SCALE = 1.5f
private const val METRONOME_TEMPO = 97
private const val REFERENCE_PITCH = 432
private const val PRINT_FONT_SIZE = 16
private const val LIBRARY_TEMPO = 97
private const val SETLIST_TEMPO = 98
