/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingRole
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingTrack
import com.pandulapeter.campfire.data.model.groove.GrooveOrigin
import com.pandulapeter.campfire.data.model.groove.StoredBackingDraft
import com.pandulapeter.campfire.presentation.ui.state.DebouncedWrite
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class BackingDraftTest {

    private val stored = CompletableDeferred<String?>()
    private val written = mutableListOf<String>()
    private val storedWrite = DebouncedWrite<StoredBackingDraft> { written += it.text }
    private val strum = BackingStyle(
        name = "Strum",
        tracks = listOf(BackingTrack(name = null, instrument = "guitar", pattern = BackingPattern.Strum)),
    )
    private val waltz = BackingStyle(
        name = "Waltz",
        tracks = listOf(BackingTrack(name = null, instrument = "bass", pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Note(BackingRole.ROOT)))))),
        beats = 3,
    )

    /** The first two built-ins unreadable or of another meter, so that the first one of 4/4 that reads is the start. */
    private suspend fun read(id: String) = when (id) {
        BuiltInBackingStyles.ids[0] -> error("unreadable")
        BuiltInBackingStyles.ids[1] -> waltz
        else -> strum
    }

    @Test
    fun `nothing is shown before the stored draft is read and then the first readable built in of 4 4 is the start`() = runTest(UnconfinedTestDispatcher()) {
        val draft = BackingDraft(backgroundScope, { stored.await()?.let { StoredBackingDraft(text = it, origin = null) } }, storedWrite::set, ::read)
        assertNull(draft.text.value)
        stored.complete(null)
        assertEquals(BackingDraftText.of(bpm = 120, style = strum), draft.text.value)
    }

    @Test
    fun `a stored draft wins over the start and an edit not yet written wins over both`() = runTest(UnconfinedTestDispatcher()) {
        val draft = BackingDraft(backgroundScope, { stored.await()?.let { StoredBackingDraft(text = it, origin = null) } }, storedWrite::set, ::read)
        stored.complete("stored")
        assertEquals("stored", draft.text.value)
        draft.update { "edited" }
        assertEquals("edited", draft.text.value)
    }

    @Test
    fun `two edits made before the draft is read again both reach it`() = runTest {
        val draft = BackingDraft(backgroundScope, { stored.await()?.let { StoredBackingDraft(text = it, origin = null) } }, storedWrite::set, ::read)
        stored.complete("stored")
        runCurrent()
        // Nothing runs between the two, so the draft's text does not emit the first edit before the second is made.
        draft.update { it + "a" }
        draft.update { it + "b" }
        storedWrite.takeWaiting()()
        assertEquals(listOf("storedab"), written)
    }

    @Test
    fun `an edit that changes nothing writes nothing`() = runTest(UnconfinedTestDispatcher()) {
        val draft = BackingDraft(backgroundScope, { stored.await()?.let { StoredBackingDraft(text = it, origin = null) } }, storedWrite::set, ::read)
        stored.complete("stored")
        assertNull(draft.update { it })
        storedWrite.takeWaiting()()
        assertEquals(emptyList(), written)
    }

    @Test
    fun `an undo restores the text before the edit and a redo the one after`() = runTest(UnconfinedTestDispatcher()) {
        val draft = storedDraft()
        draft.update { it + "a" }
        assertEquals("stored", draft.undo())
        assertEquals("stored", draft.text.value)
        assertEquals(false, draft.canUndo.value)
        assertEquals("storeda", draft.redo())
        assertEquals("storeda", draft.text.value)
        assertEquals(false, draft.canRedo.value)
    }

    @Test
    fun `a new edit clears what could be redone`() = runTest(UnconfinedTestDispatcher()) {
        val draft = storedDraft()
        draft.update { it + "a" }
        draft.undo()
        draft.update { it + "b" }
        assertEquals(false, draft.canRedo.value)
        assertNull(draft.redo())
        assertEquals("storedb", draft.text.value)
    }

    @Test
    fun `tempo steps in a row are undone as one`() = runTest(UnconfinedTestDispatcher()) {
        val draft = storedDraft()
        repeat(3) { draft.update(merge = "tempo") { it + "+" } }
        assertEquals("stored", draft.undo())
        assertNull(draft.undo())
    }

    @Test
    fun `a tempo step continues the run of tempo steps until another edit or an undo`() = runTest(UnconfinedTestDispatcher()) {
        val draft = storedDraft()
        assertFalse(draft.continues("tempo"))
        draft.update(merge = "tempo") { it + "+" }
        assertTrue(draft.continues("tempo"))
        assertFalse(draft.continues(null))
        draft.update { it + "a" }
        assertFalse(draft.continues("tempo"))
        draft.update(merge = "tempo") { it + "+" }
        draft.undo()
        assertFalse(draft.continues("tempo"))
    }

    @Test
    fun `an undo ends a merge so the next tempo step is undone alone`() = runTest(UnconfinedTestDispatcher()) {
        val draft = storedDraft()
        draft.update { it + "a" }
        draft.update(merge = "tempo") { it + "+" }
        draft.undo()
        draft.update(merge = "tempo") { it + "-" }
        assertEquals("storeda", draft.undo())
        assertEquals("stored", draft.undo())
    }

    @Test
    fun `the stack keeps the last fifty edits`() = runTest(UnconfinedTestDispatcher()) {
        val draft = storedDraft()
        repeat(BackingDraft.MAX_UNDO_STEPS + 5) { index -> draft.update { "edit $index" } }
        var undone = 0
        while (draft.undo() != null) undone++
        assertEquals(BackingDraft.MAX_UNDO_STEPS, undone)
        assertEquals("edit 4", draft.text.value)
    }

    @Test
    fun `the reading of every text the draft writes is kept for the screen and a new one is read for another text`() = runTest(UnconfinedTestDispatcher()) {
        val draft = storedDraft()
        val edited = draft.update { it + "a" }!!
        val read = draft.readingOf(edited)
        assertSame(read, draft.readingOf(edited))
        val undone = draft.undo()!!
        assertSame(draft.readingOf(undone), draft.readingOf("stored"))
        val redone = draft.redo()!!
        val redoneReading = draft.readingOf(redone)
        assertSame(redoneReading, draft.readingOf("storeda"))
        assertNotSame(redoneReading, draft.readingOf("other"))
    }

    @Test
    fun `a draft naming no key keeps the reading of the text its first edit wrote with the key named`() = runTest(UnconfinedTestDispatcher()) {
        val draft = BackingDraft(backgroundScope, { stored.await()?.let { StoredBackingDraft(text = it, origin = null) } }, storedWrite::set, ::read)
        val unnamed = BackingDraftText.of(bpm = 120, style = strum).replace("{key: G}\n", "")
        stored.complete(unnamed)
        val written = draft.update { BackingDraftText.withTempo(it, 130) }!!
        val reading = draft.readingOf(written)
        assertEquals("G", reading.namedKey)
        assertSame(reading, draft.readingOf(written))
    }

    @Test
    fun `the start is named by the built in it plays and a stored draft by the origin kept with it`() = runTest(UnconfinedTestDispatcher()) {
        val started = BackingDraft(backgroundScope, { null }, storedWrite::set, ::read)
        assertEquals(GrooveOrigin.BuiltIn(BuiltInBackingStyles.ids[2]), started.origin.value)
        val origin = GrooveOrigin.Library(fileName = "folk.groove", text = "folk")
        val restored = BackingDraft(backgroundScope, { StoredBackingDraft(text = "stored", origin = origin) }, storedWrite::set, ::read)
        assertEquals(origin, restored.origin.value)
    }

    @Test
    fun `a pick takes its origin and an undo of it puts the one before it back`() = runTest(UnconfinedTestDispatcher()) {
        val draft = storedDraft()
        val folk = GrooveOrigin.Library(fileName = "folk.groove", text = "folk")
        draft.pick(folk) { it + "folk" }
        assertEquals(folk, draft.origin.value)
        draft.update { it + "edited" }
        assertEquals(folk, draft.origin.value)
        draft.undo()
        draft.undo()
        assertNull(draft.origin.value)
        draft.redo()
        assertEquals(folk, draft.origin.value)
    }

    @Test
    fun `a pick of the groove the draft holds takes its origin without an undo step`() = runTest(UnconfinedTestDispatcher()) {
        val draft = storedDraft()
        assertNull(draft.pick(GrooveOrigin.BuiltIn("rock")) { it })
        assertEquals(GrooveOrigin.BuiltIn("rock"), draft.origin.value)
        assertEquals(false, draft.canUndo.value)
    }

    @Test
    fun `a save names the origin the draft is written with and takes no undo step`() = runTest {
        val origins = mutableListOf<GrooveOrigin?>()
        val draftWithOrigins = DebouncedWrite<StoredBackingDraft> { origins += it.origin }
        val saved = BackingDraft(backgroundScope, { StoredBackingDraft(text = "stored", origin = null) }, draftWithOrigins::set, ::read)
        runCurrent()
        saved.saved(GrooveOrigin.Library(fileName = "new.groove", text = "new"))
        draftWithOrigins.takeWaiting()()
        assertEquals(listOf<GrooveOrigin?>(GrooveOrigin.Library(fileName = "new.groove", text = "new")), origins)
        assertEquals(false, saved.canUndo.value)
    }

    @Test
    fun `starting over is the start as one undo step`() = runTest(UnconfinedTestDispatcher()) {
        val draft = storedDraft()
        val start = draft.starting()
        draft.pick(start.origin) { start.text }
        assertEquals(BackingDraftText.of(bpm = 120, style = strum), draft.text.value)
        assertEquals(GrooveOrigin.BuiltIn(BuiltInBackingStyles.ids[2]), draft.origin.value)
        assertEquals("stored", draft.undo())
    }

    @Test
    fun `a new groove is one undo step with no origin and an undo brings the old groove and its origin back`() = runTest(UnconfinedTestDispatcher()) {
        val draft = storedDraft()
        val folk = GrooveOrigin.Library(fileName = "folk.groove", text = "folk")
        val picked = draft.pick(folk) { BackingDraftText.of(bpm = 120, style = strum) }
        draft.pick(origin = null) { BackingDraftText.withNewGroove(it, "New groove") }
        assertNull(draft.origin.value)
        assertEquals(emptyList(), draft.text.value?.let { BackingDraftText.styleOf(it) }?.tracks)
        assertEquals(picked, draft.undo())
        assertEquals(folk, draft.origin.value)
    }

    @Test
    fun `a section’s groove keeps an origin of its own which an undo puts back and a cleared groove lets go of`() = runTest(UnconfinedTestDispatcher()) {
        val draft = storedDraft()
        val song = GrooveOrigin.BuiltIn("strum")
        draft.pick(song) { BackingDraftText.of(bpm = 120, style = strum) }
        val folk = GrooveOrigin.Library(fileName = "folk.groove", text = "folk")
        val waltzLike = waltz.copy(name = "Folk", beats = 4).normalized()
        draft.pick(folk, groove = "Folk") { BackingDraftText.withSectionGroove(it, 0, waltzLike) }
        assertEquals(song, draft.origin.value)
        assertEquals(mapOf("Folk" to folk), draft.grooveOrigins.value)
        assertEquals(folk, draft.originOf("Folk"))
        assertEquals(song, draft.originOf(null))
        draft.saved(GrooveOrigin.BuiltIn("folk"), groove = "Folk")
        assertEquals(GrooveOrigin.BuiltIn("folk"), draft.originOf("Folk"))
        draft.update { BackingDraftText.withSectionGroove(it, 0, null) }
        assertEquals(emptyMap(), draft.grooveOrigins.value)
        draft.undo()
        assertEquals(mapOf<String, GrooveOrigin>("Folk" to GrooveOrigin.BuiltIn("folk")), draft.grooveOrigins.value)
        draft.undo()
        assertEquals(emptyMap(), draft.grooveOrigins.value)
        assertEquals(song, draft.origin.value)
    }

    private fun TestScope.storedDraft() = BackingDraft(backgroundScope, { stored.await()?.let { StoredBackingDraft(text = it, origin = null) } }, storedWrite::set, ::read).also {
        stored.complete("stored")
    }
}
