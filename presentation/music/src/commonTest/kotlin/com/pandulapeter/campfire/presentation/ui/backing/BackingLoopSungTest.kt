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

import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class BackingLoopSungTest {

    private suspend fun loopOf(vararg lines: String) = backingLoopOf(BackingSource(text = lines.joinToString("\n")), emptyMap(), referencePitch = 440)!!

    private val styles = arrayOf(
        "{x_campfire_style: Kick}",
        "{x_campfire_start_of_style: label=\"Kick\"}",
        "{x_campfire_track: kick: x . x .}",
        "{x_campfire_end_of_style}",
        "{x_campfire_start_of_style: label=\"Pad\"}",
        "{x_campfire_track: pad: ~}",
        "{x_campfire_end_of_style}",
        "{x_campfire_start_of_style: label=\"Bass\"}",
        "{x_campfire_track: bass: R . . .}",
        "{x_campfire_end_of_style}",
    )

    @Test
    fun `a sung section plays its grid’s bars at its place in the directive’s style - else the grid’s - else the song’s`() = runTest {
        val loop = loopOf(
            *styles,
            "{start_of_grid: label=\"Intro\"}", "{x_campfire_style: Pad}", "| C . . . | G . . . |", "{end_of_grid}", "",
            "{start_of_grid: Outro}", "| F . . . |", "{end_of_grid}", "",
            "{x_campfire_over: Intro}", "[C]One", "",
            "{x_campfire_over: label=\"Intro\"}", "{x_campfire_style: Bass}", "[C]Two", "",
            "{x_campfire_over: Outro}", "[F]Three",
        )
        assertEquals(
            listOf(BackingLoopSpan(0, 0, 2, 1), BackingLoopSpan(1, 2, 1, 0), BackingLoopSpan(0, 3, 2, 1, sung = 0), BackingLoopSpan(0, 5, 2, 2, sung = 1), BackingLoopSpan(1, 7, 1, 0, sung = 2)),
            loop.spans,
        )
        assertEquals(listOf("Kick", "Pad", "Bass"), loop.styles.map { it.name })
        assertEquals(8, loop.accompaniment.bars)
    }

    @Test
    fun `a chorus given another style plays it at every repeat of it`() = runTest {
        val song = listOf(
            *styles,
            "{start_of_grid: Chorus}", "{x_campfire_style: Pad}", "{x_campfire_hidden}", "| C . . . |", "{end_of_grid}", "",
            "{start_of_chorus}", "[C]One", "{end_of_chorus}", "",
            "{chorus}", "",
            "{chorus: Last chorus}",
        ).joinToString("\n")
        suspend fun stylesHeard(text: String) = loopOf(text).let { loop -> loop.spans.map { loop.styles[it.styleIndex].name } }
        assertEquals(listOf("Pad", "Pad", "Pad"), stylesHeard(song))
        val bass = ChordProBacking.styleIn(song, "Bass")
        assertEquals(listOf("Bass", "Bass", "Bass"), stylesHeard(BackingDraftText.withSungSectionStyle(song, ordinal = 0, style = bass, keepsStyle = true)))
    }

    @Test
    fun `a hidden grid plays only where it is sung over`() = runTest {
        val loop = loopOf(
            "{start_of_grid: label=\"Verse\"}", "{x_campfire_hidden}", "| C . . . | G . . . |", "{end_of_grid}", "",
            "{x_campfire_over: Verse}", "[C]One", "", "{x_campfire_over: Verse}", "[C]Two",
        )
        assertEquals(listOf(0 to 0, 2 to 1), loop.spans.map { it.firstBar to it.sung })
        assertEquals(listOf(0, 1, 0, 1), loop.barsIntoSection)
    }

    @Test
    fun `a verse sung over its intro four times plays it four times at its place and a hidden grid adds no play of its own`() = runTest {
        val loop = loopOf(*BadMoonSong.lines)
        assertEquals(listOf(BackingLoopSpan(0, 0, 4, 0), BackingLoopSpan(0, 4, 16, 0, sung = 0), BackingLoopSpan(1, 20, 8, 0, sung = 1)), loop.spans)
        assertEquals(28, loop.accompaniment.bars)
        assertEquals(listOf(0, 1, 2, 3) + (0 until 16) + (0 until 8), loop.barsIntoSection)
    }
}
