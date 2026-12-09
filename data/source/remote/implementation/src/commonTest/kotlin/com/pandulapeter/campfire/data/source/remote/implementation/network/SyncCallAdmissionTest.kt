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

import com.pandulapeter.campfire.data.source.remote.implementation.network.SyncCallAdmission.Answer
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** How many calls of a transport go at once: as many as sent until a rate limit, then the service's pace. */
class SyncCallAdmissionTest {

    @Test
    fun `a rate limit halves how many calls go at once`() = runTest {
        val admission = SyncCallAdmission()
        val tickets = List(8) { admission.enter() }
        admission.leave(tickets.first(), Answer.RATE_LIMITED)
        tickets.drop(1).forEach { admission.leave(it, Answer.NONE) }
        assertEquals(expected = 4, actual = admitted(admission, waiting = 8))
    }

    /** The calls in flight together are limited together, for the same moment of the service's. */
    @Test
    fun `calls sent together and limited together halve it once`() = runTest {
        val admission = SyncCallAdmission()
        val tickets = List(8) { admission.enter() }
        tickets.forEach { admission.leave(it, Answer.RATE_LIMITED) }
        assertEquals(expected = 4, actual = admitted(admission, waiting = 8))
    }

    @Test
    fun `as many clean answers as calls let through raise it by one`() = runTest {
        val admission = SyncCallAdmission()
        val tickets = List(4) { admission.enter() }
        tickets.forEach { admission.leave(it, Answer.RATE_LIMITED) }
        repeat(2) { admission.leave(admission.enter(), Answer.CLEAN) }
        assertEquals(expected = 3, actual = admitted(admission, waiting = 8))
    }

    /** How many of [waiting] calls asking at once are let through. */
    private fun TestScope.admitted(admission: SyncCallAdmission, waiting: Int): Int {
        var admitted = 0
        val calls = List(waiting) { launch { admission.enter().also { admitted++ } } }
        runCurrent()
        calls.forEach { it.cancel() }
        return admitted
    }
}
