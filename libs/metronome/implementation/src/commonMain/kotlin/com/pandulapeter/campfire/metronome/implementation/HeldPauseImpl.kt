/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.metronome.implementation

import com.pandulapeter.campfire.metronome.api.HeldPause
import com.pandulapeter.campfire.metronome.api.model.HeldPauseState
import com.pandulapeter.campfire.metronome.api.model.SessionRequest
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/** The engine's [HeldPause]: no state of the click, and never on the engine's thread. */
internal class HeldPauseImpl : HeldPause {

    private val _pauseState = MutableStateFlow(HeldPauseState.NONE)
    override val pauseState = _pauseState.asStateFlow()

    // One press is enough to keep: the latest one a holder busy with an earlier press hears is the one meant.
    private val _sessionRequests = MutableSharedFlow<SessionRequest>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    override val sessionRequests = _sessionRequests.asSharedFlow()

    override fun setPauseState(state: HeldPauseState) {
        _pauseState.value = state
    }

    override fun request(request: SessionRequest) {
        _sessionRequests.tryEmit(request)
    }
}
