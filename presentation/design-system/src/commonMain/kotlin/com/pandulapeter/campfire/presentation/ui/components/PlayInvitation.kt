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
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.appBar.NEW_ITEM_BUTTON_END_INSET
import com.pandulapeter.campfire.presentation.ui.components.appBar.NEW_ITEM_BUTTON_TOP_INSET
import com.pandulapeter.campfire.presentation.ui.components.menu.NEW_ITEM_BUTTON_SIZE
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.max

/**
 * Whether [playInvitation] draws at all. It never rests by itself, so whatever renders the app and waits for it to come
 * to rest (the UI tests, the store screenshots) provides false.
 */
val LocalIsPlayInvitationShown = staticCompositionLocalOf { true }

/**
 * Draws the eye to the play button of a top level screen whose main action it is, standing on the New button's spot at
 * the window's end, far from what a wide window shows in its middle: a halo around the button as large as the screen,
 * behind its content, of discs in the primary color laid one over the other, each closing in on the button, so that
 * the halo is the deeper the nearer the button is. For the screen's root, outside its top inset, so that the halo is
 * behind everything the screen draws.
 *
 * The halo is the screen's from its first frame, arriving with it, never faded in after it. It is onboarding (the
 * owner's): it goes on until the screen first plays, then drains into the button, each disc by its own way there, the
 * nearest first, and is never drawn on that screen again, since whoever started the sound knows where the button is. It
 * keeps a pace of its own, since a silent pulse in the click's tempo would read as a click playing muted. The Tuner's
 * reference tone, on the same spot, has none: it is not its screen's main action.
 *
 * @param isInvited Whether the screen has never played on this device, as its caller remembers it.
 * @param isStopped Whether the button would start the sound, which is when it is worth pointing at.
 * @param onPlayed Called once the screen first plays, for the caller to remember it.
 * @param contentPadding The screen's insets, whose top and end ones the button keeps clear of.
 */
@Composable
fun Modifier.playInvitation(
    isInvited: Boolean,
    isStopped: Boolean,
    onPlayed: () -> Unit,
    contentPadding: PaddingValues,
): Modifier = playInvitation(isInvited = isInvited, isStopped = isStopped, onPlayed = onPlayed, isPointing = true) {
    val fromEnd = (contentPadding.calculateEndPadding(layoutDirection) + NEW_ITEM_BUTTON_END_INSET + NEW_ITEM_BUTTON_SIZE / 2).toPx()
    Offset(
        x = if (layoutDirection == LayoutDirection.Ltr) size.width - fromEnd else fromEnd,
        y = (contentPadding.calculateTopPadding() + NEW_ITEM_BUTTON_TOP_INSET + NEW_ITEM_BUTTON_SIZE / 2).toPx(),
    )
}

/**
 * The halo of [playInvitation] around a button standing anywhere: [buttonCenter] is the button's middle in the
 * drawing's own coordinates, null while it is not known. The halo is there only while [isPointing]: where that is false
 * as the screen opens (the button is not on the screen yet, or what it plays leaves something out), it waits, and grows
 * out of the button once that turns true, so that it never points at a place where nothing stands yet and is not ended
 * by a moment the button was missing. Where the button stops being worth pointing at after the halo appeared, without
 * anything having played (it left, or what it plays leaves something out), the halo drains as it does on a first play,
 * without [onPlayed], and does not come back on that screen.
 */
