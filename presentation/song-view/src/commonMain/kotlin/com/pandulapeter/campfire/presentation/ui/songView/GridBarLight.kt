/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The light on the bar of one grid line that the song's backing plays ([GridBarProgress.light]), on the chord of a lyric
 * line sung over a grid ([rememberSungChordLight]), or on the words sung to it ([rememberSungWordsLight]), each lit thing
 * a [T], which moves from one to the next as a short crossfade. Its state is read only by the line's drawing ([alphaOf],
 * [forEachLit]), so a bar heard redraws the line and recomposes nothing. It starts with [initial] lit whole: a line drawn
 * while its light is already on shows it at once rather than fading it in.
 *
 * A light that [isStruck] is whole from the moment it moves, only the one it leaves fading out: a plucked note sounds at
 * once, and a fret's digit fading into another colour is first seen near the fade's end, which reads as the light being
 * late.
 */
internal class GridBarLight<T : Any>(initial: T? = null, private val isStruck: Boolean = false) {
    private var current by mutableStateOf(initial)
    private var previous by mutableStateOf<T?>(null)
    private val progress = Animatable(1f)
    private val arriving get() = if (isStruck) 1f else progress.value

    /** How lit [value] (a bar's or a chord's index in the line) is, from 0 to 1. */
    fun alphaOf(value: T): Float = when (value) {
        current -> arriving
        previous -> 1f - progress.value
        else -> 0f
    }

    /** Hands [action] each thing lit, the one fading in and the one fading out, with how lit it is. */
    fun forEachLit(action: (value: T, alpha: Float) -> Unit) {
        current?.let { action(it, arriving) }
        previous?.let { action(it, 1f - progress.value) }
    }

    suspend fun moveTo(value: T?) {
        if (value == current) return
        previous = current
        current = value
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = LIGHT_MILLIS))
    }
}

private const val LIGHT_MILLIS = 150
