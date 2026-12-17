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
import kotlin.random.Random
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
        BackingDraftText.withSectionStyle(starting, environment = 0, style = pad),
        BackingDraftText.withStyle(starting, pad),
        BackingDraftText.withStyle(BackingDraftText.withSectionStyle(starting, environment = 0, style = pad), folk.copy(name = "Waltz")),
        BackingDraftText.withNewStyle(starting, name = "New"),
        "{key: G}\n{tempo: 120}\n{time: 4/4}\n{x_campfire_style: folk}\n\n{start_of_grid}\n${BackingDraftText.STARTING_GRID}\n{end_of_grid}\n",
    )

    @Test
    fun `a draft the app writes splits and joins back unchanged`() = written.forEach { draft ->
        val areas = BackingDraftAreas.split(draft)
        assertEquals(draft, BackingDraftAreas.join(areas.style, areas.chart))
    }

    @Test
    fun `areas as split gives them join and split back unchanged`() = written.forEach { draft ->
        val areas = BackingDraftAreas.split(draft)
        val again = BackingDraftAreas.split(BackingDraftAreas.join(areas.style, areas.chart))
        assertEquals(areas.style to areas.chart, again.style to again.chart)
    }

    @Test
    fun `the style area holds the style lines and the chart area every other line`() {
        val areas = BackingDraftAreas.split(starting)
        assertTrue(areas.style.lines().all { it.startsWith("{x_campfire_start_of_style") || it.startsWith("{x_campfire_track") || it.startsWith("{x_campfire_end_of_style") })
        assertTrue(areas.chart.startsWith("{key: G}\n{tempo: 120}\n{time: 4/4}\n{x_campfire_style: Folk}\n\n{start_of_grid}"))
        assertTrue("_of_style" !in areas.chart && "x_campfire_track" !in areas.chart)
    }

    @Test
    fun `a blank line between two styles is the style area’s and the one after the last is the chart’s`() {
        val draft = "{tempo: 90}\n{x_campfire_start_of_style: label=\"A\"}\n{x_campfire_track: kick: x}\n{x_campfire_end_of_style}\n\n{x_campfire_start_of_style: label=\"B\"}\n{x_campfire_fill: kick: x}\n{x_campfire_end_of_style}\n\n| G |\n"
        val areas = BackingDraftAreas.split(draft)
        assertEquals("{x_campfire_start_of_style: label=\"A\"}\n{x_campfire_track: kick: x}\n{x_campfire_end_of_style}\n\n{x_campfire_start_of_style: label=\"B\"}\n{x_campfire_fill: kick: x}\n{x_campfire_end_of_style}", areas.style)
        assertEquals("{tempo: 90}\n\n| G |\n", areas.chart)
        assertEquals(draft, BackingDraftAreas.join(areas.style, areas.chart))
    }

    @Test
    fun `a hand scattered draft joins with its styles at the top`() {
        val draft = "{tempo: 90}\n\n| G |\n\n{x_campfire_start_of_style: label=\"A\"}\n{x_campfire_track: kick: x}\n{x_campfire_end_of_style}\n"
        val areas = BackingDraftAreas.split(draft)
        assertEquals("{tempo: 90}\n{x_campfire_start_of_style: label=\"A\"}\n{x_campfire_track: kick: x}\n{x_campfire_end_of_style}\n\n| G |\n\n", BackingDraftAreas.join(areas.style, areas.chart))
    }

    @Test
    fun `an empty style area joins as the chart alone and an empty chart keeps the style`() {
        assertEquals("{tempo: 90}\n", BackingDraftAreas.join("", "{tempo: 90}\n"))
        val joined = BackingDraftAreas.join("{x_campfire_start_of_style: label=\"A\"}", "")
        assertEquals("{x_campfire_start_of_style: label=\"A\"}" to "", BackingDraftAreas.split(joined).let { it.style to it.chart })
    }

    @Test
    fun `a range of the draft maps into the area holding it and nowhere else`() {
        val draft = BackingDraftText.withSectionStyle(starting, environment = 0, style = pad)
        val areas = BackingDraftAreas.split(draft)
        val grid = draft.indexOf("| G")
        val gridRange = grid until grid + 3
        assertEquals("| G", areas.chart.substring(areas.rangeIn(Area.CHART, gridRange)!!))
        assertNull(areas.rangeIn(Area.STYLE, gridRange))
        val padAt = draft.indexOf("pad:")
        val padRange = padAt until padAt + 4
        assertEquals("pad:", areas.style.substring(areas.rangeIn(Area.STYLE, padRange)!!))
        assertNull(areas.rangeIn(Area.CHART, padRange))
        assertNull(areas.rangeIn(Area.CHART, 0..padAt))
    }

    @Test
    fun `an offset of either area maps into the draft as a range of the draft maps back into it`() {
        val twoStyles = BackingDraftText.withSectionStyle(starting, environment = 0, style = pad)
        val scattered = "{tempo: 90}\n\n{start_of_grid}\n| G |\n{end_of_grid}\n\n{x_campfire_start_of_style: label=\"A\"}\n{x_campfire_track: kick: x}\n{x_campfire_end_of_style}\n"
        listOf(twoStyles, scattered).forEach { draft ->
            val areas = BackingDraftAreas.split(draft)
            Area.entries.forEach { area ->
                (0..areas.textOf(area).length).forEach { offset ->
                    val inDraft = areas.offsetInDraft(area, offset)
                    assertEquals(offset until offset, areas.rangeIn(area, inDraft until inDraft), "$area $offset")
                }
            }
        }
    }

    @Test
    fun `every place of two areas being typed has one in their draft — and back`() {
        val lines = listOf("", "{tempo: 90}", "| G |", "{start_of_grid}", "{x_campfire_start_of_style: label=\"A\"}", "{x_campfire_track: kick: x}", "{x_campfire_end_of_style}", "{x_campf", "\\")
        val random = Random(1)
        repeat(2_000) {
            fun text() = List(random.nextInt(6)) { lines.random(random) }.joinToString("\n")
            val style = text()
            val chart = text()
            val areas = BackingDraftAreas.of(style, chart)
            assertEquals(style to chart, areas.style to areas.chart)
            assertEquals(BackingDraftAreas.join(style, chart), areas.draft)
            Area.entries.filter { it == Area.CHART || style.isNotEmpty() }.forEach { area ->
                (0..areas.textOf(area).length).forEach { offset ->
                    val inDraft = areas.offsetInDraft(area, offset)
                    assertTrue(inDraft in 0..areas.draft.length)
                    assertEquals(area, areas.areaAt(inDraft))
                    assertEquals(offset, areas.offsetIn(area, inDraft))
                }
            }
            (0..areas.draft.length).forEach { offset ->
                val area = areas.areaAt(offset)
                assertEquals(offset, areas.offsetInDraft(area, checkNotNull(areas.offsetIn(area, offset))))
            }
        }
    }
}
