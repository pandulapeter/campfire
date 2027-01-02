/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.setlists

import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.setlist.SetlistItem
import com.pandulapeter.campfire.data.model.setlist.items
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
internal class SetlistBreakEditingTest {

    private val interval = Setlist.Break(title = "Interval", length = 20.minutes)
    private val gig = Setlist(
        fileName = "gig.setlist.json",
        title = "Gig",
        description = "",
        date = LocalDate(2027, 1, 2),
        isArchived = false,
        entries = listOf(Setlist.Entry("a.cho"), Setlist.Entry("b.cho", breaks = listOf(interval)), Setlist.Entry("c.cho")),
        size = 0,
    )
    private val files = FakeSetlistFiles(gig)

    @Test
    fun `a break goes after the row it was asked for at and without one to the end`() = runTest {
        val editing = editing(MessageSink(this))
        assertTrue(editing.addBreak(gig.fileName, afterItemId = "b.cho", title = " Tea ", length = null).await())
        assertTrue(editing.addBreak(gig.fileName, afterItemId = null, title = "", length = 5.minutes).await())
        assertEquals(listOf("a.cho", "Interval", "b.cho", "Tea", "c.cho", ""), rows())
        assertEquals(5.minutes, files[gig.fileName]?.closingBreaks?.single()?.length)
    }

    @Test
    fun `a removed break is offered back and comes back where it stood`() = runTest {
        val messageSink = MessageSink(this)
        editing(messageSink).removeBreak(gig.fileName, breakId())
        runCurrent()
        assertEquals(listOf("a.cho", "b.cho", "c.cho"), rows())

        val message = messageSink.messageQueue.value.single().value as Message.SetlistBreakRemoved
        message.undo()
        runCurrent()
        assertEquals(gig, files[gig.fileName])
    }

    @Test
    fun `a break that opened the setlist comes back first`() = runTest {
        val messageSink = MessageSink(this)
        files.write(gig.copy(entries = listOf(Setlist.Entry("a.cho", breaks = listOf(interval)))))
        editing(messageSink).removeBreak(gig.fileName, breakId())
        runCurrent()
        (messageSink.messageQueue.value.single().value as Message.SetlistBreakRemoved).undo()
        runCurrent()
        assertEquals(listOf("Interval", "a.cho"), rows())
    }

    @Test
    fun `a form about a break or a song that is gone by then is told that nothing was written`() = runTest {
        val editing = editing(MessageSink(this))
        assertFalse(editing.editBreak(gig.fileName, itemId = "//break:3::Gone", title = "New", length = null).await())
        assertFalse(editing.setSongNote(gig.fileName, songFileName = "gone.cho", note = "Hello").await())
        assertFalse(editing.addBreak("gone.setlist.json", afterItemId = null, title = "", length = null).await())
        assertEquals(gig, files[gig.fileName])
    }

    @Test
    fun `an archived setlist takes neither a note nor a break`() = runTest {
        files.write(gig.copy(isArchived = true))
        val editing = editing(MessageSink(this))
        assertFalse(editing.setSongNote(gig.fileName, songFileName = "a.cho", note = "Hello").await())
        assertFalse(editing.addBreak(gig.fileName, afterItemId = null, title = "", length = null).await())
        assertEquals(gig.entries, files[gig.fileName]?.entries)
    }

    @Test
    fun `a note is written on its song’s place alone and taken away when emptied`() = runTest {
        val editing = editing(MessageSink(this))
        assertTrue(editing.setSongNote(gig.fileName, songFileName = "B.cho", note = " Capo on ").await())
        assertEquals(listOf("", "Capo on", ""), files[gig.fileName]?.entries?.map { it.note })
        assertTrue(editing.setSongNote(gig.fileName, songFileName = "b.cho", note = " ").await())
        assertEquals(gig, files[gig.fileName])
    }

    private fun editing(messageSink: MessageSink) = SetlistBreakEditing(messageSink) { fileName, transform ->
        files(fileName) { if (it.isArchived) it else transform(it) }?.takeUnless { it.isArchived }
    }

    private fun breakId() = files[gig.fileName]!!.items.first { it is SetlistItem.Break }.id

    /** The songs by their files and the breaks by their titles, as the setlist plays them. */
    private fun rows() = files[gig.fileName]?.items?.map { if (it is SetlistItem.Break) it.setlistBreak.title else it.id }
}
