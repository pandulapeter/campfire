/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.launch

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.song.SongOnScreen
import com.pandulapeter.campfire.domain.api.library.ScreenData
import com.pandulapeter.campfire.domain.api.preferences.StoreUserPreferencesUseCase
import com.pandulapeter.campfire.domain.api.songs.NoteSongOnScreenUseCase
import com.pandulapeter.campfire.domain.api.songs.TakeSongOnScreenUseCase
import com.pandulapeter.campfire.presentation.CAMPFIRE_VERSION_NAME
import com.pandulapeter.campfire.presentation.ui.navigation.BrowserRoutes
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.NavigationState
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import com.pandulapeter.campfire.presentation.ui.state.PendingWrites
import com.pandulapeter.campfire.presentation.ui.state.setlists.ListedSetlists
import com.pandulapeter.campfire.presentation.ui.state.songs.SongGroup
import com.pandulapeter.campfire.presentation.ui.state.songs.SongGroups
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

class LaunchStateTest {

    private val song = Song(
        fileName = "song.cho", title = "Song", artist = "", key = null, transpose = 0,
        tags = emptyList(), languages = emptyList(), coverArtUrl = null, hasChords = false,
        canUpdateFileName = false, lastModified = 0L, size = 0L,
    )
    private val screenData = MutableStateFlow<DataState<ScreenData>>(
        DataState.Loading(
            ScreenData(setlists = emptyList(), songs = listOf(song), songSections = emptyList(), tags = emptyList(), languages = emptyList(), unfilteredSongs = listOf(song)),
        ),
    )
    private val backStack = mutableStateListOf<CampfireDestination>(CampfireDestination.Songs)

    @Test
    fun `the launch screen waits for the whole read while random picks would lead the songs list`() = runTest {
        val songGroups = MutableStateFlow(songGroups(isLibraryRead = false, areRandomPicksAwaited = true))
        val state = launchState(songGroups)
        runCurrent()
        assertFalse(state.hasLibraryToShow.value)

        songGroups.value = songGroups(isLibraryRead = true, areRandomPicksAwaited = false)
        runCurrent()
        assertTrue(state.hasLibraryToShow.value)
    }

    @Test
    fun `the launch screen goes at the first batch when no random picks are awaited`() = runTest {
        val state = launchState(MutableStateFlow(songGroups(isLibraryRead = false, areRandomPicksAwaited = false)))
        runCurrent()
        assertTrue(state.hasLibraryToShow.value)
    }

    @Test
    fun `a screen pushed over the songs list releases the wait at once`() = runTest {
        val state = launchState(MutableStateFlow(songGroups(isLibraryRead = false, areRandomPicksAwaited = true)))
        runCurrent()
        assertFalse(state.hasLibraryToShow.value)

        backStack.add(CampfireDestination.SongDetails(songFileNames = listOf(song.fileName), setlistFileName = null, initialIndex = 0))
        Snapshot.sendApplyNotifications()
        runCurrent()
        assertTrue(state.hasLibraryToShow.value)
    }

    @Test
    fun `a link the app was started with holds the launch screen until the library is read`() = runTest {
        val restored = mutableListOf<NavigationState>()
        val state = launchState(MutableStateFlow(songGroups(isLibraryRead = true, areRandomPicksAwaited = false))) { restored.add(it) }
        val opened = async { state.navigateToLink { _, _, _ -> metronome } }
        runCurrent()
        assertTrue(state.isLaunchNavigationPending.value)
        assertFalse(state.hasLibraryToShow.value)

        screenData.value = DataState.Idle(screenData.value.data!!)
        runCurrent()
        assertNull(opened.await())
        assertEquals(listOf(metronome), restored)
        assertFalse(state.isLaunchNavigationPending.value)
    }

    @Test
    fun `a link that starts the app on a restored stack replaces it`() = runTest {
        screenData.value = DataState.Idle(screenData.value.data!!)
        val restored = mutableListOf<NavigationState>()
        val state = launchState(MutableStateFlow(songGroups(isLibraryRead = true, areRandomPicksAwaited = false))) { restored.add(it) }
        backStack.add(CampfireDestination.SongDetails(songFileNames = listOf(song.fileName), setlistFileName = null, initialIndex = 0))

        assertNull(state.navigateToLink { _, _, _ -> metronome })
        assertEquals(listOf(metronome), restored)
    }

