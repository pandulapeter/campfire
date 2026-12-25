/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.metronome.PlayStopMark

/**
 * The mark of a backing's play button ([state]): play or stop, morphing into each other as [PlayStopMark] does; a
 * spinner between the press and the first beat heard ([BackingPlayState.Starting]); and the count-in's beat as a number,
 * each crossfading into the next. On the web the loop's sounds are rendered on the page's thread, so the spinner may
 * stand still for that moment; it still says the press was taken. Where [isPausing] (a backing that resumes where it was
 * paused), the mark is play and pause in place of play and stop.
 */
@Composable
fun BackingPlayMark(
    modifier: Modifier = Modifier,
    state: BackingPlayState,
    size: Dp = 24.dp,
    isPausing: Boolean = false,
) = AnimatedContent(
    modifier = modifier.size(size),
    targetState = state,
    transitionSpec = { fadeIn() togetherWith fadeOut() },
    // Play and stop are one mark, which morphs rather than crossfading.
    contentKey = { if (it is BackingPlayState.Stopped || it is BackingPlayState.Playing) MARK_KEY else it },
    contentAlignment = Alignment.Center,
) { shown ->
    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        when (shown) {
            BackingPlayState.Starting -> CircularProgressIndicator(
                modifier = Modifier.size(size).padding(size / SPINNER_INSET_FRACTION),
                color = LocalContentColor.current,
                strokeWidth = 2.dp,
            )

            is BackingPlayState.CountIn -> Text(
                text = shown.beat.toString(),
                // As tall as the mark it stands in for, whatever size the button draws it at. The line is cut to the
                // font's own height and centred on it: the typography's line height is taller than a small mark (a grid
                // heading's chip on song details), and would leave the digit sitting high in it.
                style = with(LocalDensity.current) { (size * COUNT_IN_TEXT_FRACTION).toSp() }.let { fontSize ->
                    MaterialTheme.typography.titleMedium.copy(
                        fontSize = fontSize,
                        lineHeight = fontSize,
                        lineHeightStyle = LineHeightStyle(alignment = LineHeightStyle.Alignment.Center, trim = LineHeightStyle.Trim.Both),
                    )
                },
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )

            else -> PlayStopMark(
                isPlaying = shown == BackingPlayState.Playing,
                size = size,
                isPausing = isPausing,
                // The wait and the count-in take the triangle's place before it could turn, so it turns as it takes theirs.
                isTurningIn = transition.currentState == EnterExitState.PreEnter,
            )
        }
    }
}

private const val MARK_KEY = "mark"

/** The spinner stands as far inside the mark's square as the play and stop shapes do. */
private const val SPINNER_INSET_FRACTION = 6

private const val COUNT_IN_TEXT_FRACTION = 0.7f
