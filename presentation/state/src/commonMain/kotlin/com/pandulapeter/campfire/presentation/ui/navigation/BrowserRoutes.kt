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

import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.library.normalizedToNfc
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song

/**
 * The addresses of the web build, relative to the folder the page is served from and still percent-encoded. Every
 * entry of the browser's history the app writes is one of these:
 *
 * - `songs`, and `songs/search` over them while their search is open;
 * - `setlists`, and `setlists/search`;
 * - `metronome`;
 * - `backing`;
 * - `tuner`;
 * - `settings`, directly on top of the home screen, and `settings/general`, `settings/sync`, `settings/library`, and the
 *   rest on top of that while a category is open — a Back from one goes to the list of them before it leaves the
 *   screen, while one category picked after another replaces the entry rather than adding one;
 * - `song/{song}`, and `song/{song}/edit` for its editor;
 * - `setlist/{setlist}/{song}` — a song read from a setlist, which follows the pager from song to song;
 * - `setlist/{setlist}`, never written: the setlists screen with that setlist brought into sight
 *   ([setlistToRevealOf]), which a home screen widget opens for the setlist it shows;
 * - `import` — the import screen, which an address opened on its own names nothing for, since what it shows is an
 *   import running in the page that is gone;
 * - the address of the screen under it again for the editor of a song that has no file yet, which a reload reopens from
 *   its draft;
 * - the address of the screen under it again for the onboarding, which an address names nothing for either: a reload
 *   or a typed address opens the app rather than a page of questions. Its pages are one entry, which a Back steps
 *   through before it leaves, the way it closes a dialog, and the entry is put back on top while there is a page left;
 * - `setlists` again while a setlist's songs are being reordered with the search closed, so that Back ends the mode
 *   before it leaves the screen;
 * - `songs` again while songs are being selected, under `songs/search` where the search is open too, so that Back
 *   closes the search, then ends the mode, and only then leaves the page;
 * - the address again of the song details screen, the Metronome tab, or the Backing screen on top while it plays (a song
 *   scrolling by itself, a click, a backing), so that Back stops it before it leaves the screen;
 * - and, on top of any of them, the same address again while a dialog, a sheet or a menu is open over it.
 *
 * The bare address names no screen: it opens the home screen (`CampfireDestination.TopLevel.home`) and is written over
 * with that screen's address, as `search` is with `songs/search`, which it was before the songs had an address of their
 * own. That is what keeps an address the same whichever screen the app opens on, the songs or, with them switched off,
 * the first main screen left.
 *
 * A song is named by its file name without the `.cho` every song the app writes ends in, and a setlist without its
 * `.setlist.json`; a song file with one of the other extensions keeps it, since the name has to find the file again.
 *
 * Two more are never written, since they name no place but something to do there: `new` and `paste`, the app links of
 * the launcher shortcuts New song and Paste a song ([LinkAction]). Each opens the home screen, which is all a typed one
 * does on the web.
 *
 * A new first segment has to be added to `ROUTES` in `app/web`'s `service-worker.js` and `webpack.config.d/routes.js`
 * too, or its address does not open offline or on the development server; `app/web/tests/offline.test.cjs` fails until
 * it is, reading the segments from this file's constants.
 */
object BrowserRoutes {

