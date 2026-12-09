/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.sync

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlin.random.Random

/**
 * Calls [onReturned] on every ON_START but the first one of the process, which is the launch, whose run the restore
 * starts. Saved, so that an Android activity recreated by a configuration change it does not handle in place (the
 * system's dark mode, its language, applied as the app comes back) takes its first start as the return it is; and
 * keyed to the process, so that one restored after the process was killed takes its first start as the launch.
 */
@Composable
internal fun AppReturnEffect(onReturned: () -> Unit) {
    var startedInProcess by rememberSaveable { mutableStateOf<Long?>(null) }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        if (startedInProcess == processToken) onReturned() else startedInProcess = processToken
    }
}

/** Another value in every process, which is what tells a saved state restored after process death from a recreation. */
private val processToken = Random.nextLong()
