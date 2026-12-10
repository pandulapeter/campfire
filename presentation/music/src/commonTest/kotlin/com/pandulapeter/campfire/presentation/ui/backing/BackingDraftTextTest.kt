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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingRole
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingTrack
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackingDraftTextTest {

    private val folk = BackingStyle(
        name = "Folk",
        tracks = listOf(
            BackingTrack(name = null, instrument = "kick", pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Hit(isAccent = false), BackingStep.Rest)))),
            BackingTrack(name = null, instrument = "bass", pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Hold)))),
        ),
    )
    private val pad = BackingStyle(name = "Pad", tracks = listOf(BackingTrack(name = null, instrument = "pad", pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Sustain))))))

    @Test
    fun `a groove only a later version’s directive names is still in use`() {
        val text = listOf(
            "{x_campfire_start_of_groove: label=\"Tune\"}",
            "{x_campfire_track: kick: x}",
            "{x_campfire_end_of_groove}",
            "{start_of_abc: x_campfire_backing=\"Tune\"}",
            "X:1",
            "{end_of_abc}",
            "{x_campfire_future: backing=\"Tune\"}",
        ).joinToString("\n")
        assertEquals(text, BackingDraftText.withoutUnusedGroove(text, "Tune"))
        val withoutAbc = text.replace("{start_of_abc: x_campfire_backing=\"Tune\"}", "{start_of_abc}")
        assertEquals(withoutAbc, BackingDraftText.withoutUnusedGroove(withoutAbc, "Tune"))
    }

    @Test
    fun `a starting draft plays its style as a copy of its own at its tempo in 4 4`() = runTest {
        val text = BackingDraftText.of(bpm = 96, style = folk)
        assertEquals(folk.normalized(), BackingDraftText.styleOf(text))
        assertEquals(96, BackingDraftText.tempoOf(text))
        assertEquals(TimeSignature.COMMON_TIME, BackingDraftText.timeSignatureOf(text))
        val loop = backingLoopOf(BackingSource(text), storedShapes = emptyMap(), referencePitch = 440)
        assertEquals(BackingStyleKind.CUSTOM, loop?.styleKind)
        assertEquals(96, loop?.accompaniment?.spans?.single()?.bpm)
    }

    @Test
    fun `a draft with no style reads none and plays at the default tempo it is written with`() {
        val text = BackingDraftText.of(bpm = 120, style = null)
        assertNull(BackingDraftText.styleOf(text))
        assertEquals(120, BackingDraftText.tempoOf(text))
    }

    @Test
    fun `a song with no grid reads the tempo and time signature its header names`() {
        val reading = BackingDraftReading("{title: Lantern Road}\n{tempo: 96}\n{time: 3/4}\n\n{start_of_verse}\n[G]Words\n{end_of_verse}\n")
        assertEquals(96, reading.tempo)
        assertEquals(TimeSignature(3, 4), reading.timeSignature)
    }

    @Test
    fun `a tempo is written over the header’s own and nothing else changes`() {
        val text = BackingDraftText.of(bpm = 120, style = folk)
        val faster = BackingDraftText.withTempo(text, 140)
        assertEquals(140, BackingDraftText.tempoOf(faster))
        assertEquals(text.replace("{tempo: 120}", "{tempo: 140}"), faster)
    }

    @Test
    fun `picking another style leaves one style in the draft and keeps the tempo and the grid`() {
        val grid = "| Am . . . | F . . . |"
        val draft = BackingDraftText.of(bpm = 88, style = folk).replace(BackingDraftText.STARTING_GRID, grid)
        val text = BackingDraftText.withStyle(draft, pad)
        assertEquals(listOf(pad.normalized()), ChordProBacking.stylesIn(text))
        assertEquals(pad.normalized(), BackingDraftText.styleOf(text))
        assertEquals(88, BackingDraftText.tempoOf(text))
        assertTrue(text.contains(grid))
        assertEquals(text, BackingDraftText.withStyle(text, pad))
        assertEquals(listOf(folk.normalized()), ChordProBacking.stylesIn(BackingDraftText.withStyle(text, folk)))
    }

    @Test
    fun `a new groove is a style of no track in the grid’s meter and keeps the chart the tempo and the key`() = runTest {
        val grid = "| Am . . . | F . . . |"
        val waltz = BackingDraftText.withTimeSignature(BackingDraftText.of(bpm = 88, style = folk), TimeSignature(3, 4))
            .replace(BackingDraftText.STARTING_GRID, grid)
        val text = BackingDraftText.withNewGroove(waltz, "New groove")
        val style = BackingDraftText.styleOf(text)
        assertEquals(BackingStyle(name = "New groove", tracks = emptyList(), beats = 3, unit = 4), style)
        assertEquals(listOf(style), ChordProBacking.stylesIn(text))
        assertEquals(88, BackingDraftText.tempoOf(text))
        assertEquals(TimeSignature(3, 4), BackingDraftText.timeSignatureOf(text))
        assertEquals(BackingDraftText.keyOf(waltz), BackingDraftText.keyOf(text))
        assertTrue(text.contains(grid))
        assertEquals(text, BackingDraftText.withNewGroove(text, "New groove"))
        // Silence, as written: a style of the grid's meter is never swapped for the automatic one, tracks or none.
        val loop = backingLoopOf(BackingSource(text), storedShapes = emptyMap(), referencePitch = 440)
        assertEquals(BackingStyleKind.CUSTOM, loop?.styleKind)
        assertEquals(emptyList(), loop?.instruments)
        assertEquals(emptyList(), loop?.accompaniment?.tracks)
    }

    @Test
    fun `a new groove in place of a section’s groove is in that groove’s meter`() {
        val text = listOf(
            "{time: 4/4}",
            "{x_campfire_start_of_groove: label=\"Three\" time=\"3/4\"}",
            "{x_campfire_track: pad: ~}",
            "{x_campfire_end_of_groove}",
            "{start_of_grid}",
            "| C . . . |",
            "{end_of_grid}",
            "{time: 3/4}",
            "{start_of_grid: label=\"Waltz\" x_campfire_backing=\"Three\"}",
            "| F . . |",
            "{end_of_grid}",
        ).joinToString("\n")
        val written = BackingDraftText.withNewGroove(text, "New groove", groove = "Three")
        assertEquals(listOf(BackingStyle(name = "New groove", tracks = emptyList(), beats = 3, unit = 4)), ChordProBacking.stylesIn(written))
    }

    @Test
    fun `a track added to a new groove is the groove’s only track`() {
        val text = BackingDraftText.withNewGroove(BackingDraftText.of(bpm = 120, style = folk), "New groove")
        val kick = folk.tracks.first()
        val added = BackingDraftText.withEditedStyle(text, BackingDraftText.styleOf(text)!!.copy(tracks = listOf(kick)))
        assertEquals(listOf("kick"), BackingDraftText.styleOf(added)?.tracks?.map { it.instrument })
        assertEquals(listOf("New groove"), ChordProBacking.stylesIn(added).map { it.name })
    }

    @Test
    fun `an edited style is written over the draft’s copy and writing it again changes nothing`() {
        val text = BackingDraftText.of(bpm = 120, style = folk)
        val edited = folk.copy(tracks = folk.tracks.take(1))
        val once = BackingDraftText.withEditedStyle(text, edited)
        assertEquals(edited.normalized(), BackingDraftText.styleOf(once))
        assertEquals(once, BackingDraftText.withEditedStyle(once, edited))
        assertTrue(once.contains(BackingDraftText.STARTING_GRID))
    }

    @Test
    fun `a new time signature is written into the header and refits the draft’s style to it`() = runTest {
        val text = BackingDraftText.withTimeSignature(BackingDraftText.of(bpm = 120, style = folk), TimeSignature(3, 4))
        assertEquals(TimeSignature(3, 4), BackingDraftText.timeSignatureOf(text))
        val style = BackingDraftText.styleOf(text)!!
        assertEquals(folk.normalized().refitted(beats = 3, unit = 4), style)
        assertTrue(style.fits(TimeSignature(3, 4)))
        assertTrue(text.contains(BackingDraftText.STARTING_GRID))
        val loop = backingLoopOf(BackingSource(text), storedShapes = emptyMap(), referencePitch = 440)
        assertEquals(BackingStyleKind.CUSTOM, loop?.styleKind)
        assertEquals(TimeSignature(3, 4), loop?.accompaniment?.spans?.single()?.timeSignature)
    }

    @Test
    fun `a new key moves the grid’s chords with it and leaves the style as written`() {
        val text = BackingDraftText.of(bpm = 120, style = folk)
        assertEquals(BackingDraftText.STARTING_KEY, BackingDraftText.keyOf(text))
        val moved = BackingDraftText.withKeyMoved(text, 2)
        assertEquals("A", BackingDraftText.keyOf(moved))
        assertTrue(moved.contains("| A . . . | D . . . | E . . . | A . . . |"))
        assertEquals(ChordProBacking.stylesIn(text), ChordProBacking.stylesIn(moved))
        assertEquals(text, BackingDraftText.withKeyMoved(moved, -2))
    }

    @Test
    fun `a draft naming no key is in the key its chords are heard in and names it once edited`() {
        val unnamed = BackingDraftText.of(bpm = 120, style = folk).replace("{key: G}\n", "")
        assertEquals("G", BackingDraftText.keyOf(unnamed))
        val named = BackingDraftText.withKeyNamed(unnamed)
        assertEquals("G", ChordProParser.parse(named).metadata.key)
        assertEquals(named, BackingDraftText.withKeyNamed(named))
        assertEquals("A", ChordProParser.parse(BackingDraftText.withKeyMoved(unnamed, 2)).metadata.key)
        val startingAway = unnamed.replace("| G . . . | C . . . | D . . . | G . . . |", "| C . . . | G . . . | D . . . | G . . . |")
        assertEquals("G", BackingDraftText.keyOf(startingAway))
        val minor = unnamed.replace("| G . . . | C . . . | D . . . | G . . . |", "| Am . . . | Dm . . . | E7 . . . | Am . . . |")
        assertEquals("Am", BackingDraftText.keyOf(minor))
    }

    @Test
    fun `one reading of a draft answers what each reader of it says`() {
        val starting = BackingDraftReading(BackingDraftText.of(bpm = 96, style = folk))
        assertEquals(folk.normalized(), starting.style)
        assertEquals(96, starting.tempo)
        assertEquals(TimeSignature.COMMON_TIME, starting.timeSignature)
        assertEquals("G", starting.namedKey)
        assertEquals("G", starting.key)
        val unnamed = BackingDraftReading(starting.text.replace("{key: G}\n", ""))
        assertNull(unnamed.namedKey)
        assertEquals("G", unnamed.key)
        val gridless = BackingDraftReading("{title: Nothing}\n")
        assertEquals(120, gridless.tempo)
        assertEquals(TimeSignature.COMMON_TIME, gridless.timeSignature)
        assertNull(gridless.style)
        assertNull(gridless.key)
        val builtIn = BackingDraftReading("{x_campfire_backing: rock}\n{start_of_grid}\n| G . . . |\n{end_of_grid}\n")
        assertNull(builtIn.style)
        assertEquals("G", builtIn.key)
        listOf(starting, unnamed, gridless, builtIn).forEach { reading ->
            assertEquals(BackingDraftText.withKeyNamed(reading.text), BackingDraftText.withKeyNamed(reading))
        }
    }

    @Test
    fun `a draft whose grid plays no chord has no key`() {
        val silent = BackingDraftText.of(bpm = 120, style = folk).replace("{key: G}\n", "").replace(Regex("[GCD] \\."), ". .")
        assertNull(BackingDraftText.keyOf(silent))
        assertEquals(silent, BackingDraftText.withKeyNamed(silent))
    }

    @Test
    fun `every writer of the draft keeps its key`() {
        val text = BackingDraftText.of(bpm = 120, style = folk)
        val written = listOf(
            BackingDraftText.withStyle(text, pad),
            BackingDraftText.withEditedStyle(text, folk.copy(tracks = folk.tracks.dropLast(1))),
            BackingDraftText.withTempo(text, 90),
            BackingDraftText.withTimeSignature(text, TimeSignature(3, 4)),
        )
        written.forEach { assertEquals(BackingDraftText.STARTING_KEY, ChordProParser.parse(it).metadata.key, it) }
    }

    @Test
    fun `a time signature picked and picked back refits from the style the sheet opened on`() {
        val hit = BackingStep.Hit(isAccent = false)
        val kick = BackingStyle(
            name = "Kick",
            tracks = listOf(BackingTrack(name = null, instrument = "kick", pattern = BackingPattern.Steps(List(2) { List(8) { hit } }))),
        ).normalized()
        val text = BackingDraftText.of(bpm = 120, style = kick)
        val shorter = BackingDraftText.withTimeSignature(text, TimeSignature(2, 4), from = listOf(kick))
        val back = BackingDraftText.withTimeSignature(shorter, TimeSignature(4, 4), from = listOf(kick))
        assertEquals(kick, BackingDraftText.styleOf(back))
    }

    @Test
    fun `a refit from the opening style writes it unchanged in its own meter`() {
        val bass = BackingStyle(
            name = "Bass",
            tracks = listOf(
                BackingTrack(
                    name = null,
                    instrument = "bass",
                    pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Note(BackingRole.ROOT), BackingStep.Hold, BackingStep.Note(BackingRole.FIFTH)))),
                ),
            ),
        ).normalized()
        val text = BackingDraftText.of(bpm = 120, style = bass)
        val waltz = BackingDraftText.withTimeSignature(text, TimeSignature(3, 4), from = listOf(bass))
        val back = BackingDraftText.withTimeSignature(waltz, TimeSignature(4, 4), from = listOf(bass))
        assertEquals(bass, BackingDraftText.styleOf(back))
    }

    @Test
    fun `a draft saved as a song is titled and keeps its own style`() {
        val text = BackingDraftText.of(bpm = 96, style = folk)
        val song = BackingDraftText.asSong(text, title = "Campfire blues", builtInIdOf = { null })
        val metadata = ChordProParser.parse(song).metadata
        assertEquals("Campfire blues", metadata.title)
        assertEquals(folk.normalized(), BackingDraftText.styleOf(song))
        assertEquals(96, BackingDraftText.tempoOf(song))
    }

    @Test
    fun `a draft saved as a song names a built-in it still plays by its id alone`() {
        val text = BackingDraftText.of(bpm = 120, style = folk)
        val song = BackingDraftText.asSong(text, title = "Campfire blues", builtInIdOf = { "folk" })
        assertEquals("folk", ChordProBacking.styleNameOf(ChordProParser.parse(song).metadata))
        assertTrue(ChordProBacking.stylesIn(song).isEmpty())
    }

    @Test
    fun `a lyric section’s groove is a copy written for it alone and taken away with it`() {
        val text = "{start_of_grid: Intro}\n| G |\n{end_of_grid}\n\n{x_campfire_over: Intro}\n[G]One"
        val picked = BackingDraftText.withSungSectionGroove(text, ordinal = 0, style = pad)
        assertEquals("Pad", BackingDraftReading(picked).lyricSections.single().sungOver?.groove)
        assertTrue(ChordProBacking.styleIn(picked, "Pad") != null)
        val cleared = BackingDraftText.withSungSectionGroove(picked, ordinal = 0, style = null)
        assertNull(BackingDraftReading(cleared).lyricSections.single().sungOver?.groove)
        assertNull(ChordProBacking.styleIn(cleared, "Pad"))
    }
}
