/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.audience

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import com.pandulapeter.campfire.presentation.ui.audience.AudienceFrame
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * What is on the audience screen while one page gives way to the next. A new page is a staged change, as every whole page
 * of the app's is: the old one is gone before the new one comes, so that no two lines are ever read through each other,
 * and both are quick, since the singers are already on the next line. Only a page whose words stay where they are, with
 * the chords coming or going over them, fades across.
 *
 * A song shown by the line moves on instead, for as long as the next one follows ([AudienceLinesSheet.leadsTo]).
 *
 * The [background] is no part of a page: it stays under the pages as they turn, and moves only between light and black.
 * Faded with its page, a light one would flash black at every turn.
 */
@Stable
internal class AudiencePageTurn {

    private var shown by mutableStateOf<AudienceSheet?>(null)
    private var leaving by mutableStateOf<AudienceSheet?>(null)
    private val shownAlpha = Animatable(0f)
    private val leavingAlpha = Animatable(0f)
    private var frame: AudienceFrame? = null
    private var screen: Size? = null
    private val lightness = Animatable(0f)

    /** The last page that was set, which stays known through a black screen, and its text size. */
    private var lastSet: Pair<AudienceFrame, Float>? = null

    /** The color under the pages. */
    val background get() = lerp(Color.Black, Color.White, lightness.value)

    /**
     * The text size the song of [frame] is set in on [screen] already, if it is. A mode has a size of its own, and so has a
     * page whose headings or title were switched on or off: whoever does that is making room for larger words, or taking
     * it, and is to see so.
     */
    fun textSizeFor(frame: AudienceFrame, screen: Size) = lastSet
        ?.takeIf { (last, _) -> this.screen == screen && last.songKey == frame.songKey && last.mode == frame.mode && last.view == frame.view && !last.hasOtherHeadingsThan(frame) }
        ?.second

    /**
     * Puts [page], made of [frame] for [screen], where the last one is. One for a screen that has just been connected or
     * has another size is there at once: that is a picture to be put right, not a page to be turned.
     */
    suspend fun show(frame: AudienceFrame?, page: AudienceSheet?, screen: Size) {
        val isAtOnce = this.screen != screen
        val isSamePage = frame != null && this.frame?.hasWordsOf(frame) == true
        val previous = shown
        if (!isAtOnce && page != null && previous?.isShowing(page) == true) {
            this.frame = frame
            stay(previous, page)
            return
        }
        this.frame = frame
        this.screen = screen
        if (frame != null && page != null) lastSet = frame to page.textSize
        val lightnessShown = if (frame?.isLight == true && page != null) 1f else 0f
        // A page still coming in when the next is asked for leaves from as far as it got.
        val previousAlpha = shownAlpha.value
        shownAlpha.snapTo(0f)
        leaving = previous
        leavingAlpha.snapTo(previousAlpha)
        shown = page
        if (isAtOnce) {
            leaving = null
            lightness.snapTo(lightnessShown)
            shownAlpha.snapTo(1f)
            return
        }
        coroutineScope {
            val isBlackout = page == null
            if (lightness.value != lightnessShown) {
                launch { lightness.animateTo(lightnessShown, tween(if (isSamePage) CROSSFADE_MILLISECONDS else BLACKOUT_MILLISECONDS, easing = LinearEasing)) }
            }
            if (isSamePage) {
                launch { leavingAlpha.animateTo(0f, tween(CROSSFADE_MILLISECONDS, easing = LinearEasing)) }
                shownAlpha.animateTo(1f, tween(CROSSFADE_MILLISECONDS, easing = LinearEasing))
            } else {
                if (previousAlpha > 0f) leavingAlpha.animateTo(0f, tween(if (isBlackout) BLACKOUT_MILLISECONDS else LEAVE_MILLISECONDS, easing = LinearEasing))
                if (!isBlackout) shownAlpha.animateTo(1f, tween(if (previous == null) BLACKOUT_MILLISECONDS else ARRIVE_MILLISECONDS, easing = FastOutSlowInEasing))
            }
        }
        leaving = null
    }

    /** Whether [page] is what is on the screen already, or where the lines on it move on to. */
    private fun AudienceSheet.isShowing(page: AudienceSheet) =
        this === page || this is AudienceLinesSheet && page is AudienceLinesSheet && song === page.song && leadsTo(page.sung)

    /** Moves [sheet] on to [page], finishing the turn that brought it, which the change of place has cut short. */
    private suspend fun stay(sheet: AudienceSheet, page: AudienceSheet) = coroutineScope {
        if (sheet is AudienceLinesSheet && page is AudienceLinesSheet) launch { sheet.moveTo(page.sung) }
        if (leavingAlpha.value > 0f) leavingAlpha.animateTo(0f, tween(LEAVE_MILLISECONDS, easing = LinearEasing))
        leaving = null
        launch { lightness.animateTo(if (frame?.isLight == true) 1f else 0f, tween(CROSSFADE_MILLISECONDS, easing = LinearEasing)) }
        shownAlpha.animateTo(1f, tween(ARRIVE_MILLISECONDS, easing = FastOutSlowInEasing))
    }

    fun DrawScope.draw() {
        leaving?.let { page -> if (leavingAlpha.value > 0f) with(page) { draw(leavingAlpha.value) } }
        shown?.let { page ->
            val alpha = shownAlpha.value
            if (alpha > 0f) translate(top = if (leaving == null || leavingAlpha.value > 0f) 0f else (1f - alpha) * size.height * RISE) { with(page) { draw(alpha) } }
        }
    }

    private companion object {
        const val LEAVE_MILLISECONDS = 110
        const val ARRIVE_MILLISECONDS = 210
        const val CROSSFADE_MILLISECONDS = 220
        const val BLACKOUT_MILLISECONDS = 320

        /** How far below its place a page comes in from, as a part of the screen's height. */
        const val RISE = 0.012f
    }
}

private val AudienceFrame.songKey get() = "$title\n$artist"

/** Whether the two are one page, whatever is over its words: nobody singing from it has lost their place. */
private fun AudienceFrame.hasWordsOf(other: AudienceFrame) = songKey == other.songKey && view == other.view && place == other.place && words == other.words

private fun AudienceFrame.hasOtherHeadingsThan(other: AudienceFrame) =
    hasWordsOf(other) && (isFirstPage != other.isFirstPage || sections.map { it.heading } != other.sections.map { it.heading })

private val AudienceFrame.words
    get() = sections.flatMap { section -> section.lines.filter { it.kind == AudienceFrame.LineKind.LYRICS }.map { it.text } }
