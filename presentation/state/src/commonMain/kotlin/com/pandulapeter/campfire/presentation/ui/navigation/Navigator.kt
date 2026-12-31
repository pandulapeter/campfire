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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.components.ScrollPosition
import com.pandulapeter.campfire.presentation.ui.components.SearchState
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.components.ToolSearch
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportReport
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistWithSongs
import com.pandulapeter.campfire.presentation.ui.state.SavedStateStore
import com.pandulapeter.campfire.presentation.ui.state.SavedStateStore.Companion.BACK_STACK_KEY
import com.pandulapeter.campfire.presentation.ui.state.SavedStateStore.Companion.ONBOARDING_STEP_KEY
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.Json

/**
 * Where the user is: the back stack, which every way of moving through the app changes, the settings category, the page
 * each song details screen is on, and the scroll positions the top level screens keep while they are away. What
 * else a change of the back stack does - stopping a click, ending the setlist reorder mode - is registered by the
 * owner as a listener, see [addOnBackStackChanged].
 *
 * @param userPreferences The preferences as the repository has read them, which may be ahead of the view model's.
 * @param hasUnsavedEditorText Whether the editor holds text that is not written yet, as of this moment.
 * @param unsavedChangesQuestion What a way back from the screen on top asks first, as its state says: the editor's
 *   unsaved changes question where it holds an edit not written yet, else null.
 * @param onTransitionEnded Called once a navigation transition has ended, see [setNavigationTransitionRunning].
 */
