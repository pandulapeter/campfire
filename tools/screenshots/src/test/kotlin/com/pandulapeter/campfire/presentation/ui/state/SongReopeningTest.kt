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

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.preferences.PrintSettings
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.song.SongOnScreen
import com.pandulapeter.campfire.data.model.sync.AuthorizationCompletionPage
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.repository.api.SyncRepository
import com.pandulapeter.campfire.data.source.local.api.SongOnScreenLocalSource
import com.pandulapeter.campfire.data.source.local.api.UserPreferencesLocalSource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.song_details_next_song
import com.pandulapeter.campfire.presentation.resources.song_details_open_setlist_songs
import com.pandulapeter.campfire.presentation.resources.song_details_previous_song
import com.pandulapeter.campfire.presentation.resources.song_details_transpose_up
import com.pandulapeter.campfire.presentation.resources.whats_new_card_title
import com.pandulapeter.campfire.presentation.resources.whats_new_message
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.platform.SharedTextPayload
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import com.pandulapeter.campfire.presentation.ui.state.following.SharedFolder
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.ConnectingSyncRepository
import com.pandulapeter.campfire.screenshots.HOME_ON_THE_RANGE
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.HandedOver
import com.pandulapeter.campfire.screenshots.VirtualMain
import com.pandulapeter.campfire.screenshots.WRITE_TIMEOUT_MILLIS
import com.pandulapeter.campfire.screenshots.hasClickLabel
import com.pandulapeter.campfire.screenshots.openPlayingSheet
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.runHeadlessApp
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.json.JsonArray
import org.koin.dsl.module

/** What the app opens on where it was closed on a song, by `SongReopening`. */
@OptIn(ExperimentalTestApi::class)
internal class SongReopeningTest {

