/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.settings

import androidx.compose.animation.Crossfade
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.preferences.AudiencePreferencesPage
import com.pandulapeter.campfire.presentation.ui.screens.withoutTopInset
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.components.rememberRetainedScrollState
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.SettingsTab
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomePlaybackSection
import com.pandulapeter.campfire.presentation.ui.backing.BackingSection
import com.pandulapeter.campfire.presentation.ui.preferences.ChordsPreferencesPage
import com.pandulapeter.campfire.presentation.ui.preferences.GeneralPreferencesPage
import com.pandulapeter.campfire.presentation.ui.preferences.SongPreferencesPage
import com.pandulapeter.campfire.presentation.ui.settingsPage.AnimatedSettingsRow
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsPage
import com.pandulapeter.campfire.presentation.ui.settingsPage.PageWidthLayout
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * The settings of the app as its [SettingsTab]s. Once the screen is wider than the tab row's maximum width they are the entries
 * of a [SettingsCategoryPane] at the start of the screen with the selected page next to it, the way a list and its
 * detail sit side by side; anywhere narrower they are a row of tabs at the top with one page of a pager under each
 * (see [SettingsTabPager]), so that they stay in reach however far a page is scrolled. Either way there is no app bar
 * above them: the screen has nothing to put in one but its name, which the navigation bar or rail already says. Each
 * tab holds a section or two, laid out side by side where the room next to the pane, or the whole window, has room for
 * them (see [SettingsPage]).
 *
 * The tabs lie flat on the screen and never tint or lift as a page scrolls under them, a page scrolled under them
 * fading out into them instead.
 *
 * Every page is composed as the screen is rather than as it is first swiped to, and everything a section draws is a
 * state the view model already holds by then, so the first frame of a tab is the tab as it is rather than a guess that
 * the next frame corrects - and what does change afterwards (a sync run starting, the demo songs arriving) is animated
 * inside its section by [AnimatedSettingsRow].
 *
 * @param layout What the width the screen settles at decides: the layout and the number of columns.
 */
