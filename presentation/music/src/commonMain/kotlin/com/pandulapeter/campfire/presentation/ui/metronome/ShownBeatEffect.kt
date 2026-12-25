/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.metronome

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter

/**
 * Calls [onBeat] as each beat is heard (the clicks between two beats left out), the latest cutting the call before it
 * short, for what draws the beats.
 *
 * Only while the app is in sight. A click plays on for a whole set on a locked phone, where an effect goes on running: each
 * beat it wrote would move a layer nobody sees, and have an accessibility service told of it, for several times what the
 * click itself costs.
 */
@Composable
internal fun ShownBeatEffect(beats: Flow<MetronomeBeat>, onBeat: suspend (MetronomeBeat) -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnBeat by rememberUpdatedState(onBeat)
    LaunchedEffect(lifecycleOwner, beats) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            beats.filter { !it.isSubdivision }.collectLatest { currentOnBeat(it) }
        }
    }
}