class Navigator(
    private val savedStateStore: SavedStateStore,
    private val dialogHost: DialogHost,
    private val songsSearch: () -> SearchState,
    private val setlistsSearch: () -> SearchState,
    importReportSearch: () -> SearchState,
    chordLibrary: () -> ToolSearch,
    scaleLibrary: () -> ToolSearch,
    private val onboardingSteps: () -> List<OnboardingStep>,
    private val topLevelDestinations: () -> List<CampfireDestination.TopLevel>,
    private val userPreferences: () -> UserPreferences?,
    private val hasUnsavedEditorText: () -> Boolean,
    private val unsavedChangesQuestion: (top: CampfireDestination?) -> DialogType?,
    private val isSetlistReordering: () -> Boolean,
    private val endSetlistReordering: () -> Unit,
    private val isSongSelecting: () -> Boolean,
    private val endSongSelection: () -> Unit,
    private val onTransitionEnded: () -> Unit,
) {
    /** Written into [savedStateStore] on every change, see [persistBackStack], and read back from it here. */
    val backStack: SnapshotStateList<CampfireDestination> = mutableStateListOf<CampfireDestination>().apply {
        // The import screen shows what an import running in this process is doing or did, and a preview the songs of an
        // import not written yet, so a new process has nothing to put on either and comes back on the screen under them.
        addAll(
            savedStateStore.restore<List<CampfireDestination>>(BACK_STACK_KEY)
                ?.filterNot { it == CampfireDestination.ImportReport || it is CampfireDestination.SongDetails && it.importPreview != null }
                ?.takeIf { it.isNotEmpty() }
                ?: listOf(CampfireDestination.Songs),
        )
    }

    /**
     * Bumped whenever the back stack changes while a navigation transition is still running. The UI puts it into
     * the metadata of every entry, which makes the new scene differ from the one the running transition started
     * from: Navigation 3 then retargets the running animation instead of taking its "predictive back cancelled"
     * path, which cannot handle an interrupted animation and leaves the UI stuck halfway.
     *
     * Not bumped by the pop that completes a predictive back gesture, although the transition it seeked is running
     * then: that path is the one Navigation 3 finishes such a gesture with, and only while the new scene is the very one
     * the gesture seeked towards. A different one starts a second animation towards a scene of the same key, whose
     * screens go from visible to visible - and whatever they animate on their own enter transition, the scrim of the
     * screen being returned to among them, stays where the gesture left it.
     */
    var navigationGeneration by mutableIntStateOf(0)
        private set

    var isNavigationTransitionRunning = false
        private set

    /**
     * Where each of these top level screens is scrolled to - the settings screen once per category, since each of its
     * pages scrolls on its own - kept here because a tab that is left is taken off the back stack and loses everything
     * it remembered with it, see [ScrollPosition].
     */
    val metronomeScrollPosition = ScrollPosition()
    val backingScrollPosition = ScrollPosition()
    val settingsSession = SettingsSession(savedStateStore)

    /**
     * Which category of the settings screen is open, or null while none is picked: a narrow window then shows the list of
     * them, a wide one [SettingsCategory.HOME] beside it (and never keeps that one as picked, so that Back has no step to
     * take that changes nothing). Kept here so that the sync consent can reach it. It is a state because the
     * web build's address names the category, and follows it.
     */
    var settingsCategory by settingsSession::category

    /**
     * The tool that was on screen last, which the chrome's Tools item opens again (see `toolsItemDestination`),
     * starting on the Metronome. It lasts for the session, as the scroll positions above.
     */
    var lastTool by mutableStateOf(backStack.lastTool() ?: CampfireDestination.Metronome)
        private set

    /**
     * The page the onboarding is on, kept here rather than in the screen so that every way back - the desktop's Escape
     * included, which [navigateBack] answers from outside the composition - steps back through the pages before it leaves
     * the screen ([isOnboardingBackToPreviousStep]). It is kept in [savedStateStore] with the back stack, so a process
     * the system ends behind the onboarding comes back on the page it was left on: on Android that is how the Dropbox page
     * shows how a consent answered after the browser outlived the app went. The answers are in the preferences already.
     */
    var onboardingStep by mutableStateOf(savedStateStore.restore<OnboardingStep>(ONBOARDING_STEP_KEY) ?: OnboardingStep.entries.first())
        private set

    /** Whether a way back out of the onboarding goes to its previous page rather than leaving it, see [onboardingStep]. */
    val isOnboardingBackToPreviousStep
        get() = backStack.lastOrNull() is CampfireDestination.Onboarding && previousOnboardingStep(onboardingStep, onboardingSteps()) != null

    /** Whether an unsaved text waits for an answer, which an editor opened by an address would hide, see `EditorReopening`. */
    var isEditorWithheld: () -> Boolean = { false }

    val playback = ScreenPlayback()
    val setlistJump = SetlistJump()
    val songFullscreen = SongFullscreen(backStack, isRefused = dialogHost.overlayState.isSongDrawnOn::value)

    /** Whether the onboarding is on its last page, or was left from it: closing it leaves [onboardingStep] as it was. */
    val isOnboardingOnLastStep get() = nextOnboardingStep(onboardingStep, onboardingSteps()) == null

    /**
     * Whether a way back out of the settings screen goes to where it starts rather than leaving it: a category picked is
     * a step taken from the list, so a Back from it is a step back to that before it is one back to the songs.
     */
    val isSettingsBackToStart
        get() = backStack.lastOrNull() == CampfireDestination.Settings && settingsCategory != null

    /**
     * The song each song details screen on the back stack has settled on, by [CampfireDestination.SongDetails.id]: the
     * pager is the screen's own, and its page is the one thing about where the user is that the destination does not
     * say. Reported by the screen, see [onSongDetailsPageSettled], and read by [navigationState].
     */
    private val songDetailsCurrentSongs = mutableStateMapOf<String, String>()

    /** The searches of the screens, as the keys that reach them from outside the composition see them. */
    val searches = ScreenSearches(
        top = { backStack.lastOrNull() },
        dialogHost = dialogHost,
        songsSearch = songsSearch,
        setlistsSearch = setlistsSearch,
        importReportSearch = importReportSearch,
        chordLibrary = chordLibrary,
        scaleLibrary = scaleLibrary,
        isSetlistReordering = isSetlistReordering,
    )

    /** Emitted when the item of the top level screen that is already open is pressed, see [ScrollToTopRequest]. */
    private val _scrollToTopRequests = MutableSharedFlow<ScrollToTopRequest>(extraBufferCapacity = 1)
    val scrollToTopRequests = _scrollToTopRequests.asSharedFlow()

    /** The UI's report of [isNavigationTransitionRunning] whenever it changes, see [navigationGeneration]. */
    fun setNavigationTransitionRunning(isRunning: Boolean) {
        val hasTransitionEnded = isNavigationTransitionRunning && !isRunning
        isNavigationTransitionRunning = isRunning
        if (hasTransitionEnded) onTransitionEnded()
    }

    /** Changes the back stack, then tells every listener what was on top before and what the stack is now, in order. */
    fun updateBackStack(
        isPredictiveBackCompleted: Boolean = false,
        update: SnapshotStateList<CampfireDestination>.() -> Unit,
    ) {
        if (isNavigationTransitionRunning && !isPredictiveBackCompleted) navigationGeneration++
        val previousTop = backStack.lastOrNull()
        backStack.update()
        backStack.songDetailsIds().let { ids -> songDetailsCurrentSongs.keys.retainAll(ids) }
        backStack.lastTool()?.let { lastTool = it }
        backStackListeners.forEach { it(previousTop, backStack) }
        persistBackStack()
    }

    private val backStackListeners = mutableListOf<(previousTop: CampfireDestination?, stack: List<CampfireDestination>) -> Unit>()

    /** Called after every change to [backStack], in the order the listeners were added, before it is saved. */
    fun addOnBackStackChanged(listener: (previousTop: CampfireDestination?, stack: List<CampfireDestination>) -> Unit) {
        backStackListeners += listener
    }

    /**
     * Called after every change to [backStack]. The state Navigation 3 saves for each entry (the editor's text, a
     * scroll position) is saved with the Activity regardless, but it is only ever handed back to an entry with the
     * same content key, so a stack that restarted on the Songs screen would leave all of it behind unclaimed.
     *
     * A stack whose JSON would not fit [MAX_SAVED_BACK_STACK_LENGTH] is saved only up to the screen that makes it too
     * long - in practice a song opened from a setlist of thousands, which names every one of them. A restored process
     * then comes back one screen short, which beats one that crashes as it is sent to the background: the saved state
     * crosses to the system in a single transaction of at most a megabyte.
     */
    private fun persistBackStack() {
        val stack = backStack.toList()
        // The stack is a few screens deep at most, so encoding it once per screen is nothing, and the first one fits
        // in every case but the pathological one.
        savedStateStore.persistJson(
            BACK_STACK_KEY,
            (stack.size downTo 1).asSequence()
                .map { Json.encodeToString<List<CampfireDestination>>(stack.subList(0, it)) }
                .firstOrNull { it.length <= MAX_SAVED_BACK_STACK_LENGTH }
                ?: Json.encodeToString<List<CampfireDestination>>(listOf(CampfireDestination.Songs)),
        )
    }

    /** Reported by the song details screen whenever its pager comes to rest, see [songDetailsCurrentSongs]. */
    fun onSongDetailsPageSettled(destination: CampfireDestination.SongDetails, songFileName: String) {
        if (backStack.any { it is CampfireDestination.SongDetails && it.id == destination.id }) {
            songDetailsCurrentSongs[destination.id] = songFileName
        }
    }

    /**
     * Rewrites every screen open on the song file [from] to name [to] instead, in place: an entry is rewritten rather
     * than popped (see `followingSongRename`), and its pager stays on the song, so this goes past [updateBackStack] -
     * nothing has been navigated, and no listener may take it for a navigation. Saved at once, like any other change.
     */
    fun followSongRename(from: String, to: String) {
        backStack.replaceEach { it.followingSongRename(from = from, to = to) }
        songDetailsCurrentSongs.entries.filter { it.value == from }.forEach { songDetailsCurrentSongs[it.key] = to }
        persistBackStack()
    }

    /** [followSongRename] for the setlist the songs were opened from. */
    fun followSetlistRename(from: String, to: String) = backStack.replaceEach { it.followingSetlistRename(from = from, to = to) }.also { persistBackStack() }

    /** See [followNewSongCreated]; past [updateBackStack], as [followSongRename] is, since nothing has been navigated. */
    fun followNewSongCreated(fileName: String) {
        if (backStack.followNewSongCreated(fileName)) persistBackStack()
    }

    /** The file name of the song the given details screen is showing, which is where it was opened until it is paged. */
    fun currentSongFileName(destination: CampfireDestination.SongDetails) =
        songDetailsCurrentSongs[destination.id] ?: destination.songFileNames.getOrNull(destination.initialIndex) ?: destination.songFileNames.firstOrNull()

    /** Whether the screen on top is a details screen showing the song file [fileName], see [songEditorEntries]. */
    fun isSongShownOnTop(fileName: String) = (backStack.lastOrNull() as? CampfireDestination.SongDetails)?.let(::currentSongFileName) == fileName

    /**
     * Where the user is right now, see [NavigationState]. Its snapshot states can be observed with snapshotFlow, and the
     * two searches, which are flows, have to be combined in by whoever observes it.
     */
    val navigationState: NavigationState
        get() = NavigationState(
            backStack = backStack.map { destination ->
                if (destination is CampfireDestination.SongDetails) {
                    destination.copy(initialIndex = destination.songFileNames.indexOf(currentSongFileName(destination)).takeIf { it >= 0 } ?: destination.initialIndex)
                } else {
                    destination
                }
            },
            isSongsSearchOpen = songsSearch().isOpen.value,
            isSetlistsSearchOpen = setlistsSearch().isOpen.value,
            settingsCategory = settingsCategory,
        )

    /**
     * Takes the user to [state] in one step, which is how the web build follows an address it was opened on or the
     * browser's Forward button. Refused, returning false, while the editor holds unsaved text: only the editor's own ways
     * out, which ask first, may take that off the screen. A search it opens is reopened on the text its field still holds,
     * since this steps back to a place rather than asks anything new. A screen of a feature switched off is cut off with
     * everything above it ([withoutDisabledFeatures]), as is an editor while [isEditorWithheld], so an address naming one opens
     * what is under it, and the browser's address is then written over with that.
     */
    fun restoreNavigationState(state: NavigationState): Boolean {
        if (hasUnsavedEditorText()) return false
        // The repository's own state, which the launch has waited for: the view model's copy may not have caught up yet.
        val allowedState = state.withoutDisabledFeatures(FeatureSwitches.of(userPreferences())).let { if (isEditorWithheld()) it.withoutEditor() else it }
        settingsCategory = allowedState.settingsCategory
        listOf(songsSearch() to allowedState.isSongsSearchOpen, setlistsSearch() to allowedState.isSetlistsSearchOpen).forEach { (search, isOpen) ->
            if (isOpen != search.isOpen.value) if (isOpen) search.reopen() else search.close()
        }
        if (backStack.toList() != allowedState.backStack) {
            updateBackStack {
                clear()
                addAll(allowedState.backStack)
            }
        }
        return true
    }

    /**
     * Rebuilds the stack around a top level screen, over the home screen ([CampfireDestination.TopLevel.home]) unless it
     * is that one. Refused while an editor on the stack holds unsaved text: the
     * navigation chrome that calls this is hidden over the editor, and nothing else may take that text off the screen
     * without asking, see [navigateBack]. Refused too for a screen whose feature is switched off: its item stays on
     * screen, and tappable, for as long as it takes to shrink away.
     *
     * @param destinationWhenAtTop Where a press of the open screen's item goes once that screen is at its top, see
     *   [ScrollToTopRequest].
     */
    fun selectTopLevelDestination(
        destination: CampfireDestination.TopLevel,
        destinationWhenAtTop: CampfireDestination.TopLevel? = null,
    ) {
        if (destination !in topLevelDestinations()) return
        if (backStack.lastOrNull() == destination) {
            // Pressing the item of the screen that is already open takes that screen back to its resting state.
            if (destination != CampfireDestination.Settings) searches.currentSearch?.close()
            _scrollToTopRequests.tryEmit(ScrollToTopRequest(destination, destinationWhenAtTop?.takeIf { it != destination }))
            return
        }
        if (isUnsavedEditorOpen(backStack, hasUnsavedEditorText)) return
        val home = topLevelDestinations().first()
        updateBackStack {
            clear()
            add(home)
            if (destination != home) {
                add(destination)
            }
        }
    }

    /**
     * Puts the home screen [features] leave at the bottom of the stack and takes out the main screens switched off, called
     * whenever the switches change: in Settings and the onboarding, or on another device, under an open song or editor, which
     * both stay ([keepingOpenSongs]). What changes is where Back goes: with the songs switched off it goes to the first main
     * screen left rather than to a screen that is no longer there.
     */
    fun followFeatureSwitches(features: FeatureSwitches) {
        val rooted = backStack.keepingOpenSongs(features)
        if (rooted != backStack.toList()) {
            updateBackStack {
                clear()
                addAll(rooted)
            }
        }
    }

    fun openSong(song: Song) = openSongDetails(
        CampfireDestination.SongDetails(songFileNames = listOf(song.fileName), setlistFileName = null, initialIndex = 0)
    )

    /**
     * The pager can only page through the songs that are actually there, so the index is taken from those rather
     * than from the position of the row in the setlist, which also counts the entries whose file is missing.
     */
    fun openSongInSetlist(setlistWithSongs: SetlistWithSongs, song: Song) = openSongDetails(
        CampfireDestination.SongDetails(
            songFileNames = setlistWithSongs.songs.map { it.fileName },
            setlistFileName = setlistWithSongs.setlist.fileName,
            initialIndex = setlistWithSongs.songs.indexOfFirst { it.fileName == song.fileName }.coerceAtLeast(0),
        )
    )

    /** Refused while the songs are switched off, which an import's snackbar or screen can still offer to open one in. */
    private fun openSongDetails(destination: CampfireDestination.SongDetails) {
        if (backStack.lastOrNull() !is CampfireDestination.SongDetails && isEnabled(destination)) {
            updateBackStack { add(destination) }
        }
    }

    /**
     * Where a file opened with the app lands. It is put on top of whatever is on screen, so that Back returns there,
     * except over a song that is already open, which it takes the place of rather than stacking a second pager on: not
     * over the preview of an import, whose only screen that is, so that closing it would drop the import.
     * An editor is covered like any other screen as long as everything in it is saved, and Back returns to it. One
     * holding unsaved text is left alone, as [selectTopLevelDestination] leaves it: the song's arrival is announced all
     * the same, and the unsaved changes question is only ever asked of an editor on top, so the text would be one
     * closed window away from being lost without it. Nothing is opened while the songs are switched off.
     */
    fun openImportedSong(fileName: String) {
        if (isUnsavedEditorOpen(backStack, hasUnsavedEditorText)) return
        val songFileNames = listOf(fileName)
        val destination = CampfireDestination.SongDetails(songFileNames = songFileNames, setlistFileName = null, initialIndex = 0)
        if (!isEnabled(destination)) return
        val current = backStack.lastOrNull()
        if (current is CampfireDestination.SongDetails && current.setlistFileName == null && current.songFileNames == songFileNames) return
        updateBackStack {
            if (current is CampfireDestination.SongDetails && current.importPreview == null) removeAt(lastIndex)
            add(destination)
        }
    }

    /**
     * A song of the import screen's list, opened in a pager over the songs of the group it was listed in, so that what an
     * import brought can be read through one after the other and Back returns to the list.
     */
    fun openReportedSong(songFileNames: List<String>, index: Int) {
        val (pages, initialIndex) = reportedSongPages(songFileNames, index)
        openSongDetails(CampfireDestination.SongDetails(songFileNames = pages, setlistFileName = null, initialIndex = initialIndex))
    }

    /**
     * Puts the onboarding over whatever is on screen, on [step]. Refused over an onboarding that is already open,
     * which a second tap on the settings screen's row during the push would otherwise stack a second one on.
     */
    fun openOnboarding(isOpenedFromSettings: Boolean, step: OnboardingStep = OnboardingStep.entries.first()) {
        if (backStack.any { it is CampfireDestination.Onboarding }) return
        isOnboardingFinishCelebrated = false
        showOnboardingStep(step)
        updateBackStack { add(CampfireDestination.Onboarding(isOpenedFromSettings = isOpenedFromSettings)) }
    }

    /**
     * Moves the onboarding on to its next page, or finishes it, celebrated, on its last one. [screenAfter] is the screen
     * of an import that waits behind the onboarding (a first run opened from a link or a file): it takes the onboarding's
     * place in the same back stack change, so that it is what the celebration zooms in. Pushed a frame later, it would
     * interrupt the zoom with a slide.
     */
    fun showNextOnboardingStep(screenAfter: CampfireDestination?) {
        if (backStack.lastOrNull() !is CampfireDestination.Onboarding) return
        val next = nextOnboardingStep(onboardingStep, onboardingSteps())
        if (next != null) return showOnboardingStep(next)
        isOnboardingFinishCelebrated = true
        updateBackStack {
            removeAll { it is CampfireDestination.Onboarding }
            screenAfter?.let(::add)
        }
    }

    /**
     * Whether the onboarding was left by finishing it (Start playing, or Done from Settings) rather than by Skip, Close,
     * or a back: the transition reads it to zoom the onboarding away instead of sliding it off, and
     * `OnboardingCelebration` to send its embers up, clearing it once they have burnt out so that nothing replays them.
     */
    var isOnboardingFinishCelebrated by mutableStateOf(false)

    /** Moves the onboarding to [step] where it is the screen on top, and does nothing otherwise. */
    fun showOnboardingStepIfOpen(step: OnboardingStep) {
        if (backStack.lastOrNull() is CampfireDestination.Onboarding) showOnboardingStep(step)
    }

    private fun showOnboardingStep(step: OnboardingStep) {
        onboardingStep = step
        savedStateStore.persist(ONBOARDING_STEP_KEY, step)
    }

    /** Takes the onboarding off the stack, which slides the screen under it back in. */
    fun closeOnboarding() {
        if (backStack.none { it is CampfireDestination.Onboarding }) return
        updateBackStack { removeAll { it is CampfireDestination.Onboarding } }
    }

    /**
     * Every way out of a screen ends up here - the app bar's button, the system's back gesture and the desktop window's
     * Escape key - which is why this is where the editor's unsaved changes are caught: nothing the user made is thrown away
     * without being asked about it first, and why a settings category goes back to the list of them before the
     * screen is left ([isSettingsBackToStart]), why what plays on the screen is stopped first, and then [songFullscreen] left.
     *
     * @param isPredictiveBackCompleted Whether this is the pop a predictive back gesture ends in, see [navigationGeneration].
     * @param isClosing Whether this is a Close button, which means to leave: what plays stops on the way, not instead.
     */
    fun navigateBack(isPredictiveBackCompleted: Boolean = false, isClosing: Boolean = false) {
        // An open search is closed by the field's own handler, so a step that would close it goes on to the screen.
        val step = escapeStepOf(
            isReordering = isSetlistReordering(),
            isSearchOpen = songsSearch().isOpen.value,
            isSelecting = isSongSelecting(),
            stackSize = backStack.size,
            // The songs screen's own back handler resets the filters, and the desktop's Escape, before a back gets here.
            isFilterShown = false,
        )
        when (step) {
            EscapeStep.END_REORDERING -> return endSetlistReordering()
            EscapeStep.END_SELECTION -> return endSongSelection()
            EscapeStep.CLOSE_SEARCH, EscapeStep.GO_BACK, EscapeStep.CLEAR_FILTERS, EscapeStep.EXIT -> Unit
        }
        if (playback.isPlaying) playback.stop().also { if (!isClosing) return }
        if (songFullscreen.leave() && !isClosing) return
        val question = unsavedChangesQuestion(backStack.lastOrNull())
        when {
            question != null -> dialogHost.showDialog(question)
            isSettingsBackToStart -> settingsCategory = null
            isOnboardingBackToPreviousStep -> previousOnboardingStep(onboardingStep, onboardingSteps())?.let { showOnboardingStep(it) }
            else -> popBackStack(isPredictiveBackCompleted)
        }
    }

    fun popBackStack(isPredictiveBackCompleted: Boolean = false) {
        if (backStack.size > 1) updateBackStack(isPredictiveBackCompleted = isPredictiveBackCompleted) { removeAt(lastIndex) }
    }

    private fun isEnabled(destination: CampfireDestination) = CampfireDestination.isEnabled(destination, FeatureSwitches.of(userPreferences()))

    private companion object {
        const val MAX_SAVED_BACK_STACK_LENGTH = 100_000 // Characters of JSON, about 200 KB as the UTF-16 a Bundle writes.
    }
}
