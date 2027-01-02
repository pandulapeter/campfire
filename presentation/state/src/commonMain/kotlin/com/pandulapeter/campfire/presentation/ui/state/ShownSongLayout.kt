/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.components.WindowSize
import com.pandulapeter.campfire.presentation.ui.components.sizeIn

/**
 * How a song is laid out in the window as it is now, [SongLayout.AUTOMATIC] answered with the layout it stands for, and
 * null before the preferences are read. Whatever draws or steps through a song asks this, never
 * [UserPreferences.songLayout], which only says what was picked.
 */
@Composable
fun rememberShownSongLayout(userPreferences: UserPreferences?): SongLayout? {
    val windowInfo = LocalWindowInfo.current
    val density = LocalDensity.current
    // Derived, so that a window being resized composes the song's screen again only where its size changes the answer.
    val windowSize by remember(windowInfo, density) { derivedStateOf { WindowSize.fromWidth(windowInfo.sizeIn(density).width) } }
    return userPreferences?.songLayout?.shownIn(windowSize)
}

/**
 * The layout [SongLayout.AUTOMATIC] stands for in a window of [windowSize]: one column where the window is too narrow for
 * two of most songs. Their pages are one column just past the line as well, so dragging a window across it rearranges
 * little, small text aside, of which two columns fit a narrower window.
 * Never by the window's shape, since many foldables are taller than wide once unfolded, nor by the text's size, which a
 * pinch would then change the layout with.
 */
internal fun SongLayout.shownIn(windowSize: WindowSize) = when (this) {
    SongLayout.AUTOMATIC -> if (windowSize == WindowSize.COMPACT) SongLayout.CONTINUOUS else SongLayout.PAGES
    SongLayout.PAGES, SongLayout.CONTINUOUS -> this
}
