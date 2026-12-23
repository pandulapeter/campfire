/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.setlists

import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.domain.api.setlists.DeleteSetlistUseCase
import com.pandulapeter.campfire.domain.api.setlists.RestoreSetlistUseCase
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SetlistDeletionControllerTest {

    private val setlist = Setlist(
        fileName = "gig.setlist.json",
        title = "Gig",
        description = "",
        date = LocalDate(2026, 12, 22),
        isArchived = false,
        entries = listOf(Setlist.Entry("a.cho", transposition = 3)),
        size = 0L,
    )
    private var deleted: RecentlyDeleted.Setlist? = RecentlyDeleted.Setlist(id = "1", deletedAt = 0, size = 0, setlist = setlist)
    private var isStorageFull = false
    private val restored = mutableListOf<Setlist>()
    private val reordersStopped = mutableListOf<String>()
    private var reported = listOf("gig.setlist.json", "other.setlist.json")
    private lateinit var messageSink: MessageSink

    private fun TestScope.delete() {
        messageSink = MessageSink(backgroundScope)
        SetlistDeletionController(
            messageSink = messageSink,
            stopReordering = { reordersStopped += it },
            followReportedFileNames = { follow -> reported = reported.mapNotNull(follow) },
            useCases = SetlistDeletionUseCases(
                delete = object : DeleteSetlistUseCase {
                    override suspend fun invoke(fileName: String) = deleted
                },
                restore = object : RestoreSetlistUseCase {
                    override suspend fun invoke(deleted: RecentlyDeleted.Setlist) {
                        check(!isStorageFull) { "No room." }
                        restored += deleted.setlist
                    }
                },
            ),
        ).deleteSetlist("gig.setlist.json", "Gig")
        runCurrent()
    }

    private fun messages() = messageSink.messageQueue.value.map { it.value }

    @Test
    fun `a deleted setlist is let go of and its message offers Undo`() = runTest {
        delete()
        assertEquals(listOf("gig.setlist.json"), reordersStopped)
        assertEquals(listOf("other.setlist.json"), reported)
        val message = assertIs<Message.SetlistDeleted>(messages().single())
        assertEquals("Gig", message.title)
        assertTrue(message.isKept)

        assertNotNull(message.undo).invoke()
        runCurrent()
        assertEquals(listOf(setlist), restored)
        assertEquals(1, messages().size)
    }

    @Test
    fun `a setlist whose file could not be read offers no Undo and says that no copy was kept`() = runTest {
        deleted = null
        delete()
        val message = assertIs<Message.SetlistDeleted>(messages().single())
        assertNull(message.undo)
        assertFalse(message.isKept)
    }

    @Test
    fun `a setlist no copy could be kept of says so and offers Undo`() = runTest {
        deleted = deleted?.copy(isKept = false)
        delete()
        val message = assertIs<Message.SetlistDeleted>(messages().single())
        assertFalse(message.isKept)
        assertNotNull(message.undo)
    }

    @Test
    fun `an Undo that failed is offered again`() = runTest {
        isStorageFull = true
        delete()
        assertNotNull(assertIs<Message.SetlistDeleted>(messages().single()).undo).invoke()
        runCurrent()
        assertEquals(Message.OperationFailed, messages()[1])

        isStorageFull = false
        assertNotNull(assertIs<Message.SetlistDeleted>(messages().last()).undo).invoke()
        runCurrent()
        assertEquals(listOf(setlist), restored)
        assertEquals(3, messages().size)
    }
}
