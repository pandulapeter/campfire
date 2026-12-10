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
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftAreas.Area
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackingDraftAreasTest {

    private val folk = BackingStyle(
        name = "Folk",
        tracks = listOf(
            BackingTrack(name = null, instrument = "kick", pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Hit(isAccent = false), BackingStep.Rest)))),
            BackingTrack(name = null, instrument = "bass", pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Hold)))),
        ),
    )
    private val pad = BackingStyle(name = "Pad", tracks = listOf(BackingTrack(name = null, instrument = "pad", pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Sustain))))))
    private val starting = BackingDraftText.of(bpm = 120, style = folk)

    /** Drafts as the app itself writes them. */
    private val written = listOf(
        starting,
        BackingDraftText.withSectionGroove(starting, environment = 0, style = pad),
        BackingDraftText.withStyle(starting, pad),
        BackingDraftText.withStyle(BackingDraftText.withSectionGroove(starting, environment = 0, style = pad), folk.copy(name = "Waltz")),
        BackingDraftText.withNewGroove(starting, name = "New"),
        "{key: G}\n{tempo: 120}\n{time: 4/4}\n{x_campfire_groove: folk}\n\n{start_of_grid}\n${BackingDraftText.STARTING_GRID}\n{end_of_grid}\n",
    )

    @Test
    fun `a draft the app writes splits and joins back unchanged`() = written.forEach { draft ->
        val areas = BackingDraftAreas.split(draft)
        assertEquals(draft, BackingDraftAreas.join(areas.groove, areas.chart))
    }

    @Test
    fun `areas as split gives them join and split back unchanged`() = written.forEach { draft ->
        val areas = BackingDraftAreas.split(draft)
        val again = BackingDraftAreas.split(BackingDraftAreas.join(areas.groove, areas.chart))
        assertEquals(areas.groove to areas.chart, again.groove to again.chart)
    }

    @Test
    fun `the groove area holds the groove lines and the chart area every other line`() {
        val areas = BackingDraftAreas.split(starting)
        assertTrue(areas.groove.lines().all { it.startsWith("{x_campfire_start_of_groove") || it.startsWith("{x_campfire_track") || it.startsWith("{x_campfire_end_of_groove") })
        assertTrue(areas.chart.startsWith("{key: G}\n{tempo: 120}\n{time: 4/4}\n{x_campfire_groove: Folk}\n\n{start_of_grid}"))
        assertTrue("_of_groove" !in areas.chart && "x_campfire_track" !in areas.chart)
    }

    @Test
    fun `a blank line between two grooves is the groove area’s and the one after the last is the chart’s`() {
        val draft = "{tempo: 90}\n{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: kick: x}\n{x_campfire_end_of_groove}\n\n{x_campfire_start_of_groove: label=\"B\"}\n{x_campfire_fill: kick: x}\n{x_campfire_end_of_groove}\n\n| G |\n"
        val areas = BackingDraftAreas.split(draft)
        assertEquals("{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: kick: x}\n{x_campfire_end_of_groove}\n\n{x_campfire_start_of_groove: label=\"B\"}\n{x_campfire_fill: kick: x}\n{x_campfire_end_of_groove}", areas.groove)
        assertEquals("{tempo: 90}\n\n| G |\n", areas.chart)
        assertEquals(draft, BackingDraftAreas.join(areas.groove, areas.chart))
    }

    @Test
    fun `a hand scattered draft joins with its grooves at the top`() {
        val draft = "{tempo: 90}\n\n| G |\n\n{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: kick: x}\n{x_campfire_end_of_groove}\n"
        val areas = BackingDraftAreas.split(draft)
        assertEquals("{tempo: 90}\n{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: kick: x}\n{x_campfire_end_of_groove}\n\n| G |\n\n", BackingDraftAreas.join(areas.groove, areas.chart))
    }

    @Test
    fun `an empty groove area joins as the chart alone and an empty chart keeps the groove`() {
        assertEquals("{tempo: 90}\n", BackingDraftAreas.join("", "{tempo: 90}\n"))
        val joined = BackingDraftAreas.join("{x_campfire_start_of_groove: label=\"A\"}", "")
        assertEquals("{x_campfire_start_of_groove: label=\"A\"}" to "", BackingDraftAreas.split(joined).let { it.groove to it.chart })
    }

    @Test
    fun `a range of the draft maps into the area holding it and nowhere else`() {
        val draft = BackingDraftText.withSectionGroove(starting, environment = 0, style = pad)
        val areas = BackingDraftAreas.split(draft)
        val grid = draft.indexOf("| G")
        val gridRange = grid until grid + 3
        assertEquals("| G", areas.chart.substring(areas.rangeIn(Area.CHART, gridRange)!!))
        assertNull(areas.rangeIn(Area.GROOVE, gridRange))
        val padAt = draft.indexOf("pad:")
        val padRange = padAt until padAt + 4
        assertEquals("pad:", areas.groove.substring(areas.rangeIn(Area.GROOVE, padRange)!!))
        assertNull(areas.rangeIn(Area.CHART, padRange))
        assertNull(areas.rangeIn(Area.CHART, 0..padAt))
    }

    @Test
    fun `an offset of either area maps into the draft as a range of the draft maps back into it`() {
        val twoGrooves = BackingDraftText.withSectionGroove(starting, environment = 0, style = pad)
        val scattered = "{tempo: 90}\n\n{start_of_grid}\n| G |\n{end_of_grid}\n\n{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: kick: x}\n{x_campfire_end_of_groove}\n"
        listOf(twoGrooves, scattered).forEach { draft ->
            val areas = BackingDraftAreas.split(draft)
            Area.entries.forEach { area ->
                (0..areas.textOf(area).length).forEach { offset ->
                    val inDraft = areas.offsetInDraft(area, offset)
                    assertEquals(offset until offset, areas.rangeIn(area, inDraft until inDraft), "$area $offset")
                }
            }
        }
    }
}
