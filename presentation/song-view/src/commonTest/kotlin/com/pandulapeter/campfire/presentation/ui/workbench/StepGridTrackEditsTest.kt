/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingRole
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingTrack
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StepGridTrackEditsTest {

    private val hit = BackingStep.Hit(isAccent = false)
    private val root = BackingStep.Note(BackingRole.ROOT)
    private val style = BackingStyle(
        name = "Mine",
        tracks = listOf(
            BackingTrack(null, "kick", BackingPattern.Steps(listOf(listOf(hit, BackingStep.Rest, hit, BackingStep.Rest)))),
            BackingTrack(null, "bass", BackingPattern.Steps(listOf(listOf(root, BackingStep.Hold, BackingStep.Sustain, BackingStep.Rest)))),
            BackingTrack(null, "guitar", BackingPattern.Strum),
        ),
    ).normalized()

    private fun draftWith(edited: BackingStyle) = BackingDraftText.withEditedStyle(BackingDraftText.of(bpm = 120, style = style), edited)

    @Test
    fun `an added track is a silent row at the grid’s resolution read back from the draft as written`() {
        val grid = stepGridOf(style)
        val added = style.withTrackAdded(grid, BackingInstrument.CLAP)
        val read = BackingDraftText.styleOf(draftWith(added))!!
        assertEquals(added, read)
        assertEquals(List(grid.steps) { BackingStep.Rest }, stepGridOf(read).tracks.last().cellsOf(0))
        assertEquals(BackingInstrument.CLAP, read.tracks.last().kind)
    }

    @Test
    fun `a track removed leaves the draft and the others as they were`() {
        val read = BackingDraftText.styleOf(draftWith(style.withTrackRemoved(0)))!!
        assertEquals(style.tracks.drop(1), read.tracks)
    }

    @Test
    fun `a melodic track moved onto a drum strikes where it struck and rests where it held`() {
        val drummed = style.withTrackInstrument(1, BackingInstrument.SNARE)
        assertEquals(BackingPattern.Steps(listOf(listOf(hit, BackingStep.Rest, hit, BackingStep.Rest))), drummed.tracks[1].pattern)
        assertEquals("snare", BackingDraftText.styleOf(draftWith(drummed))!!.tracks[1].instrument)
    }

    @Test
    fun `a drum moved onto a melodic instrument keeps its hits as chords struck`() {
        val played = style.withTrackInstrument(0, BackingInstrument.PAD)
        assertEquals(style.tracks[0].pattern, played.tracks[0].pattern)
        assertEquals(BackingInstrument.PAD, played.tracks[0].kind)
    }

    @Test
    fun `a bass moved onto another melodic instrument keeps its notes and holds and is written by the new instrument’s id`() {
        listOf(
            BackingInstrument.KEYS to "keys",
            BackingInstrument.ORGAN to "organ",
            BackingInstrument.UKULELE to "ukulele",
            BackingInstrument.MANDOLIN to "mandolin",
            BackingInstrument.BANJO to "banjo",
            BackingInstrument.VIBRAPHONE to "vibraphone",
            BackingInstrument.MARIMBA to "marimba",
        ).forEach { (instrument, id) ->
            val read = BackingDraftText.styleOf(draftWith(style.withTrackInstrument(1, instrument)))!!
            assertEquals(style.tracks[1].pattern, read.tracks[1].pattern)
            assertEquals(id, read.tracks[1].instrument)
            assertEquals(instrument, stepGridOf(read).tracks[1].instrument)
        }
    }

    @Test
    fun `a pattern made two bars long plays its bar twice and made one bar long again is as it was`() {
        val twoBars = style.withPatternBars(stepGridOf(style), 2)
        val kick = (twoBars.tracks[0].pattern as BackingPattern.Steps).bars
        assertEquals(2, kick.size)
        assertEquals(kick[0], kick[1])
        assertEquals(BackingPattern.Strum, twoBars.tracks[2].pattern)
        assertEquals(2, stepGridOf(twoBars).bars)
        assertEquals(style, twoBars.withPatternBars(stepGridOf(twoBars), 1))
        assertEquals(style, style.withPatternBars(stepGridOf(style), 1))
    }

    @Test
    fun `a pattern made a phrase of four or eight bars repeats what it has and keeps its first bars when cut`() {
        val twoBars = style.withPatternBars(stepGridOf(style), 2)
        val varied = (twoBars.tracks[0].pattern as BackingPattern.Steps).bars.let { bars -> listOf(bars[0], bars[0].map { BackingStep.Rest }) }
        val edited = twoBars.copy(tracks = twoBars.tracks.mapIndexed { index, track -> if (index == 0) track.copy(pattern = BackingPattern.Steps(varied)) else track })
        val eight = edited.withPatternBars(stepGridOf(edited), 8)
        assertEquals(List(4) { varied }.flatten(), (eight.tracks[0].pattern as BackingPattern.Steps).bars)
        assertEquals(8, stepGridOf(eight).bars)
        assertEquals(edited, eight.withPatternBars(stepGridOf(eight), 2))
    }

    @Test
    fun `a pattern lengthened a bar at a time goes on as it played`() {
        val silent = BackingStep.Rest
        fun styleOf(vararg bars: List<BackingStep>) = BackingStyle(
            name = "Mine",
            tracks = listOf(BackingTrack(null, "kick", BackingPattern.Steps(bars.toList()))),
        ).normalized()
        fun kickOf(style: BackingStyle) = (style.tracks[0].pattern as BackingPattern.Steps).bars
        fun BackingStyle.stepped(to: Int) = (kickOf(this).size + 1..to).fold(this) { current, bars -> current.withPatternBars(stepGridOf(current), bars) }
        val a = listOf(hit, silent)
        val b = listOf(silent, hit)
        val c = listOf(hit, hit)
        assertEquals(listOf(a, b, a, b, a), kickOf(styleOf(a, b).stepped(to = 5)))
        assertEquals(listOf(a, b, c, a, b, c, a), kickOf(styleOf(a, b, c).stepped(to = 7)))
        // A last bar that differs is part of what the pattern plays, so the whole of it comes round.
        assertEquals(listOf(a, a, b, a, a, b), kickOf(styleOf(a, a, b).stepped(to = 6)))
        val seven = styleOf(a, b, c).stepped(to = 7)
        assertEquals(styleOf(a, b, c), seven.withPatternBars(stepGridOf(seven), 3))
    }

    @Test
    fun `a track the grid cannot edit keeps its bars when the pattern length is picked`() {
        val fourBars = listOf(listOf(hit, BackingStep.Rest), listOf(hit, hit), listOf(BackingStep.Rest, hit), listOf(hit, hit))
        val unknownToken = fourBars.mapIndexed { index, bar -> if (index == 3) listOf(hit, BackingStep.Unknown("f")) else bar }
        val locked = BackingStyle(
            name = "Mine",
            tracks = listOf(
                BackingTrack(null, "kick", BackingPattern.Steps(listOf(listOf(hit, BackingStep.Rest, hit, BackingStep.Rest)))),
                BackingTrack(null, "snare", BackingPattern.Steps(unknownToken)),
                BackingTrack(null, "theremin", BackingPattern.Steps(fourBars)),
            ),
        ).normalized()
        val twoBars = locked.withPatternBars(stepGridOf(locked), 2)
        assertEquals(2, (twoBars.tracks[0].pattern as BackingPattern.Steps).bars.size)
        assertEquals(locked.tracks.drop(1), twoBars.tracks.drop(1))
    }

    @Test
    fun `Add track stops at eight tracks while a style written with more still has every one`() {
        val seven = (4..7).fold(style) { added, _ -> added.withTrackAdded(stepGridOf(added), BackingInstrument.CLAP) }
        assertTrue(canAddTrack(stepGridOf(seven)))
        val eight = seven.withTrackAdded(stepGridOf(seven), BackingInstrument.CLAP)
        assertFalse(canAddTrack(stepGridOf(eight)))
        val nine = eight.copy(tracks = eight.tracks + eight.tracks.first())
        val read = BackingDraftText.styleOf(draftWith(nine))!!
        assertEquals(9, stepGridOf(read).tracks.size)
        assertFalse(canAddTrack(stepGridOf(read)))
    }

    @Test
    fun `a fill switched on is the track’s first bar right after it and switched off is gone`() {
        val grid = stepGridOf(style)
        val filled = style.withFill(grid, 0, isOn = true)
        val read = BackingDraftText.styleOf(draftWith(filled))!!
        assertEquals(filled, read)
        assertTrue(read.tracks[1].fills(read.tracks[0]))
        assertEquals(BackingPattern.Steps(listOf(grid.tracks[0].bars!!.first())), read.tracks[1].pattern)
        assertEquals(listOf(1), read.fillsOf(0))
        assertEquals(read, read.withFill(stepGridOf(read), 0, isOn = true))
        assertEquals(style, read.withFill(stepGridOf(read), 0, isOn = false))
        assertEquals(style, style.withFill(grid, 2, isOn = true))
    }

    @Test
    fun `a track removed or moved to another instrument takes its fill with it`() {
        val filled = style.withFill(stepGridOf(style), 1, isOn = true)
        assertEquals(style.tracks.filterIndexed { index, _ -> index != 1 }, filled.withTrackRemoved(1).tracks)
        val keys = filled.withTrackInstrument(1, BackingInstrument.KEYS)
        assertTrue(keys.tracks[2].fills(keys.tracks[1]))
        assertEquals(BackingInstrument.KEYS, keys.tracks[2].kind)
        assertEquals(filled, filled.withTrackInstrument(2, BackingInstrument.KEYS))
    }

    @Test
    fun `a track moved passes a whole track and takes its fill with it`() {
        val filled = style.withFill(stepGridOf(style), 1, isOn = true)
        val (kick, bass, fill, guitar) = filled.tracks
        fun moved(index: Int, offset: Int) = filled.trackOrderMoving(index, offset)?.let { filled.withTrackOrder(it) }
        assertEquals(listOf(bass, fill, kick, guitar), moved(1, -1)?.tracks)
        assertEquals(listOf(bass, fill, kick, guitar), moved(0, 1)?.tracks)
        assertEquals(listOf(kick, guitar, bass, fill), moved(1, 1)?.tracks)
        assertEquals(moved(1, 1), BackingDraftText.styleOf(draftWith(moved(1, 1)!!)))
    }

    @Test
    fun `the first track cannot move up nor the last down nor a fill by itself`() {
        val filled = style.withFill(stepGridOf(style), 1, isOn = true)
        assertEquals(listOf(null, null, null, null), listOf(0 to -1, 3 to 1, 2 to -1, 2 to 1).map { (index, offset) -> filled.trackOrderMoving(index, offset) })
    }

    @Test
    fun `a fill keeps its one bar when the pattern length is picked`() {
        val filled = style.withFill(stepGridOf(style), 0, isOn = true)
        val twoBars = filled.withPatternBars(stepGridOf(filled), 2)
        assertEquals(filled.tracks[1], twoBars.tracks[1])
        assertEquals(1, stepGridOf(twoBars).tracks[1].rowOf(2)!!.size)
    }

    @Test
    fun `the swing stepper moves to the next tenth and stays between straight and a triplet’s`() {
        assertEquals(10, swingStepped(0, isMore = true))
        assertEquals(70, swingStepped(67, isMore = true))
        assertEquals(60, swingStepped(67, isMore = false))
        assertEquals(50, swingStepped(60, isMore = false))
        assertEquals(100, swingStepped(100, isMore = true))
        assertEquals(0, swingStepped(5, isMore = false))
        assertEquals(0, swingStepped(0, isMore = false))
    }

    /** A style of [tracks] in [time], each a track's value, or a fill's after `fill `. */
    private fun styleOf(vararg tracks: String, time: String = "4/4") = ChordProBacking.stylesIn(
        (
            listOf("{x_campfire_start_of_style: label=\"Test\" time=\"$time\"}") +
                tracks.map { if (it.startsWith("fill ")) "{x_campfire_fill: ${it.removePrefix("fill ")}}" else "{x_campfire_track: $it}" } +
                "{x_campfire_end_of_style}"
            ).joinToString("\n"),
    ).single()

    private fun cellsOf(style: BackingStyle, index: Int) = (style.tracks[index].pattern as BackingPattern.Steps).bars

    @Test
    fun `a value on every step fills each of a track’s bars and on every beat strikes each beat’s first step`() {
        val style = styleOf("hat: x . . . x . . . | x . . . x . . .", "bass: R . . . 5 . . .")
        val grid = stepGridOf(style)
        assertEquals(8, grid.steps)
        assertEquals(List(2) { List(8) { hit } }, cellsOf(style.withEveryStep(grid, 0, hit, isEveryBeat = false), 0))
        val onBeats = List(4) { listOf(hit, BackingStep.Rest) }.flatten()
        assertEquals(List(2) { onBeats }, cellsOf(style.withEveryStep(grid, 0, hit, isEveryBeat = true), 0))
        assertEquals(listOf(List(4) { listOf(root, BackingStep.Rest) }.flatten()), cellsOf(style.withEveryStep(grid, 1, root, isEveryBeat = true), 1))
    }

    @Test
    fun `at triplets every beat is every third step`() {
        val style = styleOf("hat: x x x x x x x x x x x x")
        val written = cellsOf(style.withEveryStep(stepGridOf(style), 0, hit, isEveryBeat = true), 0).single()
        assertEquals(List(12) { if (it % 3 == 0) hit else BackingStep.Rest }, written)
    }

    @Test
    fun `every beat is offered only where a beat is several steps`() {
        assertTrue(canStampEveryBeat(stepGridOf(styleOf("hat: x x x x x x x x"))))
        assertTrue(canStampEveryBeat(stepGridOf(styleOf("hat: x x x x x x x x x x x x"))))
        assertTrue(canStampEveryBeat(stepGridOf(styleOf("hat: x x x x x x x x x x x x x x x x"))))
        assertTrue(canStampEveryBeat(stepGridOf(styleOf("hat: x x x x x x x x x x x x", time = "6/8"))))
        assertFalse(canStampEveryBeat(stepGridOf(styleOf("hat: x x x x"))))
        assertFalse(canStampEveryBeat(stepGridOf(styleOf("hat: x x x x x x", time = "6/8"))))
        assertFalse(canStampEveryBeat(stepGridOf(styleOf("hat: x x x x x x x x x", time = "6/8"))))
    }

    @Test
    fun `Clear rests every step keeping the track’s bars and a fill’s one`() {
        val style = styleOf("snare: x . x . | . x . x", "fill snare: x x x x")
        val grid = stepGridOf(style)
        val cleared = style.withEveryStep(grid, 0, BackingStep.Rest, isEveryBeat = false)
        assertEquals(List(2) { List(grid.steps) { BackingStep.Rest } }, cellsOf(cleared, 0))
        assertEquals(1, cellsOf(style.withEveryStep(grid, 1, hit, isEveryBeat = false), 1).size)
        assertTrue(cleared.tracks[1] === style.tracks[1], "Another track was written anew.")
    }

    @Test
    fun `a locked track and a track out of range are left as they were`() {
        val style = styleOf("theremin: x . x .", "kick: x . x .")
        val grid = stepGridOf(style)
        assertEquals(style, style.withEveryStep(grid, 0, hit, isEveryBeat = false))
        assertEquals(style, style.withEveryStep(grid, 5, hit, isEveryBeat = false))
    }
}
