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

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

/**
 * Material window size class buckets, based on the width of the window.
 */
enum class WindowSize {
    COMPACT, MEDIUM, EXPANDED;

    val usesNavigationRail get() = this != COMPACT

    companion object {
        fun fromWidth(width: Dp) = when {
            width < 600.dp -> COMPACT
            width < 840.dp -> MEDIUM
            else -> EXPANDED
        }
    }
}

/**
 * The window's size in the dp everything in it is drawn in, whose [density] is the interface's (`ProvideInterfaceScale`).
 * Never [WindowInfo.containerDpSize], which counts in the platform's dp: on the desktop those are larger, so a window
 * would be taken for a smaller one than its content finds it. For a derived state, [interfaceWindowSize] elsewhere.
 */
fun WindowInfo.sizeIn(density: Density): DpSize = with(density) { DpSize(containerSize.width.toDp(), containerSize.height.toDp()) }

/** The window's size in the interface's dp, see [sizeIn]: what any threshold of the window's size is compared with. */
val interfaceWindowSize: DpSize
    @Composable get() = LocalWindowInfo.current.sizeIn(LocalDensity.current)

/**
 * Below this height a window is short: a phone on its side, or the smallest phone with the keyboard up. Short windows
 * let headers scroll away, slim their bars and take the status bar back while typing, since what they would pin
 * otherwise leaves no room for the field or the list it is there for.
 */
val SHORT_WINDOW_HEIGHT = 480.dp
