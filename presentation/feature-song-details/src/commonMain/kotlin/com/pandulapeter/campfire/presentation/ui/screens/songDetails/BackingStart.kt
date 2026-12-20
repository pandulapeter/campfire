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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.pandulapeter.campfire.presentation.ui.songBacking.SongBackingControls
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Where the reader was in the song as its backing started from [firstBar] (null until a bar says so): a start stopped
 * within its first [JUST_STARTED_BARS] bars, its count-in included, was a press by mistake, and gives them their place
 * back, which the page following the backing left. One heard for longer was meant, and its stop is the song's end.
 */
internal class BackingStart(
    val scrollState: ScrollState?,
    private var firstBar: Int?,
) {
    val scroll = scrollState?.value ?: 0

    var isJustStarted = true
        private set

    /** The loop's [bar] is heard. */
    fun heard(bar: Int) {
        val first = firstBar ?: bar.also { firstBar = it }
        if (bar !in first until first + JUST_STARTED_BARS) isJustStarted = false
    }
}

/** Holds the [BackingStart] of the song whose backing plays or is paused, see [rememberBackingStartHolder]. */
internal class BackingStartHolder {
    var start: BackingStart? = null

    /** Whether a stop now takes the reader back to where they were rather than to the song's start. */
    val isJustStarted get() = start?.isJustStarted == true
}

/**
 * Takes the reader of the page scrolled by [currentScrollState] back to where they were when the backing of [backing]
 * started, however it is stopped (its stop, a chip, Escape), while it has only [just started][BackingStart]. A pause
 * and its resume are one start. Nothing for a tab looping alone, which the page does not follow, nor for a page turned
 * away from.
 */
@Composable
internal fun rememberBackingStartHolder(backing: SongBackingControls?, currentScrollState: ScrollState?): BackingStartHolder {
    val holder = remember(backing) { BackingStartHolder() }
    val scrollState = rememberUpdatedState(currentScrollState)
    if (backing != null) {
        LaunchedEffect(backing, holder) {
            launch { backing.player.heardBeat.collect { beat -> beat?.accompanimentBar?.let { holder.start?.heard(it) } } }
            combine(backing.playback.song, backing.playback.held) { song, held -> song ?: held?.fileName }.distinctUntilChanged().collect { fileName ->
                val start = holder.start
                holder.start = null
                if (fileName != null && backing.playback.tab.value == null) {
                    holder.start = BackingStart(scrollState = scrollState.value, firstBar = backing.playback.pending.value?.section?.firstBar)
                } else if (fileName == null && start?.isJustStarted == true && start.scrollState != null && start.scrollState === scrollState.value && start.scroll != start.scrollState.value) {
                    println("Song backing stopped as it started: the page taken back to where it was")
                    launch { start.scrollState.animateScrollTo(start.scroll) }
                }
            }
        }
    }
    return holder
}

/** A few seconds of music at any tempo: long enough to hear that a press was a mistake and to find the stop. */
internal const val JUST_STARTED_BARS = 4
