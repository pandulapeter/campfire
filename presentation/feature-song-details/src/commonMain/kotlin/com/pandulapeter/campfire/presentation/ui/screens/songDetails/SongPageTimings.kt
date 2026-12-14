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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateMap
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.mapper.timeSignatureOf
import com.pandulapeter.campfire.presentation.ui.metronome.SongTiming
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.autoScroll.SongAutoScroller
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.RowSnapFlingBehavior
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.SongStepper
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.piecesOnScreen
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.timingIndexOf
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.timingIndexAtReadingLine
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SongLyricsModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull

/**
 * How a page follows its song's changes of tempo and time signature: [headedOffset] is where the reader is headed in the
 * song ([SongStepper.headedOffset]), [onStretchChanged] is told the stretch of the song that is in whenever it changes,
 * null for its opening (the screen being headed for, rather than the one a finger is still dragging past, is what the
 * click follows), and [onStretchesChanged] every stretch the song has with the section it starts at, in order, which a
 * song scrolling by itself is paced by, whether its changes are lines of the page or not.
 */
internal class SongPageTimings(
    val headedOffset: () -> Int?,
    val onStretchChanged: (SongTiming?) -> Unit,
    val onStretchesChanged: (List<Pair<Int, SongTiming>>) -> Unit,
)

/**
 * The [SongPageTimings] of [song]'s page: the stretch it is in kept in [songTimings] for the click and the tempo chip
 * until the page leaves, and its stretches handed to [autoScroller] with the song's own pace at [bpm], which it keeps
 * to until its reader sets one.
 */
@Composable
internal fun rememberSongPageTimings(
    song: Song,
    bpm: Int,
    songTimings: SnapshotStateMap<String, SongTiming>,
    stepper: SongStepper,
    autoScroller: SongAutoScroller,
): SongPageTimings {
    DisposableEffect(song.fileName) { onDispose { songTimings.remove(song.fileName) } }
    SideEffect {
        autoScroller.pace = SongAutoScroller.OwnPace(
            duration = song.duration,
            bpm = bpm,
            beatsPerBar = (timeSignatureOf(song.time) ?: TimeSignature.COMMON_TIME).beats,
        )
    }
    return remember(song.fileName, songTimings, stepper, autoScroller) {
        SongPageTimings(
            headedOffset = { stepper.headedOffset },
            onStretchChanged = { timing -> if (timing == null) songTimings.remove(song.fileName) else songTimings[song.fileName] = timing },
            onStretchesChanged = { autoScroller.timings = it },
        )
    }
}

/**
 * Hands [timings] the stretches of [model], the ones it is laid out without included, and, each time it is another one,
 * the stretch the page is headed for: in pages the one most of the lines on the screen it comes to rest on are under
 * ([timingIndexOf]), in one column ([isContinuous]) the one the line being played is in
 * ([timingIndexAtReadingLine]), a song scrolling by itself included, whose scroll is where the song is at every frame.
 */
@Composable
internal fun SongTimingEffect(
    model: SongLyricsModel,
    flingBehavior: RowSnapFlingBehavior,
    scrollState: ScrollState,
    isContinuous: Boolean,
    timings: SongPageTimings,
) {
    val stretches = remember(model.sections) {
        model.sections.filterIsInstance<RenderSection.Timing>().mapIndexed { index, timing -> timing.toSongTiming(index) }
    }
    // With the metronome off the changes are no lines of the page, and no click follows them, but the song still plays
    // by them, so a song scrolling by itself is paced by those instead.
    val paced = remember(model.sections, model.joinedTimings) {
        val shown = model.sections.mapIndexedNotNull { section, timing -> (timing as? RenderSection.Timing)?.let { section to it } }
        (shown + model.joinedTimings.map { it.section to it.timing }).mapIndexed { index, (section, timing) -> section to timing.toSongTiming(index) }
    }
    val latestTimings by rememberUpdatedState(timings)
    LaunchedEffect(paced) { latestTimings.onStretchesChanged(paced) }
    LaunchedEffect(stretches, flingBehavior, scrollState, isContinuous) {
        snapshotFlow {
            latestTimings.headedOffset()?.let { offset ->
                if (isContinuous) {
                    timingIndexAtReadingLine(offset, flingBehavior.rows, flingBehavior.readingWindow, scrollState.viewportSize, scrollState.maxValue)
                } else {
                    piecesOnScreen(offset, scrollState.viewportSize, flingBehavior.rows, flingBehavior.readingWindow)
                        ?.let { pieces -> timingIndexOf(pieces, flingBehavior.rows.timingSections) }
                }
            }
        }
            .filterNotNull()
            .distinctUntilChanged()
            .collect { index -> latestTimings.onStretchChanged(stretches.getOrNull(index)) }
    }
}

/** The stretch after the [index]-th change of a song, as its line on the page reads it and as the click plays it. */
private fun RenderSection.Timing.toSongTiming(index: Int) = SongTiming(
    index = index,
    bpm = tempo?.toIntOrNull(),
    timeSignature = timeSignatureOf(time) ?: TimeSignature.COMMON_TIME,
)
