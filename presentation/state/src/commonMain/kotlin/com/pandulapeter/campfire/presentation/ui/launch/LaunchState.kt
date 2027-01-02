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

import androidx.compose.runtime.snapshotFlow
import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.domain.api.library.ScreenData
import com.pandulapeter.campfire.presentation.ui.navigation.BrowserRoutes
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.NavigationState
import com.pandulapeter.campfire.presentation.ui.state.SongNames
import com.pandulapeter.campfire.presentation.ui.state.setlists.ListedSetlists
import com.pandulapeter.campfire.presentation.ui.state.songs.SongGroups
import com.pandulapeter.campfire.presentation.ui.state.asState
import com.pandulapeter.campfire.presentation.ui.state.isReadOnlyInEffect
import com.pandulapeter.campfire.presentation.ui.state.setlistsSpeltAsLibrary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.launch

/**
 * What the launch screen waits for before it goes, and the place an address asked the app to open on.
 *
 * @param songGroups The song list as the songs screen shows it, see [hasLibraryToShow].
 * @param listedSetlists The setlists as the setlists screen shows them, see [hasLibraryToShow].
 * @param isDemoLibraryPending See `FirstRunController.isDemoLibraryPending`.
 * @param isEditorDraftRecoveryPending Whether a draft a previous run left is still being reopened.
 * @param editorDraftRecovery Completed with whether the editor was reopened on a stored draft.
 * @param navigationState See `Navigator.navigationState`.
 * @param restoreNavigationState See `Navigator.restoreNavigationState`.
 * @param onReopened Called once [reopenOnLaunch] has opened a place again, which the player did not turn to.
 */