    @Test
    fun `a link is refused over the onboarding and over what leaving would lose`() = runTest {
        screenData.value = DataState.Idle(screenData.value.data!!)
        val restored = mutableListOf<NavigationState>()
        val state = launchState(MutableStateFlow(songGroups(isLibraryRead = true, areRandomPicksAwaited = false))) { restored.add(it) }
        state.hasShownApp = true

        backStack.add(CampfireDestination.Onboarding(isOpenedFromSettings = false))
        assertEquals(LinkRefusal.ONBOARDING, state.navigateToLink { _, _, _ -> metronome })
        backStack[1] = CampfireDestination.ImportReport
        assertEquals(LinkRefusal.IMPORT, state.navigateToLink(loss = { LinkRefusal.IMPORT }) { _, _, _ -> metronome })
        assertEquals(emptyList(), restored)
        assertNull(state.navigateToLink { _, _, _ -> metronome })
        assertEquals(listOf(metronome), restored)
    }

    @Test
    fun `a link is followed over the onboarding replayed from settings`() = runTest {
        screenData.value = DataState.Idle(screenData.value.data!!)
        val restored = mutableListOf<NavigationState>()
        val state = launchState(MutableStateFlow(songGroups(isLibraryRead = true, areRandomPicksAwaited = false))) { restored.add(it) }
        state.hasShownApp = true
        backStack.add(CampfireDestination.Onboarding(isOpenedFromSettings = true))

        assertNull(state.navigateToLink { _, _, _ -> metronome })
        assertEquals(listOf(metronome), restored)
    }

    @Test
    fun `a link arriving while the app is in use replaces whatever stack it is on`() = runTest {
        screenData.value = DataState.Idle(screenData.value.data!!)
        val restored = mutableListOf<NavigationState>()
        val state = launchState(MutableStateFlow(songGroups(isLibraryRead = true, areRandomPicksAwaited = false))) { restored.add(it) }
        state.hasShownApp = true
        backStack.add(CampfireDestination.Settings)

        assertNull(state.navigateToLink { _, _, _ -> metronome })
        assertEquals(listOf(metronome), restored)
        assertFalse(state.isLaunchNavigationPending.value)
    }

    @Test
    fun `a link refused over unsaved editor text says so`() = runTest {
        screenData.value = DataState.Idle(screenData.value.data!!)
        val state = launchState(MutableStateFlow(songGroups(isLibraryRead = true, areRandomPicksAwaited = false))) { false }
        state.hasShownApp = true

        assertEquals(LinkRefusal.UNSAVED_EDITOR_TEXT, state.navigateToLink { _, _, _ -> metronome })
    }

    @Test
    fun `the song the app was closed on holds the launch screen until the library is read`() = runTest {
        val restored = mutableListOf<NavigationState>()
        val state = launchState(MutableStateFlow(songGroups(isLibraryRead = true, areRandomPicksAwaited = false))) { restored.add(it) }
        state.reopenOnLaunch(takePath = { "song/song" }, isNothingInFront = { true })
        runCurrent()
        assertTrue(state.isLaunchNavigationPending.value)

        screenData.value = DataState.Idle(screenData.value.data!!)
        runCurrent()
        assertEquals(listOf(song.fileName), (restored.single().backStack.last() as CampfireDestination.SongDetails).songFileNames)
        assertFalse(state.isLaunchNavigationPending.value)
    }

