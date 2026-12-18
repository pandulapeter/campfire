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
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.appBar.NEW_ITEM_BUTTON_END_INSET
import com.pandulapeter.campfire.presentation.ui.components.appBar.NEW_ITEM_BUTTON_TOP_INSET
import com.pandulapeter.campfire.presentation.ui.components.menu.NEW_ITEM_BUTTON_SIZE
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.LocalTabChromeScope
import kotlin.math.hypot
import kotlin.math.max
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Whether [playInvitation] draws at all. It never rests by itself, so whatever renders the app and waits for it to come
 * to rest (the UI tests, the store screenshots) provides false.
 */
val LocalIsPlayInvitationShown = staticCompositionLocalOf { true }

/**
 * Draws the eye to the play button of a top level screen whose main action it is, standing on the New button's spot at
 * the window's end, far from what a wide window shows in its middle: rings in the primary color, one inside the other
 * over the whole screen and behind its content, close in on the button, the stronger the nearer they are to it. For the
 * screen's root, inside its top inset, so that the rings are behind everything the screen draws.
 *
 * The rings go on until something plays (the owner's), then are over for as long as the screen is shown: whoever started
 * the sound knows where the button is. They keep a pace of their own, since a silent pulse in the click's tempo would
 * read as a click playing muted. The Tuner's reference tone, on the same spot, has none: it is not its screen's main
 * action.
 *
 * @param isStopped Whether the button would start the sound, which is when it is worth pointing at.
 * @param contentPadding The screen's insets, whose end one the button keeps clear of.
 */
@Composable
fun Modifier.playInvitation(
    isStopped: Boolean,
    contentPadding: PaddingValues,
): Modifier {
    if (!LocalIsPlayInvitationShown.current) return this
    val closing = remember { Animatable(0f) }
    val strength = remember { Animatable(0f) }
    var isSpent by remember { mutableStateOf(false) }
    val tabChromeScope = LocalTabChromeScope.current
    LaunchedEffect(isStopped) {
        if (!isStopped) {
            isSpent = true
            strength.animateTo(targetValue = 0f, animationSpec = tween(durationMillis = FADE_OUT_MILLIS))
        } else if (!isSpent) {
            delay(ARRIVAL_MILLIS)
            snapshotFlow { tabChromeScope?.isSwapping == true }.first { !it }
            launch { strength.animateTo(targetValue = 1f, animationSpec = tween(durationMillis = FADE_IN_MILLIS)) }
            // Each ring travels to where the next one in stood and the round starts over, which no eye can tell from
            // rings closing in forever.
            while (true) {
                closing.snapTo(0f)
                closing.animateTo(targetValue = 1f, animationSpec = tween(durationMillis = RING_MILLIS, easing = LinearEasing))
            }
        }
    }
    val color = MaterialTheme.colorScheme.primary
    return drawBehind {
        val shown = strength.value
        if (shown <= 0f) return@drawBehind
        val fromEnd = (contentPadding.calculateEndPadding(layoutDirection) + NEW_ITEM_BUTTON_END_INSET + NEW_ITEM_BUTTON_SIZE / 2).toPx()
        val center = Offset(
            x = if (layoutDirection == LayoutDirection.Ltr) size.width - fromEnd else fromEnd,
            y = (NEW_ITEM_BUTTON_TOP_INSET + NEW_ITEM_BUTTON_SIZE / 2).toPx(),
        )
        // As far as the corner furthest from the button, so that the rings leave no part of the screen out.
        val reach = hypot(max(center.x, size.width - center.x), max(center.y, size.height - center.y))
        val gap = RING_GAP.toPx()
        val stroke = Stroke(width = RING_WIDTH.toPx())
        var radius = gap * (1f - closing.value)
        while (radius < reach) {
            drawCircle(
                color = color.copy(alpha = RING_ALPHA * shown * (1f - radius / reach)),
                radius = radius,
                center = center,
                style = stroke,
            )
            radius += gap
        }
    }
}

private val RING_GAP = 96.dp
private val RING_WIDTH = 10.dp
private const val RING_ALPHA = 0.25f

/** How long a ring takes to travel one [RING_GAP] inwards. */
private const val RING_MILLIS = 2200
private const val FADE_IN_MILLIS = 600
private const val FADE_OUT_MILLIS = 300

/** The wait before the rings show, for the screen to have arrived and been looked at. */
private const val ARRIVAL_MILLIS = 600L
