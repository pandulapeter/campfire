/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.midi.implementation

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/**
 * Calls into a driver, each waited for from outside and left behind once it takes too long, since nothing can end one.
 *
 * @param confined The one thread at a time this is used from.
 * @param driver Where the calls block.
 */
internal class DriverCalls(
    private val scope: CoroutineScope,
    private val confined: CoroutineDispatcher,
    private val driver: CoroutineDispatcher,
) {
    private var leftBehind = 0

    /** Whether a call that was left behind has still not returned. */
    val isAnyLeftBehind get() = leftBehind > 0

    /** Whether to stop trying: each call left behind keeps a thread, so there is one more attempt and no third. */
    val isStuck get() = leftBehind >= MOST_LEFT_BEHIND

    /**
     * What [call] answers, or null where it has not in time.
     *
     * @param failed The answer of a call that throws.
     * @param onLateAnswer Run where the call blocks, on an answer nobody waits for any more.
     */
    suspend fun <T : Any> ask(failed: T, onLateAnswer: suspend (T) -> Unit = {}, call: suspend () -> T): T? {
        val answer = scope.async(driver) { answerOf(failed, call) }
        withTimeoutOrNull(PATIENCE) { answer.join() }
        if (answer.isCompleted) return answer.await()
        leftBehind++
        scope.launch(driver) {
            answerOf(Unit) { onLateAnswer(answer.await()) }
            withContext(confined) { leftBehind-- }
        }
        return null
    }

    /** Whatever [call] throws, since nobody is there to catch it: it would end the app. */
    private suspend fun <T> answerOf(failed: T, call: suspend () -> T): T = try {
        call()
    } catch (throwable: Throwable) {
        currentCoroutineContext().ensureActive()
        println("MIDI: a call to the driver failed: $throwable")
        failed
    }

    companion object {
        /** The code of a call that threw, which is no system's. */
        const val THREW = Int.MIN_VALUE


        private val PATIENCE = 2.seconds
        private const val MOST_LEFT_BEHIND = 2
    }
}
