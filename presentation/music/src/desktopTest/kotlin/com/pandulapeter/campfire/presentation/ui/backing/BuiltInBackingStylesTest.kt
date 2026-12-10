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
     * lists below (anywhere in the picker's order); only the shown `name` may change, which the checksum leaves out.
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
            "boom-chuck" to "19035a8cd623d1b2166894053898ec1a445d7e15d660f2f3956793e1d0ff99a6",
            "bluegrass" to "af251185104a971514782d31816e8c45195f047156ad6c247c777ff65bca3e3d",
            "waltz" to "72369b59129efbf70bab4e0a50c07f6ee34f43898fd2e4282318d76adb83a1a1",
            "strum" to "b800ccbc0661b365e5c13fff54f804ec4dd7550a5b9cdc0054b3eded0fd7b9d6",
            "folk" to "81c048e6e697a07b0faeb044be72e953ad0b0d8e56ec8a2e90e6ae4064ee1ded",
            "island" to "3daf5ae8a067503ae93c5adeb70acef16f217a1c595af73235dc589179a75f26",
            "pop" to "f1ad454b1256570ee75bd3d84da7c0fa5fb51cf27f9553fb8ed00d6c8ebfb54c",
            "rock" to "37302e0aa939e46c6000e9c8223355eb771794180f4b4a4fd6c07ae1c488ad77",
            "soul" to "917da7a024e8d125ab50092517fd7d121056583cc86a2899fe20c9a83c6e120b",
            "funk" to "e38f3794c0b6bd2e8fbadcdaa01a66d78d27b6faa506aca46b711815f149a1df",
            "dance" to "4da28d4676ce01908fa58da6166897132e0ef2d7ea5c34ca544a25bc3c21a4f4",
            "reggae" to "dda7fdb8ba1407cc970272263aa3542c29cdba716dd13c3d17d13aaf26cdcf26",
            "shuffle" to "25bd8ecf6690aa3462460fef5fe9b99ccb6ed508bfc9c45d5addbb355ace827c",
            "swing" to "46d98c115366816e61f547cd71ee3312564cdf0bb3aa517fbdfb3f81ae4de1dd",
            "bossa-nova" to "b2e9bea9882041adfa7fbb4820116e0ab46152f474cc45fa0b7b6d30e1d533b8",
            "ballad" to "8cb28986192bad4c9ab8c596ee89a14dd48f6e32ea95b4e77cc9503c0575c363",
            "keys-ballad" to "f33747e9f9cd71217140065491286122267bb3f92cf7e0a5a9a5f901119f1241",
            "waltz-ballad" to "1a74ba9eeb840dfa20eb361a24613bd3084731cc1c0f8b80adc6d93760c7c4a9",
            "ballad-six-eight" to "12b55fd79a7aa991ef4af74b430a307c227a7d81fc4a708df0dbde6ff7e4ab36",
            "soul-six-eight" to "0e10d920eea357a2ed7ed265cc3b5299b46e80e1621c6e5d47a26dd32a21b585",
            "worship-pad" to "7da89e97619af0202dbdfb88e931da486ca1150dd44e32aa2c4be08b1b89201b",
        )
        released.forEach { (id, checksum) ->
            val text = File(directory, "$id.cho").readText().replace("\r\n", "\n").replace(Regex("name=\"[^\"]*\""), "name=\"\"")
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
