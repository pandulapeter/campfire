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

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.autoScroll.AutoScrollCover
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.autoScroll.SongAutoScroller
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.autoScroll.SongAutoScrolling
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.autoScroll.SongBackStop
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.autoScroll.rememberSongAutoScrolling
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.PageStepper
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.SongStepper
import com.pandulapeter.campfire.presentation.ui.songBacking.SongBackingControls
import com.pandulapeter.campfire.presentation.ui.state.rememberShownSongLayout
import kotlinx.coroutines.CoroutineScope

/**
 * How the song details screen steps through its songs: the step buttons, the keys that press them, a tap on the song,
 * and the setlist's pager row, all driving the same [stepBack] and [stepForward]. [current] is the page being read, which
 * hands up its scroll and its stepper.
 */
internal data class SongDetailsSteps(
    val coroutineScope: CoroutineScope,
    val pageStepper: PageStepper,
    val current: CurrentSongPage,
    val pageScrollStates: SnapshotStateMap<Int, ScrollState>,
    val hasPreviousSongToStepTo: Boolean,
    val hasNextSongToStepTo: Boolean,
    val isContinuous: Boolean,
    val autoScrolling: SongAutoScrolling,
    val isSongScrollable: Boolean,
    val canStepBackInSong: Boolean,
    val canStepForwardInSong: Boolean,
    val nextSongConfirmation: NextSongConfirmation,
    val backingStart: BackingStartHolder,
    val stepActions: SongStepActions,
    val stepBack: (from: Int?) -> Unit,
    val stepForward: (from: Int?) -> Unit,
) {
    /** Whether the song scrolls by itself or could be started doing so, which Space then plays and stops ([spaceActionOf]). */
    val isAutoScrollTaking get() = isContinuous && (autoScrolling.isPlaying || autoScrolling.scroller?.canPlay == true)

    /** Stops the [backing] of the song [fileName], and takes the page back to the song's start. */
    fun stopBacking(backing: SongBackingControls, fileName: String) {
        backing.playback.stop(fileName)
        // One stopped as it started takes the page back to where it was instead.
        if (!backingStart.isJustStarted) coroutineScope.scrollBackToTop(current.scrollState, "the backing's stop button")
    }

    /** Takes the scroll, the stepper, and the self-scrolling of the page that has become the current one. */
    fun onCurrentPage(scrollState: ScrollState, stepper: SongStepper, autoScroller: SongAutoScroller) {
        current.scrollState = scrollState
        current.stepper = stepper
        autoScrolling.scroller = autoScroller
    }
}

/** The scroll and the stepper of the page being read, which it hands up as it becomes the current one. */
internal class CurrentSongPage {
    // The arrow keys scroll the song the reader is looking at, and the pages each scroll on their own, so the one
    // that is current hands its state up here for them to drive.
    var scrollState by mutableStateOf<ScrollState?>(null)

    // The step buttons, and the keys that press them, step between the sections or the rows of the song being read, for
    // the same reason.
    var stepper by mutableStateOf<SongStepper?>(null)
}

/**
 * The [SongDetailsSteps] of a pager ([pagerState]) through [songs], each composed page's stepper in [steppers], the one
 * on screen being [currentSong]; [cover] is what covers the screen, which a song scrolling by itself stops or pauses
 * under, and [isSetlist] whether the songs are a setlist's (outside an import preview), where, as the Preferences say, a
 * step past a song's end waits for a second press and a song scrolling by itself plays on into the next one; [backing]
 * plays a song's backing on the screen, which takes the scrolling by itself away while it does; [isHeldToSong] whether a
 * step stays in the song, as while it is drawn on; [backStop] what the first step back stops with it.
 */
