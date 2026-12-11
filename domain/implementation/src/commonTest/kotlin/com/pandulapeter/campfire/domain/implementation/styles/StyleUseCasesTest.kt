/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.styles

import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingTrack
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.domain.implementation.FakeStyleRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A style saved, listed, renamed, and deleted through the use cases the Backing screen calls. */
class StyleUseCasesTest {

    private val repository = FakeStyleRepository()

    @Test
    fun `a style saved as new is the style block alone and reads back as the style it was`() = runTest {
        val style = assertNotNull(SaveStyleUseCaseImpl(repository)(FOLK, fileName = null, expectedText = null))

        assertEquals("folk_strum.style", style.fileName)
        assertEquals(ChordProBacking.linesOf(FOLK).joinToString("\n", postfix = "\n"), repository.files["folk_strum.style"])
        assertEquals(listOf(FOLK.normalized()), ChordProBacking.stylesIn(style.text))
    }

    @Test
    fun `a save over a style its file no longer holds as opened writes nothing`() = runTest {
        val save = SaveStyleUseCaseImpl(repository)
        val opened = assertNotNull(save(FOLK, fileName = null, expectedText = null))
        repository.files[opened.fileName] = "{x_campfire_start_of_style: label=\"Folk strum\" time=\"3/4\"}\n"

        assertNull(save(FOLK.copy(beats = 6), fileName = opened.fileName, expectedText = opened.text))
        assertNull(save(FOLK.copy(beats = 6), fileName = "gone.style", expectedText = opened.text))

        assertEquals(setOf(opened.fileName), repository.files.keys)
        assertEquals(3, ChordProBacking.stylesIn(repository.files.getValue(opened.fileName)).single().beats)
    }

    @Test
    fun `saving as new twice numbers the second and saving over one keeps its name`() = runTest {
        val save = SaveStyleUseCaseImpl(repository)
        val first = assertNotNull(save(FOLK, fileName = null, expectedText = null))
        save(FOLK, fileName = null, expectedText = null)
        save(FOLK.copy(beats = 3), fileName = first.fileName, expectedText = null)

        assertEquals(setOf("folk_strum.style", "folk_strum_2.style"), repository.files.keys)
        assertEquals(3, ChordProBacking.stylesIn(repository.files.getValue("folk_strum.style")).single().beats)
        LoadStylesUseCaseImpl(repository)()
        assertEquals(2, GetStylesUseCaseImpl(repository)().first().data?.size)
    }

    @Test
    fun `a new style whose style has no name is refused and nothing is written`() = runTest {
        assertFailsWith<IllegalArgumentException> { SaveStyleUseCaseImpl(repository)(FOLK.copy(name = " "), fileName = null, expectedText = null) }
        assertEquals(emptyMap(), repository.files)
    }

    @Test
    fun `a style with no name saved over a library style is written`() = runTest {
        repository.files["notes.style"] = "Not a style"

        SaveStyleUseCaseImpl(repository)(FOLK.copy(name = ""), fileName = "notes.style", expectedText = null)

        assertEquals(listOf(""), ChordProBacking.stylesIn(repository.files.getValue("notes.style")).map { it.name })
    }

    @Test
    fun `a step edit saved over a style keeps every line and attribute this version cannot read`() = runTest {
        val text = "{x_campfire_start_of_style: label=\"Later\" time=\"4/4\" humanize=\"0.2\"}\n" +
            "{x_campfire_track: kick:  x . Q .}\n" +
            "{x_campfire_track: sitar: R . 5 . ; tone=\"drone\"}\n" +
            "{x_campfire_future: 1}\n"
        repository.files["later.style"] = text
        val style = ChordProBacking.stylesIn(text).single()
        val edited = style.copy(tracks = style.tracks + BackingTrack(name = null, instrument = "bass", pattern = BackingPattern.Steps(emptyList())))

        assertNotNull(SaveStyleUseCaseImpl(repository)(edited, fileName = "later.style", expectedText = text))

        val saved = repository.files.getValue("later.style")
        assertEquals(edited.normalized(), ChordProBacking.stylesIn(saved).single())
        assertEquals(listOf("{x_campfire_future: 1}"), ChordProBacking.linesBesideStyles(saved))
        assertTrue(saved.startsWith(text.lines().take(3).joinToString("\n")))
    }

    @Test
    fun `a rename gives the style its new name and moves the file`() = runTest {
        val saved = assertNotNull(SaveStyleUseCaseImpl(repository)(FOLK, fileName = null, expectedText = null))

        val renamed = RenameStyleUseCaseImpl(repository)(saved.fileName, "Waltz")

        assertEquals("waltz.style", renamed?.fileName)
        assertEquals(listOf("Waltz"), ChordProBacking.stylesIn(repository.files.getValue("waltz.style")).map { it.name })
        assertEquals(setOf("waltz.style"), repository.files.keys)
    }

    @Test
    fun `a rename of a style that is gone or holds no style writes nothing`() = runTest {
        repository.files["notes.style"] = "Not a style"

        assertNull(RenameStyleUseCaseImpl(repository)("gone.style", "Waltz"))
        assertNull(RenameStyleUseCaseImpl(repository)("notes.style", "Waltz"))
        assertEquals(mapOf("notes.style" to "Not a style"), repository.files)
    }

    @Test
    fun `a rename to a blank name answers the style unchanged and writes nothing`() = runTest {
        val saved = assertNotNull(SaveStyleUseCaseImpl(repository)(FOLK, fileName = null, expectedText = null))
        val before = repository.files.toMap()

        assertEquals(saved, RenameStyleUseCaseImpl(repository)(saved.fileName, " "))
        assertEquals(before, repository.files)
    }

    @Test
    fun `a deleted style is gone and a read of it finds nothing`() = runTest {
        val saved = assertNotNull(SaveStyleUseCaseImpl(repository)(FOLK, fileName = null, expectedText = null))

        DeleteStyleUseCaseImpl(repository)(saved.fileName)

        assertNull(GetStyleUseCaseImpl(repository)(saved.fileName))
    }

    private companion object {
        val FOLK = BackingStyle(
            name = "Folk strum",
            tracks = listOf(BackingTrack(name = null, instrument = "kick", pattern = BackingPattern.Steps(emptyList()))),
        )
    }
}
