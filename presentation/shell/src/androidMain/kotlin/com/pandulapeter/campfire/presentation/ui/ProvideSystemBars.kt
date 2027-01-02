/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import android.app.Activity
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.core.view.WindowInsetsCompat
import com.pandulapeter.campfire.presentation.ui.components.LocalSettledContentEdges
import com.pandulapeter.campfire.presentation.ui.components.contentEdges
import com.pandulapeter.campfire.presentation.ui.navigation.SongFullscreen
import com.pandulapeter.campfire.presentation.ui.platform.hideSystemBars
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/**
 * Hides both system bars while the song on top is fullscreen; a swipe from an edge shows them for a moment. They may stand
 * in a dialog's or a sheet's window opened over the song, which has bars of its own. Never in split screen, where Android
 * keeps the bars: asked to hide them there, it leaves a strip of the window's own background under the status bar.
 *
 * The [content] is told the edges the bars come to ([LocalSettledContentEdges]) from the frame the mode changes in, until the
 * system has moved them there.
 */
@Composable
internal fun ProvideSystemBars(activity: Activity?, fullscreen: SongFullscreen, content: @Composable () -> Unit) {
    // Entering and leaving split screen changes the configuration, which is what reads the activity's answer again.
    val configuration = LocalConfiguration.current
    val isInMultiWindowMode = remember(activity, configuration) { activity?.isInMultiWindowMode == true }
    val isHidden = fullscreen.isOnTop && !isInMultiWindowMode
    DisposableEffect(activity, isHidden) {
        val show = activity?.window?.takeIf { isHidden }?.hideSystemBars(WindowInsetsCompat.Type.systemBars())
        onDispose { show?.invoke() }
    }
    CompositionLocalProvider(LocalSettledContentEdges provides rememberSettledContentEdges(isHidden && activity != null), content = content)
}

/** The edges the system bars come to where they [areHidden] or are on their way back, null once they have come back. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun rememberSettledContentEdges(areHidden: Boolean): WindowInsets? {
    val live = WindowInsets.contentEdges
    val cutout = WindowInsets.displayCutout
    val shown = WindowInsets.systemBarsIgnoringVisibility.union(cutout)
    val density = LocalDensity.current
    val areComingBack = remember { mutableStateOf(false) }
    // Written before it is read, in the composition that learns of the mode.
    if (areHidden) areComingBack.value = true
    LaunchedEffect(areHidden, live, shown, density) {
        if (areHidden || !areComingBack.value) return@LaunchedEffect
        // Bars the system keeps away for a reason of its own never come back.
        withTimeoutOrNull(MAX_RETURN) { snapshotFlow { live.getTop(density) == shown.getTop(density) && live.getBottom(density) == shown.getBottom(density) }.first { it } }
        areComingBack.value = false
    }
    return if (areHidden) cutout else shown.takeIf { areComingBack.value }
}

/** Well past the third of a second the system takes. */
private val MAX_RETURN = 1.seconds
