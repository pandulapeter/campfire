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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember

/**
 * Whether a tune's first rendering lands in this composition ([arrival], `SongNotations.arrival`, new since the last
 * one), which lays the song out anew without narrating it (see [SectionGlides]).
 */
@Composable
internal fun rememberIsNotationArriving(arrival: Any?): Boolean {
    val seen = remember { SeenArrival() }
    val isArriving = arrival != null && arrival !== seen.value
    SideEffect { seen.value = arrival }
    return isArriving
}

/** The tunes' arrival (`SongNotations.arrival`) [SongLyrics] was last composed with. Not a state. */
private class SeenArrival(var value: Any? = null)