@Composable
internal fun rememberSongDetailsSteps(
    pagerState: PagerState,
    steppers: Map<Int, SongStepper>,
    songs: List<Song>,
    currentSong: Song?,
    userPreferences: UserPreferences?,
    cover: AutoScrollCover,
    writeSpeed: (songFileName: String, speed: Int) -> Unit,
    isSetlist: Boolean,
    backing: SongBackingControls?,
    isHeldToSong: Boolean,
    backStop: SongBackStop,
): SongDetailsSteps {
    val canPage = songs.size > 1
    val coroutineScope = rememberCoroutineScope()
    val pageStepper = remember(pagerState, coroutineScope) { PageStepper(pagerState, coroutineScope) }
    val current = remember { CurrentSongPage() }
    val currentPageStepper = current.stepper
    // The scroll of every page that is composed, the ones beside the current page included, which the songs' one scroll
    // sideways goes on from one to the next.
    val pageScrollStates = remember { mutableStateMapOf<Int, ScrollState>() }
    // The steps go on to the song beside this one at either end of it, worked out from the page being headed for like the
    // pager bar's buttons. Both are decided again at the time of the press.
    val hasPreviousSongToStepTo = canPage && !isHeldToSong && pagerState.targetPage > 0
    val hasNextSongToStepTo = canPage && !isHeldToSong && pagerState.targetPage < songs.lastIndex
    // A song in one column scrolls by itself, and the step buttons, their keys, and a tap only nudge it there.
    val isContinuous = rememberShownSongLayout(userPreferences) == SongLayout.CONTINUOUS
    val autoScrolling = rememberSongAutoScrolling(
        userPreferences = userPreferences,
        cover = cover,
        currentPage = pagerState.currentPage,
        settledPage = { pagerState.settledPage },
        lastPage = songs.lastIndex,
        isContinuous = isContinuous,
        isPlayedThroughSetlist = isSetlist && userPreferences?.shouldAutoScrollThroughSetlist != false,
        songFileName = currentSong?.fileName,
        isBackingPlaying = backing?.playback?.song?.collectAsStateWithLifecycle()?.value != null,
        backStop = backStop,
        writeSpeed = writeSpeed,
    )
    // Whether the song needs its step and play buttons at all: one that fits the screen goes without them, while one that
    // scrolls keeps them, disabled at its ends, so that reaching an end moves nothing. A scroll no lyrics have been laid
    // out in yet says it goes on forever. One read whole scrolls for the frames the dock takes to grow, laid out for where
    // it comes to rest. Derived, since the extent changes on every frame of a pinch.
    val isSongScrollable by remember(current) { derivedStateOf { (current.scrollState?.maxValue ?: 0) in 1..<Int.MAX_VALUE && current.stepper?.layout?.rows?.isReadWhole != true } }
    val canStepBackInSong = if (isContinuous) autoScrolling.scroller?.canNudge(-1) == true else currentPageStepper?.canStepBack == true
    val canStepForwardInSong = if (isContinuous) autoScrolling.scroller?.canNudge(1) == true else currentPageStepper?.canStepForward == true
    val nextSongConfirmation = rememberNextSongConfirmation(
        isAsked = isSetlist && userPreferences?.shouldConfirmNextSong != false,
        targetPage = pagerState.targetPage,
        canStepForwardInSong = canStepForwardInSong,
    )
    val stepActions = SongStepActions(
        coroutineScope = coroutineScope,
        pagerState = pagerState,
        pageStepper = pageStepper,
        steppers = steppers,
        stepper = currentPageStepper,
        continuousScrolling = autoScrolling.takeIf { isContinuous },
        lastPage = songs.lastIndex,
        isHeldToSong = isHeldToSong,
        nextSongConfirmation = nextSongConfirmation,
    )
    return SongDetailsSteps(
        coroutineScope = coroutineScope,
        pageStepper = pageStepper,
        current = current,
        pageScrollStates = pageScrollStates,
        hasPreviousSongToStepTo = hasPreviousSongToStepTo,
        hasNextSongToStepTo = hasNextSongToStepTo,
        isContinuous = isContinuous,
        autoScrolling = autoScrolling,
        isSongScrollable = isSongScrollable,
        canStepBackInSong = canStepBackInSong,
        canStepForwardInSong = canStepForwardInSong,
        nextSongConfirmation = nextSongConfirmation,
        backingStart = rememberBackingStartHolder(backing, current.scrollState),
        stepActions = stepActions,
        stepBack = rememberLatestStep(stepActions) { from -> stepBack(from) },
        stepForward = rememberLatestStep(stepActions) { from -> stepForward(from) },
    )
}
