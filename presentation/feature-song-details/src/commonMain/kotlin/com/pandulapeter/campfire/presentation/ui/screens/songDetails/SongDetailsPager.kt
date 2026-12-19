/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import com.pandulapeter.campfire.presentation.ui.screens.songDetails.autoScroll.AutoScrollControls
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.SongDockState
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.stepOnTap
import com.pandulapeter.campfire.presentation.ui.songView.LocalBoldLyrics
import com.pandulapeter.campfire.presentation.ui.songView.LocalChordChangeLines
import com.pandulapeter.campfire.presentation.ui.songView.model.ChordDiagrams
import com.pandulapeter.campfire.presentation.ui.songView.model.SongLyricsModelCache
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.fontScale.FontScaleController
import com.pandulapeter.campfire.presentation.ui.playing.PlayingOverrides
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore
import com.pandulapeter.campfire.presentation.ui.components.DelayedLoadingIndicator
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.metronome.SongTiming
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination

/**
 * The songs of the song details screen and the step buttons drawn over them, which are drawn over the pager rather
 * than over each page, so there is one pair of them that stays where it is while the songs slide past under it. A
 * composable of its own for the same reason as [SongDetailsAppBar]; the current page's scroll and stepper are read from
 * [SongDetailsSteps.current] where they are used, since the screen keeps them in state that only the reads here and in
 * its keys should follow.
 *
 * A song laid out in one column that scrolls by itself ([SongDetailsSteps.isContinuous]) has no step buttons and no dots: their column
 * holds the controls of the scroll instead ([AutoScrollControls]). Songs turned a column at a time have them in a row
 * along the bottom instead ([StepControls]). Their last is the song's backing's play and stop wherever the song has one
 * ([SongBackingButton]), the halo behind the songs inviting the reader to it ([songBackingInvitation]).
 */
@Composable
internal fun SongDetailsPager(
    modifier: Modifier,
    contentPadding: PaddingValues,
    songTextStore: SongTextStore,
    lyricsModels: SongLyricsModelCache,
    overrides: PlayingOverrides,
    preferencesController: PreferencesController,
    fontScaleController: FontScaleController,
    songRenderer: SongRenderer,
    dialogHost: DialogHost,
    destination: CampfireDestination.SongDetails,
    importPreview: ImportPreviewState?,
    pageKey: (Song) -> String,
    songs: List<Song>,
    pagerState: PagerState,
    dock: SongDockState,
    songTimings: SnapshotStateMap<String, SongTiming>,
    isReadOnly: Boolean,
    chordSpelling: UserPreferences.ChordSpelling,
    shouldShowChords: Boolean,
    isMetronomeEnabled: Boolean,
    canPage: Boolean,
    settledWidth: Dp,
    pageContentPadding: PaddingValues,
    chordDiagrams: ChordDiagrams?,
    isViewportSettled: () -> Boolean,
    steps: SongDetailsSteps,
    invitation: SongBackingInvitation = rememberSongBackingInvitation(),
) = if (songs.isEmpty()) {
    // The library has not been read yet (or the screen is on its way out, see SongDetailsScreen, or a preview's import
    // is being written under an activity created again), so there is nothing to page through; a pager with no pages
    // would leave the screen blank under an app bar with no title in it.
    Box(modifier = modifier.padding(contentPadding), contentAlignment = Alignment.Center) { DelayedLoadingIndicator() }
} else Box(
    modifier = modifier
        .songBackingInvitation(invitation = invitation, dock = dock, preferencesController = preferencesController)
        .stepOnTap(
            pagerState = pagerState,
            isMovingFreely = {
                steps.current.scrollState?.isScrollInProgress == true && steps.current.stepper?.isStepping != true ||
                    pagerState.isScrollInProgress && !steps.pageStepper.isStepping
            },
            isStepping = { steps.current.stepper?.isStepping == true },
            stepOrigin = { steps.current.stepper?.origin },
            stepsAcross = { steps.current.stepper?.takeIf { it.isAcross }?.readsLeftwards },
            onStep = { direction, from -> if (direction < 0) steps.stepBack(from) else steps.stepForward(from) },
        ),
) {
    val layoutDirection = LocalLayoutDirection.current
    val pagePadding = pageContentPadding.only(start = true, end = true, bottom = true, extraTop = PAGE_TOP_PADDING_UNDER_APP_BAR)
    val userPreferences = preferencesController.userPreferences.collectAsStateWithLifecycle().value
    CompositionLocalProvider(LocalChordChangeLines provides (userPreferences?.areChordChangeLinesShown == true), LocalBoldLyrics provides (userPreferences?.areLyricsBold == true)) {
        SongPages(
            songTextStore = songTextStore,
            lyricsModels = lyricsModels,
            overrides = overrides,
            preferencesController = preferencesController,
            fontScaleController = fontScaleController,
            songRenderer = songRenderer,
            dialogHost = dialogHost,
            destination = destination,
            importPreview = importPreview,
            pageKey = pageKey,
            songs = songs,
            pagerState = pagerState,
            pageScrollStates = steps.pageScrollStates,
            dock = dock,
            songTimings = songTimings,
            isReadOnly = isReadOnly,
            chordSpelling = chordSpelling,
            shouldShowChords = shouldShowChords,
            isMetronomeEnabled = isMetronomeEnabled,
            canPage = canPage,
            settledWidth = settledWidth,
            pageContentPadding = pagePadding,
            chordDiagrams = chordDiagrams,
            isViewportSettled = isViewportSettled,
            onCurrentPage = steps::onCurrentPage,
        )
    }
    val controlsPadding = stepControlsPadding(pagePadding, layoutDirection)
    val coroutineScope = rememberCoroutineScope()
    val backing = dock.backing
    val backingFileName = dock.songKey
    val hasBackingButton = dock.rows.hasBackingButton && backing != null && backingFileName != null
    StepControls(
        isNudging = steps.isContinuous,
        isRow = !steps.isContinuous && userPreferences?.pageTurn == PageTurn.COLUMN,
        stepper = steps.current.stepper,
        isSongScrollable = steps.isSongScrollable,
        canStepBackInSong = steps.canStepBackInSong,
        canStepForwardInSong = steps.canStepForwardInSong,
        hasPreviousSong = steps.hasPreviousSongToStepTo,
        hasNextSong = steps.hasNextSongToStepTo,
        contentPadding = controlsPadding,
        onStepBack = { steps.stepBack(null) },
        onStepForward = { steps.stepForward(null) },
        onBackToTop = { coroutineScope.scrollBackToTop(steps.current.scrollState, "a long press on the step back button") },
        hasBackingButton = hasBackingButton,
        backingButton = {
            if (backing != null && backingFileName != null) {
                SongBackingButton(
                    isVisible = hasBackingButton,
                    backing = backing,
                    fileName = backingFileName,
                    onPressed = preferencesController::rememberSongBackingPlayed,
                    onCentered = { invitation.buttonCenter = it },
                )
            }
        },
    )
    AutoScrollControls(
        isVisible = steps.isContinuous && steps.isSongScrollable,
        autoScrolling = steps.autoScrolling,
        contentPadding = controlsPadding,
        hasBackingButton = hasBackingButton,
    )
}
