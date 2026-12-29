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

class IosExitRecordTest {

    private val tree = """
        {"callStackPerThread": true, "note": "a \" { [ , : b", "callStacks": [
          {"threadAttributed": false, "callStackRootFrames": [{"binaryName": "other", "address": 1}]},
          {"threadAttributed": true, "callStackRootFrames": [{
            "binaryUUID": "70B89F27-1634-3580-A695-57CDB41D7743", "offsetIntoBinaryTextSegment": 4096, "sampleCount": 1,
            "binaryName": "Campfire", "address": 4299161600, "subFrames": [
              {"binaryUUID": "AAAA", "offsetIntoBinaryTextSegment": 16, "sampleCount": 2, "binaryName": "UIKitCore", "address": 8192},
              {"binaryUUID": "70B89F27-1634-3580-A695-57CDB41D7743", "offsetIntoBinaryTextSegment": 8192, "sampleCount": 9,
               "binaryName": "Campfire", "address": 4299165696}
            ]}]}
        ]}
    """

    private fun record(signal: Int? = null, hangSeconds: Double? = null) = iosExitRecord(
        from = 0,
        until = 60_000,
        index = 0,
        processId = null,
        build = "Campfire 6.3.0 (630)",
        signal = signal,
        hangSeconds = hangSeconds,
        reasons = listOf("Signal 11", ""),
        stackTree = { tree },
    )

    @Test
    fun `a crash names the build and each binary’s UUID and load address`() {
        val record = record(signal = 11)
        assertEquals("by 1970-01-01T00:01:00Z, crashed, Campfire 6.3.0 (630)", record.headline)
        assertEquals(
            """
            Signal 11
              #0 Campfire 0x100400000 +4096
              #1 Campfire 0x100401000 +8192
            Campfire 70B89F27-1634-3580-A695-57CDB41D7743 loaded at 0x1003ff000
            """.trimIndent(),
            record.details(),
        )
    }

    @Test
    fun `a long hang is a crash and a short one is not`() {
        assertEquals(true, record(hangSeconds = 5.0).isCrash)
        assertEquals(false, record(hangSeconds = 0.6).isCrash)
    }

    @Test
    fun `only an abort can be an exception nobody caught`() {
        assertEquals(true, record(signal = 6).mayBeException)
        assertEquals(false, record(signal = 11).mayBeException)
        assertEquals(false, record(hangSeconds = 9.0).mayBeException)
    }

    @Test
    fun `a tree that is none is an empty stack`() = listOf("", "{", "[]", "{}", """{"callStacks": 3}""", """{"callStacks": [{}]}""")
        .forEach { assertEquals("", stackOf(it)) }

    @Test
    fun `a tree cut short is read as far as it goes`() = tree.indices.forEach { stackOf(tree.take(it)) }

    @Test
    fun `a stack as deep as an endless recursion leaves is read to its bound`() {
        val frame = """{"binaryName": "Campfire", "address": 5, "sampleCount": 1, "subFrames": ["""
        val json = """{"callStacks": [{"callStackRootFrames": [""" + frame.repeat(5_000) + "]}".repeat(5_000) + "]}]}"
        assertEquals(61, stackOf(json).lines().size)
    }
}