    @Test
    fun `a song quit from in a setlist is opened there again, as it was played, and Back leads to the setlists`() = runAppTest(libraryFiles = mapOf("setlists/$SETLIST" to TWO_SONGS.encodeToByteArray())) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        tap(hasText(RISING_SUN_TITLE, substring = true) and hasClickAction())
        // The song read last, not the one the setlist was opened on.
        tap(hasContentDescription(string(Res.string.song_details_next_song)))
        waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { songOnTop() == HOME_ON_THE_RANGE }
        openPlayingSheet()
        tap(hasContentDescription(string(Res.string.song_details_transpose_up)))
        restart()
        awaitTop { it is CampfireDestination.SongDetails && it.setlistFileName == SETLIST }
        assertEquals(HOME_ON_THE_RANGE, songOnTop())
        assertEquals(1, viewModel.overrides.transpositions.value[HOME_ON_THE_RANGE, SETLIST])
        runOnIdle { viewModel.navigator.navigateBack() }
        awaitTop { it == CampfireDestination.Setlists }
    }

    @Test
    fun `a crash on a song opens it again, and a second one before it is drawn opens the list`() = runAppTest {
        openSong()
        waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { note() != null }
        kill()
        awaitTop { it is CampfireDestination.SongDetails }
        // As the app was while it opened the song: it had taken the note.
        val data = copyData()
        File(data, "preferences/$NOTE").delete()
        kill(data)
        assertEquals(listOf<CampfireDestination>(CampfireDestination.Songs), viewModel.navigator.backStack.toList())
    }

    @Test
    fun `the note is off the device as the song is opened again`() {
        val note = noted("song/$RISING_SUN_PATH", ago = 10.minutes)
        runAppTest(preferenceFiles = note) {
            awaitTop { it is CampfireDestination.SongDetails }
            // None, or on a slow machine already the song's next one.
            assertNotEquals(note.getValue(NOTE), note())
        }
    }

    @Test
    fun `a song left is not opened again`() = runAppTest {
        openSong()
        waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { note() != null }
        runOnIdle { viewModel.navigator.navigateBack() }
        waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { note() == null }
        restart()
        assertEquals(listOf<CampfireDestination>(CampfireDestination.Songs), viewModel.navigator.backStack.toList())
    }

    @Test
    fun `too late or with the song gone the app opens as ever`() {
        val song = "song/$RISING_SUN_PATH"
        val cases = listOf(
            noted(song, ago = 4.hours) to CampfireDestination.Songs,
            noted(song, ago = (-1).hours) to CampfireDestination.Songs,
            noted("song/gone", ago = 1.hours) to CampfireDestination.Songs,
            noted("setlist/gone/$RISING_SUN_PATH", ago = 1.hours) to CampfireDestination.Setlists,
        )
        for ((note, expected) in cases) runAppTest(preferenceFiles = note) {
            assertEquals(expected, viewModel.navigator.backStack.last(), "$note")
        }
    }

    @Test
    fun `the song gives way to What's new where the version has any`() = runAppTest(
        preferenceFiles = noted("song/$RISING_SUN_PATH", ago = 1.hours),
        extraPreferences = mapOf("seenWhatsNewVersions" to JsonArray(emptyList())),
    ) {
        val isIntroduced = listOf(Res.string.whats_new_message, Res.string.whats_new_card_title).any { string(it).isNotBlank() }
        assertEquals(!isIntroduced, viewModel.navigator.backStack.last() is CampfireDestination.SongDetails)
    }

    @Test
    fun `a file, a text, or a link the app is opened with is what it opens on`() {
        val file = ImportedFile(name = "new.cho", bytes = "{title: New}\n[C]Handed over\n".encodeToByteArray())
        val text = SharedTextPayload(texts = listOf("New\n\nC      G\nHanded over\nAm     F\nto the app\n"), subject = null)
        val link = checkNotNull(ShareLinks.parse(LINK))
        val cases = mapOf(
            "a file" to HandedOver(files = flowOf(listOf(file))),
            "a file still being read" to HandedOver(files = flowOf(emptyList())),
            "a text" to HandedOver(texts = flowOf(text)),
            "a link" to HandedOver(links = flowOf(link)),
        )
        val openedOnSong = cases.filterValues { handedOver ->
            var isOnSong = false
            runAppTest(preferenceFiles = noted("song/$RISING_SUN_PATH", ago = 1.hours), extraFakes = listOf(SharedFolder(setlist = null, "New").module()), handedOver = handedOver) {
                // Said as well as seen, since what it opens may only have won the race to the screen.
                isOnSong = !viewModel.launchState.isOpenedForSomething || viewModel.navigator.backStack.any { it is CampfireDestination.SongDetails && it.importPreview == null }
            }
            isOnSong
        }
        assertEquals(emptySet(), openedOnSong.keys)
    }

    @Test
    fun `a consent asked for from a song's export is answered there rather than on the song`() {
        var isAnswered = false
        val sync = ConnectingSyncRepository(isConnected = false)
        val answering = object : SyncRepository by sync {
            override suspend fun restore(onReturnedFromAuthorization: (isReconnect: Boolean) -> Unit): SyncRepository.RestoreResult {
                if (isAnswered) onReturnedFromAuthorization(false)
                return sync.restore(onReturnedFromAuthorization)
            }
        }
        VirtualMain().let { main ->
            main.use {
                runHeadlessApp(main, songs = mapOf("one.cho" to "{title: One}\n[C]One\n"), extraFakes = listOf(module { single<SyncRepository> { answering } })) {
                    val song = viewModel.libraryState.allSongs.value.single()
                    viewModel.navigator.openSong(song)
                    viewModel.dialogHost.showDialog(DialogType.Export(song = song, format = PrintSettings.Format.LINK))
                    viewModel.connectSyncProvider(SyncProviderId.DROPBOX, AuthorizationCompletionPage(title = "", message = ""))
                    pass(millis = 1)
                    // As the web leaves the page for the consent's.
                    isAnswered = true
                    endProcess(isReturnedTo = false, kept = setOf("syncConsentOrigin"))
                    awaitUntil("the export screen is back") { viewModel.dialogHost.visibleDialog.value is DialogType.Export }
                    assertTrue(viewModel.launchState.isOpenedForSomething)
                    assertEquals(listOf<CampfireDestination>(CampfireDestination.Songs), viewModel.navigator.backStack.toList())
                }
            }
        }
    }

    @Test
    fun `a song whose note cannot be taken off the device is not opened again`() = runAppTest(extraFakes = listOf(refusingDevice())) {
        assertEquals(listOf<CampfireDestination>(CampfireDestination.Songs), viewModel.navigator.backStack.toList())
    }

    @Test
    fun `on a device that refuses every write a setlist is turned through without a message`() = runAppTest(
        extraFakes = listOf(refusingDevice()),
        libraryFiles = mapOf("setlists/$SETLIST" to TWO_SONGS.encodeToByteArray()),
    ) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        tap(hasText(RISING_SUN_TITLE, substring = true) and hasClickAction())
        repeat(6) { turn ->
            mainClock.advanceTimeBy(10_000)
            waitForIdle()
            assertEquals(emptyList(), viewModel.messageSink.messageQueue.value)
            val step = hasContentDescription(string(if (turn % 2 == 0) Res.string.song_details_next_song else Res.string.song_details_previous_song))
            tap(step and hasAnySibling(hasAnyDescendant(hasClickLabel(string(Res.string.song_details_open_setlist_songs)))))
        }
    }

    /** Its preferences are the tests' own, which it reads and cannot write, and so is the note of a song that was on screen now. */
    private fun refusingDevice() = module {
        single<UserPreferencesLocalSource> {
            object : UserPreferencesLocalSource {
                override suspend fun loadUserPreferences() = testPreferences().copy(
                    seenWhatsNewVersions = setOf(System.getProperty("campfire.screenshots.versionName")),
                    isCoverArtEnabled = false,
                )

                override suspend fun saveUserPreferences(userPreferences: UserPreferences) = throw IOException("No space left on device")
            }
        }
        single<SongOnScreenLocalSource> {
            object : SongOnScreenLocalSource {
                override suspend fun loadSongOnScreen() = SongOnScreen(path = "song/$RISING_SUN_PATH", atEpochMillis = System.currentTimeMillis())

                override suspend fun saveSongOnScreen(song: SongOnScreen?) = throw IOException("No space left on device")
            }
        }
    }

    private fun noted(path: String, ago: Duration) = mapOf(NOTE to "${System.currentTimeMillis() - ago.inWholeMilliseconds} $path")

    private fun AppTestScope.note() = File(dataDirectory, "preferences/$NOTE").takeIf { it.exists() }?.readText()

    private fun AppTestScope.songOnTop() = (viewModel.navigator.backStack.last() as? CampfireDestination.SongDetails)?.let(viewModel.navigator::currentSongFileName)

    private fun AppTestScope.awaitTop(isExpected: (CampfireDestination) -> Boolean) =
        waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { isExpected(viewModel.navigator.backStack.last()) }
}

private const val LINK = "campfire://s/1.song.k3jq7abcdz2m5x6y.abc123def456ghi789jkl.a1b2c3d4e5f6g7h8i9j0k1l2m.New"
private const val NOTE = "song-on-screen.txt"
private const val SETLIST = "campfire_tests-an_evening_by_the_fire.setlist.json"
private const val RISING_SUN_PATH = "traditional_american-house_of_the_rising_sun"
private const val RISING_SUN_TITLE = "House of the Rising Sun"
private const val TWO_SONGS = """{"title": "Two Songs", "songs": [{"file": "$HOUSE_OF_THE_RISING_SUN"}, {"file": "$HOME_ON_THE_RANGE"}]}"""