@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    holders: SettingsHolders,
    layout: PageWidthLayout,
    contentPadding: PaddingValues,
    urlOpener: (String) -> Unit,
) {
    val userPreferences by holders.userPreferences.collectAsStateWithLifecycle()
    // A tab that cannot work is left out, and an address that names it, or a tab whose feature is switched off while it
    // is open, opens the first tab.
    val tabs = settingsTabs(userPreferences = userPreferences, isAudienceScreenSupported = holders.audienceController.targets.collectAsStateWithLifecycle().value != null)
    LaunchedEffect(tabs) {
        snapshotFlow { holders.navigator.settingsTab }.collect { if (it !in tabs) holders.navigator.settingsTab = SettingsTab.HOME }
    }
    val scrollStates = SettingsTab.entries.map { rememberRetainedScrollState(holders.navigator.settingsSession.pages.getValue(it)) }
    val coroutineScope = rememberCoroutineScope()
    val scrollTabToTop = { tab: SettingsTab -> coroutineScope.launch { scrollStates[tab.ordinal].animateScrollTo(0) }; Unit }
    LaunchedEffect(holders, scrollStates) {
        // Latest rather than plain collect: a finger that touches the page while it scrolls takes the scroll over, and
        // the animation it interrupts ends in a CancellationException, which inside a plain collect would end the whole
        // collector, and every later press of the item with it, without a word. collectLatest runs each request in a
        // child of its own, so an interruption ends that request alone.
        // A tab scrolled down is first taken to its top, and only a tab already there goes on to the first tab.
        holders.navigator.scrollToTopRequests.collectLatest {
            if (it.destination == CampfireDestination.Settings) {
                val currentScrollState = scrollStates[holders.navigator.settingsTab.ordinal]
                if (currentScrollState.canScrollBackward) {
                    currentScrollState.animateScrollTo(0)
                } else if (holders.navigator.settingsTab != SettingsTab.HOME) {
                    holders.navigator.settingsTab = SettingsTab.HOME
                    scrollStates[SettingsTab.HOME.ordinal].animateScrollTo(0)
                }
            }
        }
    }
    // Claims the gesture rather than leaving it to the back stack's handler, which would preview the screen giving way to
    // the songs while the finger is still down and then only change the tab once it lifts. Registered whether or not
    // it is enabled, since a handler that comes and goes changes the order the dispatcher picks between handlers in.
    val backGesture = rememberNavigationEventState(currentInfo = NavigationEventInfo.None)
    NavigationBackHandler(
        state = backGesture,
        isBackEnabled = holders.navigator.isSettingsBackToHome,
        onBackCompleted = holders.navigator::navigateBack,
    )
    // How far a predictive back gesture towards the first tab has come, or null while there is none: both layouts preview
    // the step with it, so that the drag says what letting go will do, and the animation that follows a release picks
    // up from wherever the drag left the pages.
    val backProgress = remember(backGesture) {
        {
            (backGesture.transitionState as? NavigationEventTransitionState.InProgress)
                ?.takeIf { it.direction == NavigationEventTransitionState.TRANSITIONING_BACK }
                ?.latestEvent
                ?.progress
        }
    }
    val isImporting by holders.importController.isImporting.collectAsStateWithLifecycle()
    val isPerformanceModeEnabled by holders.preferencesController.isPerformanceModeEnabled.collectAsStateWithLifecycle()
    val isSyncWaitingForUser by holders.syncController.isWaitingForUser.collectAsStateWithLifecycle()
    val layoutDirection = LocalLayoutDirection.current
    val endPadding = contentPadding.calculateEndPadding(layoutDirection)
    val badgedTab = SettingsTab.LIBRARY.takeIf { isSyncWaitingForUser }
    // Both layouts are drawn through the fade while a window is resized across the line between them, and so are the
    // pages of the wide one as a category is picked: the pager slides where a finger is dragging it, and everything
    // else changes in place, which is a change of what is on screen rather than of where.
    val fadeSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    Crossfade(
        modifier = modifier.fillMaxSize(),
        targetState = layout.isWide,
        animationSpec = fadeSpec,
    ) { isWide ->
        if (isWide) {
            Row(modifier = Modifier.fillMaxSize()) {
                SettingsCategoryPane(
                    modifier = Modifier.padding(contentPadding.only(start = true, top = true)),
                    tabs = tabs,
                    selectedTab = holders.navigator.settingsTab,
                    badgedTab = badgedTab,
                    isKeyboard = userPreferences?.instrument == UserPreferences.Instrument.KEYBOARD,
                    onTabSelected = { if (it == holders.navigator.settingsTab) scrollTabToTop(it) else holders.navigator.settingsTab = it },
                )
                // Seekable, so that a back gesture can hold the fade to the first tab at the fraction the finger has
                // reached; letting go carries it on to the first tab, and a cancelled gesture fades back from there.
                val pageTransition = remember { SeekableTransitionState(holders.navigator.settingsTab) }
                LaunchedEffect(pageTransition) {
                    snapshotFlow { holders.navigator.settingsTab to backProgress() }.collectLatest { (tab, progress) ->
                        if (progress != null && tab != SettingsTab.HOME) {
                            pageTransition.seekTo(fraction = progress, targetState = SettingsTab.HOME)
                        } else {
                            pageTransition.animateTo(tab)
                        }
                    }
                }
                rememberTransition(pageTransition).Crossfade(
                    modifier = Modifier.weight(1f),
                    animationSpec = fadeSpec,
                ) { tab ->
                    SettingsTabContent(
                        holders = holders,
                        tab = tab,
                        scrollState = scrollStates[tab.ordinal],
                        contentPadding = contentPadding.only(top = true, bottom = true, extraEnd = endPadding),
                        isImporting = isImporting,
                        isPerformanceModeEnabled = isPerformanceModeEnabled,
                        userPreferences = userPreferences,
                        urlOpener = urlOpener,
                    )
                }
            }
        } else {
            SettingsTabPager(
                navigator = holders.navigator,
                tabs = tabs,
                badgedTab = badgedTab,
                contentPadding = contentPadding,
                backProgress = backProgress,
                onSelectedTabPressed = scrollTabToTop,
            ) { tab ->
                SettingsTabContent(
                    holders = holders,
                    tab = tab,
                    scrollState = scrollStates[tab.ordinal],
                    contentPadding = contentPadding.withoutTopInset(),
                    isImporting = isImporting,
                    isPerformanceModeEnabled = isPerformanceModeEnabled,
                    userPreferences = userPreferences,
                    urlOpener = urlOpener,
                )
            }
        }
    }
}

