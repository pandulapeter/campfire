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

class BackingSectionStylesTest {

    private suspend fun loopOf(vararg lines: String) = backingLoopOf(BackingSource(text = lines.joinToString("\n")), emptyMap(), referencePitch = 440)!!

    private val songStyle = arrayOf(
        "{x_campfire_style: Kick}",
        "{x_campfire_start_of_style: label=\"Kick\"}",
        "{x_campfire_track: kick: x . x .}",
        "{x_campfire_end_of_style}",
        "{x_campfire_start_of_style: label=\"Pad\"}",
        "{x_campfire_track: pad: ~}",
        "{x_campfire_track: bass: R . . .}",
        "{x_campfire_end_of_style}",
        "{x_campfire_start_of_style: label=\"Waltz pad\" time=\"3/4\"}",
        "{x_campfire_track: pad: ~}",
        "{x_campfire_end_of_style}",
    )

    private fun section(label: String, styleName: String?, row: String = "| C . . . | G . . . |") = arrayOf(
        if (styleName == null) "{start_of_grid: $label}" else "{start_of_grid: label=\"$label\"}\n{x_campfire_style: $styleName}",
        row,
        "{end_of_grid}",
    )

    /** The bars of [this] track that have a hit, a bar being 1,920 ticks in 4/4. */
    private fun AccompanimentTrack.barsWithHits() = hits.map { it.tick / 1920 }.toSet()

    @Test
    fun `a section naming a style plays it in its own bars and the others play the song’s`() = runTest {
        val loop = loopOf(*songStyle, *section("Verse", null), *section("Chorus", "Pad"), *section("Outro", null, "| F . . . |"))
        assertEquals(listOf("Kick", "Pad"), loop.styles.map { it.name })
        assertEquals(listOf(BackingStyleKind.CUSTOM, BackingStyleKind.CUSTOM), loop.styles.map { it.kind })
        assertEquals(listOf(BackingInstrument.KICK, BackingInstrument.PAD, BackingInstrument.BASS), loop.instruments)
        assertEquals(
            listOf(BackingLoopSpan(0, 0, 2, 0), BackingLoopSpan(1, 2, 2, 1), BackingLoopSpan(2, 4, 1, 0)),
            loop.spans,
        )
        val (kick, pad, bass) = loop.accompaniment.tracks
        assertEquals(setOf(0, 1, 4), kick.barsWithHits())
        assertEquals(setOf(2, 3), pad.barsWithHits())
        assertEquals(setOf(2, 3), bass.barsWithHits())
        assertEquals("Pad", loop.styleAt(3)?.name)
        assertEquals("Kick", loop.styleAt(5)?.name, "The loop's bar past its end is not counted round.")
        assertEquals(listOf(0, 1, 0, 1, 0), loop.barsIntoSection)
    }

    @Test
    fun `a part naming none plays silence where the song plays a style`() = runTest {
        val loop = loopOf(*songStyle, *section("Verse", null), *section("Chorus", "none"))
        val chorus = loop.styles[loop.spans[1].styleIndex]
        assertEquals("none" to 0, chorus.name to chorus.trackCount)
        assertEquals(setOf(0, 1), loop.accompaniment.tracks.first().barsWithHits())
        val silent = loopOf(*songStyle.map { it.replace("{x_campfire_style: Kick}", "{x_campfire_style: none}") }.toTypedArray(), *section("Verse", null))
        assertTrue(silent.accompaniment.tracks.all { it.hits.isEmpty() })
    }

    @Test
    fun `a section naming a style that is not there or not of the meter plays the song’s`() = runTest {
        val loop = loopOf(*songStyle, *section("Verse", "Nothing"), *section("Chorus", "Waltz pad"))
        assertEquals(listOf("Kick"), loop.styles.map { it.name })
        assertEquals(listOf(0, 0), loop.spans.map { it.styleIndex })
        assertEquals(listOf(BackingInstrument.KICK), loop.instruments)
    }

    @Test
    fun `a section naming a built-in plays it and one of no song’s style plays the automatic style elsewhere`() = runTest {
        val loop = loopOf(*section("Verse", null), *section("Chorus", "rock"))
        assertEquals(listOf(null, "rock"), loop.styles.map { it.name })
        assertEquals(listOf(BackingStyleKind.AUTOMATIC, BackingStyleKind.BUILT_IN), loop.styles.map { it.kind })
        assertEquals(BackingStyleKind.AUTOMATIC, loop.styleKind)
        assertEquals(listOf(BackingInstrument.GUITAR) + BuiltInBackingStyles.read("rock")!!.tracks.map { it.kind }, loop.instruments)
    }

