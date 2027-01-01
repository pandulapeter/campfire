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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Keeps what the song's backing plays in view on the editor's Visual pane while it plays, as song details does
 * (`BackingFollowEffect`): the grid section or the lyric line heard is brought onto the page as it starts. The reader
 * moving the page themselves (a drag, a fling, a wheel, a section held at an edge: any scroll of [scroll] but this one's
 * own) suspends it until another part is heard, the gestures only noticed, never taken; and nothing moves while a line
 * is typed into or a chord picked for it ([isLineHeld]), the line keeping its place under the caret or above the sheet.
 *
 * Every line played over a grid is followed, so they are all watched by one observer ([watchHeard]): Compose tells each
 * observer of every change of any state and copies the list of them for each one added, so that one a line would cost a
 * long song memory by the square of its length.
 */
@Stable
internal class VisualBackingFollow(
    private val scroll: SectionDragScroll,
    private val isLineHeld: () -> Boolean,
) {
    private var heard: Any? = null
    private var suspendedIn: Any? = null
    private var isMoving by mutableStateOf(false)
    private val followed = LinkedHashSet<FollowedPart>()

    /** Read with [followed], which is no state itself, so that a part added while it is heard is noticed. */
    private var followedChanges by mutableIntStateOf(0)

    fun add(part: FollowedPart) {
        followed += part
        followedChanges++
    }

    fun remove(part: FollowedPart) {
        followed -= part
        followedChanges++
    }

    /** Follows each part added as it starts to be heard. */
    suspend fun watchHeard() = coroutineScope {
        var heardBefore = emptySet<FollowedPart>()
        snapshotFlow {
            followedChanges
            followed.filterTo(mutableSetOf()) { it.isHeard() }
        }.collect { heardNow ->
            // Each on its own, since a move still settling must not hold back the part heard next.
            (heardNow - heardBefore).forEach { launch { follow(it.part, it.requester) } }
            heardBefore = heardNow
        }
    }

    /** Suspends following while the reader moves the page, until another part is heard. */
    suspend fun watchReader() = snapshotFlow { scroll.isScrolling && !isMoving }.filter { it }.collect {
        val part = heard ?: return@collect
        if (suspendedIn == null) println("Visual backing follow: suspended by the reader")
        suspendedIn = part
    }

    /** Brings what [requester] marks of the [part] heard into view, unless the reader or a line being edited holds the page. */
    private suspend fun follow(part: Any, requester: BringIntoViewRequester) {
        if (part != heard) {
            heard = part
            if (suspendedIn != null && suspendedIn != part) {
                println("Visual backing follow: resumed in another part")
                suspendedIn = null
            }
        }
        if (suspendedIn != null || isLineHeld() || scroll.isScrolling) return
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

/** A piece of the [part] followed, brought into view by [requester] as [isHeard] turns true. */
internal class FollowedPart(val part: Any, val requester: BringIntoViewRequester, val isHeard: () -> Boolean)

/** The [VisualBackingFollow] of the Visual pane's song, provided by `VisualSongHost`; none elsewhere. */
internal val LocalVisualBackingFollow = staticCompositionLocalOf<VisualBackingFollow?> { null }

/**
 * Brought into view by the pane's [VisualBackingFollow] each time [isHeard] turns true, as a piece of the [part] (a key
 * telling the parts apart: a lyric part's block, a grid section's place on the lane).
 */
@Composable
internal fun Modifier.followedWhileHeard(part: Any, isHeard: () -> Boolean): Modifier {
    val follow = LocalVisualBackingFollow.current ?: return this
    val currentIsHeard by rememberUpdatedState(isHeard)
    val followed = remember(part) { FollowedPart(part, BringIntoViewRequester()) { currentIsHeard() } }
    DisposableEffect(follow, followed) {
        follow.add(followed)
        onDispose { follow.remove(followed) }
    }
    return bringIntoViewRequester(followed.requester)
}
