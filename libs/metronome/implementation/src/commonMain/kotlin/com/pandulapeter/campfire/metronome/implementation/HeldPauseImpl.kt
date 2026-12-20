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
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/** The engine's [HeldPause]: no state of the click, and never on the engine's thread. */
internal class HeldPauseImpl : HeldPause {

    private val _isResumable = MutableStateFlow(false)
    override val isResumable = _isResumable.asStateFlow()

    // One press is enough to keep: a second one before the first is heard would only ask for the same pause again.
    private val _playRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    override val playRequests = _playRequests.asSharedFlow()

    override fun setResumable(isResumable: Boolean) {
        _isResumable.value = isResumable
    }

    override fun requestPlay() {
        _playRequests.tryEmit(Unit)
    }
}