@Composable
fun Modifier.playInvitation(
    isInvited: Boolean,
    isStopped: Boolean,
    onPlayed: () -> Unit,
    isPointing: Boolean,
    buttonCenter: DrawScope.() -> Offset?,
): Modifier {
    if (!LocalIsPlayInvitationShown.current) return this
    val closing = remember { Animatable(0f) }
    val isThereAtOnce = isInvited && isStopped && isPointing
    // How much of the way from the screen's furthest corner to the button the discs have been drained by: all of it
    // from the start on a screen that has played before or is opened playing, which has no halo, and on one whose halo
    // waits for the button.
    val drained = remember { Animatable(if (isThereAtOnce) 0f else 1f) }
    val progress = remember { PlayInvitationProgress(hasAppeared = isThereAtOnce, isOver = !isInvited) }
    val currentIsInvited by rememberUpdatedState(isInvited)
    val currentOnPlayed by rememberUpdatedState(onPlayed)
    LaunchedEffect(isStopped, isPointing) {
        when (playInvitationPhaseOf(isOver = progress.isOver, hasAppeared = progress.hasAppeared, isStopped = isStopped, isPointing = isPointing)) {
            PlayInvitationPhase.WAITING -> Unit
            PlayInvitationPhase.INVITING -> {
                progress.hasAppeared = true
                // Out of the button, for a halo that waited for it; nothing to do for one there from the first frame.
                launch { drained.animateTo(targetValue = 0f, animationSpec = tween(durationMillis = APPEAR_MILLIS, easing = LinearOutSlowInEasing)) }
                // Each disc shrinks to the size of the next one in and the round starts over, which no eye can tell from
                // discs closing in forever.
                while (true) {
                    closing.snapTo(0f)
                    closing.animateTo(targetValue = 1f, animationSpec = tween(durationMillis = DISC_MILLIS, easing = LinearEasing))
                }
            }
            PlayInvitationPhase.DRAINING -> {
                progress.isOver = true
                if (!isStopped && currentIsInvited) currentOnPlayed()
                // Also for a sound stopped again before the halo had drained, which would else stand half drained.
                drained.animateTo(targetValue = 1f, animationSpec = tween(durationMillis = DRAIN_MILLIS, easing = FastOutLinearInEasing))
            }
        }
    }
    val color = MaterialTheme.colorScheme.primary
    return drawBehind {
        if (drained.value >= 1f) return@drawBehind
        val center = buttonCenter() ?: return@drawBehind
        // As far as the corner furthest from the button, so that the halo leaves no part of the screen out.
        val reach = hypot(max(center.x, size.width - center.x), max(center.y, size.height - center.y))
        val step = DISC_STEP.toPx()
        // Draining takes every disc the same way in, as far as the outermost has to go, and lets no new one in.
        val drain = drained.value * (reach + step)
        var resting = step * (1f - closing.value)
        while (resting < reach) {
            val radius = resting - drain
            if (radius > 0f) {
                drawCircle(
                    color = color.copy(alpha = DISC_EDGE_ALPHA + DISC_ALPHA * (1f - radius / reach)),
                    radius = radius,
                    center = center,
                )
            }
            resting += step
        }
    }
}

/** Where a [playInvitation] stands, which no frame redraws by itself, so plain fields rather than states. */
private class PlayInvitationProgress(var hasAppeared: Boolean, var isOver: Boolean)

/** What a [playInvitation] does next: nothing yet, invite (appearing, or going on), or drain for good. */
internal enum class PlayInvitationPhase { WAITING, INVITING, DRAINING }

/**
 * The phase of a [playInvitation] whose halo has [hasAppeared] (or has drained, [isOver]), once its button would start
 * the sound ([isStopped]) and is worth pointing at ([isPointing]): a sound started always drains it, and a button not
 * worth pointing at drains only a halo that has been seen, so that the moment before the button arrives ends nothing.
 */
internal fun playInvitationPhaseOf(isOver: Boolean, hasAppeared: Boolean, isStopped: Boolean, isPointing: Boolean) = when {
    isOver || !isStopped -> PlayInvitationPhase.DRAINING
    isPointing -> PlayInvitationPhase.INVITING
    hasAppeared -> PlayInvitationPhase.DRAINING
    else -> PlayInvitationPhase.WAITING
}

/** How much smaller each disc is than the one around it. */
private val DISC_STEP = 144.dp

/** A disc's own share of the halo's depth at the button, and what the outermost still has, so that it shows at all. */
private const val DISC_ALPHA = 0.06f
private const val DISC_EDGE_ALPHA = 0.012f

/** How long a disc takes to shrink by one [DISC_STEP]. */
private const val DISC_MILLIS = 2400
private const val DRAIN_MILLIS = 500

/** How long a halo that waited for its button takes to grow out of it. */
private const val APPEAR_MILLIS = 900
