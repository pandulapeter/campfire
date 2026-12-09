/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.network

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update

/**
 * Which calls of a [SyncHttpTransport] may be sent, and how many at once.
 *
 * Nothing is held back until the service rate limits a call: from then on, no call is sent while one waits out a limit
 * ([holdFor]), and at most a limit of calls is in flight, halved by every rate limit (down to one) and raised by one
 * once as many calls as it lets through are answered without one - the service's own pace, found the way TCP finds a
 * link's. Without it, the transfers held back by a wait all went out together the moment it ended, were limited again
 * together, and a first upload alternated between all of them at once and none. A rate limit halves the limit only
 * when its call was sent after the last halving: the calls in flight together are usually limited together, and
 * answer for the same moment.
 *
 * Every [enter] is matched by one [leave], whatever the call's end, a cancellation included, so a slot is never lost.
 */
internal class SyncCallAdmission {

    private val state = MutableStateFlow(State())

    /** Suspends until a call may be sent, and takes its slot. The answer is the call's ticket for [leave]. */
    suspend fun enter(): Int {
        while (true) {
            val current = state.first { it.admits }
            if (state.compareAndSet(current, current.copy(inFlight = current.inFlight + 1))) return current.halvings
        }
    }

    /**
     * Gives back the slot [enter] took. [answer] is what came back: [Answer.RATE_LIMITED] lowers the limit,
     * [Answer.CLEAN] counts towards raising it, and [Answer.NONE] (no answer, or the service's own trouble) does neither.
     */
    fun leave(ticket: Int, answer: Answer) = state.update { current ->
        val left = current.copy(inFlight = current.inFlight - 1)
        when (answer) {
            Answer.RATE_LIMITED -> if (ticket == current.halvings) {
                left.copy(
                    limit = (minOf(current.limit ?: current.inFlight, current.inFlight) / 2).coerceAtLeast(1),
                    halvings = current.halvings + 1,
                    cleanAnswers = 0,
                )
            } else {
                left
            }

            Answer.CLEAN -> when {
                current.limit == null -> left
                current.cleanAnswers + 1 >= current.limit -> left.copy(limit = current.limit + 1, cleanAnswers = 0)
                else -> left.copy(cleanAnswers = current.cleanAnswers + 1)
            }

            Answer.NONE -> left
        }
    }

    /** Waits [millis] out for a rate limit, while which no call is let through. */
    suspend fun holdFor(millis: Long) {
        state.update { it.copy(rateLimitWaits = it.rateLimitWaits + 1) }
        try {
            delay(millis)
        } finally {
            state.update { it.copy(rateLimitWaits = it.rateLimitWaits - 1) }
        }
    }

    enum class Answer { RATE_LIMITED, CLEAN, NONE }

    /** [limit] is null until the first rate limit: as many calls at once as the caller sends. */
    private data class State(
        val inFlight: Int = 0,
        val limit: Int? = null,
        val halvings: Int = 0,
        val cleanAnswers: Int = 0,
        val rateLimitWaits: Int = 0,
    ) {
        val admits get() = rateLimitWaits == 0 && (limit == null || inFlight < limit)
    }
}
