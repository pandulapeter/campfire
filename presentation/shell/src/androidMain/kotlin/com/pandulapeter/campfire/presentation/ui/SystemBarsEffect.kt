/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.pandulapeter.campfire.presentation.ui.navigation.SongFullscreen

/**
 * Hides both system bars while the song on top is fullscreen; a swipe from an edge shows them for a moment. They may stand
 * in a dialog's or a sheet's window opened over the song, which has bars of its own.
 */
@Composable
internal fun SystemBarsEffect(activity: Activity?, fullscreen: SongFullscreen) {
    val isHidden = fullscreen.isOnTop
    DisposableEffect(activity, isHidden) {
        val controller = activity?.window?.takeIf { isHidden }?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }
}
