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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import com.pandulapeter.campfire.presentation.ui.audience.AudienceFrame
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * What is on the audience screen while one page gives way to the next. A new page is a staged change, as every whole page
 * of the app's is: the old one is gone before the new one comes, so that no two lines are ever read through each other,
 * and both are quick, since the singers are already on the next line. Only a page whose words stay where they are, with
 * the chords coming or going over them, fades across.
 */
@Stable
internal class AudiencePageTurn {

    private var shown by mutableStateOf<PreparedAudiencePage?>(null)
    private var leaving by mutableStateOf<PreparedAudiencePage?>(null)
    private val shownAlpha = Animatable(0f)
    private val leavingAlpha = Animatable(0f)
    private var frame: AudienceFrame? = null
    private var screen: Size? = null
    private var lastTextSize: Triple<String, String, Float>? = null

    /** The text size the song of [frame] is set in on [screen] already, if it is. A mode has a size of its own. */
    fun textSizeFor(frame: AudienceFrame, screen: Size) = lastTextSize?.takeIf { this.screen == screen && it.first == frame.songKey && it.second == frame.mode.name }?.third

    /**
     * Puts [page], made of [frame] for [screen], where the last one is. One for a screen that has just been connected or
     * has another size is there at once: that is a picture to be put right, not a page to be turned.
     */
    suspend fun show(frame: AudienceFrame?, page: PreparedAudiencePage?, screen: Size) {
        val isAtOnce = this.screen != screen
        val isSamePage = frame != null && this.frame?.hasWordsOf(frame) == true
        val previous = shown
        this.frame = frame
        this.screen = screen
        if (frame != null && page != null) lastTextSize = Triple(frame.songKey, frame.mode.name, page.textSize)
        // A page still coming in when the next is asked for leaves from as far as it got.
        val previousAlpha = shownAlpha.value
        shownAlpha.snapTo(0f)
        leaving = previous
        leavingAlpha.snapTo(previousAlpha)
        shown = page
        when {
            isAtOnce -> {
                leaving = null
                shownAlpha.snapTo(1f)
            }

            isSamePage -> coroutineScope {
                launch { leavingAlpha.animateTo(0f, tween(CROSSFADE_MILLISECONDS, easing = LinearEasing)) }
                shownAlpha.animateTo(1f, tween(CROSSFADE_MILLISECONDS, easing = LinearEasing))
            }

            else -> {
                val isBlackout = page == null
                if (previousAlpha > 0f) leavingAlpha.animateTo(0f, tween(if (isBlackout) BLACKOUT_MILLISECONDS else LEAVE_MILLISECONDS, easing = LinearEasing))
                if (!isBlackout) shownAlpha.animateTo(1f, tween(if (previous == null) BLACKOUT_MILLISECONDS else ARRIVE_MILLISECONDS, easing = FastOutSlowInEasing))
            }
        }
        leaving = null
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
private fun AudienceFrame.hasWordsOf(other: AudienceFrame) = songKey == other.songKey && words == other.words

private val AudienceFrame.words
    get() = sections.flatMap { section -> section.lines.filter { it.kind == AudienceFrame.LineKind.LYRICS }.map { it.text } }