    /**
     * The path of every history entry the app should have, in order, from the songs at the bottom to the screen on
     * top: one per step a back gesture would take, which is a screen of the back stack, an open search, the setlist
     * reorder mode, the song selection mode, or a dialog, a sheet or a menu open over them all. A pure function of [inputs], which are read from
     * states, so that it can be observed.
     */
    fun paths(inputs: RouteInputs) = buildList {
        inputs.backStack.forEach { destination ->
            when (destination) {
                CampfireDestination.Songs -> {
                    add(SONGS)
                    // The selection mode is a step of its own under an open search, which Back closes first.
                    if (inputs.isSongSelecting) add(SONGS)
                    if (inputs.isSongsSearchOpen) add("$SONGS/$SEARCH")
                }

                CampfireDestination.Setlists -> {
                    add(SETLISTS)
                    if (inputs.isSetlistsSearchOpen) add("$SETLISTS/$SEARCH")
                    // A transient step with the same address gives browser Back a mode to dismiss before the tab.
                    if (inputs.isSetlistReordering && !inputs.isSetlistsSearchOpen) add(SETLISTS)
                }

                CampfireDestination.Metronome -> add(METRONOME)
                CampfireDestination.Backing -> add(BACKING)
                CampfireDestination.Tuner -> add(TUNER)
                CampfireDestination.Chords -> add(CHORDS)
                CampfireDestination.Scales -> add(SCALES)

                CampfireDestination.Settings -> {
                    add(SETTINGS)
                    inputs.settingsCategory?.let { add("$SETTINGS/${it.pathSegment}") }
                }
                // A preview names no file, and is the import's, as the import screen is.
                is CampfireDestination.SongDetails -> if (destination.importPreview != null) {
                    add(IMPORT)
                } else {
                    val song = inputs.currentSongFileNames[destination.id]?.let(::songPathSegment).orEmpty()
                    add(destination.setlistFileName?.let { "$SETLIST/${setlistPathSegment(it)}/$song" } ?: "$SONG/$song")
                    // The fullscreen mode is a step of its own to go back from.
                    if (destination.id == inputs.fullscreenSongDetailsId) add(last())
                }

                // A song with no file yet has no address: a reload reopens its editor from the draft, over the screen
                // under it, as the onboarding is reopened over nothing.
                is CampfireDestination.SongEditor -> add(if (destination.isNewSong) lastOrNull() ?: ROOT else "$SONG/${songPathSegment(destination.fileName)}/$EDIT")
                CampfireDestination.ImportReport -> add(IMPORT)
                is CampfireDestination.Onboarding -> add(lastOrNull() ?: ROOT)
            }
        }
        // A click plays on under a sheet opened over it, which then closes first; a song scrolling by itself is stopped by
        // anything drawn over it, so under one its entry is a passing one.
        if (inputs.isPlaying && inputs.backStack.lastOrNull().stopsPlaybackOnBack) lastOrNull()?.let(::add)
        // Without an entry of its own, a Back on a screen with nothing under it in the history leaves the page rather
        // than closing what is open over the screen. It keeps the screen's address, since nothing could open it again.
        // The unsaved changes question gets none: it is asked in answer to a Back, whose entry is then gone forward to
        // again, and an entry for it would be one more pushed on top of that without a user gesture, which Chrome's
        // Back skips the entry under.
        if (inputs.hasOverlay) lastOrNull()?.let(::add)
    }

    /**
     * How many history entries [state] makes, which is the size [paths] has once the app is there: one per screen of
     * the back stack, one more for each list screen whose search is open, and one more for a settings screen with
     * a category open. A dialog, the setlist reorder mode, the song selection mode, a song's fullscreen mode, and what plays on a
     * screen are never part of [state], so Forward to the entry of one that was closed is refused, and the browser is taken back to the screen under it.
     */
    fun entryCount(state: NavigationState) = state.backStack.size + state.backStack.count { destination ->
        destination == CampfireDestination.Songs && state.isSongsSearchOpen ||
                destination == CampfireDestination.Setlists && state.isSetlistsSearchOpen ||
                destination == CampfireDestination.Settings && state.settingsCategory != null
    }

