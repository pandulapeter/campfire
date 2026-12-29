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
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * A tint shown for a moment behind what the user was just taken to, so that the eye finds it: a part a link jumps to, the
 * switch the read only mark opens. Drawn by [arrivalFlash], read only while drawing; decoration, said to no screen reader.
 */
class ArrivalFlash internal constructor() {

    /** How strongly the flash shows, from none (0) to its full tint (1). */
    private val progress = Animatable(0f)
    internal val strength get() = progress.value
    internal var tint = Color.Unspecified
    internal var fadeIn: AnimationSpec<Float> = snap()
    internal var fadeOut: AnimationSpec<Float> = snap()

    /**
     * Fades the tint in, holds it, and fades it out: about 700 ms with the motion scheme's effects springs. One cut short
     * (its place leaving the page) takes the tint away at once, so that it is never left standing.
     */
    suspend fun flash(holdMillis: Long = FLASH_HOLD_MILLIS) {
        try {
            progress.animateTo(1f, fadeIn)
            delay(holdMillis)
            progress.animateTo(0f, fadeOut)
        } finally {
            if (progress.value > 0f && !progress.isRunning) withContext(NonCancellable) { progress.snapTo(0f) }
        }
    }
}

@Composable
fun rememberArrivalFlash(): ArrivalFlash {
    val flash = remember { ArrivalFlash() }
    val fadeIn = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val fadeOut = MaterialTheme.motionScheme.slowEffectsSpec<Float>()
    val tint = MaterialTheme.colorScheme.primary
    SideEffect {
        flash.fadeIn = fadeIn
        flash.fadeOut = fadeOut
        flash.tint = tint
    }
    return flash
}

/** Draws [flash] behind this, reaching past its edges by the outsets (inside them where negative). */
fun Modifier.arrivalFlash(flash: ArrivalFlash, horizontalOutset: Dp, verticalOutset: Dp) = drawBehind {
    val strength = flash.strength
    if (strength > 0f) {
        val outsetX = horizontalOutset.toPx()
        val outsetY = verticalOutset.toPx()
        drawRoundRect(
            color = flash.tint,
            topLeft = Offset(-outsetX, -outsetY),
            size = Size(size.width + outsetX * 2, size.height + outsetY * 2),
            cornerRadius = CornerRadius(FLASH_CORNER_RADIUS.toPx()),
            alpha = strength * FLASH_ALPHA,
        )
    }
}

private const val FLASH_HOLD_MILLIS = 250L
private const val FLASH_ALPHA = 0.16f
private val FLASH_CORNER_RADIUS = 12.dp
