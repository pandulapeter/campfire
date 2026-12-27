/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.settings

import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import com.pandulapeter.campfire.presentation.ui.navigation.Navigator
import com.pandulapeter.campfire.presentation.ui.navigation.SettingsCategory
import kotlinx.coroutines.flow.collectLatest

/**
 * The open category as the state of a transition, null while none is picked. Seekable, so that a back gesture can hold the
 * way back at the fraction the finger has reached ([backProgress]); letting go carries it on, and a cancelled gesture
 * returns from there.
 */
@Composable
internal fun rememberCategoryTransition(navigator: Navigator, backProgress: () -> Float?): SeekableTransitionState<SettingsCategory?> {
    val state = remember { SeekableTransitionState(navigator.settingsCategory) }
    LaunchedEffect(state) {
        snapshotFlow { navigator.settingsCategory to backProgress() }.collectLatest { (category, progress) ->
            if (progress != null && category != null) state.seekTo(fraction = progress, targetState = null) else state.animateTo(category)
        }
    }
    return state
}
