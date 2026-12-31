/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProToolbar

import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.edit.ChordProCaretSections
import com.pandulapeter.campfire.chordpro.edit.ChordProGridRows
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class EditorCaretContextTest {

    /** The context at the `¦` in [marked]. */
    private fun contextOf(marked: String, isBackingShown: Boolean = true, notation: ChordNotation = ChordNotation.STANDARD) =
        editorCaretContextOf(marked.replace("¦", ""), marked.indexOf('¦'), isBackingShown, notation)

    private val styleText = "{x_campfire_start_of_style: label=\"Folk\" time=\"3/4\"}\n{x_campfire_track: kick: x . .}\n{x_campfire_track: guitar: x x x}\n"

    @Test
    fun `lyrics and an empty song give the content row`() {
        assertEquals(EditorCaretContext.Content, contextOf("¦"))
        assertEquals(EditorCaretContext.Content, contextOf("Some w¦ords"))
    }

    @Test
    fun `a heading in brackets gives the content row and a chord in them its suggestions`() {
        listOf("", "\n[G]Paper [C]boat").forEach { song ->
            listOf("[Verse 1¦]", "[Cho¦rus]", "[¦Bridge]", "[Intro¦]").forEach { assertEquals(EditorCaretContext.Content, contextOf("$it$song"), it) }
        }
        assertIs<EditorCaretContext.Chord>(contextOf("[¦]"))
        listOf("A", "B", "C", "D", "E", "F", "G", "Bb", "Bri", "Am", "Dm7", "Csus4", "G/B").forEach {
            assertIs<EditorCaretContext.Chord>(contextOf("[$it¦]Lanterns\n[G]Paper [Em]boat"), it)
        }
    }

    @Test
    fun `a grid’s row gives its kind`() {
        assertEquals(EditorCaretContext.GridRow(ChordProGridRows.Kind.CHORDS), contextOf("{start_of_grid}\n| G ¦|\n{end_of_grid}"))
    }

    @Test
    fun `the song’s style value lists its own styles in the meter of the song`() {
        val context = contextOf("{time: 3/4}\n{x_campfire_style: F¦}\n$styleText")
        assertEquals(EditorCaretContext.StyleName(listOf("Folk"), 3 to 4, ChordProCaretSections.StyleScope.SONG), context)
    }

    @Test
    fun `a style line gives its parts and its time its meters`() {
        assertEquals(EditorCaretContext.StyleLine, contextOf("{x_campfire_start_of_st¦yle: label=\"Folk\" time=\"3/4\"}"))
        assertEquals(EditorCaretContext.Meter, contextOf("{x_campfire_start_of_style: label=\"Folk\" time=\"3/¦4\"}"))
    }

    @Test
    fun `a time directive’s value gives its meters — backing or not`() {
        assertEquals(EditorCaretContext.Meter, contextOf("{time: ¦}", isBackingShown = false))
    }

    @Test
    fun `a track line gives its instrument and whether it is a fill`() {
        assertEquals(EditorCaretContext.TrackLine(BackingInstrument.KICK, isFill = false), contextOf("{x_campfire_start_of_style: A}\n{x_campfire_track: kick: x ¦.}"))
        assertEquals(EditorCaretContext.TrackLine(BackingInstrument.KICK, isFill = true), contextOf("{x_campfire_start_of_style: A}\n{x_campfire_fill: kick: x ¦.}"))
    }

    @Test
    fun `a grid’s start line gives its hiding and passes — its style the styles`() {
        val start = contextOf("{start_of_grid: Intro¦}\n| G | C |\n{end_of_grid}")
        assertEquals(EditorCaretContext.GridStart(isHidden = false, passes = 1), start)
        val hidden = contextOf("{start_of_grid: label=\"Intro\"¦}\n{x_campfire_hidden}\n| G |\n{end_of_grid}")
        assertIs<EditorCaretContext.GridStart>(hidden)
        assertTrue(hidden.isHidden)
        assertIs<EditorCaretContext.StyleName>(contextOf("{start_of_grid: label=\"Intro\"}\n{x_campfire_style: Fo¦}\n| G |\n{end_of_grid}\n$styleText"))
    }

    @Test
    fun `a sung over line gives its parts — its name the grids — its times the passes`() {
        val song = "{start_of_grid: Intro}\n| G |\n{end_of_grid}\n{start_of_verse}\n"
        assertEquals(EditorCaretContext.SungOverLine, contextOf("$song{x_campfire_over: label=\"Intro\" ¦times=\"2\"}\nWords\n{end_of_verse}".replace(" ¦times", "¦ times")))
        assertEquals(EditorCaretContext.GridName(listOf("Intro")), contextOf("$song{x_campfire_over: In¦}\nWords\n{end_of_verse}"))
        assertEquals(EditorCaretContext.Times, contextOf("$song{x_campfire_over: label=\"Intro\" times=\"¦2\"}\nWords\n{end_of_verse}"))
    }

    @Test
    fun `the backing tracks switch off leaves the backing’s lines to the content row`() {
        assertEquals(EditorCaretContext.Content, contextOf("{x_campfire_style: F¦}", isBackingShown = false))
        assertEquals(EditorCaretContext.Content, contextOf("{x_campfire_start_of_style: A}\n{x_campfire_track: kick: x ¦.}", isBackingShown = false))
    }

    @Test
    fun `a chord in brackets on a lyric line suggests the song’s chords`() {
        val context = contextOf("{key: G}\n[G]One [C]two [D]three\n[G]Four [¦]five")
        assertIs<EditorCaretContext.Chord>(context)
        assertTrue(context.suggestions.isNotEmpty())
        assertTrue(context.suggestions.all { it in setOf("G", "C", "D", "Em", "Am", "Bm", "F#m", "D7", "G7", "A", "E") }, context.suggestions.toString())
    }

    @Test
    fun `a chord is suggested in the field’s notation`() {
        val context = contextOf("{key: H}\n[H]One [E]two [Fis]three\n[H]Four [¦]five", notation = ChordNotation.GERMAN)
        assertIs<EditorCaretContext.Chord>(context)
        assertTrue("H" in context.suggestions, context.suggestions.toString())
        assertTrue("B" !in context.suggestions, context.suggestions.toString())
    }

    @Test
    fun `a style line says whose it is - for a section’s to be taken out`() {
        val grid = contextOf("{start_of_grid: label=\"Intro\"}\n{x_campfire_style: Fo¦}\n| G |\n{end_of_grid}\n$styleText")
        assertEquals(ChordProCaretSections.StyleScope.GRID, (grid as EditorCaretContext.StyleName).scope)
        val sung = contextOf("{start_of_grid: Intro}\n| G |\n{end_of_grid}\n{start_of_verse}\n{x_campfire_over: label=\"Intro\"}\n{x_campfire_style: F¦}\nWords\n{end_of_verse}")
        assertEquals(ChordProCaretSections.StyleScope.SECTION, (sung as EditorCaretContext.StyleName).scope)
        assertEquals(ChordProCaretSections.StyleScope.SONG, (contextOf("{x_campfire_style: F¦}\n$styleText") as EditorCaretContext.StyleName).scope)
    }

    @Test
    fun `the old spellings of a style name are no style name`() {
        assertIs<EditorCaretContext.GridStart>(contextOf("{start_of_grid: label=\"Intro\" x_campfire_backing=\"Fo¦\"}\n| G |\n{end_of_grid}"))
        assertTrue(contextOf("{meta: x_campfire_backing F¦}\n$styleText") !is EditorCaretContext.StyleName)
    }

    @Test
    fun `the grid names offered never include the reserved one`() {
        val song = "{start_of_grid: Intro}\n| G |\n{end_of_grid}\n{start_of_grid: label=\"None\"}\n| C |\n{end_of_grid}\n{start_of_verse}\n"
        assertEquals(EditorCaretContext.GridName(listOf("Intro")), contextOf("$song{x_campfire_over: In¦}\nWords\n{end_of_verse}"))
    }
}
