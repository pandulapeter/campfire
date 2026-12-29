/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.shared

import com.pandulapeter.campfire.data.model.setlist.ParsedSetlist
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.source.local.api.SetlistComparison
import com.pandulapeter.campfire.data.source.local.api.SetlistLocalSource
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals

class SharedCopyContentsTest {

    @Test
    fun `a setlist’s songs are named as its document names them however this device lists them`() = runTest {
        val setlist = Setlist(
            fileName = "gig.setlist.json",
            title = "Gig",
            description = "",
            date = LocalDate(2026, 12, 24),
            isArchived = false,
            // Escaped, so that no editor or formatter folds the two forms into one.
            entries = listOf(Setlist.Entry(songFileName = "caf\u00e9.cho")),
            size = 0,
        )
        val contents = SharedCopyContentsImpl(
            setlistLocalSource = object : SetlistLocalSource by unused() {
                override suspend fun parseSetlist(document: String) = ParsedSetlist(setlist = setlist, isDated = true)
            },
            setlistComparison = object : SetlistComparison by unused() {
                override fun songFilesNamedBy(bytes: ByteArray) = setOf("cafe\u0301.cho", " ")
            },
            songLocalSource = unused(),
            archiveLocalSource = unused(),
        )

        assertEquals(listOf("cafe\u0301.cho"), contents.setlistSongFileNames(byteArrayOf()))
    }

    /** A collaborator that fails whatever is asked of it. */
    private inline fun <reified T : Any> unused() =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ -> error("${method.name} is not to be called.") } as T
}
