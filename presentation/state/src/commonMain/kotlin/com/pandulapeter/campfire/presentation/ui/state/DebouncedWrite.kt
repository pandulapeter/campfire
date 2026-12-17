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

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * A value kept in a file of its own (not the preferences document, which [DebouncedPreference] writes) that changes on
 * every edit and is written once it has held still, or every so often while it does not ([atRest]), as the Backing
 * screen's draft is. The owner holds the value itself; this only holds what is still to be written. A value is let go of
 * after its write only if nothing newer arrived meanwhile, or that one would never be written. One is made through
 * `PendingWrites.write`, which writes what is still waiting on the way out.
 *
 * @param save What writes the value.
 */
class DebouncedWrite<T : Any>(
    private val save: suspend (T) -> Unit,
) {
    private val pending = MutableStateFlow<T?>(null)

    fun set(value: T) {
        pending.value = value
    }

    /** Whether the last write failed, so that a full disk is logged once rather than at every edit. */
    private var hasFailed = false

    /** Writes every value that has held still for [delayMillis], see [atRest], for as long as [scope] is alive. */
    fun start(scope: CoroutineScope, delayMillis: Long) = scope.launch {
        // Read again: a value the way out wrote meanwhile is no longer waiting, and is not written a second time.
        pending.filterNotNull().atRest(delayMillis).collect { pending.value?.let { write(it) } }
    }

    /**
     * Returns what writes the value still waiting, read now, for an owner or a process about to go; a write that fails
     * only loses what was already being lost, so it is reported rather than thrown.
     */
    fun takeWaiting(): suspend () -> Unit {
        val value = pending.value ?: return {}
        return { write(value) }
    }

    private suspend fun write(value: T) {
        try {
            save(value)
            pending.compareAndSet(value, null)
            hasFailed = false
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            if (!hasFailed) println("Could not write a waiting value: ${exception::class.simpleName}")
            hasFailed = true
        }
    }
}