class LaunchState(
    private val scope: CoroutineScope,
    private val screenData: StateFlow<DataState<ScreenData>>,
    songGroups: StateFlow<SongGroups>,
    listedSetlists: StateFlow<ListedSetlists>,
    private val isDemoLibraryPending: StateFlow<Boolean>,
    isEditorDraftRecoveryPending: StateFlow<Boolean>,
    private val editorDraftRecovery: Deferred<Boolean>,
    private val userPreferencesState: StateFlow<DataState<UserPreferences>>,
    private val backStack: List<CampfireDestination>,
    private val navigationState: () -> NavigationState,
    private val restoreNavigationState: (NavigationState) -> Boolean,
    private val onReopened: () -> Unit,
) {

    /**
     * True while a place the app was asked to open on is waiting for the library to be read, see [navigateOnLaunch].
     * The launch screen waits for it too ([hasLibraryToShow]), so that the app is uncovered on the screen it was
     * asked for rather than on the song list, a moment before that screen slides in over it.
     */
    private val _isLaunchNavigationPending = MutableStateFlow(false)
    val isLaunchNavigationPending: StateFlow<Boolean> = _isLaunchNavigationPending.asStateFlow()

    private var hasNavigatedOnLaunch = false

    /** Whether the app was opened for something, which the song it was closed on gives way to, see [reopenOnLaunch]. */
    internal var isOpenedForSomething = false
        private set

    /**
     * Called with the files, the text, or the shared link the app is handed, and the answer to a consent page. An address or an
     * app link says so by being followed.
     */
    fun onOpenedForSomething() {
        isOpenedForSomething = true
    }

    /**
     * False for as long as the song list would have nothing on it but a loading indicator, which is what the launch
     * screen stays up in place of. Either the read has put songs together - the first batch of one that publishes as
     * it goes counts, so a slow read still fills the list in front of the user rather than behind the launch screen -
     * or it has finished with none, which is an answer to show as much as a library is. On the one run where a
     * library that has finished empty is about to be filled anyway ([isDemoLibraryPending]), neither is true yet, and
     * neither is it while the screen the app was asked to open on is still being looked for ([isLaunchNavigationPending]),
     * nor while a draft a previous run left is being reopened ([isEditorDraftRecoveryPending]).
     *
     * The two lists are asked as well as the read, since each is put together from the read off the main thread and
     * lands a few frames after it: uncovered in between, the songs screen would open on its loading placeholder,
     * without the New button, which then makes its room in the bar and moves the pill aside as the list arrives, and
     * the setlists screen would show its loading placeholder for those frames. Neither list holds
     * a slow read back by more than its first batch, unless the random picks are to lead the songs list: the songs as
     * soon as some are listed, the setlists as soon as the read has found none yet or they are listed. The picks are
     * drawn only from the whole library ([SongGroups.areRandomPicksAwaited]), and uncovered before it is read, the list
     * would have them land above its first section and push it down. That wait is taken only while the songs list is
     * on top, since a screen restored or pushed over it hides the list anyway; [backStack] is read in a snapshot flow
     * so that a screen pushed over the list during the read lets the launch screen go at once, not at the next batch.
     *
     * Latched like `PreferencesController.arePreferencesLoaded`: a rescan reads the library again and says so, and none
     * of that is a reason to put the launch screen back up over an app the user is already using.
     */
    val hasLibraryToShow = combine(
        combine(
            screenData,
            songGroups,
            listedSetlists,
            snapshotFlow { backStack.lastOrNull() == CampfireDestination.Songs },
        ) { state, songGroups, listedSetlists, isSongsOnTop ->
            (state !is DataState.Loading || state.data?.songs?.isNotEmpty() == true) &&
                (songGroups.isLibraryRead || (songGroups.groups.isNotEmpty() && !(songGroups.areRandomPicksAwaited && isSongsOnTop))) &&
                (listedSetlists.isLibraryRead || listedSetlists.setlists.isNotEmpty() || state.data?.setlists.isNullOrEmpty())
        },
        isDemoLibraryPending,
        _isLaunchNavigationPending,
        isEditorDraftRecoveryPending,
    ) { areListsBuilt, isDemoLibraryPending, isLaunchNavigationPending, isEditorDraftRecoveryPending ->
        !isDemoLibraryPending && !isLaunchNavigationPending && !isEditorDraftRecoveryPending && areListsBuilt
    }
        .runningFold(false) { hasHadSomethingToShow, hasSomethingToShow -> hasHadSomethingToShow || hasSomethingToShow }
        .asState(scope, false)

    /**
     * Whether the launch screen has already been taken away once. A plain flag rather than a state, since it is only
     * read as the root composition starts: Android recreates its activity, and with it the whole composition, on the
     * configuration changes it does not handle itself (the language and the dark mode, see the manifest) and when the
     * system reclaims it, and a composition that started from nothing would put the launch screen back over an app the
     * user is already using. Worse, it would hold the new activity's first frame back until that screen had faded,
     * which is a frozen window and a few hundred milliseconds of lost taps on every recreation. A process that is
     * started again gets a new view model, which is the start the launch screen is for.
     */
    var hasShownApp = false
        set(value) {
            field = value
            if (value) _isAppOnScreen.value = true
        }

    /**
     * [hasShownApp] as something to wait for, which What's new does, see `FirstRunController.showWhatsNewOnVersionChange`, and as
     * something to watch, which the store's update check does, see `rememberAppUpdateController`.
     */
    private val _isAppOnScreen = MutableStateFlow(false)
    val isAppOnScreen: StateFlow<Boolean> = _isAppOnScreen.asStateFlow()

    /**
     * Opens the app on the place [resolve] picks from the library, once the library has been read - the web build's
     * address, which can name a song or a setlist that only the library can say is still there. The launch screen is
     * held until then, see [isLaunchNavigationPending]. Only the first call counts, since only one start up can be
     * answered, and the answer is only taken while the app is still where every start opens: coming back from a
     * consent page opens Settings or the onboarding on its own, and that is the screen the user is waiting for.
     * [resolve] is told whether read only mode is in effect as the preferences were read rather than as
     * `PreferencesController.isPerformanceModeEnabled` says, since that state may not have caught up with the read yet,
     * and the mode decides whether an editor may be opened at all.
     *
     * Called by the shell while it is first composed, which is before the read it waits for can possibly have ended:
     * that read resumes on the main thread, and the composition is holding it.
     */
    fun navigateOnLaunch(resolve: (songs: List<Song>, setlists: List<Setlist>, isPerformanceModeEnabled: Boolean) -> NavigationState?) {
        if (hasNavigatedOnLaunch) return
        hasNavigatedOnLaunch = true
        isOpenedForSomething = true
        _isLaunchNavigationPending.value = true
        scope.launch {
            try {
                navigate(resolve)
            } finally {
                _isLaunchNavigationPending.value = false
            }
        }
    }

    /**
     * Opens the app on the address [takePath] answers, that of the song it was closed on ([SongReopening]), or on what is left
     * of it, holding the launch screen as [navigateOnLaunch] does. Gives way to whatever else a start opens on: a stack
     * restored, an onboarding, a draft, what the app was opened for, and a dialog ([isNothingInFront]). What has already come
     * is not made to wait for the library.
     */
    fun reopenOnLaunch(takePath: suspend () -> String?, isNothingInFront: () -> Boolean) {
        fun isOpenedForNothingElse() = !isOpenedForSomething && isNothingInFront() && backStack.size == 1
        _isLaunchNavigationPending.value = true
        scope.launch {
            try {
                val path = takePath()?.takeIf { isOpenedForNothingElse() } ?: return@launch
                val destination = awaitDestination { songs, setlists, isPerformanceModeEnabled ->
                    (listOf(path) + BrowserRoutes.fallbackPathsOf(path = path, renamedSetlists = emptyMap())).firstNotNullOfOrNull {
                        BrowserRoutes.resolve(path = it, songs = songs, setlists = setlists, current = navigationState(), isPerformanceModeEnabled = isPerformanceModeEnabled)
                    }
                }
                val isReopened = destination != null && isOpenedForNothingElse() && restoreNavigationState(destination)
                if (isReopened) onReopened()
                println(if (isReopened) "Opened where the app was closed" else "Not opened where the app was closed")
            } finally {
                // Else whatever took the launch over lets the launch screen go.
                if (!hasNavigatedOnLaunch) _isLaunchNavigationPending.value = false
            }
        }
    }

    /**
     * Opens the place [resolve] picks for an app link (`AppLinks`), and answers why not where it did not ([LinkRefusal]).
     * One that started the app holds the launch screen as [navigateOnLaunch] does, unless an address already did; any
     * replaces whatever stack the app is on, as a browser's typed address does, a stack restored after the process was
     * killed included, since the link is what the user has just asked for. Refused over a first run's onboarding and over
     * what leaving would lose: what [loss] answers ([linkLossOf]) and the editor's unsaved text
     * (`Navigator.restoreNavigationState`).
     */
    suspend fun navigateToLink(
        loss: () -> LinkRefusal? = { null },
        resolve: suspend (songs: List<Song>, setlists: List<Setlist>, isPerformanceModeEnabled: Boolean) -> NavigationState?,
    ): LinkRefusal? {
        isOpenedForSomething = true
        val isLaunch = !hasShownApp && !hasNavigatedOnLaunch
        if (isLaunch) {
            hasNavigatedOnLaunch = true
            _isLaunchNavigationPending.value = true
        }
        return try {
            val destination = awaitDestination(resolve)
            when {
                backStack.any { it is CampfireDestination.Onboarding && !it.isOpenedFromSettings } -> LinkRefusal.ONBOARDING
                destination == null -> LinkRefusal.NOWHERE
                else -> loss() ?: LinkRefusal.UNSAVED_EDITOR_TEXT.takeUnless { restoreNavigationState(destination) }
            }
        } finally {
            if (isLaunch) _isLaunchNavigationPending.value = false
        }
    }

    /** Waits for the library and opens what [resolve] picks from it, only from the launch's home screen alone. */
    private suspend fun navigate(resolve: suspend (songs: List<Song>, setlists: List<Setlist>, isPerformanceModeEnabled: Boolean) -> NavigationState?): Boolean {
        val destination = awaitDestination(resolve)
        // Its home screen alone, whichever that is: the Songs switch may move it while the launch is waiting.
        return destination != null && backStack.size == 1 && restoreNavigationState(destination)
    }

    /** What [resolve] picks once the library has been read and a draft reopened on launch is on screen. */
    private suspend fun awaitDestination(resolve: suspend (songs: List<Song>, setlists: List<Setlist>, isPerformanceModeEnabled: Boolean) -> NavigationState?): NavigationState? {
        val state = combine(screenData, isDemoLibraryPending) { state, isDemoLibraryPending -> state.takeUnless { isDemoLibraryPending } }
            .first { it != null && it !is DataState.Loading }
            ?.data
        val isPerformanceModeEnabled = userPreferencesState.first { it !is DataState.Loading }.data.isReadOnlyInEffect
        // The songs named as the library names them, as `LibraryState.knownSetlists` has them, which may not have caught up with the read yet.
        val setlists = setlistsSpeltAsLibrary(setlists = state?.listedSetlists.orEmpty(), names = SongNames(state?.unfilteredSongs.orEmpty()))
        val destination = resolve(state?.run { unfilteredSongs + followedSongs }.orEmpty(), setlists, isPerformanceModeEnabled)
        // A draft reopened on launch is unsaved text on screen, which an address does not get to replace.
        editorDraftRecovery.await()
        return destination
    }
}