    @Test
    fun `the song the app was closed on gives way to whatever else the start opens on`() = runTest {
        suspend fun reopenedWith(isNothingInFront: Boolean = true, path: String? = "song/song", meanwhile: suspend LaunchState.() -> Unit = {}): List<NavigationState> {
            screenData.value = DataState.Loading(screenData.value.data)
            val restored = mutableListOf<NavigationState>()
            val state = launchState(MutableStateFlow(songGroups(isLibraryRead = true, areRandomPicksAwaited = false))) { restored.add(it) }
            state.reopenOnLaunch(takePath = { path }, isNothingInFront = { isNothingInFront })
            state.meanwhile()
            screenData.value = DataState.Idle(screenData.value.data!!)
            runCurrent()
            assertFalse(state.isLaunchNavigationPending.value)
            return restored
        }
        assertEquals(1, reopenedWith().size)
        assertEquals(emptyList(), reopenedWith(path = null))
        assertEquals(emptyList(), reopenedWith(isNothingInFront = false))
        assertEquals(emptyList(), reopenedWith { onOpenedForSomething() })
        // The address names nothing, and the link is the only one followed.
        assertEquals(emptyList(), reopenedWith { navigateOnLaunch { _, _, _ -> null } })
        assertEquals(listOf(metronome), reopenedWith { backgroundScope.launch { navigateToLink { _, _, _ -> metronome } } })
        backStack.add(CampfireDestination.Settings)
        assertEquals(emptyList(), reopenedWith())
    }

    @Test
    fun `a stack restored is not kept waiting for the library by a song the app was closed on`() = runTest {
        val state = launchState(MutableStateFlow(songGroups(isLibraryRead = true, areRandomPicksAwaited = false))) { true }
        backStack.add(CampfireDestination.Settings)
        var isNoteTaken = false
        state.reopenOnLaunch(takePath = { "song/song".also { isNoteTaken = true } }, isNothingInFront = { true })
        runCurrent()
        assertTrue(isNoteTaken)
        assertFalse(state.isLaunchNavigationPending.value)
    }

    @Test
    fun `a song is opened again within three hours of being on screen`() {
        val note = SongOnScreen(path = "song/song", atEpochMillis = 1_000_000_000)
        fun isReopenedAfter(time: Duration) = note.isReopenedAt(note.atEpochMillis + time.inWholeMilliseconds)
        assertTrue(isReopenedAfter(Duration.ZERO))
        assertTrue(isReopenedAfter(3.hours))
        assertFalse(isReopenedAfter(3.hours + 1.seconds))
        assertFalse(isReopenedAfter((-1).seconds))
    }

    @Test
    fun `the song opened again is noted only once it is read for a minute or the app is left from it or another is turned to`() = runTest {
        suspend fun notesAfter(act: suspend (turnTo: (String?) -> Unit, leave: suspend () -> Unit) -> Unit): List<String?> {
            val notes = mutableListOf<String?>()
            val path = mutableStateOf<String?>("song/song")
            val pendingWrites = reopening(backgroundScope, noted = SongOnScreen("song/song", atEpochMillis = 0), songPath = path::value, onNoted = { notes += it?.path })
            runCurrent()
            act({ path.value = it; Snapshot.sendApplyNotifications(); runCurrent() }, pendingWrites::flushAll)
            runCurrent()
            return notes
        }
        assertEquals(emptyList(), notesAfter { _, _ -> delay(59.seconds) })
        assertEquals(listOf<String?>("song/song"), notesAfter { _, _ -> delay(61.seconds) })
        assertEquals(listOf<String?>("song/song"), notesAfter { _, leave -> leave() })
        assertEquals(listOf("song/two", "song/song"), notesAfter { turnTo, _ ->
            turnTo("song/two")
            delay(6.seconds)
            turnTo("song/song")
            delay(6.seconds)
        })
    }

    @Test
    fun `the view model going long after the app was left does not note the song anew`() = runTest {
        val notes = mutableListOf<SongOnScreen?>()
        val scope = CoroutineScope(coroutineContext + Job())
        val pendingWrites = reopening(scope, noted = null, songPath = { "song/song" }, onNoted = { notes += it })
        runCurrent()
        pendingWrites.flushAll()
        assertEquals(1, notes.size)
        scope.cancel()
        pendingWrites.takeAll()()
        assertEquals(1, notes.size)
    }

