/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.setlists

import com.pandulapeter.campfire.data.model.setlist.ParsedSetlist
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.domain.implementation.FakeRecentlyDeletedRepository
import com.pandulapeter.campfire.domain.implementation.SetlistRepositoryStub
import com.pandulapeter.campfire.domain.implementation.testSetlist
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class RestoreSetlistUseCaseImplTest {

    @Test
    fun `a restored setlist replaces nothing and is listed under the name it was given`() = runTest {
        val files = mutableMapOf("gig.setlist.json" to testSetlist("gig.setlist.json", title = "Another gig"))
        val listed = mutableListOf<Setlist>()
        val recentlyDeleted = FakeRecentlyDeletedRepository()
        val restore = RestoreSetlistUseCaseImpl(
            recentlyDeleted,
            object : SetlistRepositoryStub() {
                override suspend fun importSetlist(setlist: Setlist, shouldReplace: Boolean): Setlist {
                    val name = if (shouldReplace || setlist.fileName !in files) setlist.fileName else "gig_(2).setlist.json"
                    return setlist.copy(fileName = name).also { files[name] = it }
                }

                override suspend fun adoptImported(setlists: Collection<Setlist>) {
                    listed += setlists
                }

                override suspend fun loadSetlistDocument(fileName: String) = fileName.takeIf { it in files }

                override suspend fun parseSetlist(document: String) = ParsedSetlist(files.getValue(document).copy(fileName = "parsed.setlist.json", size = 0), isDated = true)
            },
        )

        val deleted = recentlyDeleted.addSetlist(testSetlist("gig.setlist.json", title = "Gig", entries = listOf("a.cho")))
        restore(deleted)
        // A second press, of the message's Undo or the list's Restore, brings back nothing twice.
        restore(deleted)

        assertEquals("Another gig", files.getValue("gig.setlist.json").title)
        assertEquals(listOf(testSetlist("gig_(2).setlist.json", title = "Gig", entries = listOf("a.cho"))), listed)
    }

    @Test
    fun `a setlist that is there already is said to have been put back rather than written`() = runTest {
        val gig = testSetlist("gig.setlist.json", title = "Gig")
        val recentlyDeleted = FakeRecentlyDeletedRepository()
        val confirmed = mutableListOf<Pair<String, String>>()
        val restore = RestoreSetlistUseCaseImpl(
            recentlyDeleted,
            object : SetlistRepositoryStub() {
                override suspend fun loadSetlistDocument(fileName: String) = "stored"

                override suspend fun parseSetlist(document: String) = ParsedSetlist(gig.copy(fileName = "parsed.setlist.json", size = 0), isDated = true)

                override suspend fun confirmRestored(fileName: String, document: String): Boolean {
                    confirmed += fileName to document
                    return true
                }
            },
        )

        restore(recentlyDeleted.addSetlist(gig))

        assertEquals(listOf("gig.setlist.json" to "stored"), confirmed)
    }
}