    /**
     * The place [path] names in the given library, or null for a path that is not one of the addresses above, or one
     * naming a song or a setlist the library does not hold. Whatever a path leaves open is taken from [current]; a bare
     * `settings` leaves nothing open, being the address of the screen with no category picked. An editor's address
     * opens only the song under it while performance mode is on and for a followed song, since neither leaves a way into
     * the editor and an address typed or bookmarked is no exception.
     */
    fun resolve(
        path: String,
        songs: List<Song>,
        setlists: List<Setlist>,
        current: NavigationState,
        isPerformanceModeEnabled: Boolean,
    ): NavigationState? {
        val segments = path.split('/').filter { it.isNotEmpty() }.map { decodePathSegment(it) ?: return null }
        val songFileNames = songs.mapTo(mutableSetOf()) { it.fileName }
        val home = current.copy(
            backStack = listOf(CampfireDestination.Songs),
            isSongsSearchOpen = false,
            isSetlistsSearchOpen = false,
        )
        return when (segments.size) {
            0 -> home
            1 -> when (segments[0]) {
                SONGS -> home
                SEARCH -> home.copy(isSongsSearchOpen = true)
                SETLISTS -> home.copy(backStack = home.backStack + CampfireDestination.Setlists)
                METRONOME -> home.copy(backStack = home.backStack + CampfireDestination.Metronome)
                BACKING -> home.copy(backStack = home.backStack + CampfireDestination.Backing)
                TUNER -> home.copy(backStack = home.backStack + CampfireDestination.Tuner)
                CHORDS -> home.copy(backStack = home.backStack + CampfireDestination.Chords)
                SCALES -> home.copy(backStack = home.backStack + CampfireDestination.Scales)
                SETTINGS -> home.copy(backStack = home.backStack + CampfireDestination.Settings, settingsCategory = null)
                NEW, PASTE -> home
                else -> null
            }

            2 -> when (segments[0]) {
                SONGS -> home.copy(isSongsSearchOpen = true).takeIf { segments[1] == SEARCH }
                SETLISTS -> home.copy(backStack = home.backStack + CampfireDestination.Setlists, isSetlistsSearchOpen = true).takeIf { segments[1] == SEARCH }
                SETTINGS -> settingsCategoryOf(segments[1])?.let { category ->
                    home.copy(backStack = home.backStack + CampfireDestination.Settings, settingsCategory = category)
                }

                SONG -> songFileName(segments[1], songFileNames)?.let { fileName ->
                    home.copy(backStack = home.backStack + CampfireDestination.SongDetails(songFileNames = listOf(fileName), setlistFileName = null, initialIndex = 0))
                }

                SETLIST -> setlistFileName(segments[1], setlists)?.let { home.copy(backStack = home.backStack + CampfireDestination.Setlists) }
                else -> null
            }

            3 -> when (segments[0]) {
                SONG -> songFileName(segments[1], songFileNames)?.takeIf { segments[2] == EDIT || segments[2] == BACKING }?.let { fileName ->
                    val songDetails = CampfireDestination.SongDetails(songFileNames = listOf(fileName), setlistFileName = null, initialIndex = 0)
                    // An address of the retired Edit backing opens the editor on its Visual pane, under the editor's own address.
                    val editor = CampfireDestination.SongEditor(fileName = fileName, startsOnBacking = segments[2] == BACKING)
                    home.copy(backStack = home.backStack + listOfNotNull(songDetails, editor.takeUnless { isPerformanceModeEnabled || FollowedName.isFollowed(fileName) }))
                }

                SETLIST -> {
                    val setlist = setlistFileName(segments[1], setlists)?.let { name -> setlists.first { it.fileName == name } }
                    // The songs the pager of a setlist pages through are the ones that can be opened, as when the
                    // setlist's row is tapped (SetlistWithSongs.songs).
                    val pages = setlist?.entries?.map { it.songFileName }?.filter { it in songFileNames }.orEmpty()
                    val index = songFileName(segments[2], pages.toSet())?.let(pages::indexOf) ?: -1
                    if (setlist == null || index < 0) null else home.copy(
                        backStack = home.backStack + listOf(
                            CampfireDestination.Setlists,
                            CampfireDestination.SongDetails(songFileNames = pages, setlistFileName = setlist.fileName, initialIndex = index),
                        ),
                    )
                }

                else -> null
            }

            else -> null
        }
    }

    /**
     * The place [path] names, as [resolve] has it, where a browser Forward to the entry at [depth] may open it, or null.
     * An address stands for a whole stack, which is only this entry when it is as deep as the entry is. One that is
     * not - the editor of a song whose setlist page underneath was paged on, which forgot what the entry above it was
     * when it was rewritten - would take away the screens under it and leave the browser an entry ahead of the app, for
     * every further Forward to do the same again. It is refused, and the browser is taken back to where the app stayed.
     * The depth is that of the stack the app will actually be on, rooted on the home screen the switches leave
     * ([withoutDisabledFeatures], which `Navigator.restoreNavigationState` applies), since [resolve] builds every
     * address on the songs.
     */
    fun resolveForward(
        path: String,
        depth: Int,
        songs: List<Song>,
        setlists: List<Setlist>,
        current: NavigationState,
        isPerformanceModeEnabled: Boolean,
        features: FeatureSwitches,
    ) = resolve(path = path, songs = songs, setlists = setlists, current = current, isPerformanceModeEnabled = isPerformanceModeEnabled)
        ?.takeIf { entryCount(it.withoutDisabledFeatures(features)) == depth + 1 }

