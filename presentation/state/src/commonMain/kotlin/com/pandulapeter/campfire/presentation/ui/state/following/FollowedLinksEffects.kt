/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.following

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch

/**
 * Asks after the followed links whenever the app comes to the front, the launch included, and after those on screen for
 * as long as it stays there: nothing is asked in the background. ON_RESUME, since the desktop's ON_START is only a
 * restored window; what else resumes an app (iOS's Control Center) costs nothing within the minute the repository keeps
 * between two checks.
 */
@Composable
fun FollowedLinksEffects(controller: FollowedLinksController) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { controller.check() }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, controller) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            launch { controller.watchArrivingLinks() }
            controller.watchShownLinks()
        }
    }
}
