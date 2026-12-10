/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.backing

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.backing.BackingStep.Hit
import com.pandulapeter.campfire.chordpro.backing.BackingStep.Rest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChordProBackingStyleWritersTest {

    private val kick = "{x_campfire_track: kick:  x . . .}"
    private val comment = "{x_campfire_track: # the bass walks}"
    private val bass = "{x_campfire_track: bass:  R . 5 .}"
    private val pad = "{x_campfire_track: pad:   ~}"
    private val song = listOf(
        "{title: Song}",
        "{x_campfire_groove: Rock}",
        "{x_campfire_start_of_groove: label=\"Rock\" time=\"4/4\" part='verse'}",
        kick,
        comment,
        bass,
        pad,
        "{x_campfire_end_of_groove}",
        "{x_campfire_start_of_groove: label=\"Waltz\" time=\"3/4\"}",
        "{x_campfire_track: bass: R . .}",
        "{x_campfire_end_of_groove}",
        "",
        "[G]Words",
    ).joinToString("\n")

    private val rock get() = ChordProBacking.styleIn(song, "Rock")!!

    private fun styleNameOf(text: String) = ChordProBacking.styleNameOf(ChordProParser.parse(text))

    private fun assertWritesOnce(expected: String, write: (String) -> String) {
        val written = write(song)
        assertEquals(expected, written)
        assertEquals(written, write(written))
    }

    @Test
    fun `reordered tracks are written in the style’s order each line kept as written`() {
        val reordered = rock.copy(tracks = rock.tracks.reversed())
        assertWritesOnce(song.replace("$kick\n$comment\n$bass\n$pad", "$pad\n$comment\n$bass\n$kick")) { ChordProBacking.withStyle(it, reordered) }
        assertEquals(reordered, ChordProBacking.styleIn(ChordProBacking.withStyle(song, reordered), "Rock"))
    }

    @Test
    fun `a track added goes right after the track before it in the style`() {
        val snare = BackingTrack(null, "snare", BackingPattern.Steps(listOf(listOf(Rest, Hit(isAccent = true)))))
        val added = rock.copy(tracks = rock.tracks.take(1) + snare + rock.tracks.drop(1))
        val snareLine = "{x_campfire_track: snare: . X}"
        assertWritesOnce(song.replace(kick, "$kick\n$snareLine")) { ChordProBacking.withStyle(it, added) }
        val first = rock.copy(tracks = listOf(snare) + rock.tracks)
        assertWritesOnce(song.replace(kick, "$snareLine\n$kick")) { ChordProBacking.withStyle(it, first) }
        assertEquals(first, ChordProBacking.styleIn(ChordProBacking.withStyle(song, first), "Rock"))
    }

    @Test
    fun `a track removed and the others reordered drops its line alone`() {
        val style = rock.copy(tracks = listOf(rock.tracks[2], rock.tracks[0]))
        assertWritesOnce(song.replace("$kick\n$comment\n$bass\n$pad", "$pad\n$comment\n$kick")) { ChordProBacking.withStyle(it, style) }
    }

    @Test
    fun `a renamed style keeps its other attributes and lines and the backing line follows it`() {
        val expected = song
            .replace("{x_campfire_groove: Rock}", "{x_campfire_groove: Hard rock}")
            .replace("label=\"Rock\"", "label=\"Hard rock\"")
        assertWritesOnce(expected) { ChordProBacking.withStyleRenamed(it, "Rock", "Hard rock") }
        val renamed = ChordProBacking.withStyleRenamed(song, "Rock", "Hard rock")
        assertEquals(rock.copy(name = "Hard rock"), ChordProBacking.styleIn(renamed, "Hard rock"))
        assertEquals("Hard rock", styleNameOf(renamed))
    }

    @Test
    fun `renaming a style the song does not play leaves the backing line`() {
        assertWritesOnce(song.replace("label=\"Waltz\"", "label='Say \"hi\"'")) { ChordProBacking.withStyleRenamed(it, "Waltz", "Say \"hi\"") }
        assertEquals("Rock", styleNameOf(ChordProBacking.withStyleRenamed(song, "Waltz", "Slow")))
    }

    @Test
    fun `a style line of a bare name or of no name attribute gets one`() {
        val bare = "{x_campfire_start_of_groove: Rock}\n$kick"
        assertEquals("{x_campfire_start_of_groove: label=\"Pop\"}\n$kick", ChordProBacking.withStyleRenamed(bare, "Rock", "Pop"))
        val unnamed = "{x_campfire_start_of_groove: time=\"3/4\"}\n$kick"
        assertEquals("{x_campfire_start_of_groove: label=\"Pop\" time=\"3/4\"}\n$kick", ChordProBacking.withStyleRenamed(unnamed, "", "Pop"))
    }

    @Test
    fun `a bare name is renamed in place and other bare attributes are kept as written`() {
        val bare = "{x_campfire_start_of_groove: label=Rock time=3/4 part=verse}\n$kick"
        assertEquals("{x_campfire_start_of_groove: label=\"Pop\" time=3/4 part=verse}\n$kick", ChordProBacking.withStyleRenamed(bare, "Rock", "Pop"))
    }

    @Test
    fun `a changed meter keeps a bare attribute as written`() {
        val text = "{x_campfire_start_of_groove: label=Rock part=verse}\n$kick"
        val style = ChordProBacking.styleIn(text, "Rock")!!
        assertEquals("{x_campfire_start_of_groove: label=\"Rock\" time=\"3/4\" part=verse}\n$kick", ChordProBacking.withStyle(text, style.copy(beats = 3)))
    }

    @Test
    fun `a rename renames every style line of the name`() {
        val twice = song.replace("{x_campfire_start_of_groove: label=\"Waltz\" time=\"3/4\"}", "{x_campfire_start_of_groove: label=\"Rock\" part=\"chorus\" feel=loose}")
        val expected = twice
            .replace("{x_campfire_groove: Rock}", "{x_campfire_groove: Pop}")
            .replace("label=\"Rock\" time=\"4/4\"", "label=\"Pop\" time=\"4/4\"")
            .replace("label=\"Rock\" part=\"chorus\"", "label=\"Pop\" part=\"chorus\"")
        assertEquals(expected, ChordProBacking.withStyleRenamed(twice, "Rock", "Pop"))
    }

    @Test
    fun `a rename never brings a shadowed style forward`() {
        val twice = "{x_campfire_start_of_groove: Rock}\n$kick\n{x_campfire_start_of_groove: label=\"Rock\" part=\"chorus\"}\n$bass"
        assertNull(ChordProBacking.styleIn(ChordProBacking.withStyleRenamed(twice, "Rock", "Pop"), "Rock"))
    }

    @Test
    fun `a rename onto a name taken an empty name or an unknown style changes nothing`() {
        listOf("Waltz" to "Rock", "Rock" to "Waltz", "Rock" to " ", "Rock" to "Rock", "Polka" to "Pop").forEach { (name, newName) ->
            assertEquals(song, ChordProBacking.withStyleRenamed(song, name, newName))
        }
    }

    @Test
    fun `a removed style takes its lines and the backing line naming it`() {
        val expected = song.replace("{x_campfire_groove: Rock}\n", "")
            .replace("{x_campfire_start_of_groove: label=\"Rock\" time=\"4/4\" part='verse'}\n$kick\n$comment\n$bass\n$pad\n{x_campfire_end_of_groove}\n", "")
        assertWritesOnce(expected) { ChordProBacking.withoutStyle(it, "Rock") }
        val removed = ChordProBacking.withoutStyle(song, "Rock")
        assertNull(styleNameOf(removed))
        assertEquals(listOf("Waltz"), ChordProBacking.stylesIn(removed).map { it.name })
    }

    @Test
    fun `removing a style the song does not play keeps the backing line and the other style`() {
        assertWritesOnce(song.replace("\n{x_campfire_start_of_groove: label=\"Waltz\" time=\"3/4\"}\n{x_campfire_track: bass: R . .}\n{x_campfire_end_of_groove}", "")) {
            ChordProBacking.withoutStyle(it, "Waltz")
        }
        assertEquals(rock, ChordProBacking.styleIn(ChordProBacking.withoutStyle(song, "Waltz"), "Rock"))
    }

    @Test
    fun `every style of the name is removed with its end line and one left open with its lines alone`() {
        val end = "{x_campfire_end_of_groove}"
        val twice = "{x_campfire_start_of_groove: A}\n$kick\n$end\n{x_campfire_start_of_groove: B}\n$bass\n$end\n{x_campfire_start_of_groove: A}\n$pad"
        assertEquals("{x_campfire_start_of_groove: B}\n$bass\n$end", ChordProBacking.withoutStyle(twice, "A"))
    }

    @Test
    fun `untouched text is returned byte for byte`() {
        val crlf = song.replace("\n", "\r\n") + "\r\n"
        listOf(song, crlf).forEach { text ->
            assertEquals(text, ChordProBacking.withoutStyle(text, "Polka"))
            assertEquals(text, ChordProBacking.withStyleRenamed(text, "Polka", "Pop"))
            ChordProBacking.stylesIn(text).forEach { assertEquals(text, ChordProBacking.withStyle(text, it)) }
        }
        assertEquals(crlf.replace("Rock", "Pop"), ChordProBacking.withStyleRenamed(crlf, "Rock", "Pop"))
    }

    @Test
    fun `a groove is never renamed to none`() {
        val text = "{x_campfire_groove: A}\n{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: kick: x . x .}\n{x_campfire_end_of_groove}"
        assertEquals(text, ChordProBacking.withStyleRenamed(text, "A", "None"))
        assertEquals(text, ChordProBacking.withStyleRenamed(text, "A", "no-ne"))
        assertEquals(true, ChordProBacking.isReservedName(" NONE "))
        assertEquals(false, ChordProBacking.isReservedName("nothing"))
    }
}
