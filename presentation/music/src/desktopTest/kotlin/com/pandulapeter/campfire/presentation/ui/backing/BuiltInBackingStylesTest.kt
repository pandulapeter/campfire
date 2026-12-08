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
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class BuiltInBackingStylesTest {

    private val directory = File(System.getProperty("campfire.presentationResources"), "commonMain/composeResources/files/backing")

    @Test
    fun `the ids are exactly the bundled files, each once`() {
        assertEquals(BuiltInBackingStyles.ids.distinct(), BuiltInBackingStyles.ids)
        assertEquals(directory.listFiles().orEmpty().map { it.name }.sorted(), BuiltInBackingStyles.ids.map { "$it.cho" }.sorted())
    }

    @Test
    fun `every built-in reads as one named style in the meter it is written for`() = runTest {
        val meters = mapOf("waltz" to (3 to 4), "waltz-ballad" to (3 to 4), "ballad-six-eight" to (6 to 8), "soul-six-eight" to (6 to 8))
        val names = BuiltInBackingStyles.ids.map { id ->
            val style = assertNotNull(BuiltInBackingStyles.read(id), id)
            assertTrue(style.name.isNotBlank(), id)
            assertEquals(meters[id] ?: (4 to 4), style.beats to style.unit, id)
            assertTrue(style.tracks.isNotEmpty(), id)
            style.tracks.forEach { track ->
                assertNotNull(track.kind, "$id: ${track.instrument}")
                (track.pattern as? BackingPattern.Steps)?.bars?.forEach { bar ->
                    // One step is a whole bar, as a pad's `~` is; any other count is an even split of every beat.
                    assertTrue(bar.size == 1 || bar.size % style.beats == 0, "$id: a bar of ${bar.size} steps in ${style.beats} beats")
                }
            }
            style.name
        }
        assertEquals(names.distinct(), names)
    }

    @Test
    fun `every token of every built-in is one the reader knows`() = runTest {
        BuiltInBackingStyles.ids.forEach { id ->
            val tokens = File(directory, "$id.cho").readLines().filter { "x_campfire_track:" in it }.map { line ->
                line.substringAfter("x_campfire_track:").substringAfter(':').substringBeforeLast('}').trim()
                    .split('|', ' ').filter { it.isNotEmpty() }
            }
            val tracks = assertNotNull(BuiltInBackingStyles.read(id)).tracks
            assertEquals(tokens.size, tracks.size, id)
            tokens.zip(tracks).forEach { (written, track) ->
                when (val pattern = track.pattern) {
                    BackingPattern.Strum -> assertEquals(listOf("strum"), written, id)
                    is BackingPattern.Steps -> {
                        assertTrue(written.all { it in knownTokens }, "$id: $written")
                        val steps = pattern.bars.flatten()
                        assertEquals(written.size, steps.size, id)
                        assertEquals(written.count { it == "." }, steps.count { it == BackingStep.Rest }, id)
                    }
                }
            }
        }
    }

    @Test
    fun `every track of every built-in is heard over a progression in its meter`() = runTest {
        BuiltInBackingStyles.ids.forEach { id ->
            val style = assertNotNull(BuiltInBackingStyles.read(id), id)
            val bar = List(style.beats - 1) { "." }.joinToString(" ")
            val text = listOf("{x_campfire_backing: $id}", "{time: ${style.beats}/${style.unit}}", "{start_of_grid}", "| Am $bar | G7 $bar |", "{end_of_grid}")
            val loop = assertNotNull(backingLoopOf(BackingSource(text.joinToString("\n")), storedShapes = emptyMap(), referencePitch = 440), id)
            assertEquals(BackingStyleKind.BUILT_IN, loop.styleKind, id)
            assertEquals(style.tracks.map { it.kind }, loop.instruments, id)
            loop.accompaniment.tracks.forEachIndexed { index, track ->
                assertTrue(track.hits.any { it.hit.notes.isNotEmpty() }, "$id: ${style.tracks[index].instrument}")
            }
        }
    }

    private val knownTokens = setOf(".", "x", "X", "R", "3", "5", "7", "8", "-", "~")
}
