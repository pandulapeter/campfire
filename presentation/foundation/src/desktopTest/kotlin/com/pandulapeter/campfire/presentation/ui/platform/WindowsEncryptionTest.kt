/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import kotlin.io.path.createTempFile
import kotlin.io.path.deleteIfExists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class WindowsEncryptionTest {

    private val file = createTempFile("attachment", ".pdf").apply { writeText("content") }

    @AfterTest
    fun cleanUp() {
        file.deleteIfExists()
    }

    @Test
    fun `a file that is not encrypted is handed to another app as it is`() {
        file.toFile().removeWindowsEncryption()

        assertEquals("content", file.readText())
    }

    /** Only Windows, in an edition with encryption, can tell. */
    @Test
    fun `an encrypted file is decrypted before another app opens it`() {
        if (!file.encryptOnWindows()) return

        file.toFile().removeWindowsEncryption()

        assertFalse(file.isEncryptedByWindows)
        assertEquals("content", file.readText())
    }
}
