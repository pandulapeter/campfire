/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.autoScroll

import com.pandulapeter.campfire.presentation.ui.navigation.ScreenPlayback

/**
 * What the first step back from the song details screen stops beside the song scrolling by itself: the click and the
 * backing, whether either plays ([isSoundPlaying], a backing still being arranged included) and how to stop both at once
 * ([stopSound]); and [playback], which hands the screen the ways back that are not a gesture.
 */
internal class SongBackStop(val playback: ScreenPlayback, val isSoundPlaying: Boolean, val stopSound: () -> Unit)
