/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform.exits

import kotlin.test.Test
import kotlin.test.assertEquals

class AndroidExitRecordTest {

    private fun isCrash(
        reason: Int,
        status: Int = 0,
        importance: Int = IN_FRONT,
        isLowMemoryReported: Boolean = true,
        words: String = "the system’s words",
    ) = androidExitRecord(
        reason = reason,
        status = status,
        importance = importance,
        isLowMemoryReported = isLowMemoryReported,
        processId = 12,
        time = 0,
        words = words,
        details = { "" },
    ).isCrash

    @Test
    fun `an exception and a native crash and a freeze and a kill for memory are crashes`() =
        listOf(3, 4, 5, 6).forEach { assertEquals(true, isCrash(it), "reason $it") }

    @Test
    fun `nothing that ended the app out of the user’s sight is a crash`() = listOf(125, 230, 300, 325, 400).forEach { importance ->
        (0..18).forEach { reason ->
            listOf(9, 11).forEach { status ->
                val isCrash = isCrash(reason, status, importance, isLowMemoryReported = false, words = MEMORY_LIMITED)
                assertEquals(false, isCrash, "reason $reason, status $status, importance $importance")
            }
        }
    }

    @Test
    fun `an app beside another one is in the user’s sight`() = assertEquals(true, isCrash(6, importance = 200))

    @Test
    fun `an end the user or an update or the system asked for is none`() =
        ((0..18) - setOf(2, 3, 4, 5, 6) + 99).forEach { assertEquals(false, isCrash(it), "reason $it") }

    @Test
    fun `a process ended for passing its own memory limit is told by the system’s words`() =
        assertEquals(true, isCrash(13, words = MEMORY_LIMITED))

    @Test
    fun `a signal is a crash where it is one of a fault or stands for a kill for memory`() {
        assertEquals(true, isCrash(2, status = 11))
        assertEquals(true, isCrash(2, status = 9, isLowMemoryReported = false))
        assertEquals(false, isCrash(2, status = 9))
        assertEquals(false, isCrash(2, status = 15))
    }

    private companion object {
        const val IN_FRONT = 100
        const val MEMORY_LIMITED = "reason=13 (OTHER KILLS BY SYSTEM) description=MemoryLimiter:AnonSwap"
    }
}
