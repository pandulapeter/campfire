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
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.timingIndexOfSection
import com.pandulapeter.campfire.presentation.ui.songView.BackingHeardLine
import com.pandulapeter.campfire.presentation.ui.songView.GridBacking
import com.pandulapeter.campfire.presentation.ui.songView.SongTimingPicks
import com.pandulapeter.campfire.presentation.ui.songView.heardLine
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SongLyricsModel
import com.pandulapeter.campfire.presentation.ui.songView.pieceOf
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
 * the stretch the click follows: in pages the one the first played line on the screen it comes to rest on is under
 * ([timingIndexOf]), in one column ([isContinuous]) the one the line being played is in ([timingIndexAtReadingLine]), a
 * song scrolling by itself included, whose scroll is where the song is at every frame; or the one picked with a timing
 * line's button for as long as the screen holds it ([TimingPickState]). The opening's own line is no stretch: picked, it
 * hands null, the song's own tempo with its setlist or library override. While the song's [backing] is heard, its bar
 * heard ([heardTune] for a tune's) decides instead, whatever the screen shows.
 */
@Composable
internal fun rememberSongTimingPicks(
    model: SongLyricsModel,
    flingBehavior: RowSnapFlingBehavior,
    scrollState: ScrollState,
    isContinuous: Boolean,
    timings: SongPageTimings,
    backing: GridBacking?,
    heardTune: (() -> BackingHeardLine.Tune?)?,
): SongTimingPicks {
    val changes = remember(model.sections) { model.sections.filterIsInstance<RenderSection.Timing>().filterNot { it.isOpening } }
    val stretches = remember(changes) { changes.mapIndexed { index, timing -> timing.toSongTiming(index) } }
    // With the metronome off the changes are no lines of the page, and no click follows them, but the song still plays
    // by them, so a song scrolling by itself is paced by those instead.
    val paced = remember(model.sections, model.joinedTimings) {
        val shown = model.sections.mapIndexedNotNull { section, timing -> (timing as? RenderSection.Timing)?.takeUnless { it.isOpening }?.let { section to it } }
        (shown + model.joinedTimings.map { it.section to it.timing }).mapIndexed { index, (section, timing) -> section to timing.toSongTiming(index) }
    }
    val latestTimings by rememberUpdatedState(timings)
    LaunchedEffect(paced) { latestTimings.onStretchesChanged(paced) }
    val state = remember(stretches, isContinuous) { TimingPickState() }
    LaunchedEffect(state, flingBehavior, scrollState) {
        snapshotFlow {
            latestTimings.headedOffset()?.let { offset ->
                if (isContinuous) {
                    val index = timingIndexAtReadingLine(offset, flingBehavior.rows, flingBehavior.readingWindow, scrollState.viewportSize, scrollState.maxValue)
                    TimingReading(index = index, anchor = index)
                } else {
                    // The offset is only an anchor while a pick holds, so that a song nobody picked in is read once per
                    // change of what it follows rather than once per screen.
                    piecesOnScreen(offset, scrollState.viewportSize, flingBehavior.rows, flingBehavior.readingWindow)?.let { pieces ->
                        TimingReading(index = timingIndexOf(pieces, flingBehavior.rows.timingSections), anchor = if (state.isPicked) offset else UNPICKED)
                    }
                }
            }
        }
            .filterNotNull()
            .distinctUntilChanged()
            .collect(state::read)
    }
    LaunchedEffect(state, backing, heardTune, flingBehavior) {
        snapshotFlow {
            // A bar held by a pause is not heard: its timing lines can be picked again while it is paused.
            val isHeard = backing?.heardBeat()?.accompanimentBar != null && !backing.isHeld()
            val piece = if (isHeard) (backing.heardLine() ?: heardTune?.invoke())?.let(flingBehavior.rows::pieceOf) else null
            isHeard to piece?.let { timingIndexOfSection(it.section, flingBehavior.rows.timingSections) }
        }.collect { (isHeard, index) ->
            // A bar the page draws nowhere (a tune's bar of rests) is played under the change of the one before it.
            if (!isHeard || index != null) state.hear(index)
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { state.followed }.filterNotNull().collect { index -> latestTimings.onStretchChanged(stretches.getOrNull(index)) }
    }
    return remember(state, changes) {
        SongTimingPicks(
            followed = { state.followed ?: -1 },
            canPick = { !state.isHeard },
            onPick = { index ->
                println("Song details: tempo and time picked from a timing line")
                state.pick(index, anchor = if (isContinuous) null else latestTimings.headedOffset())
            },
            indexOf = { timing -> changes.indexOfFirst { it === timing } },
        )
    }
}

/** The anchor of a screen of a song read in pages while nothing is picked on it. */
private const val UNPICKED = Int.MIN_VALUE

/** The stretch after the [index]-th change of a song, as its line on the page reads it and as the click plays it. */
private fun RenderSection.Timing.toSongTiming(index: Int) = SongTiming(
    index = index,
    bpm = tempo?.toIntOrNull(),
    timeSignature = timeSignatureOf(time) ?: TimeSignature.COMMON_TIME,
)
