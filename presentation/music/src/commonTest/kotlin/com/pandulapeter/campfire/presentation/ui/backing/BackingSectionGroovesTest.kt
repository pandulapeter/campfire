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

import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingTrack
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.data.model.preferences.BackingMixer
import com.pandulapeter.campfire.metronome.api.model.AccompanimentTrack
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackingSectionGroovesTest {

    private suspend fun loopOf(vararg lines: String) = backingLoopOf(BackingSource(text = lines.joinToString("\n")), emptyMap(), referencePitch = 440)!!

    private val songStyle = arrayOf(
        "{x_campfire_groove: Kick}",
        "{x_campfire_start_of_groove: label=\"Kick\"}",
        "{x_campfire_track: kick: x . x .}",
        "{x_campfire_end_of_groove}",
        "{x_campfire_start_of_groove: label=\"Pad\"}",
        "{x_campfire_track: pad: ~}",
        "{x_campfire_track: bass: R . . .}",
        "{x_campfire_end_of_groove}",
        "{x_campfire_start_of_groove: label=\"Waltz pad\" time=\"3/4\"}",
        "{x_campfire_track: pad: ~}",
        "{x_campfire_end_of_groove}",
    )

    private fun section(label: String, groove: String?, row: String = "| C . . . | G . . . |") = arrayOf(
        if (groove == null) "{start_of_grid: $label}" else "{start_of_grid: label=\"$label\"}\n{x_campfire_groove: $groove}",
        row,
        "{end_of_grid}",
    )

    /** The bars of [this] track that have a hit, a bar being 1,920 ticks in 4/4. */
    private fun AccompanimentTrack.barsWithHits() = hits.map { it.tick / 1920 }.toSet()

    @Test
    fun `a section naming a groove plays it in its own bars and the others play the song’s`() = runTest {
        val loop = loopOf(*songStyle, *section("Verse", null), *section("Chorus", "Pad"), *section("Outro", null, "| F . . . |"))
        assertEquals(listOf("Kick", "Pad"), loop.grooves.map { it.name })
        assertEquals(listOf(BackingStyleKind.CUSTOM, BackingStyleKind.CUSTOM), loop.grooves.map { it.kind })
        assertEquals(listOf(BackingInstrument.KICK, BackingInstrument.PAD, BackingInstrument.BASS), loop.instruments)
        assertEquals(
            listOf(BackingLoopSpan(0, 0, 2, 0), BackingLoopSpan(1, 2, 2, 1), BackingLoopSpan(2, 4, 1, 0)),
            loop.spans,
        )
        val (kick, pad, bass) = loop.accompaniment.tracks
        assertEquals(setOf(0, 1, 4), kick.barsWithHits())
        assertEquals(setOf(2, 3), pad.barsWithHits())
        assertEquals(setOf(2, 3), bass.barsWithHits())
        assertEquals("Pad", loop.grooveAt(3)?.name)
        assertEquals("Kick", loop.grooveAt(5)?.name, "The loop's bar past its end is not counted round.")
        assertEquals(listOf(0, 1, 0, 1, 0), loop.barsIntoSection)
    }

    @Test
    fun `a part naming none plays silence where the song plays a groove`() = runTest {
        val loop = loopOf(*songStyle, *section("Verse", null), *section("Chorus", "none"))
        val chorus = loop.grooves[loop.spans[1].groove]
        assertEquals("none" to 0, chorus.name to chorus.trackCount)
        assertEquals(setOf(0, 1), loop.accompaniment.tracks.first().barsWithHits())
        val silent = loopOf(*songStyle.map { it.replace("{x_campfire_groove: Kick}", "{x_campfire_groove: none}") }.toTypedArray(), *section("Verse", null))
        assertTrue(silent.accompaniment.tracks.all { it.hits.isEmpty() })
    }

    @Test
    fun `a section naming a groove that is not there or not of the meter plays the song’s`() = runTest {
        val loop = loopOf(*songStyle, *section("Verse", "Nothing"), *section("Chorus", "Waltz pad"))
        assertEquals(listOf("Kick"), loop.grooves.map { it.name })
        assertEquals(listOf(0, 0), loop.spans.map { it.groove })
        assertEquals(listOf(BackingInstrument.KICK), loop.instruments)
    }

    @Test
    fun `a section naming a built-in plays it and one of no song’s groove plays the automatic style elsewhere`() = runTest {
        val loop = loopOf(*section("Verse", null), *section("Chorus", "rock"))
        assertEquals(listOf(null, "rock"), loop.grooves.map { it.name })
        assertEquals(listOf(BackingStyleKind.AUTOMATIC, BackingStyleKind.BUILT_IN), loop.grooves.map { it.kind })
        assertEquals(BackingStyleKind.AUTOMATIC, loop.styleKind)
        assertEquals(listOf(BackingInstrument.GUITAR) + BuiltInBackingStyles.read("rock")!!.tracks.map { it.kind }, loop.instruments)
    }

    @Test
    fun `the song’s groove leads the loop’s grooves even where a section of another plays first`() = runTest {
        val loop = loopOf(*songStyle, *section("Intro", "Pad"), *section("Verse", null))
        assertEquals(listOf("Kick", "Pad"), loop.grooves.map { it.name })
        assertEquals(listOf(1, 0), loop.spans.map { it.groove })
    }

    @Test
    fun `the groovebox’s mix of a groove reaches only that groove’s tracks`() = runTest {
        val loop = loopOf(*songStyle, *section("Verse", null), *section("Chorus", "Pad"))
        val mixes = BackingTrackMixes().with("Pad") { withTrack(0) { copy(isMuted = true) } }
        assertEquals(listOf(1f, 0f, 1f), loop.mixedBy(BackingMixer(), mixes).tracks.map { it.level })
        assertEquals(listOf(1f, 1f, 1f), loop.mixedBy(BackingMixer(), mixes.without("Pad")).tracks.map { it.level })
    }

    private val kick = style("Kick", "kick")
    private val pad = style("Pad", "pad")

    private fun style(name: String, instrument: String) = BackingStyle(
        name = name,
        tracks = listOf(BackingTrack(name = null, instrument = instrument, pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Hit(isAccent = false)))))),
    ).normalized()

    private fun twoSections() = ChordProGridSections.withSectionAdded(BackingDraftText.of(bpm = 120, style = kick), after = null, label = "Chorus", bars = listOf(listOf(listOf("C"))))

    @Test
    fun `a section’s groove is written as a copy and the song’s groove picked again clears it from the draft`() {
        val text = BackingDraftText.withSectionGroove(twoSections(), 1, pad)
        val reading = BackingDraftReading(text)
        assertEquals(listOf(null, "Pad"), reading.sectionGrooves)
        assertEquals(listOf("Kick", "Pad"), reading.grooves.map { it.name })
        assertEquals(pad, reading.grooveNamed("Pad"))
        assertEquals(kick, reading.grooveNamed("Gone"))
        val cleared = BackingDraftText.withSectionGroove(text, 1, null)
        assertEquals(listOf("Kick"), ChordProBacking.stylesIn(cleared).map { it.name }, "The groove nothing plays was left behind.")
        assertEquals(listOf(null, null), ChordProGridSections.groovesOf(cleared))
    }

    @Test
    fun `a groove replaced is replaced in every section playing it and the song’s stays`() {
        val text = BackingDraftText.withSectionGroove(BackingDraftText.withSectionGroove(twoSections(), 1, pad), 0, pad)
        val replaced = BackingDraftText.withGrooveReplaced(text, "Pad", style("Organ", "organ"))
        assertEquals(listOf("Organ", "Organ"), ChordProGridSections.groovesOf(replaced))
        assertEquals(kick, BackingDraftText.styleOf(replaced))
        assertEquals(setOf("Kick", "Organ"), ChordProBacking.stylesIn(replaced).map { it.name }.toSet())
    }

    @Test
    fun `a time signature refits every groove of the draft and a section’s removal takes its unused groove`() {
        val text = BackingDraftText.withSectionGroove(twoSections(), 1, pad)
        val waltz = BackingDraftText.withTimeSignature(text, TimeSignature(3, 4))
        assertEquals(listOf(3, 3), ChordProBacking.stylesIn(waltz).map { it.beats })
        val removed = BackingDraftText.withoutGroovesLeft(text, ChordProGridSections.withSectionRemoved(text, 1))
        assertEquals(listOf("Kick"), ChordProBacking.stylesIn(removed).map { it.name })
        assertEquals(text, BackingDraftText.withoutUnusedGroove(text, "Pad"))
    }

    @Test
    fun `a draft saved as a song names each built-in groove by its id alone`() {
        val text = BackingDraftText.withSectionGroove(twoSections(), 1, pad)
        val song = BackingDraftText.asSong(text, title = "Song", builtInIdOf = { if (it.name == "Pad") "pad" else null })
        assertEquals(listOf(null, "pad"), ChordProGridSections.groovesOf(song))
        assertEquals(listOf("Kick"), ChordProBacking.stylesIn(song).map { it.name })
        assertNull(BackingDraftReading(song).grooves.firstOrNull { it.name == "Pad" })
    }
}
