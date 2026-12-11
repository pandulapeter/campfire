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

class BackingLoopOnlyGrooveTest {

    private suspend fun loopOf(onlyGroove: OnlyGroove?, vararg lines: String) =
        backingLoopOf(BackingSource(text = lines.joinToString("\n"), onlyGroove = onlyGroove), emptyMap(), referencePitch = 440)!!

    private val styles = arrayOf(
        "{x_campfire_groove: Kick}",
        "{x_campfire_start_of_groove: label=\"Kick\"}",
        "{x_campfire_track: kick: x . x .}",
        "{x_campfire_end_of_groove}",
        "{x_campfire_start_of_groove: label=\"Pad\"}",
        "{x_campfire_track: pad: ~}",
        "{x_campfire_end_of_groove}",
    )

    private fun section(label: String, groove: String?, row: String) = arrayOf(
        if (groove == null) "{start_of_grid: $label}" else "{start_of_grid: label=\"$label\"}\n{x_campfire_groove: $groove}",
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
    fun `a loop limited to the song’s groove plays its plays alone in song order`() = runTest {
        val loop = loopOf(OnlyGroove("Kick"), *song)
        assertEquals(5, loop.accompaniment.bars)
        assertEquals(listOf(0, 2), loop.spans.map { it.environment })
        assertEquals(listOf("Kick"), loop.grooves.map { it.name })
    }

    @Test
    fun `a loop limited to one groove names the bars of the whole song it plays`() = runTest {
        val loop = loopOf(OnlyGroove("Kick"), *song)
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
    fun `a loop limited to a section’s groove plays that section alone`() = runTest {
        val loop = loopOf(OnlyGroove("Pad"), *song)
        assertEquals(1, loop.accompaniment.bars)
        assertEquals(listOf(1), loop.spans.map { it.environment })
        assertEquals(listOf("Pad"), loop.grooves.map { it.name })
    }

    @Test
    fun `a loop limited to a groove no play is heard in plays the whole song`() = runTest {
        assertEquals(6, loopOf(OnlyGroove("Gone"), *song).accompaniment.bars)
        assertEquals(6, loopOf(null, *song).accompaniment.bars)
    }

    @Test
    fun `a groove no section plays is heard over the section its sheet was opened for`() = runTest {
        val unplayed = arrayOf(*styles, "{x_campfire_start_of_groove: label=\"Strings\"}", "{x_campfire_track: pad: ~}")
        val loop = loopOf(
            OnlyGroove("Strings", over = GrooveOver(environments = listOf(1), sung = null)),
            *unplayed,
            *section("Verse", null, "| C . . . | G . . . |"),
            *section("Chorus", "Pad", "| F . . . |"),
        )
        assertEquals(listOf(1), loop.spans.map { it.environment })
        assertEquals(listOf("Strings"), loop.grooves.map { it.name })
    }

    @Test
    fun `the automatic style is a groove of its own to limit a loop to`() = runTest {
        val loop = loopOf(OnlyGroove(null), *section("Verse", null, "| C . . . |"), *section("Chorus", "Pad", "| F . . . | G . . . |"), *styles.drop(1).toTypedArray())
        assertEquals(1, loop.accompaniment.bars)
        assertEquals(listOf(BackingStyleKind.AUTOMATIC), loop.grooves.map { it.kind })
    }

    @Test
    fun `the plays kept are those of the groove where one of them sounds a chord and else every play`() {
        val names = listOf("A", "B", "A", null)
        assertEquals(listOf(0, 2), playsKeptFor(OnlyGroove("A"), names, listOf(true, true, false, true)))
        assertEquals(listOf(3), playsKeptFor(OnlyGroove(null), names, listOf(true, true, true, true)))
        assertEquals(listOf(0, 1, 2, 3), playsKeptFor(OnlyGroove("B"), names, listOf(true, false, true, true)))
        assertEquals(listOf(0, 1, 2, 3), playsKeptFor(null, names, listOf(true, true, true, true)))
    }
}
