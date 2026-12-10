/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first

/**
 * Keeps what the song's backing plays in view on the editor's Visual pane while it plays, as song details does
 * (`BackingFollowEffect`): the grid section or the lyric line heard is brought onto the page as it starts. The reader
 * moving the page themselves (a drag, a fling, a wheel, a section held at an edge: any scroll of [scroll] but this one's
 * own) suspends it until another part is heard, the gestures only noticed, never taken; and nothing moves while a line
 * is typed into ([isTyping]), the field keeping its place under the caret.
 */
@Stable
internal class VisualBackingFollow(
    private val scroll: SectionDragScroll,
    private val isTyping: () -> Boolean,
) {
    private var heard: Any? = null
    private var suspendedIn: Any? = null
    private var isMoving by mutableStateOf(false)

    /** Suspends following while the reader moves the page, until another part is heard. */
    suspend fun watchReader() = snapshotFlow { scroll.isScrolling && !isMoving }.filter { it }.collect {
        val part = heard ?: return@collect
        if (suspendedIn == null) println("Visual backing follow: suspended by the reader")
        suspendedIn = part
    }

    /** Brings what [requester] marks of the [part] heard into view, unless the reader or the typing holds the page. */
    suspend fun follow(part: Any, requester: BringIntoViewRequester) {
        if (part != heard) {
            heard = part
            if (suspendedIn != null && suspendedIn != part) {
                println("Visual backing follow: resumed in another part")
                suspendedIn = null
            }
        }
        if (suspendedIn != null || isTyping() || scroll.isScrolling) return
        isMoving = true
        try {
            requester.bringIntoView()
            // Until the page has settled, so that the end of this move is not taken for the reader's.
            snapshotFlow { scroll.isScrolling }.first { !it }
        } finally {
            isMoving = false
        }
    }
}

/** The [VisualBackingFollow] of the Visual pane's song, provided by `VisualSongHost`; none elsewhere. */
internal val LocalVisualBackingFollow = staticCompositionLocalOf<VisualBackingFollow?> { null }

/**
 * Brought into view by the pane's [VisualBackingFollow] each time [isHeard] turns true, as a piece of the [part] (a key
 * telling the parts apart: a lyric part's block, a grid section's place on the lane).
 */
@Composable
internal fun Modifier.followedWhileHeard(part: Any, isHeard: () -> Boolean): Modifier {
    val follow = LocalVisualBackingFollow.current ?: return this
    val requester = remember { BringIntoViewRequester() }
    val currentIsHeard by rememberUpdatedState(isHeard)
    LaunchedEffect(follow, part, requester) {
        snapshotFlow { currentIsHeard() }.filter { it }.collect { follow.follow(part, requester) }
    }
    return bringIntoViewRequester(requester)
}
