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
import com.pandulapeter.campfire.data.model.style.LibraryStyle
import com.pandulapeter.campfire.data.model.style.StyleOrigin
import com.pandulapeter.campfire.data.model.song.Song
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StyleChoicesTest {

    private val folk = style("Folk", BackingStep.Hit(isAccent = false), BackingStep.Rest)
    private val rock = style("Rock", BackingStep.Hit(isAccent = true), BackingStep.Hit(isAccent = false))
    private val builtIns = listOf("folk" to folk)

    @Test
    fun `a search finds a choice by its name or by what tells it apart with accents and case set aside`() {
        val normalize = { text: String -> text.lowercase().replace("é", "e").filter(Char::isLetterOrDigit) }
        val choices = listOf(
            StyleChoice(style = folk.normalized(), origin = StyleOrigin.BuiltIn("folk"), description = null),
            StyleChoice(style = rock.normalized(), origin = null, description = "Café Blues"),
        )
        assertEquals(listOf(folk.normalized()), styleChoicesMatching(choices, "FOLK", normalize).map { it.style })
        assertEquals(listOf(rock.normalized()), styleChoicesMatching(choices, "cafe", normalize).map { it.style })
        assertEquals(emptyList(), styleChoicesMatching(choices, "jazz", normalize))
        assertEquals(choices, styleChoicesMatching(choices, " ", normalize))
    }

    @Test
    fun `the built-ins keep their order and are picked with their ids`() {
        val choices = styleChoicesOf(builtIns = listOf("rock" to rock, "folk" to folk), styles = emptyList(), songs = emptyList())
        assertEquals(listOf(StyleOrigin.BuiltIn("rock"), StyleOrigin.BuiltIn("folk")), choices.builtIns.map { it.origin })
        assertEquals(listOf(rock.normalized(), folk.normalized()), choices.builtIns.map { it.style })
    }

    @Test
    fun `the library’s styles are sorted by name and only namesakes show their file names`() {
        val waltz = libraryStyle("Waltz.cho", style("Waltz", BackingStep.Hold))
        val shuffle = libraryStyle("Shuffle.cho", style("shuffle", BackingStep.Rest))
        val shuffleCopy = libraryStyle("Shuffle (conflict).cho", style("Shuffle", BackingStep.Hit(isAccent = false)))
        val choices = styleChoicesOf(builtIns = builtIns, styles = listOf(waltz, shuffle, shuffleCopy), songs = emptyList())
        assertEquals(listOf("Shuffle", "shuffle", "Waltz"), choices.yours.map { it.style.name })
        assertEquals(listOf("Shuffle (conflict).cho", "Shuffle.cho", null), choices.yours.map { it.description })
        assertEquals(StyleOrigin.Library(waltz.fileName, waltz.text), choices.yours.last().origin)
    }

    @Test
    fun `a song’s style is offered once under the first title and never where a built-in or a style has it`() {
        val reggae = style("Reggae", BackingStep.Rest, BackingStep.Hit(isAccent = true))
        val mine = style("Mine", BackingStep.Hold, BackingStep.Rest)
        val songs = listOf(
            song("b.cho", "Banana", reggae, folk),
            song("a.cho", "Apple", reggae),
            song("c.cho", "Cherry", mine),
            song("d.cho", "Durian", null),
        )
        val choices = styleChoicesOf(builtIns = builtIns, styles = listOf(libraryStyle("Mine.cho", mine)), songs = songs)
        assertEquals(listOf(reggae.normalized()), choices.fromSongs.map { it.style })
        assertEquals("Apple", choices.fromSongs.single().description)
        assertNull(choices.fromSongs.single().origin)
    }

    @Test
    fun `a song’s style names its artist before its title and is found by either`() {
        val reggae = style("Reggae", BackingStep.Rest, BackingStep.Hit(isAccent = true))
        val choices = styleChoicesOf(builtIns = emptyList(), styles = emptyList(), songs = listOf(song("a.cho", "Apple", reggae, artist = "The Orchard"))).fromSongs
        val description = choices.single().description.orEmpty()
        assertTrue(description.indexOf("The Orchard") in 0 until description.indexOf("Apple"))
        assertTrue(" - " in description)
        val normalize: (String) -> String = { it.lowercase() }
        assertEquals(choices, styleChoicesMatching(choices, "orchard", normalize))
        assertEquals(choices, styleChoicesMatching(choices, "apple", normalize))
        assertEquals(emptyList(), styleChoicesMatching(choices, "pear", normalize))
    }

    @Test
    fun `a choice is played only unchanged and from where it was picked`() {
        val choice = styleChoicesOf(builtIns = builtIns, styles = emptyList(), songs = emptyList()).builtIns.single()
        assertTrue(choice.isPlayed(folk.normalized(), StyleOrigin.BuiltIn("folk")))
        assertFalse(choice.isPlayed(folk.normalized(), null))
        assertFalse(choice.isPlayed(rock.copy(name = "Folk").normalized(), StyleOrigin.BuiltIn("folk")))
    }

    @Test
    fun `a style is only in the draft unless a built-in or the library or a song is the same or it has no track to lose`() {
        val mine = style("Mine", BackingStep.Hold, BackingStep.Rest)
        val reggae = style("Reggae", BackingStep.Rest, BackingStep.Hit(isAccent = true))
        val choices = styleChoicesOf(builtIns = builtIns, styles = listOf(libraryStyle("Mine.cho", mine)), songs = listOf(song("a.cho", "Apple", reggae)))
        listOf(folk, mine, reggae, null, rock.copy(tracks = emptyList())).forEach { assertFalse(isStyleOnlyInDraft(it, choices), it?.name) }
        listOf(rock, folk.copy(name = "Folk 2"), rock.copy(name = "Reggae")).forEach { assertTrue(isStyleOnlyInDraft(it, choices), it.name) }
        assertTrue(isStyleOnlyInDraft(folk, choices = null))
    }

    @Test
    fun `a style is edited once it differs from its saved version and never without an origin`() {
        val saved = libraryStyle("Folk.cho", folk)
        val library = StyleOrigin.Library(saved.fileName, saved.text)
        assertFalse(isStyleEdited(folk, library, builtIns))
        assertTrue(isStyleEdited(rock, library, builtIns))
        assertFalse(isStyleEdited(folk, StyleOrigin.BuiltIn("folk"), builtIns))
        assertTrue(isStyleEdited(folk.copy(name = "Folk 2"), StyleOrigin.BuiltIn("folk"), builtIns))
        assertFalse(isStyleEdited(rock, StyleOrigin.BuiltIn("folk"), null))
        assertFalse(isStyleEdited(rock, null, builtIns))
    }

    @Test
    fun `Save writes over a library style only while its file is still listed`() {
        val saved = libraryStyle("Folk.cho", folk)
        val library = StyleOrigin.Library(saved.fileName, saved.text)
        assertEquals(library, saveTargetOf(library, listOf(saved)))
        assertEquals(library, saveTargetOf(library, null))
        assertNull(saveTargetOf(library, listOf(libraryStyle("Folk (2).cho", folk))))
        assertNull(saveTargetOf(StyleOrigin.BuiltIn("folk"), listOf(saved)))
        assertNull(saveTargetOf(null, listOf(saved)))
    }

    @Test
    fun `a style saved with no tracks is offered among the library’s`() {
        val blank = libraryStyle("Blank.style", BackingStyle(name = "Blank", tracks = emptyList()))
        val choices = styleChoicesOf(builtIns = builtIns, styles = listOf(blank), songs = emptyList())
        assertEquals(listOf("Blank"), choices.yours.map { it.style.name })
    }

    @Test
    fun `Save is offered only for a library style and pressable only while it differs from its file`() {
        val saved = libraryStyle("Rock.style", rock)
        val origin = StyleOrigin.Library(saved.fileName, saved.text)
        assertEquals(false, styleSaveEnabledOf(rock, origin, listOf(saved), builtIns))
        assertEquals(true, styleSaveEnabledOf(folk.copy(name = "Rock"), origin, listOf(saved), builtIns))
        assertNull(styleSaveEnabledOf(rock, origin, emptyList(), builtIns))
        assertNull(styleSaveEnabledOf(folk, StyleOrigin.BuiltIn("folk"), listOf(saved), builtIns))
        assertNull(styleSaveEnabledOf(folk, null, listOf(saved), builtIns))
    }

    @Test
    fun `a name is taken by a style the same file would hold`() {
        val saved = libraryStyle("Folk.cho", folk)
        assertEquals(saved, libraryStyleNamed(" folk ", listOf(saved)))
        assertNull(libraryStyleNamed("Folk rock", listOf(saved)))
        assertNull(libraryStyleNamed("Folk", null))
    }

    @Test
    fun `a name offered for a new library style is numbered apart from the library’s`() {
        val saved = listOf(libraryStyle("Folk.cho", folk), libraryStyle("Folk 2.cho", folk.copy(name = "folk 2")))
        assertEquals("Folk", freeLibraryStyleName("Folk", null))
        assertEquals("Rock", freeLibraryStyleName("Rock", saved))
        assertEquals("Folk 3", freeLibraryStyleName("Folk", saved))
    }

    private fun style(name: String, vararg steps: BackingStep) = BackingStyle(
        name = name,
        tracks = listOf(BackingTrack(name = null, instrument = "kick", pattern = BackingPattern.Steps(listOf(steps.toList())))),
    )

    private fun libraryStyle(fileName: String, style: BackingStyle) = ChordProBacking.linesOf(style).joinToString("\n").let { text ->
        LibraryStyle(fileName = fileName, name = style.name, text = text, size = text.length.toLong())
    }

    private fun song(fileName: String, title: String, vararg styles: BackingStyle?, artist: String = "") = Song(
        fileName = fileName, title = title, artist = artist, key = null, transpose = 0, tags = emptyList(), languages = emptyList(),
        coverArtUrl = null, hasChords = true, canUpdateFileName = false, lastModified = 0, size = 0,
        backingStyles = styles.filterNotNull().takeIf { it.isNotEmpty() }?.joinToString("\n") { ChordProBacking.linesOf(it).joinToString("\n") },
    )
}
