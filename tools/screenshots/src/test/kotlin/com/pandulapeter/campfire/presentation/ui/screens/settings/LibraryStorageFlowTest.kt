/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings_library
import com.pandulapeter.campfire.presentation.resources.settings_library_size_attachments
import com.pandulapeter.campfire.presentation.resources.settings_library_size_bytes
import com.pandulapeter.campfire.presentation.resources.settings_library_size_pictures
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openSettingsCategory
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlin.test.Test

/** What Settings says the library takes up on disk, part by part. */
@OptIn(ExperimentalTestApi::class)
internal class LibraryStorageFlowTest {

    @Test
    fun `the library's size names its pictures and attachments apart`() = runAppTest(
        // Named by a song, since the library lets go of a file no song names.
        libraryFiles = mapOf(
            "songs/campfire_tests-pictured.cho" to "{title: Pictured}\n{meta: attachment $ATTACHMENT Chart}\n{image: src=$PICTURE}\n".encodeToByteArray(),
            "files/$PICTURE" to ByteArray(PICTURE_BYTES),
            "files/$ATTACHMENT" to ByteArray(ATTACHMENT_BYTES),
        ),
    ) {
        openSettingsCategory(string(Res.string.settings_library))
        // Named apart within the line under the library's size, which shows once more than one part takes up space.
        val pictures = string(Res.string.settings_library_size_pictures, bytes(PICTURE_BYTES))
        val attachments = string(Res.string.settings_library_size_attachments, bytes(ATTACHMENT_BYTES))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            listOf(pictures, attachments).all { onAllNodes(hasText(it, substring = true)).fetchSemanticsNodes().isNotEmpty() }
        }
    }

    private fun AppTestScope.bytes(count: Int) = string(Res.string.settings_library_size_bytes, count.toString())

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val PICTURE = "0123456789abcdef.jpg"
        const val ATTACHMENT = "fedcba9876543210.pdf"
        const val PICTURE_BYTES = 100
        const val ATTACHMENT_BYTES = 200
    }
}
