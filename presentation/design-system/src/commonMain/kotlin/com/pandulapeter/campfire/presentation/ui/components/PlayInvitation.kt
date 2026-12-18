/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.SharedTabChrome
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/**
 * Draws the eye to a round play button that is a screen's main action but stands at the window's end, far from what a
 * wide window shows in its middle: a halo in the primary color grows out from behind the button and fades, a few times,
 * each time its screen is shown with nothing playing. The button and its mark stay still, so the mark is read as easily
 * as ever.
 *
 * The halos are counted, never endless: a screen practised in front of for an hour must come to rest, and so must a UI
 * test waiting for it. They are over for good once the button is pressed, whoever pressed it knowing where it is, and
 * keep a rhythm of their own, since a silent pulse in the click's tempo would read as a click playing muted.
 *
 * A halo reaches past the button, into what stands under its row, so the row is drawn over it (`zIndex`). The Tuner's
 * reference tone, on the same spot, has none: it is not its screen's main action.
 *
 * @param isStopped Whether the button would start the sound, which is when it is worth pointing at.
 * @param chrome The button's part in a tab swap, which the halos wait out; null outside a top level screen.
 */
@Composable
fun Modifier.playInvitation(
    isStopped: Boolean,
    chrome: SharedTabChrome?,
): Modifier {
    val progress = remember { Animatable(1f) }
    var isSpent by remember { mutableStateOf(false) }
    LaunchedEffect(isStopped) {
        if (!isStopped) {
            isSpent = true
            // A halo on its way is let go of by growing out the rest of its way, only faster, never by vanishing.
            progress.animateTo(targetValue = 1f, animationSpec = tween(durationMillis = LETTING_GO_MILLIS))
        } else if (!isSpent) {
            delay(ARRIVAL_MILLIS)
            snapshotFlow { chrome?.isSwapping == true }.first { !it }
            repeat(HALO_COUNT) {
                progress.snapTo(0f)
                progress.animateTo(targetValue = 1f, animationSpec = tween(durationMillis = HALO_MILLIS, easing = LinearOutSlowInEasing))
                delay(HALO_REST_MILLIS)
            }
            isSpent = true
        }
    }
    val color = MaterialTheme.colorScheme.primary
    return drawBehind {
        val grown = progress.value
        if (grown < 1f) {
            drawCircle(
                color = color.copy(alpha = HALO_ALPHA * (1f - grown)),
                radius = size.minDimension / 2 + HALO_REACH.toPx() * grown,
            )
        }
    }
}

/** How far past the button's edge a halo grows: within the room the New button's spot has to the window's edges. */
private val HALO_REACH = 12.dp

private const val HALO_ALPHA = 0.5f
private const val HALO_COUNT = 3
private const val HALO_MILLIS = 1100
private const val HALO_REST_MILLIS = 300L
private const val LETTING_GO_MILLIS = 150

/** The wait before the first halo, for the screen to have arrived and been looked at. */
private const val ARRIVAL_MILLIS = 600L
