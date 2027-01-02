/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.SongDockState
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.drawing.LocalSongDrawingMode
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.drawing.SongDrawingMode
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.drawing.SongDrawingSurface
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.stepOnTap
import com.pandulapeter.campfire.presentation.ui.songView.LocalBoldLyrics
import com.pandulapeter.campfire.presentation.ui.songView.LocalChordChangeLines
import com.pandulapeter.campfire.presentation.ui.songView.LocalChordDistance
import com.pandulapeter.campfire.presentation.ui.songView.LocalChordBackgrounds
import com.pandulapeter.campfire.presentation.ui.songView.LocalChordsInline
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.fullscreen.LocalSongFullscreenStage
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.fullscreen.laidOutForRest
import com.pandulapeter.campfire.presentation.ui.songView.model.ChordDiagrams
import com.pandulapeter.campfire.presentation.ui.songView.model.SongLyricsModelCache
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import com.pandulapeter.campfire.data.model.preferences.ChordDistance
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
 * along the bottom instead ([StepControls]). Their last is the song's backing's play and pause wherever the song has one
 * ([SongBackingButton]), its stop beyond the step button beside it while it plays or is paused ([SongBackingStopButton]), the halo behind the songs inviting the reader to it ([songBackingInvitation]).
 */
@Composable
internal fun SongDetailsPager(
    modifier: Modifier,
    contentPadding: PaddingValues,
    songTextStore: SongTextStore,
    songTexts: Map<String, String>,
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
    restContentPadding: PaddingValues?,
    chordDiagrams: ChordDiagrams?,
    isViewportSettled: () -> Boolean,
    onBackingOffered: (Song) -> Unit,
    steps: SongDetailsSteps,
    invitation: SongBackingInvitation = rememberSongBackingInvitation(),
    drawingMode: SongDrawingMode? = LocalSongDrawingMode.current,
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
            onStep = { direction, from ->
                // A dot drawn while a step still moves the page would otherwise be taken for a tap.
                if (drawingMode?.active == null) if (direction < 0) steps.stepBack(from) else steps.stepForward(from)
            },
        ),
) {
    val layoutDirection = LocalLayoutDirection.current
    val pagePadding = pageContentPadding.underAppBar()
    val userPreferences = preferencesController.userPreferences.collectAsStateWithLifecycle().value
    CompositionLocalProvider(
        LocalChordChangeLines provides (userPreferences?.areChordChangeLinesShown == true),
        LocalChordsInline provides (userPreferences?.areChordsShownInline == true),
        LocalChordBackgrounds provides (userPreferences?.areChordsEnabled != false && userPreferences?.areChordBackgroundsShown == true),
        LocalChordDistance provides ChordDistance.emsOf(userPreferences?.chordDistance ?: 0),
        LocalBoldLyrics provides (userPreferences?.areLyricsBold == true),
    ) {
        // Only the pages: the controls over them stand in the room there is now, and glide with its edges as they come and go.
        SongDrawingSurface(modifier = Modifier.laidOutForRest(LocalSongFullscreenStage.current), fontScale = { fontScaleController.fontScale }) {
            SongPages(
                songTextStore = songTextStore,
                songTexts = songTexts,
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
                pageContentPadding = restContentPadding?.underAppBar() ?: pagePadding, uncoveredInset = pagePadding.calculateBottomPadding(),
                chordDiagrams = chordDiagrams,
                isViewportSettled = isViewportSettled,
                onBackingOffered = onBackingOffered,
                onCurrentPage = steps::onCurrentPage,
            )
        }
    }
    val controlsPadding = stepControlsPadding(pagePadding, layoutDirection)
    SongControlsOverPages(
        songs = songs,
        steps = steps,
        dock = dock,
        isRow = !steps.isContinuous && userPreferences?.pageTurn == PageTurn.COLUMN,
        contentPadding = controlsPadding,
        invitation = invitation,
        preferencesController = preferencesController,
        isDrawing = drawingMode?.active != null,
    )
}

private fun PaddingValues.underAppBar() = only(start = true, end = true, bottom = true, extraTop = PAGE_TOP_PADDING_UNDER_APP_BAR)
