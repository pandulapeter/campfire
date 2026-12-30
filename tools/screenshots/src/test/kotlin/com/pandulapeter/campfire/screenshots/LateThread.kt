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

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Delay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlin.coroutines.CoroutineContext
import kotlin.random.Random

/**
 * A thread of the app's beside its main one, on [main]'s virtual time: it takes one task at a time, in the order they were
 * handed to it, each of them now and then a while after it could have, as [random] says, and none while it is
 * [held up][holdUp]. A call made to it from the main thread is so still pending when the next press comes.
 */
@OptIn(ExperimentalCoroutinesApi::class, InternalCoroutinesApi::class)
internal class LateThread(
    private val main: VirtualMain,
    private val random: Random,
) : CoroutineDispatcher(), Delay by StandardTestDispatcher(main.scheduler) {
    private val clock = StandardTestDispatcher(main.scheduler)
    private val tasks = ArrayDeque<Runnable>()
    private var isTaking = false
    private var freeAt = 0L

    /** Keeps the thread busy for [millis] from now: a system call that blocks it. */
    fun holdUp(millis: Long) {
        freeAt = maxOf(freeAt, main.scheduler.currentTime + millis)
    }

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        tasks.addLast(block)
        if (!isTaking) takeNext()
    }

    /** One task at a time is all it ever runs, and in order, so a view of it confined to one coroutine is itself. */
    override fun limitedParallelism(parallelism: Int, name: String?): CoroutineDispatcher = this

    private fun takeNext() {
        isTaking = true
        val lateness = if (random.nextInt(LATE_ONE_IN) == 0) random.nextLong(LONGEST_LATENESS_MILLIS) else 0
        val wait = maxOf(freeAt - main.scheduler.currentTime, 0) + lateness
        (clock as Delay).invokeOnTimeout(
            wait,
            {
                // Held up since by what ran just before this was due.
                if (freeAt > main.scheduler.currentTime) {
                    takeNext()
                } else {
                    val task = tasks.removeFirst()
                    main.elsewhere(task::run)
                    if (tasks.isEmpty()) isTaking = false else takeNext()
                }
            },
            this,
        )
    }

    private companion object {
        const val LATE_ONE_IN = 12
        const val LONGEST_LATENESS_MILLIS = 120L
    }
}
