/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.connection

import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The requests that tell a service to drop the grant of a connection the user has already seen go, run in [scope]
 * after the disconnect: like a run, they belong to the app, and leaving the screen does not stop them. A new
 * authorization cancels whichever of its own service is still going, so that a late revocation of the old grant can
 * never meet a connection made seconds after it; another service's goes on, since it cannot meet that connection. One
 * cut short leaves the old grant in place (a Dropbox one never expires) until the user removes it in the service's own
 * settings, or connects and disconnects again.
 */
internal class SyncRevocations(private val scope: CoroutineScope) {

    /** Guarded by [mutex]: disconnecting and connecting can be asked for from different threads. */
    private val jobs = mutableListOf<Pair<SyncProviderId, Job>>()
    private val mutex = Mutex()

    /** Launches each revocation, by the provider whose grant it drops. */
    suspend fun start(revocations: List<Pair<SyncProviderId, suspend () -> Unit>>) = mutex.withLock {
        jobs.removeAll { (_, job) -> !job.isActive }
        revocations.forEach { (providerId, revocation) -> jobs += providerId to scope.launch { revocation() } }
    }

    /** Cancels the revocations of [providerId]'s grants still going, and waits for them to end. */
    suspend fun cancel(providerId: SyncProviderId) {
        val going = mutex.withLock {
            jobs.filter { (id, _) -> id == providerId }.also { jobs.removeAll(it) }
        }
        going.forEach { (_, job) -> job.cancelAndJoin() }
    }
}
