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

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.onTimeout
import kotlinx.coroutines.selects.select

/**
 * The latest value each time the values have held still for [restMillis], and while they never do, [maximumWaitMillis]
 * after the first one not passed on: what is typed without a pause is written too, where a debounce would wait for its end.
 * Values arriving while one is being collected wait for it, and only the last of them is passed on.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun <T : Any> Flow<T>.atRest(restMillis: Long, maximumWaitMillis: Long = MAXIMUM_WAIT_MILLIS): Flow<T> = flow {
    coroutineScope {
        val values = buffer(Channel.CONFLATED).produceIn(this)
        for (first in values) {
            var latest = first
            val deadline = launch { delay(maximumWaitMillis) }
            while (true) {
                latest = select {
                    deadline.onJoin { null }
                    values.onReceiveCatching { it.getOrNull() }
                    onTimeout(restMillis) { null }
                } ?: break
            }
            deadline.cancel()
            emit(latest)
        }
    }
}

internal const val MAXIMUM_WAIT_MILLIS = 10_000L
