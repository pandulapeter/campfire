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
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingTrack
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.data.model.groove.Groove
import com.pandulapeter.campfire.data.model.groove.GrooveOrigin
import com.pandulapeter.campfire.data.model.song.Song
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GrooveChoicesTest {

    private val folk = style("Folk", BackingStep.Hit(isAccent = false), BackingStep.Rest)
    private val rock = style("Rock", BackingStep.Hit(isAccent = true), BackingStep.Hit(isAccent = false))
    private val builtIns = listOf("folk" to folk)

    @Test
    fun `a search finds a choice by its name or by what tells it apart with accents and case set aside`() {
        val normalize = { text: String -> text.lowercase().replace("é", "e").filter(Char::isLetterOrDigit) }
        val choices = listOf(
            GrooveChoice(style = folk.normalized(), origin = GrooveOrigin.BuiltIn("folk"), description = null),
            GrooveChoice(style = rock.normalized(), origin = null, description = "Café Blues"),
        )
        assertEquals(listOf(folk.normalized()), grooveChoicesMatching(choices, "FOLK", normalize).map { it.style })
        assertEquals(listOf(rock.normalized()), grooveChoicesMatching(choices, "cafe", normalize).map { it.style })
        assertEquals(emptyList(), grooveChoicesMatching(choices, "jazz", normalize))
        assertEquals(choices, grooveChoicesMatching(choices, " ", normalize))
    }

    @Test
    fun `the built-ins keep their order and are picked with their ids`() {
        val choices = grooveChoicesOf(builtIns = listOf("rock" to rock, "folk" to folk), grooves = emptyList(), songs = emptyList())
        assertEquals(listOf(GrooveOrigin.BuiltIn("rock"), GrooveOrigin.BuiltIn("folk")), choices.builtIns.map { it.origin })
        assertEquals(listOf(rock.normalized(), folk.normalized()), choices.builtIns.map { it.style })
    }

    @Test
    fun `the library’s grooves are sorted by name and only namesakes show their file names`() {
        val waltz = groove("Waltz.cho", style("Waltz", BackingStep.Hold))
        val shuffle = groove("Shuffle.cho", style("shuffle", BackingStep.Rest))
        val shuffleCopy = groove("Shuffle (conflict).cho", style("Shuffle", BackingStep.Hit(isAccent = false)))
        val choices = grooveChoicesOf(builtIns = builtIns, grooves = listOf(waltz, shuffle, shuffleCopy), songs = emptyList())
        assertEquals(listOf("Shuffle", "shuffle", "Waltz"), choices.yours.map { it.style.name })
        assertEquals(listOf("Shuffle (conflict).cho", "Shuffle.cho", null), choices.yours.map { it.description })
        assertEquals(GrooveOrigin.Library(waltz.fileName, waltz.text), choices.yours.last().origin)
    }

    @Test
    fun `a song’s style is offered once under the first title and never where a built-in or a groove has it`() {
        val reggae = style("Reggae", BackingStep.Rest, BackingStep.Hit(isAccent = true))
        val mine = style("Mine", BackingStep.Hold, BackingStep.Rest)
        val songs = listOf(
            song("b.cho", "Banana", reggae, folk),
            song("a.cho", "Apple", reggae),
            song("c.cho", "Cherry", mine),
            song("d.cho", "Durian", null),
        )
        val choices = grooveChoicesOf(builtIns = builtIns, grooves = listOf(groove("Mine.cho", mine)), songs = songs)
        assertEquals(listOf(reggae.normalized()), choices.fromSongs.map { it.style })
        assertEquals("Apple", choices.fromSongs.single().description)
        assertNull(choices.fromSongs.single().origin)
    }

    @Test
    fun `a choice is played only unchanged and from where it was picked`() {
        val choice = grooveChoicesOf(builtIns = builtIns, grooves = emptyList(), songs = emptyList()).builtIns.single()
        assertTrue(choice.isPlayed(folk.normalized(), GrooveOrigin.BuiltIn("folk")))
        assertFalse(choice.isPlayed(folk.normalized(), null))
        assertFalse(choice.isPlayed(rock.copy(name = "Folk").normalized(), GrooveOrigin.BuiltIn("folk")))
    }

    @Test
    fun `a groove is edited once it differs from its saved version and never without an origin`() {
        val saved = groove("Folk.cho", folk)
        val library = GrooveOrigin.Library(saved.fileName, saved.text)
        assertFalse(isGrooveEdited(folk, library, builtIns))
        assertTrue(isGrooveEdited(rock, library, builtIns))
        assertFalse(isGrooveEdited(folk, GrooveOrigin.BuiltIn("folk"), builtIns))
        assertTrue(isGrooveEdited(folk.copy(name = "Folk 2"), GrooveOrigin.BuiltIn("folk"), builtIns))
        assertFalse(isGrooveEdited(rock, GrooveOrigin.BuiltIn("folk"), null))
        assertFalse(isGrooveEdited(rock, null, builtIns))
    }

    @Test
    fun `Save writes over a library groove only while its file is still listed`() {
        val saved = groove("Folk.cho", folk)
        val library = GrooveOrigin.Library(saved.fileName, saved.text)
        assertEquals(library, saveTargetOf(library, listOf(saved)))
        assertEquals(library, saveTargetOf(library, null))
        assertNull(saveTargetOf(library, listOf(groove("Folk (2).cho", folk))))
        assertNull(saveTargetOf(GrooveOrigin.BuiltIn("folk"), listOf(saved)))
        assertNull(saveTargetOf(null, listOf(saved)))
    }

    @Test
    fun `a groove saved with no tracks is offered among the library’s`() {
        val blank = groove("Blank.groove", BackingStyle(name = "Blank", tracks = emptyList()))
        val choices = grooveChoicesOf(builtIns = builtIns, grooves = listOf(blank), songs = emptyList())
        assertEquals(listOf("Blank"), choices.yours.map { it.style.name })
    }

    @Test
    fun `Save is offered only for a library groove and pressable only while it differs from its file`() {
        val saved = groove("Rock.groove", rock)
        val origin = GrooveOrigin.Library(saved.fileName, saved.text)
        assertEquals(false, grooveSaveEnabledOf(rock, origin, listOf(saved), builtIns))
        assertEquals(true, grooveSaveEnabledOf(folk.copy(name = "Rock"), origin, listOf(saved), builtIns))
        assertNull(grooveSaveEnabledOf(rock, origin, emptyList(), builtIns))
        assertNull(grooveSaveEnabledOf(folk, GrooveOrigin.BuiltIn("folk"), listOf(saved), builtIns))
        assertNull(grooveSaveEnabledOf(folk, null, listOf(saved), builtIns))
    }

    @Test
    fun `a name is taken by a groove the same file would hold`() {
        val saved = groove("Folk.cho", folk)
        assertEquals(saved, grooveNamed(" folk ", listOf(saved)))
        assertNull(grooveNamed("Folk rock", listOf(saved)))
        assertNull(grooveNamed("Folk", null))
    }

    private fun style(name: String, vararg steps: BackingStep) = BackingStyle(
        name = name,
        tracks = listOf(BackingTrack(name = null, instrument = "kick", pattern = BackingPattern.Steps(listOf(steps.toList())))),
    )

    private fun groove(fileName: String, style: BackingStyle) = ChordProBacking.linesOf(style).joinToString("\n").let { text ->
        Groove(fileName = fileName, name = style.name, text = text, size = text.length.toLong())
    }

    private fun song(fileName: String, title: String, vararg styles: BackingStyle?) = Song(
        fileName = fileName, title = title, artist = "", key = null, transpose = 0, tags = emptyList(), languages = emptyList(),
        coverArtUrl = null, hasChords = true, canUpdateFileName = false, lastModified = 0, size = 0,
        backingStyles = styles.filterNotNull().takeIf { it.isNotEmpty() }?.joinToString("\n") { ChordProBacking.linesOf(it).joinToString("\n") },
    )
}