    /**
     * [state] with its back stack cut short at the first screen that names a song or a setlist the library no longer
     * holds, which is what a history entry the browser returns to may do: the library changes while the entry waits.
     * A song read from a setlist pages through what the setlist holds now, as it does when the setlist's row is tapped
     * or its address is opened ([resolve]), and it is cut short too once the song it was on is gone from the setlist.
     * An editor is cut off as well while performance mode is on, which may have been turned on since, and the import
     * screen once there is no import to report on ([hasImportReport]): the one it was about has been left. So is an
     * import preview once the review it was opened over is not the one on screen ([reviewId] is the
     * `ImportReport.Review.id` the import holds now, null for any other report or none), and an onboarding the app is no
     * longer showing ([openOnboarding] is the one on its back stack now, if any), which only a start up that owes it or
     * Settings opens. An editor returned to never adds backing by itself again, nor puts its caret on the line it was
     * opened on (`SongEditor.addsBacking`, `SongEditor.startLine`).
     */
    fun validate(
        state: NavigationState,
        songs: List<Song>,
        setlists: List<Setlist>,
        isPerformanceModeEnabled: Boolean,
        hasImportReport: Boolean,
        reviewId: String?,
        openOnboarding: CampfireDestination.Onboarding?,
    ): NavigationState {
        val songFileNames = songs.mapTo(mutableSetOf()) { it.fileName }
        val setlistsByFileName = setlists.associateBy { it.fileName }
        val backStack = mutableListOf<CampfireDestination>()
        for (destination in state.backStack) {
            backStack += when (destination) {
                is CampfireDestination.SongDetails -> if (destination.importPreview != null) {
                    destination.takeIf { reviewId != null && it.importPreview?.reviewId == reviewId }
                } else if (destination.setlistFileName == null) {
                    destination.takeIf { it.songFileNames.any { fileName -> fileName in songFileNames } }
                } else {
                    val pages = setlistsByFileName[destination.setlistFileName]?.entries?.map { it.songFileName }?.filter { it in songFileNames }.orEmpty()
                    val index = destination.songFileNames.getOrNull(destination.initialIndex)?.let(pages::indexOf) ?: -1
                    if (index < 0) null else destination.copy(songFileNames = pages, initialIndex = index)
                }

                // An entry gone forward into again keeps its whole state, while its editor's one-shot memory went with it.
                is CampfireDestination.SongEditor -> destination.takeIf { !isPerformanceModeEnabled && it.fileName in songFileNames && !FollowedName.isFollowed(it.fileName) }?.copy(addsBacking = false, startLine = null)
                CampfireDestination.ImportReport -> destination.takeIf { hasImportReport }
                // The onboarding is opened by a start up that owes it or from Settings, never by an address: an entry left by
                // finishing, skipping or closing it is not one to go forward into again. One that is still open stays, since a
                // song opened from an import's snackbar can be put over it, gone back from and gone forward into again, and that
                // Forward must not close it.
                is CampfireDestination.Onboarding -> destination.takeIf { it == openOnboarding }
                else -> destination
            } ?: break
        }
        return state.copy(backStack = backStack)
    }

    /**
     * Where an address [resolve] finds nothing for is opened instead, the first of these that names something: the songs
     * screen for a song that is gone, and else the home screen; for a setlist, the same place in the one it was renamed to
     * ([renamedSetlists], the new file name by the old), then that setlist brought into sight where it no longer holds the
     * song, then the setlists screen.
     */
    fun fallbackPathsOf(path: String, renamedSetlists: Map<String, String>): List<String> {
        val segments = path.split('/').filter { it.isNotEmpty() }
        return when (segments.firstOrNull()) {
            SONG -> listOf(SONGS)
            SETLIST -> {
                val named = segments.getOrNull(1)
                val renamed = named?.let(::decodePathSegment)
                    ?.let { name -> candidates(name, LibraryFiles.SETLIST_EXTENSION).firstNotNullOfOrNull(renamedSetlists::get) }
                    ?.let(::setlistPathSegment)
                listOfNotNull(
                    renamed?.let { (listOf(SETLIST, it) + segments.drop(2)).joinToString("/") },
                    (renamed ?: named)?.let { "$SETLIST/$it" },
                    SETLISTS,
                ).distinct()
            }

            else -> listOf(ROOT)
        }
    }

