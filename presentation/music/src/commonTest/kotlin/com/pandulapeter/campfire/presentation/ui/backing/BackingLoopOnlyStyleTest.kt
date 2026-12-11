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

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class BackingLoopOnlyStyleTest {

    private suspend fun loopOf(onlyStyle: OnlyStyle?, vararg lines: String) =
        backingLoopOf(BackingSource(text = lines.joinToString("\n"), onlyStyle = onlyStyle), emptyMap(), referencePitch = 440)!!

    private val styles = arrayOf(
        "{x_campfire_style: Kick}",
        "{x_campfire_start_of_style: label=\"Kick\"}",
        "{x_campfire_track: kick: x . x .}",
        "{x_campfire_end_of_style}",
        "{x_campfire_start_of_style: label=\"Pad\"}",
        "{x_campfire_track: pad: ~}",
        "{x_campfire_end_of_style}",
    )

    private fun section(label: String, styleName: String?, row: String) = arrayOf(
        if (styleName == null) "{start_of_grid: $label}" else "{start_of_grid: label=\"$label\"}\n{x_campfire_style: $styleName}",
        row,
        "{end_of_grid}",
    )

    private val song = arrayOf(
        *styles,
        *section("Verse", null, "| C . . . | G . . . |"),
        *section("Chorus", "Pad", "| F . . . |"),
        *section("Bridge", null, "| A . . . | E . . . | D . . . |"),
    )

    @Test
    fun `a loop limited to the song’s style plays its plays alone in song order`() = runTest {
        val loop = loopOf(OnlyStyle("Kick"), *song)
        assertEquals(5, loop.accompaniment.bars)
        assertEquals(listOf(0, 2), loop.spans.map { it.environment })
        assertEquals(listOf("Kick"), loop.styles.map { it.name })
    }

    @Test
    fun `a loop limited to one style names the bars of the whole song it plays`() = runTest {
        val loop = loopOf(OnlyStyle("Kick"), *song)
        assertEquals(listOf(0, 1, 3, 4, 5), (0 until loop.accompaniment.bars).map(loop::songBarOf))
        assertEquals(2, loop.loopBarOf(3))
        assertEquals(null, loop.loopBarOf(2))
    }

    @Test
    fun `a loop of every play plays the song’s own bars`() = runTest {
        val loop = loopOf(null, *song)
        assertEquals(4, loop.songBarOf(4))
        assertEquals(2, loop.loopBarOf(2))
    }

    @Test
    fun `a loop limited to a section’s style plays that section alone`() = runTest {
        val loop = loopOf(OnlyStyle("Pad"), *song)
        assertEquals(1, loop.accompaniment.bars)
        assertEquals(listOf(1), loop.spans.map { it.environment })
        assertEquals(listOf("Pad"), loop.styles.map { it.name })
    }

    @Test
    fun `a loop limited to a style no play is heard in plays the whole song`() = runTest {
        assertEquals(6, loopOf(OnlyStyle("Gone"), *song).accompaniment.bars)
        assertEquals(6, loopOf(null, *song).accompaniment.bars)
    }

    @Test
    fun `a style no section plays is heard over the section its sheet was opened for`() = runTest {
        val unplayed = arrayOf(*styles, "{x_campfire_start_of_style: label=\"Strings\"}", "{x_campfire_track: pad: ~}")
        val loop = loopOf(
            OnlyStyle("Strings", over = StyleOver(environments = listOf(1), sung = null)),
            *unplayed,
            *section("Verse", null, "| C . . . | G . . . |"),
            *section("Chorus", "Pad", "| F . . . |"),
        )
        assertEquals(listOf(1), loop.spans.map { it.environment })
        assertEquals(listOf("Strings"), loop.styles.map { it.name })
    }

    @Test
    fun `the automatic style is a style of its own to limit a loop to`() = runTest {
        val loop = loopOf(OnlyStyle(null), *section("Verse", null, "| C . . . |"), *section("Chorus", "Pad", "| F . . . | G . . . |"), *styles.drop(1).toTypedArray())
        assertEquals(1, loop.accompaniment.bars)
        assertEquals(listOf(BackingStyleKind.AUTOMATIC), loop.styles.map { it.kind })
    }

    @Test
    fun `the plays kept are those of the style where one of them sounds a chord and else every play`() {
        val names = listOf("A", "B", "A", null)
        assertEquals(listOf(0, 2), playsKeptFor(OnlyStyle("A"), names, listOf(true, true, false, true)))
        assertEquals(listOf(3), playsKeptFor(OnlyStyle(null), names, listOf(true, true, true, true)))
        assertEquals(listOf(0, 1, 2, 3), playsKeptFor(OnlyStyle("B"), names, listOf(true, false, true, true)))
        assertEquals(listOf(0, 1, 2, 3), playsKeptFor(null, names, listOf(true, true, true, true)))
    }
}
