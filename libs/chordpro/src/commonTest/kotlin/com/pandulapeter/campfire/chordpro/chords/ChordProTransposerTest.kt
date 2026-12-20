/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.chords

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.CommentStyle
import com.pandulapeter.campfire.chordpro.model.GridToken
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ChordProTransposerTest {

    @Test
    fun `a bass note of its own chord is spelled as the degree it is`() {
        fun moved(text: String, semitones: Int, preferFlats: Boolean? = null) = ChordProTransposer.transposeText(text, semitones, preferFlats).substringAfter("\n")
        assertEquals("[C]a [D/F#]b [G]c [E/G#]d [Am]e", moved("{key: G}\n[G]a [A/C#]b [D]c [B/D#]d [Em]e", 5))
        assertEquals("[Dm]a [(A7/c#)]b [Bbm/Db]c", moved("{key: Em}\n[Em]a [(B7/d#)]b [Cm/Eb]c", -2))
        assertEquals("[G]a [A/C#]b [D]c", moved(ChordProTransposer.transposeText("{key: G}\n[G]a [A/C#]b [D]c", 5), -5))
        // No double sharp and none of E#, B#, Cb, and Fb, nor a bass the chord does not hold.
        assertEquals("[C#m]a [C#/F]b [G#/C]c", moved("{key: Am}\n[Am]a [A/C#]b [E/G#]c", 4))
        assertEquals("[F]a [C/Gb]b", moved("{key: E}\n[E]a [B/F]b", 1))
        // A spelling the reader chose is the song's throughout.
        assertEquals("[C]a [D/Gb]b", moved("{key: G}\n[G]a [A/C#]b", 5, preferFlats = true))
        // German in, German out, its B being B flat.
        assertEquals("[A/C#]a [G/H]b [Gb/B]c", moved("{key: D}\n[H/D#]a [A/C#]b [G#/C]c", -2))
        assertEquals(listOf("D/F#"), ChordProChords.namesIn(ChordProTransposer.transpose(ChordProParser.parse("{key: G}\n[A/C#]la"), 5)))
    }

    @Test
    fun `a song starting on a major seventh is no minor song`() {
        assertEquals("[Fma7]la [Bb^7]la [Eh7]la", ChordProTransposer.transposeText("[Cma7]la [F^7]la [Bh7]la", 5))
        assertEquals("[Abma7]la [Db]la", ChordProTransposer.transposeText("[Gma7]la [C]la", 1))
    }

    @Test
    fun `a tab or grid label inside a section is transposed like the text`() {
        val text = "{start_of_verse: V}\n[G]la\n{start_of_tab: Riff [G]}\ne|--3--|\n{end_of_tab}\n" +
            "{start_of_grid: Bar [C]}\n| C . |\n{end_of_grid}\n{end_of_verse}"

        assertEquals(listOf("Riff [A]", "Bar [D]"), ChordProTransposer.transpose(ChordProParser.parse(text), 2).environmentLabels())
        assertEquals(listOf("Riff [A]", "Bar [D]"), ChordProParser.parse(ChordProTransposer.transposeText(text, 2)).environmentLabels())
    }

    private fun ChordProSong.environmentLabels() = blocks.filterIsInstance<ChordProBlock.Section>()
        .flatMap { it.lines }
        .mapNotNull { (it as? ChordProLine.Tab)?.label ?: (it as? ChordProLine.Grid)?.label }
        .distinct()

    @Test
    fun `a transposition moves the chords a song defines along the neck with their names`() {
        assertEquals(
            "{define: D base-fret 2 frets x 4 3 1 2 1}\n[D]x",
            ChordProTransposer.transposeText("{define: C base-fret 1 frets x 3 2 0 1 0}\n[C]x", 2),
        )
    }

    @Test
    fun `a German-notated song is transposed in its own notation`() {
        val text = "{key: Dm}\n[Dm]a [B]b [C/H]c [A7]d"
        val up = ChordProTransposer.transposeText(text, 1)

        assertEquals("{key: Ebm}\n[Ebm]a [H]b [Db/C]c [B7]d", up)
        assertEquals(text, ChordProTransposer.transposeText(up, -1))
    }

    @Test
    fun `a German-notated song that is left with no H spells its B flat out`() {
        assertEquals("[C7]a [F]b [Bb]c", ChordProTransposer.transposeText("[H7]a [E]b [A]c", 1, preferFlats = true))
    }

    @Test
    fun `the root note and the bass note are both transposed`() {
        assertEquals("Bm7/A", ChordProTransposer.transposeChord("Am7/G", 2, preferFlats = false))
    }

    @Test
    fun `a lowercase bass note is transposed and stays lowercase`() {
        assertEquals("E/g#", ChordProTransposer.transposeChord("D/f#", 2, preferFlats = false))
        assertEquals("[E/g#] [e/g#]", ChordProTransposer.transposeText("[D/f#] [d/f#]", 2, preferFlats = false))
    }

    @Test
    fun `a lowercase bass note round-trips`() {
        val text = "[D/f#]a [d/f#]b [A/c#]c [Am7/G]d"

        assertEquals(text, ChordProTransposer.transposeText(ChordProTransposer.transposeText(text, 2, preferFlats = false), -2, preferFlats = false))
    }

    @Test
    fun `a grid cell with a lowercase bass note is transposed`() {
        assertEquals(
            "{start_of_grid}\n| E/g# | A |\n{end_of_grid}",
            ChordProTransposer.transposeText("{start_of_grid}\n| D/f# | G |\n{end_of_grid}", 2, preferFlats = false),
        )
    }

    @Test
    fun `a lowercase bass note is transposed on the model`() {
        assertEquals(listOf("E/g#", "Em/g#"), ChordProTransposer.transpose(ChordProParser.parse("[D/f#]a [d/f#]b"), 2, preferFlats = false).chordNames())
    }

    @Test
    fun `a capitalised bass note stays capitalised`() {
        assertEquals("[Bm7/A]", ChordProTransposer.transposeText("[Am7/G]", 2, preferFlats = false))
    }

    @Test
    fun `accidentals follow the preferred spelling`() {
        assertEquals("B", ChordProTransposer.transposeChord("Bb", 1, preferFlats = true))
        assertEquals("C", ChordProTransposer.transposeChord("C#", -1, preferFlats = false))
        assertEquals("Db", ChordProTransposer.transposeChord("C", 1, preferFlats = true))
        assertEquals("C#", ChordProTransposer.transposeChord("C", 1, preferFlats = false))
    }

    @Test
    fun `german notation is understood`() {
        assertEquals("C", ChordProTransposer.transposeChord("H", 1, preferFlats = false))
    }

    @Test
    fun `names that are not chords are returned unchanged`() {
        assertEquals("N.C.", ChordProTransposer.transposeChord("N.C.", 2, preferFlats = false))
    }

    @Test
    fun `flats are preferred when the key transposes into a flat key`() {
        val song = ChordProParser.parse("{key: E}\n\n[E]a [A]b")

        assertTrue(ChordProTransposer.prefersFlats(song, 1)) // E -> F
        assertFalse(ChordProTransposer.prefersFlats(song, 3)) // E -> G
        assertTrue(ChordProTransposer.prefersFlats(ChordProParser.parse("{key: Am}\n\n[Am]a"), 3)) // Am -> Cm
    }

    @Test
    fun `without a key the first chord stands in for it`() {
        assertTrue(ChordProTransposer.prefersFlats(ChordProParser.parse("[G]a [C]b [D]c"), 1))
        assertFalse(ChordProTransposer.prefersFlats(ChordProParser.parse("[Eb]a [Bb]b [Cm]c"), 1))
        assertFalse(ChordProTransposer.prefersFlats(ChordProParser.parse("[F#]a [C#]b [C]c"), 1))
    }

    @Test
    fun `transposing by zero returns the input untouched`() {
        val song = ChordProParser.parse("{key: E}\n\n[E]a")
        val text = "{key: E}\n\n[E]a"

        assertSame(song, ChordProTransposer.transpose(song, 0))
        assertSame(text, ChordProTransposer.transposeText(text, 0))
    }

    @Test
    fun `a forced spelling overrides the one the song asks for`() {
        val song = ChordProParser.parse("{key: E}\n\n[E]a [A]b") // E -> F, a flat key.

        assertEquals(listOf("F", "Bb"), ChordProTransposer.transpose(song, 1).chordNames())
        assertEquals(listOf("F", "Bb"), ChordProTransposer.transpose(song, 1, preferFlats = true).chordNames())
        assertEquals(listOf("F", "A#"), ChordProTransposer.transpose(song, 1, preferFlats = false).chordNames())
    }

    @Test
    fun `a forced spelling respells a song that is not transposed at all`() {
        val song = ChordProParser.parse("{key: Eb}\n\n[Eb]a [Bb]b")

        assertSame(song, ChordProTransposer.transpose(song, 0))
        assertEquals(listOf("Eb", "Bb"), ChordProTransposer.transpose(song, 0, preferFlats = true).chordNames())
        assertEquals(listOf("D#", "A#"), ChordProTransposer.transpose(song, 0, preferFlats = false).chordNames())
        assertEquals("D#", ChordProTransposer.transpose(song, 0, preferFlats = false).metadata.key)
    }

    @Test
    fun `a forced spelling rewrites the text of a song that is not transposed at all`() {
        val text = "{key: Eb}\n\n[Eb]a [Bb/Db]b\n\n{sog}\n| Eb . | Bb . |\n{eog}"

        assertSame(text, ChordProTransposer.transposeText(text, 0))
        assertEquals(
            "{key: D#}\n\n[D#]a [A#/C#]b\n\n{sog}\n| D# . | A# . |\n{eog}",
            ChordProTransposer.transposeText(text, 0, preferFlats = false),
        )
    }

    @Test
    fun `transposing by an octave keeps every chord name`() {
        val song = ChordProParser.parse("{key: Am}\n\n[Am]a [F]b [C]c [G]d\n\n{sog}\n| Am . | G . |\n{eog}")

        assertEquals(song.chordNames(), ChordProTransposer.transpose(song, 12).chordNames())
    }

    @Test
    fun `transposing the model moves chords grid chords and the key but not annotations`() {
        val song = ChordProTransposer.transpose(ChordProParser.parse("{key: Am}\n\n[Am]a [*hold]b\n\n{sog}\n| Am . |\n{eog}"), 2)

        assertEquals("Bm", song.metadata.key)
        assertEquals(listOf("Bm", "Bm"), song.chordNames())
        assertEquals(listOf("hold"), song.annotationNames())
    }

    @Test
    fun `a tab inside a section moves its frets while the lyrics around it move their chords`() {
        val song = ChordProParser.parse(
            """
            {start_of_verse: Solo}
            [Am]over the solo
            {start_of_tab}
            e|---0---|
            {end_of_tab}
            back to [C]lyrics
            {end_of_verse}
            """.trimIndent()
        ).let { ChordProTransposer.transpose(it, semitones = 2) }

        val lines = (song.blocks.single() as ChordProBlock.Section).lines
        assertEquals(listOf("Bm", "D"), song.chordNames())
        assertEquals("e|---2---|", (lines[1] as ChordProLine.Tab).text)
    }

    @Test
    fun `a capo counted into the move moves every chord name but no tab fret`() {
        val song = ChordProParser.parse(
            """
            {start_of_verse: Solo}
            [Am]over the solo
            {start_of_tab}
            e|---0---|
            {end_of_tab}
            {end_of_verse}
            """.trimIndent()
        ).let { ChordProTransposer.transpose(it, semitones = 3, capo = 2) }

        val lines = (song.blocks.single() as ChordProBlock.Section).lines
        assertEquals(listOf("Cm"), song.chordNames())
        assertEquals("e|---1---|", (lines[1] as ChordProLine.Tab).text)
    }

    @Test
    fun `a capo the transposition cancels still moves the tab frets by the rest`() {
        val song = ChordProParser.parse(
            """
            {start_of_tab}
            e|---0---|
            {end_of_tab}
            """.trimIndent()
        ).let { ChordProTransposer.transpose(it, semitones = 0, capo = 2) }

        assertEquals("e|---10---|", ((song.blocks.single() as ChordProBlock.Section).lines.single() as ChordProLine.Tab).text)
    }

    @Test
    fun `a recalled chorus is transposed with the song`() {
        val song = ChordProTransposer.transpose(ChordProParser.parse(CUT_CHORUS_AND_RECALL), semitones = 2)

        assertEquals(listOf("D", "A"), (song.blocks.last() as ChordProBlock.ChorusRecall).blocks.recalledChordNames())
    }

    @Test
    fun `a recalled chorus is respelled in German notation`() {
        val song = ChordProNotation.toNotation(ChordProParser.parse(CUT_CHORUS_AND_RECALL.replace("[G]", "[B]")), ChordNotation.GERMAN)

        assertEquals(listOf("C", "H"), (song.blocks.last() as ChordProBlock.ChorusRecall).blocks.recalledChordNames())
    }

    @Test
    fun `a modulation moves the chords after it only`() {
        val song = ChordProTransposer.transpose(ChordProParser.parse(KEY_CHANGE), 0)

        assertEquals(listOf("C", "G", "D", "A"), song.chordNames())
    }

    @Test
    fun `a modulation names the key the song is in from there on`() {
        val text = "{key: G}\n[G]a\n{transpose: 2}\n[G]b\n{transpose: -2}\n[G]c\n{transpose}\n[G]d"
        fun keysAt(semitones: Int, notation: ChordNotation = ChordNotation.STANDARD) =
            ChordProNotation.toNotation(ChordProTransposer.transpose(ChordProParser.parse(text), semitones), notation)
                .blocks.filterIsInstance<ChordProBlock.Transpose>().map { it.key }

        assertEquals(listOf("A", "F", "A"), keysAt(0))
        assertEquals(listOf("B", "G", "B"), keysAt(2))
        assertEquals(listOf("H", "G", "H"), keysAt(2, ChordNotation.GERMAN))
    }

    @Test
    fun `a modulation of a transposed song names its key on top of the whole song’s`() {
        val parsed = ChordProParser.parse("{key: G}\n{transpose: 2}\n[G]a\n{transpose: 3}\n[G]b")
        val song = ChordProTransposer.transpose(parsed, parsed.metadata.transpose)

        assertEquals("A", song.metadata.key)
        assertEquals(listOf("Bb"), song.blocks.filterIsInstance<ChordProBlock.Transpose>().map { it.key })
    }

    @Test
    fun `a chorus recalled after a modulation is in the new key`() {
        val song = ChordProTransposer.transpose(ChordProParser.parse("{soc}\n[C]a\n{eoc}\n{transpose: 2}\n{chorus}"), 0)

        assertEquals(listOf("C"), song.chordNames())
        assertEquals(listOf("D"), (song.blocks.last() as ChordProBlock.ChorusRecall).blocks.recalledChordNames())
    }

    @Test
    fun `the text transposition agrees with the model across a modulation`() {
        assertEquals(
            ChordProTransposer.transpose(ChordProParser.parse(KEY_CHANGE), 3),
            ChordProTransposer.transpose(ChordProParser.parse(ChordProTransposer.transposeText(KEY_CHANGE, 3)), 0),
        )
    }

    private fun List<ChordProBlock>.recalledChordNames() = filterIsInstance<ChordProBlock.Section>()
        .flatMap { it.lines }
        .filterIsInstance<ChordProLine.Lyrics>()
        .flatMap { line -> line.chords.map { it.name } }

    @Test
    fun `the key keeps the spelling of its directive and a chord the spaces in its brackets`() {
        assertEquals("{KEY:A}\n[ A ]la [Bm ]la", ChordProTransposer.transposeText("{KEY:G}\n[ G ]la [Am ]la", 2))
        assertEquals("  { key : A }  ", ChordProTransposer.transposeText("  { key : G }  ", 2))
        assertEquals("{key: }", ChordProTransposer.transposeText("{key: }", 2))
        assertEquals(6, ChordProTransposer.transposedOffset("{KEY:G}", "{KEY:A}", 6))
    }

    @Test
    fun `lowercase minors are transposed and keep their spelling in the text`() {
        assertEquals("[C#]a [c#]b [h]c", ChordProTransposer.transposeText("[H]a [h]b [a]c", 2, preferFlats = false))
        assertEquals("[D]a [b]b [A]c", ChordProTransposer.transposeText("[C]a [a]b [G]c", 2, preferFlats = false))
        assertEquals("[H]a [h]b [a]c", ChordProTransposer.transposeText("[C#]a [c#]b [h]c", -2, preferFlats = false))
        assertEquals("[C]a [a]b [G]c", ChordProTransposer.transposeText("[D]a [b]b [A]c", -2, preferFlats = false))
    }

    @Test
    fun `lowercase minors are transposed on the model`() {
        assertEquals(listOf("D", "Bm"), ChordProTransposer.transpose(ChordProParser.parse("[C]a [a]b"), 2, preferFlats = false).chordNames())
    }

    @Test
    fun `a lowercase word in brackets is not a chord`() {
        assertEquals("[fine]", ChordProTransposer.transposeText("[fine]", 2))
    }

    @Test
    fun `a section label in brackets is not transposed`() {
        val text = "[Intro] [Break] [Chorus 2x] [Bass] [Ebony]"

        assertEquals(text, ChordProTransposer.transposeText(text, 3))
        assertEquals(ChordProParser.parse(text), ChordProTransposer.transpose(ChordProParser.parse(text), 3))
    }

    @Test
    fun `a forced spelling leaves a label alone`() {
        assertEquals("[Ebony] tower", ChordProTransposer.transposeText("[Ebony] tower", 0, preferFlats = false))
    }

    @Test
    fun `a label keeps the spaces inside its brackets`() {
        assertEquals("[ Break ]la", ChordProTransposer.transposeText("[ Break ]la", 2))
    }

    @Test
    fun `a grid cell that is not a chord is left alone`() {
        assertEquals(
            "{start_of_grid}\n| Bm . A | Coda |\n{end_of_grid}",
            ChordProTransposer.transposeText("{start_of_grid}\n| Am . G | Coda |\n{end_of_grid}", 2, preferFlats = false),
        )
    }

    @Test
    fun `a key saying more than its name has its note moved and the rest kept`() {
        listOf(
            "F# (capo 2, E shapes)" to "G (capo 2, E shapes)",
            "Dm (capo 2)" to "D#m (capo 2)",
            "D dorian" to "D# dorian",
            "G - capo 2" to "G# - capo 2",
            "A minor (original)" to "A# minor (original)",
            "C-Dur, Kapo 1" to "C#-Dur, Kapo 1",
            "e (capo 2)" to "f (capo 2)",
        ).forEach { (key, moved) ->
            assertEquals("{key: $moved}\n[F]a", ChordProTransposer.transposeText("{key: $key}\n[E]a", 1, preferFlats = false), key)
            assertEquals("{key: $key}\n[E]a", ChordProTransposer.transposeText("{key: $moved}\n[F]a", -1, preferFlats = false), moved)
            assertEquals("{key: $key}\n[E]a", ChordProTransposer.transposeText("{key: $key}\n[E]a", 12, preferFlats = false), key)
        }
        assertEquals("{ meta : key G (capo 2) }", ChordProTransposer.transposeText("{ meta : key F (capo 2) }", 2))
    }

    @Test
    fun `a key in small letters keeps its case where a word names its mode`() {
        listOf("a-moll" to "h-moll", "g major" to "a major", "a minor" to "b minor", "e-moll (Kapo 2)" to "f#-moll (Kapo 2)", "f#-moll" to "g#-moll").forEach { (key, moved) ->
            assertEquals("{key: $moved}", ChordProTransposer.transposeText("{key: $key}", 2, preferFlats = false))
            assertEquals("{key: $key}", ChordProTransposer.transposeText("{key: $moved}", -2, preferFlats = false))
            assertEquals("{key: $key}", ChordProTransposer.transposeText("{key: $key}", 12, preferFlats = false))
        }
        assertEquals("a-moll", ChordProParser.parse("{key: a-moll}\n[a]la").metadata.key)
        assertEquals("h-moll", ChordProTransposer.transpose(ChordProParser.parse("{key: a-moll}\n[a]la"), 2).metadata.key)
    }

    @Test
    fun `a key whose accidental is spelled out is moved as the sign`() {
        listOf("Esz-dúr" to "F-dúr", "cisz-moll" to "eb-moll", "Fis" to "Ab", "B flat major" to "C major", "F #m" to "G#m", "E b minor (x)" to "F minor (x)").forEach { (key, moved) ->
            assertEquals("{key: $moved}", ChordProTransposer.transposeText("{key: $key}", 2), key)
            assertEquals("{key: $key}", ChordProTransposer.transposeText("{key: $key}", 12), key)
        }
    }

    @Test
    fun `a Latin key is moved in Latin and the rest of it kept`() {
        listOf(
            "Re mayor" to "Mi mayor",
            "Sol (cejilla 2)" to "La (cejilla 2)",
            "Lam" to "Sim",
            "la menor" to "si menor",
            "RE MAYOR" to "MI MAYOR",
            "Do#m (x)" to "Mibm (x)",
        ).forEach { (key, moved) ->
            assertEquals("{key: $moved}\n[E]a", ChordProTransposer.transposeText("{key: $key}\n[D]a", 2), key)
            assertEquals("{key: $key}\n[D]a", ChordProTransposer.transposeText("{key: $moved}\n[E]a", -2), moved)
            assertEquals("{key: $key}\n[D]a", ChordProTransposer.transposeText("{key: $key}\n[D]a", 12), key)
        }
        assertEquals("{key: Mib mayor}", ChordProTransposer.transposeText("{key: Re mayor}", 1))
        assertEquals("{key: Re# mayor}", ChordProTransposer.transposeText("{key: Re mayor}", 1, preferFlats = false))
    }

    @Test
    fun `a Latin key’s accidental written as a word stays a word of its language`() {
        assertEquals("{key: Mi mayor}", ChordProTransposer.transposeText("{key: Mi bemol mayor}", 1))
        assertEquals("{key: Fa sostenido menor}", ChordProTransposer.transposeText("{key: Mi bemol menor}", 3, preferFlats = false))
        assertEquals("{key: Mi bemol menor}", ChordProTransposer.transposeText("{key: Fa sostenido menor}", -3, preferFlats = true))
        assertEquals("{key: Sol dièse mineur}", ChordProTransposer.transposeText("{key: La bémol mineur}", 0, preferFlats = false))
        assertEquals("{key: Mi Bemolle maggiore}", ChordProTransposer.transposeText("{key: Re Diesis maggiore}", 0, preferFlats = true))
        assertEquals("{key: Mi b mayor}", ChordProTransposer.transposeText("{key: Mi b mayor}", 12))
    }

    @Test
    fun `a Latin key moved in French or Portuguese is written with the accents of its language`() {
        listOf(
            "Ré majeur" to "Do majeur",
            "RÉ MINEUR" to "DO MINEUR",
            "Ré maior" to "Dó maior",
            "Ré menor" to "Dó menor",
            "Fá maior" to "Mib maior",
            "Re mayor" to "Do mayor",
        ).forEach { (key, moved) ->
            assertEquals("{key: $moved}", ChordProTransposer.transposeText("{key: $key}", -2), key)
            assertEquals("{key: $key}", ChordProTransposer.transposeText("{key: $moved}", 2), moved)
        }
        // Neither says its language once moved, and Spanish accents nothing.
        assertEquals("{key: Do}", ChordProTransposer.transposeText("{key: Ré}", -2))
        assertEquals("{key: sol menor}", ChordProTransposer.transposeText("{key: lá menor}", -2))
        assertEquals("{key: la menor}", ChordProTransposer.transposeText("{key: sol menor}", 2))
        assertEquals("{key: Réb majeur}", ChordProTransposer.transposeText("{key: Ré majeur}", -1))
        assertEquals("{key: Ré# majeur}", ChordProTransposer.transposeText("{key: Ré majeur}", 1, preferFlats = false))
        assertEquals("{key: Re# majeur}", ChordProTransposer.transposeText("{key: Re majeur}", 1, preferFlats = false))
        assertEquals("{key: Ré bémol majeur}", ChordProTransposer.transposeText("{key: Do dièse majeur}", 0, preferFlats = true))
    }

    @Test
    fun `a key that could be two notes or none is left alone`() {
        listOf("b-moll", "b-dúr", "As written", "capo 2", "xyz").forEach { key ->
            assertEquals("{key: $key}", ChordProTransposer.transposeText("{key: $key}", 2), key)
        }
    }

    @Test
    fun `a key of a German text is moved as its chords are`() {
        assertEquals("{key: C (Kapo 2)}\n[C]a", ChordProTransposer.transposeText("{key: H (Kapo 2)}\n[H]a", 1))
        assertEquals("{key: H (Kapo 2)}\n[H]a [E]b", ChordProTransposer.transposeText("{key: A (Kapo 2)}\n[A]a [D]b [H]c", 2).substringBefore(" [C#]"))
        assertEquals("{key: H (Kapo 2)}\n[H]a", ChordProNotation.convertText("{key: B (Kapo 2)}\n[B]a", ChordNotation.STANDARD, ChordNotation.GERMAN))
        assertEquals("{key: B (Kapo 2)}\n[B]a", ChordProNotation.convertText("{key: H (Kapo 2)}\n[H]a", ChordNotation.GERMAN, ChordNotation.STANDARD))
        listOf("h-moll", "b-moll", "B flat major", "Esz-dúr").forEach { key ->
            assertEquals("{key: $key}\n[B]a", ChordProNotation.convertText("{key: $key}\n[Bb]a", ChordNotation.STANDARD, ChordNotation.GERMAN))
        }
    }

    @Test
    fun `a key saying more is read alike by the summary and the parser`() {
        listOf("a (capo 2)", "Sol (cejilla 2)", "H-moll", "h-moll", "Bb (x)", "D♭ dorian").forEach { key ->
            val text = "{key: $key}\n[B]a [E]b"
            assertEquals(ChordProParser.parse(text).metadata.key, ChordProParser.summarize(text).metadata.key, key)
            assertEquals(listOf("B", "E"), ChordProParser.parse(text).chordNames())
        }
    }

    @Test
    fun `a key is one that starts with a note - whatever follows it`() {
        listOf("F#m", "a", "Bb-Dur", "Dm (capo 2)", "a-moll", "Esz-dúr", "D dorian", "Lam").forEach { key ->
            assertEquals(true, ChordProTransposer.isKey(key), key)
        }
        listOf("S", "capo 2", "xyz", "Sharp").forEach { key ->
            assertEquals(false, ChordProTransposer.isKey(key), key)
        }
    }

    @Test
    fun `a key typed in small letters is named in capitals so that it can be moved`() {
        listOf("g major" to "G major", "am" to "Am", "a minor" to "A minor", " g " to "G", "bb" to "Bb", "f#m" to "F#m", "a-moll" to "A-moll").forEach { (typed, key) ->
            assertEquals(key, ChordProTransposer.typedKey(typed, isLowercaseMinor = false))
            assertEquals(true, ChordProTransposer.isMovableKey(key), key)
        }
        listOf("a" to "a", "a-moll" to "A-moll", "Am" to "Am").forEach { (typed, key) ->
            assertEquals(key, ChordProTransposer.typedKey(typed, isLowercaseMinor = true))
        }
        assertEquals("Sol mayor", ChordProTransposer.typedKey("sol mayor", isLowercaseMinor = false))
        assertEquals("some key", ChordProTransposer.typedKey("some key", isLowercaseMinor = false))
    }

    @Test
    fun `only a key the text transposition changes is movable`() {
        listOf("F#m", "a", "Bb-Dur", "G major", "D dorian", "Dm (capo 2)", "a-moll").forEach { key ->
            assertEquals(true, ChordProTransposer.isMovableKey(key), key)
        }
        listOf("S", "b-moll", "As written").forEach { key ->
            assertEquals(false, ChordProTransposer.isMovableKey(key), key)
        }
    }

    @Test
    fun `the braces of a delegate block are not directives to the transposition`() {
        assertEquals("{start_of_ly}\n{ key G }\n{end_of_ly}", ChordProTransposer.transposeText("{start_of_ly}\n{ key G }\n{end_of_ly}", 2))
    }

    @Test
    fun `a key spelled out in words is transposed`() {
        assertEquals("{key: A major}\n[A]a", ChordProTransposer.transposeText("{key: G major}\n[G]a", 2, preferFlats = false))
        assertEquals("{key: C minor}", ChordProTransposer.transposeText("{key: A minor}", 3, preferFlats = false))
        assertEquals("{key: C-Dur}", ChordProTransposer.transposeText("{key: Bb-Dur}", 2, preferFlats = false))
        assertEquals("{key: F minor}", ChordProTransposer.transposeText("{key: F# minor}", -1, preferFlats = false))
        assertEquals("A major", ChordProTransposer.transpose(ChordProParser.parse("{key: G major}\n[G]a"), 2).metadata.key)
    }

    @Test
    fun `a key spelled out in Hungarian is transposed`() {
        assertEquals("{key: D-dúr}\n[D]a", ChordProTransposer.transposeText("{key: C-dúr}\n[C]a", 2, preferFlats = false))
        assertEquals("D-dúr", ChordProTransposer.transpose(ChordProParser.parse("{key: C-dúr}\n[C]a"), 2).metadata.key)
        assertEquals("{key: C-Dúr}", ChordProTransposer.transposeText("{key: B-Dúr}", 1, preferFlats = false))
    }

    @Test
    fun `a key spelled out in words keeps choosing the spelling`() {
        assertTrue(ChordProTransposer.prefersFlats(ChordProParser.parse("{key: D minor}\n[Dm]a"), 0))
    }

    @Test
    fun `a real chord is still transposed`() {
        listOf(
            "C", "Am7/G", "C#m7b5", "Bsus4", "(Em)", "F#m", "Gadd9", "Cmaj7", "Am(no3)", "D7sus4/A", "Bb/D", "H7", "A-", "D♭",
            "G♯m", "D/f#",
        ).forEach { name ->
            assertTrue(ChordProTransposer.transposeChord(name, 1, preferFlats = false) != name, name)
        }
    }

    @Test
    fun `a caret keeps its place on a line of labels that did not change`() {
        val before = "[Break]la\n[C]lo"
        val (after, inside) = transposed(before, 1, 3)

        assertEquals("[Break]la\n[C#]lo", after)
        assertEquals(3, inside)
        assertEquals(after.length, transposed(before, 1, before.length).second)
    }

    @Test
    fun `a tab chord row still moves and its labels do not`() {
        val text = "{start_of_tab}\nRiff 1\nAm      G\ne|-0-----3-|\n{end_of_tab}"

        assertEquals(
            "{start_of_tab}\nRiff 1\nBm      A\ne|-2-----5-|\n{end_of_tab}",
            ChordProTransposer.transposeText(text, 2, preferFlats = false),
        )
    }

    @Test
    fun `a text moved with a capo moves a tab’s chord names but not its frets`() {
        val text = "{key: Am}\n[Am]la\n{start_of_tab}\nAm      G\ne|-0-----3-|\n{end_of_tab}"

        assertEquals(
            "{key: Bm}\n[Bm]la\n{start_of_tab}\nBm      A\ne|-0-----3-|\n{end_of_tab}",
            ChordProTransposer.transposeText(text, 2, preferFlats = false, capo = 2),
        )
        assertEquals(ChordProTransposer.transposeText(text, 2, preferFlats = false), ChordProTransposer.transposeText(text, 2, preferFlats = false, capo = 0))
    }

    @Test
    fun `an abc tune is moved by a transpose line of its own`() {
        val text = "{start_of_abc}\nX:1\nK:C\n[CEG]2\n{end_of_abc}\n[C]la"

        assertEquals("{start_of_abc}\nX:1\n%%transpose 2\nK:C\n[CEG]2\n{end_of_abc}\n[D]la", ChordProTransposer.transposeText(text, 2))
        assertEquals(
            ChordProParser.parse("{start_of_abc}\nX:1\nK:C\n[CEG]2\n{end_of_abc}\n[D]la"),
            ChordProTransposer.transpose(ChordProParser.parse(text), 2),
        )
    }

    @Test
    fun `an abc tune’s own transpose line is moved further and gone where it comes back to nothing`() {
        assertEquals(
            "{start_of_abc}\nX:1\n%%transpose 5\nK:C\nC|\n{end_of_abc}",
            ChordProTransposer.transposeText("{start_of_abc}\nX:1\n%%transpose 3\nK:C\nC|\n{end_of_abc}", 2),
        )
        val text = "{start_of_abc}\nX:1\nK:C\nC|\n{end_of_abc}\n[C]la\n"
        assertEquals(text, ChordProTransposer.transposeText(ChordProTransposer.transposeText(text, 1), -1))
        assertEquals(
            "{start_of_abc}\nX:1\nI:transpose 2 % up\nK:C\nC|\n{end_of_abc}",
            ChordProTransposer.transposeText("{start_of_abc}\nX:1\nI:transpose 1 % up\nK:C\nC|\n{end_of_abc}", 1),
        )
    }

    @Test
    fun `every tune of an abc block gets a transpose line of its own and a block without one is left alone`() {
        assertEquals(
            "{start_of_abc}\nX:1\n%%transpose -1\nK:C\nC|\nX:2\n%%transpose -1\nK:G\nG|\n{end_of_abc}",
            ChordProTransposer.transposeText("{start_of_abc}\nX:1\nK:C\nC|\nX:2\nK:G\nG|\n{end_of_abc}", -1),
        )
        assertEquals("{start_of_abc}\nK:C\nCDEF|\n{end_of_abc}", ChordProTransposer.transposeText("{start_of_abc}\nK:C\nCDEF|\n{end_of_abc}", 2))
        val text = "{start_of_abc}\nX:1\nK:C\nC|\n{end_of_abc}\n[C]la"
        assertEquals("{start_of_abc}\nX:1\nK:C\nC|\n{end_of_abc}\n[C]la", ChordProTransposer.transposeText(text, 0, preferFlats = true))
        assertEquals(
            "{start_of_abc}\r\nX:1\r\n%%transpose 2\r\nK:C\r\nC|\r\n{end_of_abc}\r\n",
            ChordProTransposer.transposeText("{start_of_abc}\r\nX:1\r\nK:C\r\nC|\r\n{end_of_abc}\r\n", 2),
        )
    }

    @Test
    fun `a tune stepped across an octave comes back as it was`() {
        val text = "{start_of_abc}\nX:1\n%%transpose 5\nK:C\nC|\n{end_of_abc}"
        val up = (1..7).runningFold(text) { stepped, _ -> ChordProTransposer.transposeText(stepped, 1) }
        assertEquals("%%transpose 11", up[6].lines()[2])
        assertEquals("%%transpose 12", up[7].lines()[2])
        assertEquals(text, (1..7).fold(up.last()) { stepped, _ -> ChordProTransposer.transposeText(stepped, -1) })
        assertEquals(
            "{start_of_abc}\nX:1\n%%transpose 25\nK:C\nC|\n{end_of_abc}",
            ChordProTransposer.transposeText("{start_of_abc}\nX:1\n%%transpose 36\nK:C\nC|\n{end_of_abc}", 1),
        )
    }

    @Test
    fun `a caret keeps its place when a tune’s transpose line is written or removed`() {
        val text = "{start_of_abc}\nX:1\nK:C\nC|\n{end_of_abc}\n[C]la la"
        val lyricOffset = text.indexOf("la la") + 3
        val (up, upOffset) = transposed(text, 2, lyricOffset)
        assertEquals(up.indexOf("la la") + 3, upOffset)
        val (back, backOffset) = transposed(up, -2, upOffset)
        assertEquals(text, back)
        assertEquals(lyricOffset, backOffset)
        val unreadable = "{start_of_abc}\nX:1\n%%transpose M2\nK:C\nC|\n{end_of_abc}"
        val (inserted, insertedOffset) = transposed(unreadable, 2, unreadable.indexOf("K:C") + 1)
        assertEquals(inserted.indexOf("K:C") + 1, insertedOffset)
        val rewritten = "{start_of_abc}\nX:1\n%%transpose 3\nK:C\nC|\n{end_of_abc}"
        val (five, fiveOffset) = transposed(rewritten, 2, rewritten.indexOf("transpose 3") + 3)
        assertEquals(five.indexOf("transpose 5") + 3, fiveOffset)
    }

    @Test
    fun `a caret keeps its line when one tune’s transpose line is removed and another’s written`() {
        val text = "{start_of_abc}\nX:1\n%%transpose -1\nK:C\nC|\n{end_of_abc}\n[C]la la\n{start_of_abc}\nX:2\nK:C\nC|\n{end_of_abc}"
        val (up, upOffset) = transposed(text, 1, text.indexOf("la la") + 3)

        assertEquals("{start_of_abc}\nX:1\nK:C\nC|\n{end_of_abc}\n[C#]la la\n{start_of_abc}\nX:2\n%%transpose 1\nK:C\nC|\n{end_of_abc}", up)
        assertEquals(up.indexOf("la la") + 3, upOffset)
    }

    @Test
    fun `a caret on the last line goes to the end when that line is a transpose line the transposition removes`() {
        val text = "{start_of_abc}\nX:1\n%%transpose -1"
        val (up, upOffset) = transposed(text, 1, text.length)

        assertEquals("{start_of_abc}\nX:1", up)
        assertEquals(up.length, upOffset)
    }

    @Test
    fun `a grid written with non-breaking spaces is transposed`() {
        assertEquals(
            "{start_of_grid}\n|\u00A0Bm\u00A0.\u00A0A\u00A0|\n{end_of_grid}",
            ChordProTransposer.transposeText("{start_of_grid}\n|\u00A0Am\u00A0.\u00A0G\u00A0|\n{end_of_grid}", 2, preferFlats = false),
        )
    }

    @Test
    fun `the ranges of a grid line and its tokens are the same list`() {
        val line = "A \u00A0|\u00A0Am . G~C\u00A0|\u00A0 | F |\u00A0Coda"

        assertEquals(
            "{sog}\nA \u00A0|\u00A0Bm . A~D\u00A0|\u00A0 | G |\u00A0Coda\n{eog}",
            ChordProTransposer.transposeText("{sog}\n$line\n{eog}", 2, preferFlats = false),
        )
    }

    @Test
    fun `a grid keeps its margin labels and moves every chord of a cell`() {
        val text = "{start_of_grid}\nA    || G7 . | C~A . |\nCoda | D7 |.\n{end_of_grid}"

        assertEquals(
            "{start_of_grid}\nA    || A7 . | D~B . |\nCoda | E7 |.\n{end_of_grid}",
            ChordProTransposer.transposeText(text, 2, preferFlats = false),
        )
        val tokens = ChordProTransposer.transpose(ChordProParser.parse(text), 2, preferFlats = false).blocks
            .filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }
            .filterIsInstance<ChordProLine.Grid>().flatMap { it.tokens }
        assertTrue(GridToken.Chord("D~B") in tokens)
        assertTrue(GridToken.Text("Coda") in tokens)
    }

    @Test
    fun `a modulation does not decide the spelling of the whole song`() {
        val song = ChordProTransposer.transpose(ChordProParser.parse("{key: F}\n[C]a\n{key: A}\n[E]b"), 1)

        assertEquals("F#", song.metadata.key)
        assertEquals(
            listOf("C#", "F"),
            song.blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }
                .filterIsInstance<ChordProLine.Lyrics>().flatMap { line -> line.chords.map { it.name } },
        )
    }

    @Test
    fun `a key written as meta is transposed with the chords`() {
        assertEquals("{meta: key A}\n[A]a", ChordProTransposer.transposeText("{meta: key G}\n[G]a", 2))
        assertTrue(ChordProTransposer.prefersFlats(ChordProParser.parse("{meta: key F}\n[C]a"), 0))
    }

    @Test
    fun `the chords of a comment are transposed in the text`() {
        listOf("comment", "c", "ci", "cb", "highlight").forEach { name ->
            assertEquals(
                "{$name: Intro: [A] [F#m] [*softly] [Chorus x2]}\n\n[A]a",
                ChordProTransposer.transposeText("{$name: Intro: [G] [Em] [*softly] [Chorus x2]}\n\n[G]a", 2, preferFlats = false),
            )
        }
    }

    @Test
    fun `a chord written with markup is transposed by its name and keeps its tags`() {
        assertEquals("[<b>A</b>]la [D]la", ChordProTransposer.transposeText("[<b>G</b>]la [C]la", 2, preferFlats = false))
        assertEquals("[ <i>A</i> ]la", ChordProTransposer.transposeText("[ <i>G</i> ]la", 2, preferFlats = false))
        assertEquals("[<b>*softly</b>]la [<b>Chorus x2</b>]", ChordProTransposer.transposeText("[<b>*softly</b>]la [<b>Chorus x2</b>]", 2, preferFlats = false))
        assertEquals("[D]a", ChordProTransposer.transposeText("[C&#x266F;]a", 1, preferFlats = false))
    }

    @Test
    fun `a chord written with markup in a comment is transposed on the model`() {
        assertEquals(
            ChordProBlock.Comment("Intro [<b>A</b>]", CommentStyle.PLAIN),
            ChordProTransposer.transpose(ChordProParser.parse("{c: Intro [<b>G</b>]}\n\n[G]a"), 2, preferFlats = false).blocks.first(),
        )
    }

    @Test
    fun `the chords of a comment are transposed on the model`() {
        val song = ChordProParser.parse("{c: Outro: [G] [Em] [*softly] [Chorus x2]}\n\n[G]a")

        assertEquals(
            ChordProBlock.Comment("Outro: [A] [F#m] [*softly] [Chorus x2]", CommentStyle.PLAIN),
            ChordProTransposer.transpose(song, 2, preferFlats = false).blocks.first(),
        )
    }

    @Test
    fun `the chords of a Campfire 3 heading are transposed on its label`() {
        // "Intro" makes the comment the heading of the section below it, so the chords end up in a label.
        val song = ChordProParser.parse("{key: G}\n{comment: Intro: [G] [Em] [C] [D]}\n[G]Some lyrics [Em]here")

        assertEquals(
            "Intro: [A] [F#m] [D] [E]",
            (ChordProTransposer.transpose(song, 2, preferFlats = false).blocks.first() as ChordProBlock.Section).label,
        )
    }

    @Test
    fun `the chords of a label and of a chorus recall are transposed`() {
        val text = "{start_of_chorus: Chorus [G]}\n[G]a\n{end_of_chorus}\n\n{chorus: Again, in [G]}"
        val transposed = ChordProTransposer.transpose(ChordProParser.parse(text), 2, preferFlats = false)

        assertEquals("Chorus [A]", (transposed.blocks.first() as ChordProBlock.Section).label)
        assertEquals("Again, in [A]", (transposed.blocks.last() as ChordProBlock.ChorusRecall).label)
        assertEquals(
            "{start_of_chorus: Chorus [A]}\n[A]a\n{end_of_chorus}\n\n{chorus: Again, in [A]}",
            ChordProTransposer.transposeText(text, 2, preferFlats = false),
        )
    }

    @Test
    fun `the model and the text agree about the chords of comments and labels`() {
        listOf(
            "{key: G}\n{comment: Intro: [G] [Em] [C] [D]}\n[G]Some lyrics [Em]here",
            "{key: G}\n{comment: Intro: [G] [Em] [C] [D]}\n\n[G]Some lyrics [Em]here\n\n{ci: Outro: [C] [G]}",
            "{start_of_verse: Verse [Em]}\n[G]a\n{end_of_verse}\n{cb: [Bb] and [*hold] [Coda]}",
        ).forEach { text ->
            assertEquals(
                ChordProTransposer.transpose(ChordProParser.parse(text), 2, preferFlats = false),
                ChordProParser.parse(ChordProTransposer.transposeText(text, 2, preferFlats = false)),
            )
        }
    }

    @Test
    fun `the chords of a comment are respelled in German notation but do not make a song German`() {
        val english = ChordProParser.parse("{c: Intro: [B]}\n\n[B]a")
        assertEquals(ChordProBlock.Comment("Intro: [H]", CommentStyle.PLAIN), ChordProNotation.toNotation(english, ChordNotation.GERMAN).blocks.first())

        val onlyTheCommentIsGerman = ChordProParser.parse("{c: Intro: [H]}\n\n[B]a")
        assertFalse(ChordProNotation.isGermanNotated(onlyTheCommentIsGerman))
        assertEquals(ChordProBlock.Comment("Intro: [H]", CommentStyle.PLAIN), onlyTheCommentIsGerman.blocks.first())
    }

    @Test
    fun `transposing text leaves source comments - prose comments and annotations alone and updates the key`() {
        val text = """
            # a note with [Am] inside
            {key: E}
            {comment: Not a chord}

            {start_of_tab}
            e|--[Am]--|
            {end_of_tab}

            [C]one [*hold]two

            {start_of_grid}
            | C . . . | (twice)
            {end_of_grid}
        """.trimIndent()

        assertEquals(
            """
            # a note with [Am] inside
            {key: F}
            {comment: Not a chord}

            {start_of_tab}
            e|--[Am]--|
            {end_of_tab}

            [Db]one [*hold]two

            {start_of_grid}
            | Db . . . | (twice)
            {end_of_grid}
            """.trimIndent(),
            ChordProTransposer.transposeText(text, 1),
        )
    }

    @Test
    fun `transposing text moves the frets of a tab and the chord names above it`() {
        val text = """
            {key: E}

            {start_of_tab}
            Riff 1 (play twice)
            Tuning: E A D G B E
              E        A
            e|--0--3--5--|
            B|--1--x--12-|
            {end_of_tab}
        """.trimIndent()

        assertEquals(
            """
            {key: F}

            {start_of_tab}
            Riff 1 (play twice)
            Tuning: E A D G B E
              F        Bb
            e|--1--4--6--|
            B|--2--x--13-|
            {end_of_tab}
            """.trimIndent(),
            ChordProTransposer.transposeText(text, 1),
        )
    }

    @Test
    fun `a fret number of a different width keeps the columns of the tab`() {
        val widening = "{sot}\ne|--0--3--5--|\ne|--10-12----|\n{eot}"
        val narrowing = "{sot}\ne|--3--5--|\ne|--10-12----|\n{eot}"

        assertEquals("{sot}\ne|--9--12--14--|\ne|--19-21----|\n{eot}", ChordProTransposer.transposeText(widening, 9))
        assertEquals("{sot}\ne|--1--3--|\ne|--8-10----|\n{eot}", ChordProTransposer.transposeText(narrowing, -2))
    }

    @Test
    fun `a tab that would fall off the fingerboard moves by an octave instead`() {
        assertEquals("{sot}\ne|--10--13--15--|\n{eot}", ChordProTransposer.transposeText("{sot}\ne|--0--3--5--|\n{eot}", -2))
    }

    @Test
    fun `a tab that fits in no octave is left alone`() {
        val text = "{sot}\ne|--0--24-|\n{eot}"

        assertEquals(text, ChordProTransposer.transposeText(text, 2))
    }

    @Test
    fun `two tabs in one section are two fingerboards in the model as in the text`() {
        listOf(
            "{start_of_verse: Solo}\n{start_of_tab}\ne|--0--|\n{end_of_tab}\n\n{start_of_tab}\ne|--12--|\n{end_of_tab}\n{end_of_verse}",
            "{start_of_verse: Solo}\n{start_of_tab}\ne|--0--|\n{end_of_tab}\n{start_of_tab}\ne|--12--|\n{end_of_tab}\n{end_of_verse}",
        ).forEach { text ->
            assertEquals(
                ChordProTransposer.transpose(ChordProParser.parse(text), -1, preferFlats = false),
                ChordProParser.parse(ChordProTransposer.transposeText(text, -1, preferFlats = false)),
            )
            assertEquals(listOf("e|--11--|", "e|--11--|"), ChordProTransposer.transpose(ChordProParser.parse(text), -1, preferFlats = false).tabLines())
        }
    }

    @Test
    fun `a tab with a blank line in it is one fingerboard in the model as in the text`() {
        val text = "{sov}\n{sot}\ne|--0--|\n\ne|--20--|\n{eot}\n{eov}"

        assertEquals(
            ChordProTransposer.transpose(ChordProParser.parse(text), -2, preferFlats = false),
            ChordProParser.parse(ChordProTransposer.transposeText(text, -2, preferFlats = false)),
        )
        assertEquals(
            listOf("e|--0--|", "e|--20--|"),
            ChordProTransposer.transpose(ChordProParser.parse(text), -2, preferFlats = false).tabLines(),
        )
    }

    @Test
    fun `a comment inside a tab moves the frets on both sides of it in the model as in the text`() {
        val text = "{sot}\ne|---0---2---|\n{comment: Repeat x2}\ne|---3---5---|\n{eot}"

        assertEquals("{sot}\ne|---2---4---|\n{comment: Repeat x2}\ne|---5---7---|\n{eot}", ChordProTransposer.transposeText(text, 2))
        assertEquals(listOf("e|---2---4---|", "e|---5---7---|"), ChordProTransposer.transpose(ChordProParser.parse(text), 2).tabLines())
    }

    @Test
    fun `the two halves of a tab cut by a comment are fingerboards of their own in the model as in the text`() {
        val text = "{sot}\ne|--0--|\n{c: Higher}\ne|--20--|\n{eot}"

        assertEquals(
            ChordProTransposer.transpose(ChordProParser.parse(text), -2, preferFlats = false),
            ChordProParser.parse(ChordProTransposer.transposeText(text, -2, preferFlats = false)),
        )
        assertEquals("{sot}\ne|--10--|\n{c: Higher}\ne|--18--|\n{eot}", ChordProTransposer.transposeText(text, -2, preferFlats = false))
    }

    @Test
    fun `the two halves of a tab cut by a highlight are fingerboards of their own in the model as in the text`() {
        val text = "{sot}\ne|--0--|\n{highlight: Higher}\ne|--20--|\n{eot}"

        assertEquals(
            ChordProTransposer.transpose(ChordProParser.parse(text), -2, preferFlats = false),
            ChordProParser.parse(ChordProTransposer.transposeText(text, -2, preferFlats = false)),
        )
        assertEquals("{sot}\ne|--10--|\n{highlight: Higher}\ne|--18--|\n{eot}", ChordProTransposer.transposeText(text, -2, preferFlats = false))
    }

    @Test
    fun `a comment inside a grid leaves the rest of it a grid to transpose`() {
        val song = ChordProTransposer.transpose(ChordProParser.parse("{sog}\n| Am . |\n{c: x}\n| C . |\n{eog}"), 2)

        assertEquals(listOf("Bm", "D"), song.chordNames())
    }

    @Test
    fun `a German song whose only H after a move is a lone one over a tab is written in standard`() {
        val moved = ChordProTransposer.transposeText("[Hm]x [Ab]y\n{sot}\n  A\ne|--0--|\n{eot}", 2, preferFlats = true)
        val song = ChordProParser.parse(moved)

        assertEquals(listOf("Dbm", "Bb"), song.chordNames())
        assertEquals("B", song.tabLines().first().trim())
    }

    @Test
    fun `transposing the model moves the frets of a tab section`() {
        val song = ChordProTransposer.transpose(ChordProParser.parse("{key: Am}\n\n{sot}\n  Am\ne|--0--3--|\n{eot}"), 2)

        assertEquals(listOf("  Bm", "e|--2--5--|"), song.tabLines())
    }

    private fun ChordProSong.lines() = blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }

    private fun ChordProSong.chordNames() = lines().flatMap { line ->
        when (line) {
            is ChordProLine.Lyrics -> line.chords.filter { !it.isAnnotation }.map { it.name }
            is ChordProLine.Grid -> line.tokens.filterIsInstance<GridToken.Chord>().map { it.name }
            else -> emptyList()
        }
    }

    private fun ChordProSong.tabLines() = lines().filterIsInstance<ChordProLine.Tab>().map { it.text }

    private fun ChordProSong.annotationNames() = lines()
        .filterIsInstance<ChordProLine.Lyrics>()
        .flatMap { line -> line.chords.filter { it.isAnnotation }.map { it.name } }

    @Test
    fun `transposing text keeps the trailing line break exactly where the file had one`() {
        assertEquals("[Bbm]la\n", ChordProTransposer.transposeText("[Am]la\n", 1))
        assertEquals("[Bbm]la", ChordProTransposer.transposeText("[Am]la", 1))
    }

    @Test
    fun `transposing text keeps the line endings of the file`() {
        assertEquals("[C#]la\r\n[G#]lo\r\n", ChordProTransposer.transposeText("[C]la\r\n[G]lo\r\n", 1, preferFlats = false))
    }

    @Test
    fun `transposing text keeps a CR-only file’s line endings`() {
        assertEquals("[C#]la\r[G#]lo\r", ChordProTransposer.transposeText("[C]la\r[G]lo\r", 1, preferFlats = false))
    }

    @Test
    fun `a caret after a lyric keeps its lyric when every chord above it grows`() {
        val before = "[C]Amazing [F]grace, how [C]sweet the sound\nThat [C]saved a [G]wretch like [C]me\n[C]I once was [F]lost, but [C]now am found"
        val (after, mapped) = transposed(before, 1, before.length)

        assertEquals("found", after.substring(mapped - 5, mapped))
    }

    @Test
    fun `a caret between two chords keeps its place in the lyrics`() {
        val before = "[C]Hello [G]world"
        listOf(1, -1).forEach { semitones ->
            val (after, mapped) = transposed(before, semitones, before.indexOf("lo"))

            assertEquals("Hel", after.substring(mapped - 3, mapped), "$semitones")
            assertTrue(after.substring(mapped).startsWith("lo ["), "$semitones")
        }
    }

    @Test
    fun `a caret after a chord name stays after the whole transposed name`() {
        val (after, mapped) = transposed("[C]x", 1, 2)

        assertEquals("[C#", after.substring(0, mapped))
    }

    @Test
    fun `a caret inside a chord name stays inside the brackets`() {
        val (after, mapped) = transposed("[F#m7]x", 1, 2)

        assertTrue(mapped > after.indexOf('[') && mapped <= after.indexOf(']'))
    }

    @Test
    fun `the start and the end of the text map to the start and the end`() {
        val before = "[C]la [G]lo"

        assertEquals(0, transposed(before, 1, 0).second)
        val (after, mapped) = transposed(before, 1, before.length)
        assertEquals(after.length, mapped)
    }

    @Test
    fun `a caret after a key that grows stays after the new key`() {
        val (after, mapped) = transposed("{key: C}\n[C]a", 1, 7)

        assertEquals(after.indexOf('}'), mapped)
    }

    @Test
    fun `a caret after a tab fret that grew keeps its distance from the line end`() {
        val before = "{start_of_tab}\ne|--9--|--0--|\n{end_of_tab}"
        val lineEnd = before.lastIndexOf('\n')
        val (after, mapped) = transposed(before, 2, lineEnd - 2)

        assertEquals(2, after.lastIndexOf('\n') - mapped)
    }

    @Test
    fun `a caret at the end of a CRLF line stays at the end of that line`() {
        val before = "[C]la\r\n[G]lo\r\n[C]end"
        val (after, mapped) = transposed(before, 1, before.indexOf("\r\n", before.indexOf("lo")))

        assertEquals(after.indexOf("\r\n", after.indexOf("lo")), mapped)
    }

    @Test
    fun `a caret at the end of a CR line stays at the end of that line`() {
        val before = "[C]la\r[G]lo\r[C]end"
        val (after, mapped) = transposed(before, 1, before.indexOf("\r", before.indexOf("lo")))

        assertEquals(after.indexOf("\r", after.indexOf("lo")), mapped)
    }

    @Test
    fun `a caret at the start of a line keeps it where joinLines unified the line endings`() {
        val before = "[C]a\n[G]b\r\n[C]c"
        val (after, mapped) = transposed(before, 1, before.lastIndexOf('['))

        assertEquals("[C#]a\r\n[G#]b\r\n[C#]c", after)
        assertEquals(after.lastIndexOf('['), mapped)
    }

    @Test
    fun `an unchanged text maps every offset to itself and an offset out of range is clamped`() {
        assertEquals(3, ChordProTransposer.transposedOffset("[C]la", "[C]la", 3))
        assertEquals(0, ChordProTransposer.transposedOffset("[C]la", "[C#]la", -4))
        assertEquals("[C#]la".length, ChordProTransposer.transposedOffset("[C]la", "[C#]la", 100))
    }

    @Test
    fun `a placed row of chords keeps its columns through a transposition`() {
        val row = "   [C]      [G]     [Am]    [F]"
        val transposed = ChordProTransposer.transposeText(row, 1, preferFlats = true)

        assertEquals("   [Db]     [Ab]    [Bbm]   [Gb]", transposed)
        assertEquals(row, ChordProTransposer.transposeText(transposed, -1, preferFlats = false))
    }

    @Test
    fun `a caret in a placed row stays before the chord it stood before and after the one it followed`() {
        assertEquals(7, ChordProTransposer.transposedOffset("  [C]  [G]", "  [Db] [Ab]", 7))
        assertEquals(6, ChordProTransposer.transposedOffset("  [C]  [G]", "  [Db] [Ab]", 5))
    }

    /** The transposition of [before] and where [offset] maps to in it, always against the transposer's own output. */
    private fun transposed(before: String, semitones: Int, offset: Int): Pair<String, Int> {
        val after = ChordProTransposer.transposeText(before, semitones, preferFlats = false)
        return after to ChordProTransposer.transposedOffset(before, after, offset)
    }

    private companion object {
        const val KEY_CHANGE = "{title: Key Change}\n{start_of_verse}\n[C]one [G]two\n{end_of_verse}\n\n{transpose: 2}\n{start_of_chorus}\n[C]three [G]four\n{end_of_chorus}"
        const val CUT_CHORUS_AND_RECALL = "{soc}\n[C]one\n{comment: softly}\n[G]two\n{eoc}\n\n{chorus}"
    }
}