/** One [SettingsTabPage] with the sections of its [tab], each handed the parts of the view model it uses. */
@Composable
private fun SettingsTabContent(
    holders: SettingsHolders,
    tab: SettingsTab,
    scrollState: ScrollState,
    contentPadding: PaddingValues,
    isImporting: Boolean,
    isPerformanceModeEnabled: Boolean,
    userPreferences: UserPreferences?,
    urlOpener: (String) -> Unit,
) = SettingsTabPage(
    scrollState = scrollState,
    contentPadding = contentPadding,
    section = {
        when (tab) {
            SettingsTab.GENERAL -> GeneralPreferencesPage(
                userPreferences = userPreferences,
                preferencesController = holders.preferencesController,
                isPerformanceModeEnabled = isPerformanceModeEnabled,
                showDialog = holders.dialogHost::showDialog,
            )
            SettingsTab.SONG -> SongPreferencesPage(userPreferences = userPreferences, preferencesController = holders.preferencesController)
            SettingsTab.CHORDS -> ChordsPreferencesPage(
                userPreferences = userPreferences,
                preferencesController = holders.preferencesController,
                showDialog = holders.dialogHost::showDialog,
            )
            SettingsTab.METRONOME -> MetronomePlaybackSection(metronomeController = holders.metronomeController)
            SettingsTab.BACKING -> BackingSection(
                metronomeController = holders.metronomeController,
                tunerController = holders.tunerController,
                userPreferences = userPreferences,
                // Settings sets up every screen's backing, the songs' tabs and tunes included.
                areSongPartsShown = true,
            )
            SettingsTab.AUDIENCE -> AudiencePreferencesPage(userPreferences = userPreferences, preferencesController = holders.preferencesController)
            SettingsTab.LIBRARY -> {
                SyncSection(
                    syncController = holders.syncController,
                    preferencesController = holders.preferencesController,
                    showDialog = holders.dialogHost::showDialog,
                    onConnectSyncProvider = holders.connectSyncProvider,
                )
                LibrarySections(
                    firstRunController = holders.firstRunController,
                    showDialog = holders.dialogHost::showDialog,
                    onImportFiles = holders.importController::importFiles,
                    onExportLibrary = holders.exportLibrary,
                    librarySummary = holders.libraryState.librarySummary,
                    libraryPersistence = holders.preferencesController.libraryPersistence,
                    coverArtCacheSize = holders.coverArtSearchController.coverArtCacheSize,
                    recentlyDeleted = holders.recentlyDeletedController.items,
                    areSongsEnabled = userPreferences?.areSongsEnabled != false,
                    isImporting = isImporting,
                    isPerformanceModeEnabled = isPerformanceModeEnabled,
                ) {
                    SharingSections(
                        controller = holders.shareLinkController,
                        syncController = holders.syncController,
                        libraryState = holders.libraryState,
                        showDialog = holders.dialogHost::showDialog,
                        sendMessage = holders.messageSink::sendMessage,
                        selectedTab = { holders.navigator.settingsTab },
                        onConnectSyncProvider = holders.connectSyncProvider,
                    )
                }
            }
            SettingsTab.FEATURES -> FeaturesSections(
                preferencesController = holders.preferencesController,
                userPreferences = userPreferences,
                isAudienceScreenSupported = holders.audienceController.targets.collectAsStateWithLifecycle().value != null,
                isPageLoadingSupported = holders.pastedSongController.isPageLoadingSupported,
            )
            SettingsTab.ABOUT -> AboutSections(
                userPreferences = userPreferences,
                showDialog = holders.dialogHost::showDialog,
                onOnboardingClicked = holders.openOnboarding,
                onShareLink = holders.shareLink,
                urlOpener = urlOpener,
            )
        }
    },
)
