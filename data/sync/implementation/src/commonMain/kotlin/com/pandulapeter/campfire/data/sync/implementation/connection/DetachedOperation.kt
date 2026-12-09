/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalAtomicApi::class)

package com.pandulapeter.campfire.data.sync.implementation.connection

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/**
 * An operation carried out in [scope] rather than in its caller, which only waits for it, so that a caller cancelled
 * halfway (a view model cleared by Back) never leaves it half done; one at a time, a second caller waiting for the one
 * going rather than starting another. Swapped atomically, since callers may come from different threads.
 */
internal class DetachedOperation<T>(private val scope: CoroutineScope) {

    private val current = AtomicReference<Deferred<T>?>(null)

    suspend fun run(block: suspend () -> T): T {
        while (true) {
            val going = current.load()
            if (going?.isActive == true) return going.await()
            val next = scope.async(start = CoroutineStart.LAZY) { block() }
            if (current.compareAndSet(going, next)) return next.also { it.start() }.await()
            next.cancel()
        }
    }
}
