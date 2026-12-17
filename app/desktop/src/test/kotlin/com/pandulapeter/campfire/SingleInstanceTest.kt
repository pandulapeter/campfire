/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class SingleInstanceTest {

    private val dataDirectory: File = Files.createTempDirectory("campfire-instance").toFile()

    @AfterTest
    fun deleteDataDirectory() {
        dataDirectory.deleteRecursively()
    }

    @Test
    fun `a hand-over is acknowledged only by an instance that takes it`() {
        val received = mutableListOf<List<String>>()
        var isTaking = true
        startListeningForOtherInstances(dataDirectory) { arguments ->
            received += arguments
            isTaking
        }
        val arguments = listOf("/songs/with a\nline break.cho", "campfire://tuner")
        assertTrue(sendArguments(dataDirectory, arguments))
        assertEquals(listOf(arguments), received)
        isTaking = false
        assertFalse(sendArguments(dataDirectory, arguments))
    }
}
