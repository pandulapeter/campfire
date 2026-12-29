/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.navigation

import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BrowserRoutesTest {

    private fun song(fileName: String) = Song(
        fileName = fileName,
        title = fileName,
        artist = "",
        key = null,
        transpose = 0,
        tags = emptyList(),
        languages = emptyList(),
        coverArtUrl = null,
        hasChords = true,
        canUpdateFileName = false,
        lastModified = 0,
        size = 0,
    )

    private val songs = listOf(song("a.cho"), song("b.cho"), song("c.chopro"), song("катюша.cho"))

    private val setlist = Setlist(
        fileName = "set.setlist.json",
        title = "Set",
        description = "",
        date = LocalDate(2026, 1, 1),
        isArchived = false,
        entries = listOf(Setlist.Entry(songFileName = "a.cho"), Setlist.Entry(songFileName = "gone.cho"), Setlist.Entry(songFileName = "b.cho")),
        size = 0,
    )

    private val setlists = listOf(setlist)

    private val home = NavigationState(
        backStack = listOf(CampfireDestination.Songs),
        isSongsSearchOpen = false,
        isSetlistsSearchOpen = false,
        settingsCategory = null,
    )

    private fun songDetails(vararg fileNames: String, setlistFileName: String? = null, index: Int = 0) =
        CampfireDestination.SongDetails(songFileNames = fileNames.toList(), setlistFileName = setlistFileName, initialIndex = index)

    private fun inputs(
        state: NavigationState,
        isSetlistReordering: Boolean = false,
        isSongSelecting: Boolean = false,
        isPlaying: Boolean = false,
        fullscreenSongDetailsId: String? = null,
        hasOverlay: Boolean = false,
    ) = RouteInputs(
        backStack = state.backStack,
        isSongsSearchOpen = state.isSongsSearchOpen,
        isSetlistsSearchOpen = state.isSetlistsSearchOpen,
        isSetlistReordering = isSetlistReordering,
        isSongSelecting = isSongSelecting,
        isPlaying = isPlaying,
        settingsCategory = state.settingsCategory,
        currentSongFileNames = state.backStack.filterIsInstance<CampfireDestination.SongDetails>()
            .associate { it.id to it.songFileNames.getOrNull(it.initialIndex) },
        fullscreenSongDetailsId = fullscreenSongDetailsId,
        hasOverlay = hasOverlay,
    )

    /** The states every address the app writes stands for, with the paths they make. */
    private val statesWithPaths = listOf(
        home to listOf("songs"),
        home.copy(isSongsSearchOpen = true) to listOf("songs", "songs/search"),
        home.copy(backStack = listOf(CampfireDestination.Songs, CampfireDestination.Setlists)) to listOf("songs", "setlists"),
        home.copy(backStack = listOf(CampfireDestination.Songs, CampfireDestination.Setlists), isSetlistsSearchOpen = true) to
            listOf("songs", "setlists", "setlists/search"),
        home.copy(backStack = listOf(CampfireDestination.Songs, CampfireDestination.Metronome)) to listOf("songs", "metronome"),
        home.copy(backStack = listOf(CampfireDestination.Songs, CampfireDestination.Backing)) to listOf("songs", "backing"),
        home.copy(backStack = listOf(CampfireDestination.Songs, CampfireDestination.Tuner)) to listOf("songs", "tuner"),
        home.copy(backStack = listOf(CampfireDestination.Songs, CampfireDestination.Chords)) to listOf("songs", "chords"),
        home.copy(backStack = listOf(CampfireDestination.Songs, CampfireDestination.Scales)) to listOf("songs", "scales"),
        home.copy(backStack = listOf(CampfireDestination.Songs, CampfireDestination.Settings)) to listOf("songs", "settings"),
        home.copy(backStack = listOf(CampfireDestination.Songs, CampfireDestination.Settings), settingsCategory = SettingsCategory.LIBRARY) to
            listOf("songs", "settings", "settings/library"),
        home.copy(backStack = listOf(CampfireDestination.Songs, songDetails("a.cho"))) to listOf("songs", "song/a"),
        home.copy(backStack = listOf(CampfireDestination.Songs, songDetails("c.chopro"))) to listOf("songs", "song/c.chopro"),
        home.copy(backStack = listOf(CampfireDestination.Songs, songDetails("катюша.cho"))) to
            listOf("songs", "song/%D0%BA%D0%B0%D1%82%D1%8E%D1%88%D0%B0"),
        home.copy(backStack = listOf(CampfireDestination.Songs, songDetails("a.cho"), CampfireDestination.SongEditor(fileName = "a.cho"))) to
            listOf("songs", "song/a", "song/a/edit"),
        home.copy(
            backStack = listOf(CampfireDestination.Songs, CampfireDestination.Setlists, songDetails("a.cho", "b.cho", setlistFileName = "set.setlist.json", index = 1)),
        ) to listOf("songs", "setlists", "setlist/set/b"),
    )

    @Test
    fun `an address naming a song or a setlist in decomposed letters opens the composed one`() {
        // й and é decomposed, as the widgets of version 6.3.0 on iOS link to them.
        val fileName = "\u043c\u0456\u0439.cho"
        val accented = setlist.copy(fileName = "caf\u00e9.setlist.json", entries = listOf(Setlist.Entry(songFileName = fileName)))
        fun backStackOf(path: String) = BrowserRoutes
            .resolve(path = path, songs = songs + song(fileName), setlists = listOf(accented), current = home, isPerformanceModeEnabled = false)
            ?.backStack
            ?.let(::shown)
        val songSegment = "%D0%BC%D1%96%D0%B8%CC%86"

        assertEquals(shown(listOf(CampfireDestination.Songs, songDetails(fileName))), backStackOf("song/$songSegment"))
        assertEquals(
            shown(listOf(CampfireDestination.Songs, CampfireDestination.Setlists, songDetails(fileName, setlistFileName = accented.fileName))),
            backStackOf("setlist/cafe%CC%81/$songSegment"),
        )
    }

    @Test
    fun `every screen - search and settings category is an entry of its own`() =
        statesWithPaths.forEach { (state, paths) -> assertEquals(paths, BrowserRoutes.paths(inputs(state))) }

    @Test
    fun `the selection mode repeats the songs under their search`() {
        assertEquals(listOf("songs", "songs"), BrowserRoutes.paths(inputs(home, isSongSelecting = true)))
        assertEquals(listOf("songs", "songs", "songs/search"), BrowserRoutes.paths(inputs(home.copy(isSongsSearchOpen = true), isSongSelecting = true)))
    }

    @Test
    fun `what plays on a screen repeats its address under an overlay`() {
        val song = home.copy(backStack = listOf(CampfireDestination.Songs, songDetails("a.cho")))
        assertEquals(listOf("songs", "song/a", "song/a"), BrowserRoutes.paths(inputs(song, isPlaying = true)))
        assertEquals(listOf("songs", "song/a", "song/a", "song/a"), BrowserRoutes.paths(inputs(song, isPlaying = true, hasOverlay = true)))
        assertEquals(listOf("songs", "song/a", "song/a/edit", "song/a/edit"), BrowserRoutes.paths(inputs(home.copy(backStack = song.backStack + CampfireDestination.SongEditor(fileName = "a.cho")), isPlaying = true)))
        assertEquals(listOf("songs", "metronome", "metronome"), BrowserRoutes.paths(inputs(home.copy(backStack = listOf(CampfireDestination.Songs, CampfireDestination.Metronome)), isPlaying = true)))
        assertEquals(listOf("backing", "backing"), BrowserRoutes.paths(inputs(home.copy(backStack = listOf(CampfireDestination.Backing)), isPlaying = true)))
    }

    @Test
    fun `a fullscreen song repeats its address before what plays`() {
        val song = songDetails("a.cho")
        val songScreen = home.copy(backStack = listOf(CampfireDestination.Songs, song))
        assertEquals(listOf("songs", "song/a", "song/a"), BrowserRoutes.paths(inputs(songScreen, fullscreenSongDetailsId = song.id)))
        assertEquals(listOf("songs", "song/a", "song/a", "song/a"), BrowserRoutes.paths(inputs(songScreen, fullscreenSongDetailsId = song.id, isPlaying = true)))
    }

    @Test
    fun `the reorder mode repeats the setlists only while their search is closed`() {
        val setlists = home.copy(backStack = listOf(CampfireDestination.Songs, CampfireDestination.Setlists))
        assertEquals(listOf("songs", "setlists", "setlists"), BrowserRoutes.paths(inputs(setlists, isSetlistReordering = true)))
        assertEquals(
            listOf("songs", "setlists", "setlists/search"),
            BrowserRoutes.paths(inputs(setlists.copy(isSetlistsSearchOpen = true), isSetlistReordering = true)),
        )
    }

    @Test
    fun `something open over the screen repeats its address`() {
        val state = home.copy(backStack = listOf(CampfireDestination.Songs, songDetails("a.cho")))
        assertEquals(listOf("songs", "song/a", "song/a"), BrowserRoutes.paths(inputs(state, hasOverlay = true)))
    }

    @Test
    fun `the onboarding repeats the address under it which opens no onboarding`() {
        val state = home.copy(
            backStack = listOf(CampfireDestination.Songs, CampfireDestination.Settings, CampfireDestination.Onboarding(isOpenedFromSettings = true)),
        )
        val paths = BrowserRoutes.paths(inputs(state))
        assertEquals(listOf("songs", "settings", "settings"), paths)
        assertEquals(paths.size, BrowserRoutes.entryCount(state))
        assertEquals(
            listOf<CampfireDestination>(CampfireDestination.Songs, CampfireDestination.Settings),
            BrowserRoutes.resolve(path = paths.last(), songs = songs, setlists = setlists, current = home, isPerformanceModeEnabled = false)?.backStack,
        )
    }

    @Test
    fun `the unsaved changes question is no overlay - any other dialog and a menu are`() {
        assertFalse(RouteInputs.hasOverlay(dialog = DialogType.UnsavedChanges, isAnyMenuOpen = false))
        assertFalse(RouteInputs.hasOverlay(dialog = null, isAnyMenuOpen = false))
        assertTrue(RouteInputs.hasOverlay(dialog = DialogType.ConfirmExit, isAnyMenuOpen = false))
        assertTrue(RouteInputs.hasOverlay(dialog = DialogType.UnsavedChanges, isAnyMenuOpen = true))
    }

    @Test
    fun `the entry count is the number of paths`() =
        statesWithPaths.forEach { (state, paths) -> assertEquals(paths.size, BrowserRoutes.entryCount(state)) }

    @Test
    fun `every address opens the state it was written for`() = statesWithPaths.forEach { (state, paths) ->
        val resolved = BrowserRoutes.resolve(path = paths.last(), songs = songs, setlists = setlists, current = home, isPerformanceModeEnabled = false)
        assertEquals(state.withoutIds(), resolved?.withoutIds(), paths.last())
    }

    @Test
    fun `an editor’s address opens only its song in performance mode`() = assertEquals(
        home.copy(backStack = listOf(CampfireDestination.Songs, songDetails("a.cho"))).withoutIds(),
        BrowserRoutes.resolve(path = "song/a/edit", songs = songs, setlists = setlists, current = home, isPerformanceModeEnabled = true)?.withoutIds(),
    )

    @Test
    fun `an address of the retired Edit backing opens the editor on its Backing pane under the editor’s own address`() {
        val editor = CampfireDestination.SongEditor(fileName = "a.cho", startsOnBacking = true)
        val state = home.copy(backStack = listOf(CampfireDestination.Songs, songDetails("a.cho"), editor))
        assertEquals(
            state.withoutIds(),
            BrowserRoutes.resolve(path = "song/a/backing", songs = songs, setlists = setlists, current = home, isPerformanceModeEnabled = false)?.withoutIds(),
        )
        assertEquals(listOf("songs", "song/a", "song/a/edit"), BrowserRoutes.paths(inputs(state)))
    }

    @Test
    fun `the bare address and the old search address open the songs`() {
        assertEquals(home, BrowserRoutes.resolve(path = "", songs = songs, setlists = setlists, current = home, isPerformanceModeEnabled = false))
        assertEquals(
            home.copy(isSongsSearchOpen = true),
            BrowserRoutes.resolve(path = "search", songs = songs, setlists = setlists, current = home, isPerformanceModeEnabled = false),
        )
    }

    @Test
    fun `the launcher shortcuts’ new and paste addresses open the songs on the web`() = listOf("new", "paste", "/new/").forEach { path ->
        assertEquals(home, BrowserRoutes.resolve(path = path, songs = songs, setlists = setlists, current = home, isPerformanceModeEnabled = false), path)
    }

    @Test
    fun `only the new and paste addresses ask for anything besides a place`() {
        assertEquals(BrowserRoutes.LinkAction.NEW_SONG, BrowserRoutes.LinkAction.of("new"))
        assertEquals(BrowserRoutes.LinkAction.PASTE_SONG, BrowserRoutes.LinkAction.of("paste/"))
        listOf("", "songs", "setlists", "song/new", "new/more").forEach { assertNull(BrowserRoutes.LinkAction.of(it), it) }
    }

    @Test
    fun `every top level screen’s address opens it`() = CampfireDestination.TopLevel.entries.forEach { destination ->
        val resolved = BrowserRoutes.resolve(path = BrowserRoutes.pathOf(destination), songs = songs, setlists = setlists, current = home, isPerformanceModeEnabled = false)
        assertEquals(destination, resolved?.backStack?.last(), destination.toString())
    }

    @Test
    fun `the addresses of settings pages since split or folded open the categories they became`() {
        mapOf(
            "settings/songs" to SettingsCategory.SONG,
            "settings/preferences" to SettingsCategory.GENERAL,
            "settings/sharing" to SettingsCategory.SYNC,
        ).forEach { (path, category) ->
            assertEquals(
                category,
                BrowserRoutes.resolve(path = path, songs = songs, setlists = setlists, current = home, isPerformanceModeEnabled = false)?.settingsCategory,
            )
        }
    }

    @Test
    fun `a bare settings address opens the list of categories whichever was open`() = assertEquals(
        null,
        BrowserRoutes.resolve(path = "settings", songs = songs, setlists = setlists, current = home.copy(settingsCategory = SettingsCategory.ABOUT), isPerformanceModeEnabled = false)?.settingsCategory,
    )

    @Test
    fun `an address naming nothing the library holds or written by nobody opens nothing`() = listOf(
        "song/unknown",
        "setlist/set/gone",
        "setlist/unknown/a",
        "settings/nope",
        "song/a/edit/more",
        "song/%C3",
        "nope",
    ).forEach { path ->
        assertNull(BrowserRoutes.resolve(path = path, songs = songs, setlists = setlists, current = home, isPerformanceModeEnabled = false), path)
    }

    /** The screens of [backStack] as what they show, without the ids every new one gets. */
    private fun shown(backStack: List<CampfireDestination>?) = backStack?.map { destination ->
        if (destination is CampfireDestination.SongDetails) "${destination.setlistFileName}:${destination.songFileNames}@${destination.initialIndex}" else destination
    }

    @Test
    fun `a song’s and a setlist’s address open what they name - spaces and other scripts included`() {
        val named = song("dé jà vu.cho")
        val namedSetlist = setlist.copy(fileName = "ünnep és más.setlist.json", entries = listOf(Setlist.Entry(songFileName = named.fileName)))
        val library = songs + named
        fun open(path: String) = shown(BrowserRoutes.resolve(path = path, songs = library, setlists = listOf(namedSetlist), current = home, isPerformanceModeEnabled = false)?.backStack)
        assertEquals(shown(listOf(CampfireDestination.Songs, songDetails(named.fileName))), open(BrowserRoutes.songPathOf(named.fileName)))
        assertEquals(
            shown(listOf(CampfireDestination.Songs, CampfireDestination.Setlists, songDetails(named.fileName, setlistFileName = namedSetlist.fileName))),
            open(BrowserRoutes.setlistPathOf(namedSetlist.fileName, named.fileName)),
        )
        assertEquals(listOf<Any>(CampfireDestination.Songs, CampfireDestination.Setlists), open(BrowserRoutes.setlistPathOf(namedSetlist.fileName, null)))
    }

    @Test
    fun `a setlist’s own address brings it into sight only where the library holds it`() {
        assertEquals("set.setlist.json", BrowserRoutes.setlistToRevealOf(BrowserRoutes.setlistPathOf("set.setlist.json", null), setlists))
        assertNull(BrowserRoutes.setlistToRevealOf("setlist/gone", setlists))
        assertNull(BrowserRoutes.setlistToRevealOf("setlist/set/a", setlists))
        assertNull(BrowserRoutes.resolve(path = "setlist/gone", songs = songs, setlists = setlists, current = home, isPerformanceModeEnabled = false))
    }

    @Test
    fun `an address naming a song or a setlist that is gone falls back to its list`() {
        assertEquals(listOf("songs"), BrowserRoutes.fallbackPathsOf("song/unknown", renamedSetlists = emptyMap()))
        assertEquals("setlists", BrowserRoutes.fallbackPathsOf("setlist/unknown/a", renamedSetlists = emptyMap()).last())
        assertEquals(listOf(""), BrowserRoutes.fallbackPathsOf("nope", renamedSetlists = emptyMap()))
    }

    @Test
    fun `a song gone from its setlist falls back to the setlist`() =
        assertEquals(listOf("setlist/set", "setlists"), BrowserRoutes.fallbackPathsOf("/setlist/set/gone/", renamedSetlists = emptyMap()))

    @Test
    fun `an address naming a setlist by its old name falls back to the same place in the renamed one`() {
        val renamed = mapOf("old name.setlist.json" to "new name.setlist.json")
        val old = BrowserRoutes.setlistPathOf("old name.setlist.json", null)
        val new = BrowserRoutes.setlistPathOf("new name.setlist.json", null)
        assertEquals(listOf(new, "setlists"), BrowserRoutes.fallbackPathsOf(old, renamed))
        assertEquals(listOf("$new/a", new, "setlists"), BrowserRoutes.fallbackPathsOf("$old/a", renamed))
    }

    @Test
    fun `a stack is cut at the first song the library no longer holds`() = assertEquals(
        listOf(CampfireDestination.Songs),
        BrowserRoutes.validate(
            state = home.copy(backStack = listOf(CampfireDestination.Songs, songDetails("gone.cho"), CampfireDestination.Settings)),
            songs = songs,
            setlists = setlists,
            isPerformanceModeEnabled = false,
            hasImportReport = false,
            reviewId = null,
            openOnboarding = null,
        ).backStack,
    )

    @Test
    fun `a setlist’s song pages through what the setlist holds now`() {
        val stale = songDetails("a.cho", "x.cho", "b.cho", setlistFileName = "set.setlist.json", index = 2)
        val validated = BrowserRoutes.validate(
            state = home.copy(backStack = listOf(CampfireDestination.Songs, CampfireDestination.Setlists, stale)),
            songs = songs,
            setlists = setlists,
            isPerformanceModeEnabled = false,
            hasImportReport = false,
            reviewId = null,
            openOnboarding = null,
        ).backStack.last() as CampfireDestination.SongDetails
        assertEquals(listOf("a.cho", "b.cho"), validated.songFileNames)
        assertEquals(1, validated.initialIndex)
    }

    @Test
    fun `an editor gone forward into again never adds backing by itself again`() {
        val editor = CampfireDestination.SongEditor(fileName = "a.cho", addsBacking = true)
        val state = home.copy(backStack = listOf(CampfireDestination.Songs, songDetails("a.cho"), editor))
        val validated = BrowserRoutes.validate(state, songs, setlists, isPerformanceModeEnabled = false, hasImportReport = false, reviewId = null, openOnboarding = null)
        assertEquals(editor.copy(addsBacking = false), validated.backStack.last())
    }

    @Test
    fun `the editor is cut in performance mode and the import screen without a report`() {
        val state = home.copy(backStack = listOf(CampfireDestination.Songs, songDetails("a.cho"), CampfireDestination.SongEditor(fileName = "a.cho")))
        assertEquals(2, BrowserRoutes.validate(state, songs, setlists, isPerformanceModeEnabled = true, hasImportReport = false, reviewId = null, openOnboarding = null).backStack.size)
        assertEquals(3, BrowserRoutes.validate(state, songs, setlists, isPerformanceModeEnabled = false, hasImportReport = false, reviewId = null, openOnboarding = null).backStack.size)
        val import = home.copy(backStack = listOf(CampfireDestination.Songs, CampfireDestination.ImportReport))
        assertEquals(1, BrowserRoutes.validate(import, songs, setlists, isPerformanceModeEnabled = false, hasImportReport = false, reviewId = null, openOnboarding = null).backStack.size)
        assertEquals(2, BrowserRoutes.validate(import, songs, setlists, isPerformanceModeEnabled = false, hasImportReport = true, reviewId = null, openOnboarding = null).backStack.size)
    }

    @Test
    fun `a preview is addressed as the import is and kept only over the review it was opened over`() {
        val preview = CampfireDestination.SongDetails(
            songFileNames = emptyList(),
            setlistFileName = null,
            initialIndex = 0,
            importPreview = ImportPreview.singleSong(reviewId = "review"),
        )
        val state = home.copy(backStack = listOf(CampfireDestination.Songs, preview))
        assertEquals(listOf("songs", "import"), BrowserRoutes.paths(inputs(state)))
        fun validated(hasImportReport: Boolean, reviewId: String?) = BrowserRoutes.validate(
            state = state,
            songs = songs,
            setlists = setlists,
            isPerformanceModeEnabled = false,
            hasImportReport = hasImportReport,
            reviewId = reviewId,
            openOnboarding = null,
        ).backStack.size
        assertEquals(2, validated(hasImportReport = true, reviewId = "review"))
        // A finished import (a report, but no review), another import's review, or no import at all cuts it.
        assertEquals(1, validated(hasImportReport = true, reviewId = null))
        assertEquals(1, validated(hasImportReport = true, reviewId = "another review"))
        assertEquals(1, validated(hasImportReport = false, reviewId = null))
    }

    @Test
    fun `a finished onboarding is not gone forward into again`() {
        listOf(
            listOf(CampfireDestination.Songs, CampfireDestination.Onboarding(isOpenedFromSettings = false)),
            listOf(CampfireDestination.Songs, CampfireDestination.Settings, CampfireDestination.Onboarding(isOpenedFromSettings = true)),
        ).forEach { backStack ->
            assertEquals(
                backStack.dropLast(1),
                BrowserRoutes.validate(home.copy(backStack = backStack), songs, setlists, isPerformanceModeEnabled = false, hasImportReport = false, reviewId = null, openOnboarding = null).backStack,
            )
        }
    }

    @Test
    fun `an open onboarding stays under the screen a Forward returns to`() {
        val onboarding = CampfireDestination.Onboarding(isOpenedFromSettings = false)
        val backStack = listOf(CampfireDestination.Songs, onboarding, CampfireDestination.ImportReport)
        assertEquals(
            backStack,
            BrowserRoutes.validate(home.copy(backStack = backStack), songs, setlists, isPerformanceModeEnabled = false, hasImportReport = true, reviewId = null, openOnboarding = onboarding).backStack,
        )
        // Not the one that is open: cut there, with what is over it.
        assertEquals(
            listOf(CampfireDestination.Songs),
            BrowserRoutes.validate(
                state = home.copy(backStack = backStack),
                songs = songs,
                setlists = setlists,
                isPerformanceModeEnabled = false,
                hasImportReport = true,
                reviewId = null,
                openOnboarding = CampfireDestination.Onboarding(isOpenedFromSettings = true),
            ).backStack,
        )
    }

    private fun features(
        areSongsEnabled: Boolean = true,
        areToolsEnabled: Boolean = true,
    ) = FeatureSwitches(
        areSongsEnabled = areSongsEnabled,
        areSetlistsEnabled = areSongsEnabled,
        isMetronomeEnabled = areToolsEnabled,
        isTunerEnabled = areToolsEnabled,
        isChordLibraryEnabled = areToolsEnabled,
        areScalesEnabled = areToolsEnabled,
        areScaleSuggestionsEnabled = areToolsEnabled,
        areBackingTracksEnabled = areToolsEnabled,
    )

    private fun resolveForward(path: String, depth: Int, features: FeatureSwitches, current: NavigationState = home) = BrowserRoutes.resolveForward(
        path = path,
        depth = depth,
        songs = songs,
        setlists = setlists,
        current = current,
        isPerformanceModeEnabled = false,
        features = features,
    )

    @Test
    fun `a settings category’s address is opened forward with every main screen switched off`() {
        val features = features(areSongsEnabled = false, areToolsEnabled = false)
        val onList = home.copy(backStack = listOf(CampfireDestination.Settings))
        val resolved = resolveForward("settings/library", depth = 1, features = features, current = onList)
        val restored = resolved?.withoutDisabledFeatures(features)
        assertEquals(listOf<CampfireDestination>(CampfireDestination.Settings), restored?.backStack)
        assertEquals(SettingsCategory.LIBRARY, restored?.settingsCategory)
    }

    @Test
    fun `a tool’s address is opened forward with the songs switched off`() {
        assertNotNull(resolveForward("tuner", depth = 1, features = features(areSongsEnabled = false)))
    }

    @Test
    fun `a switched-off screen’s address is refused going forward`() {
        assertNull(resolveForward("song/a", depth = 1, features = features(areSongsEnabled = false)))
    }

    @Test
    fun `an address deeper or shallower than its entry is refused`() {
        assertNotNull(resolveForward("settings/library", depth = 2, features = features()))
        assertNull(resolveForward("settings/library", depth = 1, features = features()))
    }

    /** A song details screen is identified by an id made up when it is opened, which no address carries. */
    private fun NavigationState.withoutIds() = copy(
        backStack = backStack.map { if (it is CampfireDestination.SongDetails) it.copy(id = "") else it },
    )
}