    @Test
    fun `the song’s style leads the loop’s styles even where a section of another plays first`() = runTest {
        val loop = loopOf(*songStyle, *section("Intro", "Pad"), *section("Verse", null))
        assertEquals(listOf("Kick", "Pad"), loop.styles.map { it.name })
        assertEquals(listOf(1, 0), loop.spans.map { it.styleIndex })
    }

    @Test
    fun `the groovebox’s mix of a style reaches only that style’s tracks`() = runTest {
        val loop = loopOf(*songStyle, *section("Verse", null), *section("Chorus", "Pad"))
        val mixes = BackingTrackMixes().with("Pad") { withTrack(0) { copy(isMuted = true) } }
        assertEquals(listOf(0.8f, 0f, 0.8f), loop.mixedBy(BackingMixer(), mixes).tracks.map { it.level })
        assertEquals(listOf(0.8f, 0.8f, 0.8f), loop.mixedBy(BackingMixer(), mixes.without("Pad")).tracks.map { it.level })
    }

    private val kick = style("Kick", "kick")
    private val pad = style("Pad", "pad")

    private fun style(name: String, instrument: String) = BackingStyle(
        name = name,
        tracks = listOf(BackingTrack(name = null, instrument = instrument, pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Hit(isAccent = false)))))),
    ).normalized()

    private fun twoSections() = ChordProGridSections.withSectionAdded(BackingDraftText.of(bpm = 120, style = kick), after = null, label = "Chorus", bars = listOf(listOf(listOf("C"))))

    @Test
    fun `a section’s style is written as a copy and the song’s style picked again clears it from the draft`() {
        val text = BackingDraftText.withSectionStyle(twoSections(), 1, pad)
        val reading = BackingDraftReading(text)
        assertEquals(listOf(null, "Pad"), reading.sectionStyles)
        assertEquals(listOf("Kick", "Pad"), reading.styles.map { it.name })
        assertEquals(pad, reading.styleNamed("Pad"))
        assertEquals(kick, reading.styleNamed("Gone"))
        val cleared = BackingDraftText.withSectionStyle(text, 1, null)
        assertEquals(listOf("Kick"), ChordProBacking.stylesIn(cleared).map { it.name }, "The style nothing plays was left behind.")
        assertEquals(listOf(null, null), ChordProGridSections.stylesOf(cleared))
    }

    @Test
    fun `a style replaced is replaced in every section playing it and the song’s stays`() {
        val text = BackingDraftText.withSectionStyle(BackingDraftText.withSectionStyle(twoSections(), 1, pad), 0, pad)
        val replaced = BackingDraftText.withStyleReplaced(text, "Pad", style("Organ", "organ"))
        assertEquals(listOf("Organ", "Organ"), ChordProGridSections.stylesOf(replaced))
        assertEquals(kick, BackingDraftText.styleOf(replaced))
        assertEquals(setOf("Kick", "Organ"), ChordProBacking.stylesIn(replaced).map { it.name }.toSet())
    }

    @Test
    fun `a time signature refits every style of the draft and a section’s removal takes its unused style`() {
        val text = BackingDraftText.withSectionStyle(twoSections(), 1, pad)
        val waltz = BackingDraftText.withTimeSignature(text, TimeSignature(3, 4))
        assertEquals(listOf(3, 3), ChordProBacking.stylesIn(waltz).map { it.beats })
        val removed = BackingDraftText.withoutStylesLeft(text, ChordProGridSections.withSectionRemoved(text, 1))
        assertEquals(listOf("Kick"), ChordProBacking.stylesIn(removed).map { it.name })
        assertEquals(text, BackingDraftText.withoutUnusedStyle(text, "Pad"))
    }

    @Test
    fun `a draft saved as a song names each built-in style by its id alone`() {
        val text = BackingDraftText.withSectionStyle(twoSections(), 1, pad)
        val song = BackingDraftText.asSong(text, title = "Song", builtInIdOf = { if (it.name == "Pad") "pad" else null })
        assertEquals(listOf(null, "pad"), ChordProGridSections.stylesOf(song))
        assertEquals(listOf("Kick"), ChordProBacking.stylesIn(song).map { it.name })
        assertNull(BackingDraftReading(song).styles.firstOrNull { it.name == "Pad" })
    }
}