    private fun TestScope.reopening(scope: CoroutineScope, noted: SongOnScreen?, songPath: () -> String?, onNoted: (SongOnScreen?) -> Unit): PendingWrites {
        screenData.value = DataState.Idle(screenData.value.data!!)
        val state = launchState(MutableStateFlow(songGroups(isLibraryRead = true, areRandomPicksAwaited = false))) { true }
        val useCases = LeavingUseCases(
            storeUserPreferences = object : StoreUserPreferencesUseCase {
                override suspend fun invoke() = Unit
            },
            takeSongOnScreen = object : TakeSongOnScreenUseCase {
                override suspend fun invoke() = noted
            },
            noteSongOnScreen = object : NoteSongOnScreenUseCase {
                override suspend fun invoke(song: SongOnScreen?) = onNoted(song)
            },
        )
        val pendingWrites = PendingWrites(scope, delayMillis = 500, writePreferences = { }, storePreferences = { }, awaitLaunchedWrites = { })
        val preferences = MutableStateFlow(DataState.Idle(testPreferences().copy(seenWhatsNewVersions = setOf(CAMPFIRE_VERSION_NAME))))
        SongReopening(scope, songPath, { true }, state, preferences, useCases, now = { 0 }).start(pendingWrites)
        state.hasShownApp = true
        return pendingWrites
    }

    @Test
    fun `a setlist that spells its songs in another case or Unicode form is opened with every one of them`() = runTest {
        val library = listOf(song, song.copy(fileName = "caf\u00e9.cho"))
        val setlist = setlistOf("SONG.cho", "cafe\u0301.cho")
        fun resolve(songs: List<Song>, setlists: List<Setlist>) = BrowserRoutes.resolve("setlist/gig/song", songs, setlists, current = metronome, isPerformanceModeEnabled = false)
        val starts = mapOf<String, suspend LaunchState.() -> Unit>(
            "the song closed on" to { reopenOnLaunch(takePath = { "setlist/gig/song" }, isNothingInFront = { true }) },
            "a web address" to { navigateOnLaunch { songs, setlists, _ -> resolve(songs, setlists) } },
            "an app link" to { navigateToLink { songs, setlists, _ -> resolve(songs, setlists) } },
        )
        screenData.value = DataState.Idle(screenData.value.data!!.copy(unfilteredSongs = library, setlists = listOf(setlist), listedSetlists = listOf(setlist)))
        for ((name, start) in starts) {
            val restored = mutableListOf<NavigationState>()
            launchState(MutableStateFlow(songGroups(isLibraryRead = true, areRandomPicksAwaited = false))) { restored.add(it) }.start()
            runCurrent()
            assertEquals(library.map { it.fileName }, (restored.single().backStack.last() as CampfireDestination.SongDetails).songFileNames, name)
        }
    }

    private fun setlistOf(vararg songFileNames: String) = Setlist(
        fileName = "gig.setlist.json", title = "Gig", description = "", date = LocalDate(2026, 12, 31), isArchived = false,
        entries = songFileNames.map { Setlist.Entry(it) }, size = 0,
    )

    private val metronome = NavigationState(
        backStack = listOf(CampfireDestination.Songs, CampfireDestination.Metronome),
        isSongsSearchOpen = false,
        isSetlistsSearchOpen = false,
        settingsCategory = null,
    )

    private fun songGroups(isLibraryRead: Boolean, areRandomPicksAwaited: Boolean) = SongGroups(
        filterKey = "",
        orderKey = "",
        groups = listOf(SongGroup(header = null, songs = listOf(song))),
        isLibraryRead = isLibraryRead,
        areRandomPicksAwaited = areRandomPicksAwaited,
        librarySongCount = 1,
        filteredSongCount = 1,
    )

    private fun TestScope.launchState(
        songGroups: MutableStateFlow<SongGroups>,
        restoreNavigationState: (NavigationState) -> Boolean = { false },
    ) = LaunchState(
        scope = backgroundScope,
        screenData = screenData,
        songGroups = songGroups,
        listedSetlists = MutableStateFlow(ListedSetlists.Empty),
        isDemoLibraryPending = MutableStateFlow(false),
        isEditorDraftRecoveryPending = MutableStateFlow(false),
        editorDraftRecovery = CompletableDeferred(false),
        userPreferencesState = MutableStateFlow<DataState<UserPreferences>>(DataState.Idle(testPreferences())),
        backStack = backStack,
        navigationState = { metronome.copy(backStack = listOf(CampfireDestination.Songs)) },
        restoreNavigationState = restoreNavigationState,
        onReopened = {},
    )
}
