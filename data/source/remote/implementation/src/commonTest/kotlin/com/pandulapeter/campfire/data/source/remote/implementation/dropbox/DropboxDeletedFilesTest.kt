/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.dropbox

import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.source.remote.testing.dropbox.FakeDropbox
import com.pandulapeter.campfire.data.source.remote.testing.dropbox.FakeDropboxError
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A deleted library file brought back from Dropbox's history, and every refusal of that read as "not restored". */
class DropboxDeletedFilesTest {

    private val dropbox = FakeDropbox()

    @Test
    fun `the newest revision of a deleted file is restored at its own path`() = runTest {
        deleteAfterWriting("one", "two")

        assertTrue(restore())
        assertContentEquals("two".encodeToByteArray(), dropbox.entry(PATH)?.bytes)
    }

    @Test
    fun `a revision Dropbox will not restore gives way to the one below it - three at most`() = runTest {
        deleteAfterWriting("one", "two", "three", "four")
        val newestFirst = dropbox.revisionsOf(PATH).map { it.revision!! }

        dropbox.unrestorableRevisions += newestFirst.take(3)
        assertFalse(restore())
        assertEquals(3, dropbox.requests.count { it.call == "files/restore" })

        dropbox.unrestorableRevisions -= newestFirst[2]
        assertTrue(restore())
        assertContentEquals("two".encodeToByteArray(), dropbox.entry(PATH)?.bytes)
    }

    @Test
    fun `a name with no history is not restored`() = runTest {
        assertFalse(restore())

        deleteAfterWriting("one")
        dropbox.forgetDeletedFiles()
        assertFalse(restore())
    }

    @Test
    fun `a connection without the scope restores nothing and fails nothing`() = runTest {
        deleteAfterWriting("one")
        dropbox.answerInstead = { FakeDropboxError(status = 401, summary = "missing_scope") }

        assertFalse(restore())
    }

    @Test
    fun `a restore refused for a full account restores nothing and fails nothing`() = runTest {
        deleteAfterWriting("one")
        dropbox.answerInstead = { if (it.call == "files/restore") FakeDropboxError(status = 409, summary = "insufficient_space") else null }

        assertFalse(restore())
    }

    @Test
    fun `a name the folder holds again needs no restore`() = runTest {
        deleteAfterWriting("one")
        val again = dropbox.write(PATH, "again".encodeToByteArray())

        assertTrue(restore())
        assertEquals(again.revision, dropbox.entry(PATH)?.revision)
    }

    private suspend fun TestScope.restore() = providerOf(dropbox).restoreDeleted(LibraryCollections.FILES, NAME)

    private fun deleteAfterWriting(vararg versions: String) {
        versions.forEach { dropbox.write(PATH, it.encodeToByteArray()) }
        dropbox.delete(PATH)
    }

    private companion object {
        const val NAME = "0123456789abcdef.png"
        const val PATH = "/files/$NAME"
    }
}
