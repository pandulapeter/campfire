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

    private fun isCrash(reason: Int, status: Int = 0, importance: Int = CACHED, isLowMemoryReported: Boolean = true) =
        record(reason, status, importance, isLowMemoryReported).isCrash

    private fun record(reason: Int, status: Int = 0, importance: Int = CACHED, isLowMemoryReported: Boolean = true) = androidExitRecord(
        reason = reason,
        status = status,
        importance = importance,
        isLowMemoryReported = isLowMemoryReported,
        processId = 12,
        time = 0,
        description = "the system’s words",
        details = { "" },
    )

    @Test
    fun `an exception and a native crash and a freeze are crashes wherever the app was`() =
        listOf(4, 5, 6).forEach { assertEquals(true, isCrash(it), "reason $it") }

    @Test
    fun `an end the user or an update or the system asked for is none`() =
        ((0..18) - setOf(2, 3, 4, 5, 6, 17) + 99).forEach { assertEquals(false, isCrash(it, importance = IN_FRONT), "reason $it") }

    @Test
    fun `a kill for memory is a crash only in front of the user`() {
        listOf(3, 17).forEach { reason ->
            assertEquals(false, isCrash(reason))
            assertEquals(true, isCrash(reason, importance = IN_FRONT))
        }
        assertEquals(false, isCrash(2, status = 9, isLowMemoryReported = false))
        assertEquals(true, isCrash(2, status = 9, importance = IN_FRONT, isLowMemoryReported = false))
    }

    @Test
    fun `a signal is a crash where it is one of a fault`() {
        assertEquals(true, isCrash(2, status = 11))
        assertEquals(false, isCrash(2, status = 9, importance = IN_FRONT))
        assertEquals(false, isCrash(2, status = 15))
    }

    @Test
    fun `the line names the time and the reason and the system’s own words`() = assertEquals(
        "1970-01-01T00:00:00Z, crashed in native code, status 11, in front, the system’s words",
        record(5, status = 11, importance = IN_FRONT).headline,
    )

    private companion object {
        const val IN_FRONT = 100
        const val CACHED = 400
    }
}
