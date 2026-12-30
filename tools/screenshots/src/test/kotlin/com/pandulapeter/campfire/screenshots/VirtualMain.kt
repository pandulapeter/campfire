/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import androidx.compose.runtime.snapshots.ObserverHandle
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.Delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.MainCoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.CoroutineContext

/**
 * The main thread of an app nothing draws: the thread this is made on, its time virtual ([scheduler]). `Dispatchers.Main`
 * is this until [close], its `immediate` running at once what is launched from the main thread and queueing what comes
 * from any other, as every platform's does. A thread of the app's own that a test runs on the same time says so with
 * [elsewhere]. What a screen would do for the snapshot state it reads, telling its readers of a write, is done here.
 */
@OptIn(ExperimentalCoroutinesApi::class, InternalCoroutinesApi::class)
internal class VirtualMain : AutoCloseable {
    val scheduler = TestCoroutineScheduler()
    private val queue = StandardTestDispatcher(scheduler)
    private val thread = Thread.currentThread()
    private var isElsewhere = false
    private val isApplyQueued = AtomicBoolean()
    private val immediately = MainThread(isImmediate = true)
    private val dispatcher = MainThread(isImmediate = false)
    private val snapshotWrites: ObserverHandle

    init {
        Dispatchers.setMain(dispatcher)
        snapshotWrites = Snapshot.registerGlobalWriteObserver {
            if (isApplyQueued.compareAndSet(false, true)) {
                queue.dispatch(dispatcher) {
                    isApplyQueued.set(false)
                    Snapshot.sendApplyNotifications()
                }
            }
        }
    }

    /** Runs [block], which belongs to another thread of the app: what it wakes on the main one is queued, never run inside it. */
    fun elsewhere(block: () -> Unit) {
        val wasElsewhere = isElsewhere
        isElsewhere = true
        try {
            block()
        } finally {
            isElsewhere = wasElsewhere
        }
    }

    override fun close() {
        snapshotWrites.dispose()
        Dispatchers.resetMain()
    }

    private inner class MainThread(private val isImmediate: Boolean) : MainCoroutineDispatcher(), Delay by queue {
        override val immediate: MainCoroutineDispatcher get() = if (isImmediate) this else immediately

        override fun isDispatchNeeded(context: CoroutineContext) = !isImmediate || isElsewhere || Thread.currentThread() !== thread

        override fun dispatch(context: CoroutineContext, block: Runnable) = queue.dispatch(context, block)
    }
}
