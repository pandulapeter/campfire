/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest

/**
 * How long the typing in the editor's field pauses before what is read off its whole text is read again: a song reread
 * per letter typed costs a parse of all of it each time, and on the web, where the readers' dispatcher is the one thread,
 * a running parse is not cancelled by the next letter.
 */
internal const val TYPING_PAUSE_MILLIS = 150L

/**
 * Collects [this] with [read] as `collectLatest` does, the first value at once (what the editor shows as it opens), every
 * later one only once no newer one came for [TYPING_PAUSE_MILLIS].
 */
internal suspend fun <T> Flow<T>.collectOncePaused(read: suspend (T) -> Unit) {
    var isFirst = true
    collectLatest { value ->
        if (!isFirst) delay(TYPING_PAUSE_MILLIS)
        isFirst = false
        read(value)
    }
}
