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

import com.pandulapeter.campfire.data.model.importing.ImportedFile
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class OpenedFilesTest {

    @Test
    fun `each request is said to have come before its files are read`() = runTest {
        val files = flowOf(listOf("one.cho"), listOf("two.cho", "three.cho")).readAnnounced { paths -> paths.map { ImportedFile.unread(it) } }
        assertEquals(
            listOf(emptyList(), listOf("one.cho"), emptyList(), listOf("two.cho", "three.cho")),
            files.toList().map { read -> read.map { it.name } },
        )
    }
}
