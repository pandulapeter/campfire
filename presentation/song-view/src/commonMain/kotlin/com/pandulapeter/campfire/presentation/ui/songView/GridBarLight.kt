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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow

/**
 * The light on the bar of one grid line that the song's backing plays ([GridBacking.litBar]), on the chord of a lyric
 * line sung over a grid ([rememberSungChordLight]), or on the words sung to it ([rememberSungWordsLight]), each lit thing
 * a [T], which moves from one to the next as a short crossfade. Its state is read only by the line's drawing ([alphaOf],
 * [forEachLit]), so a bar heard redraws the line and recomposes nothing.
 */
internal class GridBarLight<T : Any> {
    private var current by mutableStateOf<T?>(null)
    private var previous by mutableStateOf<T?>(null)
    private val progress = Animatable(1f)

    /** How lit [value] (a bar's or a chord's index in the line) is, from 0 to 1. */
    fun alphaOf(value: T): Float = when (value) {
        current -> progress.value
        previous -> 1f - progress.value
        else -> 0f
    }

    /** Hands [action] each thing lit, the one fading in and the one fading out, with how lit it is. */
    fun forEachLit(action: (value: T, alpha: Float) -> Unit) {
        current?.let { action(it, progress.value) }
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

/**
 * The light of the grid line [line] of the grid [environment], following the song's backing while there is one; null
 * where nothing plays this song's grids ([LocalGridBacking]), so the line draws no light.
 */
@Composable
internal fun rememberGridBarLight(environment: Int?, line: Int?): GridBarLight<Int>? {
    val backing = LocalGridBacking.current
    if (backing == null || environment == null || line == null) return null
    val light = remember(backing, environment, line) { GridBarLight<Int>() }
    LaunchedEffect(light) {
        snapshotFlow { backing.litBar()?.takeIf { it.environment == environment && it.line == line }?.bar }
            .collect { light.moveTo(it) }
    }
    return light
}

private const val LIGHT_MILLIS = 150
