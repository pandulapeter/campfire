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
import java.security.MessageDigest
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

    /**
     * A song names a built-in by its id alone, so the id and what it plays are the app's promise to every song written
     * since: never renamed, removed, or changed once released. An improved groove ships under a new id, added to both
     * lists below (anywhere in the picker's order); only the shown `label` may change, which the checksum leaves out.
     */
    @Test
    fun `the released ids are never renamed or removed`() {
        val released = listOf(
            "boom-chuck", "bluegrass", "waltz", "strum", "folk", "island", "pop", "rock", "soul", "funk", "dance", "reggae",
            "shuffle", "swing", "bossa-nova", "ballad", "keys-ballad", "waltz-ballad", "ballad-six-eight", "soul-six-eight",
            "worship-pad",
        )
        assertEquals(emptyList(), released - BuiltInBackingStyles.ids.toSet())
    }

    @Test
    fun `a released built-in plays exactly as it did`() {
        val released = mapOf(
            "boom-chuck" to "cd9dbc8cd92ea8c39e92bffd2750b25cf754b7db12e1c2341f2d3b5480e13835",
            "bluegrass" to "ae09435e6d73f5fcfe51720f38abfc6a786c61f096011f9f3c98a4d3279ada5f",
            "waltz" to "ce2f0ed01891f6035b6ab3a183183b7e2c67a194d3ee44748a542ab4403fa76e",
            "strum" to "4b2dd3840dce8e368e9a6d578447b6fb54869b2779e2a5a0ec5bff99912d84c1",
            "folk" to "4feb07c77dcb6f3e5940a75bd75f14cccd76e7dc8442ecb6b919afa8ee813ff4",
            "island" to "43cef1ecf5b33371dae13e63b0c82c0edf5f4d41fd80f52d1785bf9254cf8954",
            "pop" to "5be66dd27b2248b8ade0ce0b76dba5338d01f9492fa67b61581e59eafaeb4e3f",
            "rock" to "1aeb2430f9bb7bdd458e543c5f780c3ecc6f088e45ffc4a6033ed9c5889a5edf",
            "soul" to "f7572d321e18b6e516ad6796395a38748085790d968c162ff8c3ce06df42a422",
            "funk" to "7605b945256d65839c20ac62dffd6dc13fcbb4be6271919d69e11d712e029dec",
            "dance" to "f8de56f420aa86f263dab4466c4b71e04fe9c81bb830d94576d3460f1134be03",
            "reggae" to "f3e169aa7e5d76c774b3d0f4e39dade0265ff350a3cca38bc2a756581af0b2e8",
            "shuffle" to "47a33d3e4423831b91a6d8f66c1705b5c892da255944ea2b97b79ffe7e35ec48",
            "swing" to "7b7285375db7c03f2597ab6121f6cafb6227ac33a73d6167db6a1266933a2c90",
            "bossa-nova" to "1ff18ce8d0fd6eb926f8fa7784a04469da382ece9afc88084e4038162a61fa66",
            "ballad" to "213c5b17d376ae156b63eea94ee2ce1e0df25736178b74c4d7c7ba57a0729cd3",
            "keys-ballad" to "3412c2d41ece4bc0a3d90cad1f7be60d2b5a568560b4e2b05f7734a3f06502f5",
            "waltz-ballad" to "bbd7c584ac5ae0c51fab9c27b41e5d3a7994651e13586517db01fd250c05781a",
            "ballad-six-eight" to "56b9187982a589b4f1a407988c06a3caaf7040dad7ca3ea3fc17c8b1a7edf8e8",
            "soul-six-eight" to "31cf7109c62da760ae6323c389cbf02efad389c0f6bdb6739a228eaaf0029c74",
            "worship-pad" to "7b01733167409bb971326519b94e7f07cf6c5c9ccbca58ad631067d602796d08",
        )
        released.forEach { (id, checksum) ->
            val text = File(directory, "$id.cho").readText().replace("\r\n", "\n").replace(Regex("label=\"[^\"]*\""), "label=\"\"")
            val digest = MessageDigest.getInstance("SHA-256").digest(text.encodeToByteArray()).joinToString("") { "%02x".format(it) }
            assertEquals(checksum, digest, "$id changed: a released built-in never changes, an improved one is a new id")
        }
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