    /** The setlist a `setlist/{setlist}` address brings into sight, where [setlists] holds it. */
    fun setlistToRevealOf(path: String, setlists: List<Setlist>): String? {
        val segments = path.split('/').filter { it.isNotEmpty() }
        if (segments.size != 2 || segments[0] != SETLIST) return null
        return setlistFileName(decodePathSegment(segments[1]) ?: return null, setlists)
    }

    /** The address of the song [fileName], which opens its details screen. */
    fun songPathOf(fileName: String) = "$SONG/${songPathSegment(fileName)}"

    /** The address of the setlist [setlistFileName] read from its song [songFileName], or brought into sight without one. */
    fun setlistPathOf(setlistFileName: String, songFileName: String?) =
        "$SETLIST/${setlistPathSegment(setlistFileName)}" + songFileName?.let { "/${songPathSegment(it)}" }.orEmpty()

    /** The address of [destination], a top level screen: the settings' without a category. */
    fun pathOf(destination: CampfireDestination.TopLevel) = when (destination) {
        CampfireDestination.Songs -> SONGS
        CampfireDestination.Setlists -> SETLISTS
        CampfireDestination.Metronome -> METRONOME
        CampfireDestination.Backing -> BACKING
        CampfireDestination.Tuner -> TUNER
        CampfireDestination.Chords -> CHORDS
        CampfireDestination.Scales -> SCALES
        CampfireDestination.Settings -> SETTINGS
    }

    /**
     * What an app link's address asks for besides the place it opens, which [resolve] reads as the home screen: what the
     * songs screen's New button and its Paste from clipboard do, for the launcher shortcuts of the same names.
     */
    enum class LinkAction(val path: String) {
        NEW_SONG(NEW),
        PASTE_SONG(PASTE),
        ;

        companion object {

            /** The action [path] names, or null for an address that is a place alone. */
            fun of(path: String) = entries.firstOrNull { it.path == path.trim('/') }
        }
    }

    private fun songPathSegment(fileName: String) = encodePathSegment(fileName.removeSuffix(LibraryFiles.SONG_EXTENSION))

    private fun setlistPathSegment(fileName: String) = encodePathSegment(fileName.removeSuffix(LibraryFiles.SETLIST_EXTENSION))

    private fun setlistFileName(segment: String, setlists: List<Setlist>) =
        candidates(segment, LibraryFiles.SETLIST_EXTENSION).firstOrNull { name -> setlists.any { it.fileName == name } }

    private fun songFileName(segment: String, fileNames: Set<String>) = candidates(segment, LibraryFiles.SONG_EXTENSION).firstOrNull { it in fileNames }

    /**
     * The file names a decoded path segment may stand for: the one with the extension taken off it, or itself, each as it
     * is written before its composed form, since a widget placed on iOS by version 6.3.0 or older links to decomposed ones.
     */
    private fun candidates(segment: String, extension: String) = listOf(segment + extension, segment).flatMap { listOf(it, it.normalizedToNfc()) }

    private val SettingsCategory.pathSegment get() = name.lowercase()

    /**
     * The category a path segment names, where the addresses of ones since split into others or folded into one are still
     * in bookmarks: `songs`, how a song is read, is Song's, `preferences`, which held every page, General's, and
     * `sharing`, whose links are listed under the account they live in, Sync's.
     */
    private fun settingsCategoryOf(segment: String) = SettingsCategory.entries.firstOrNull { it.pathSegment == segment } ?: when (segment) {
        SONGS -> SettingsCategory.SONG
        PREFERENCES -> SettingsCategory.GENERAL
        SHARING -> SettingsCategory.SYNC
        else -> null
    }

    private const val ROOT = ""
    private const val SONGS = "songs"
    private const val PREFERENCES = "preferences"
    private const val SHARING = "sharing"
    private const val SEARCH = "search"
    private const val SETLISTS = "setlists"
    private const val METRONOME = "metronome"
    private const val BACKING = "backing"
    private const val TUNER = "tuner"
    private const val CHORDS = "chords"
    private const val SCALES = "scales"
    private const val SETTINGS = "settings"
    private const val SONG = "song"
    private const val SETLIST = "setlist"
    private const val EDIT = "edit"
    private const val IMPORT = "import"
    private const val NEW = "new"
    private const val PASTE = "paste"
}
