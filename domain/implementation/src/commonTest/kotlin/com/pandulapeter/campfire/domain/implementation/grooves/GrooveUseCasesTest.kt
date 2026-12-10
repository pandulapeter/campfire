/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.grooves

import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingTrack
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.domain.implementation.FakeGrooveRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A groove saved, listed, renamed, and deleted through the use cases the Backing screen calls. */
class GrooveUseCasesTest {

    private val repository = FakeGrooveRepository()

    @Test
    fun `a style saved as new is the style block alone and reads back as the style it was`() = runTest {
        val groove = assertNotNull(SaveGrooveUseCaseImpl(repository)(FOLK, fileName = null, expectedText = null))

        assertEquals("folk_strum.groove", groove.fileName)
        assertEquals(ChordProBacking.linesOf(FOLK).joinToString("\n", postfix = "\n"), repository.files["folk_strum.groove"])
        assertEquals(listOf(FOLK.normalized()), ChordProBacking.stylesIn(groove.text))
    }

    @Test
    fun `a save over a groove its file no longer holds as opened writes nothing`() = runTest {
        val save = SaveGrooveUseCaseImpl(repository)
        val opened = assertNotNull(save(FOLK, fileName = null, expectedText = null))
        repository.files[opened.fileName] = "{x_campfire_start_of_groove: label=\"Folk strum\" time=\"3/4\"}\n"

        assertNull(save(FOLK.copy(beats = 6), fileName = opened.fileName, expectedText = opened.text))
        assertNull(save(FOLK.copy(beats = 6), fileName = "gone.groove", expectedText = opened.text))

        assertEquals(setOf(opened.fileName), repository.files.keys)
        assertEquals(3, ChordProBacking.stylesIn(repository.files.getValue(opened.fileName)).single().beats)
    }

    @Test
    fun `saving as new twice numbers the second and saving over one keeps its name`() = runTest {
        val save = SaveGrooveUseCaseImpl(repository)
        val first = assertNotNull(save(FOLK, fileName = null, expectedText = null))
        save(FOLK, fileName = null, expectedText = null)
        save(FOLK.copy(beats = 3), fileName = first.fileName, expectedText = null)

        assertEquals(setOf("folk_strum.groove", "folk_strum_2.groove"), repository.files.keys)
        assertEquals(3, ChordProBacking.stylesIn(repository.files.getValue("folk_strum.groove")).single().beats)
        LoadGroovesUseCaseImpl(repository)()
        assertEquals(2, GetGroovesUseCaseImpl(repository)().first().data?.size)
    }

    @Test
    fun `a new groove whose style has no name is refused and nothing is written`() = runTest {
        assertFailsWith<IllegalArgumentException> { SaveGrooveUseCaseImpl(repository)(FOLK.copy(name = " "), fileName = null, expectedText = null) }
        assertEquals(emptyMap(), repository.files)
    }

    @Test
    fun `a style with no name saved over a library groove is written`() = runTest {
        repository.files["notes.groove"] = "Not a style"

        SaveGrooveUseCaseImpl(repository)(FOLK.copy(name = ""), fileName = "notes.groove", expectedText = null)

        assertEquals(listOf(""), ChordProBacking.stylesIn(repository.files.getValue("notes.groove")).map { it.name })
    }

    @Test
    fun `a step edit saved over a groove keeps every line and attribute this version cannot read`() = runTest {
        val text = "{x_campfire_start_of_groove: label=\"Later\" time=\"4/4\" humanize=\"0.2\"}\n" +
            "{x_campfire_track: kick:  x . Q .}\n" +
            "{x_campfire_track: sitar: R . 5 . ; tone=\"drone\"}\n" +
            "{x_campfire_future: 1}\n"
        repository.files["later.groove"] = text
        val style = ChordProBacking.stylesIn(text).single()
        val edited = style.copy(tracks = style.tracks + BackingTrack(name = null, instrument = "bass", pattern = BackingPattern.Steps(emptyList())))

        assertNotNull(SaveGrooveUseCaseImpl(repository)(edited, fileName = "later.groove", expectedText = text))

        val saved = repository.files.getValue("later.groove")
        assertEquals(edited.normalized(), ChordProBacking.stylesIn(saved).single())
        assertEquals(listOf("{x_campfire_future: 1}"), ChordProBacking.linesBesideStyles(saved))
        assertTrue(saved.startsWith(text.lines().take(3).joinToString("\n")))
    }

    @Test
    fun `a rename gives the style its new name and moves the file`() = runTest {
        val saved = assertNotNull(SaveGrooveUseCaseImpl(repository)(FOLK, fileName = null, expectedText = null))

        val renamed = RenameGrooveUseCaseImpl(repository)(saved.fileName, "Waltz")

        assertEquals("waltz.groove", renamed?.fileName)
        assertEquals(listOf("Waltz"), ChordProBacking.stylesIn(repository.files.getValue("waltz.groove")).map { it.name })
        assertEquals(setOf("waltz.groove"), repository.files.keys)
    }

    @Test
    fun `a rename of a groove that is gone or holds no style writes nothing`() = runTest {
        repository.files["notes.groove"] = "Not a style"

        assertNull(RenameGrooveUseCaseImpl(repository)("gone.groove", "Waltz"))
        assertNull(RenameGrooveUseCaseImpl(repository)("notes.groove", "Waltz"))
        assertEquals(mapOf("notes.groove" to "Not a style"), repository.files)
    }

    @Test
    fun `a rename to a blank name answers the groove unchanged and writes nothing`() = runTest {
        val saved = assertNotNull(SaveGrooveUseCaseImpl(repository)(FOLK, fileName = null, expectedText = null))
        val before = repository.files.toMap()

        assertEquals(saved, RenameGrooveUseCaseImpl(repository)(saved.fileName, " "))
        assertEquals(before, repository.files)
    }

    @Test
    fun `a deleted groove is gone and a read of it finds nothing`() = runTest {
        val saved = assertNotNull(SaveGrooveUseCaseImpl(repository)(FOLK, fileName = null, expectedText = null))

        DeleteGrooveUseCaseImpl(repository)(saved.fileName)

        assertNull(GetGrooveUseCaseImpl(repository)(saved.fileName))
    }

    private companion object {
        val FOLK = BackingStyle(
            name = "Folk strum",
            tracks = listOf(BackingTrack(name = null, instrument = "kick", pattern = BackingPattern.Steps(emptyList()))),
        )
    }
}
