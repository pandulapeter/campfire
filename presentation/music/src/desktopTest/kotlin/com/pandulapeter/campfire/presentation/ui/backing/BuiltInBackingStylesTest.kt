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
    fun `the ids are exactly the bundled files - each once`() {
        assertEquals(BuiltInBackingStyles.ids.distinct(), BuiltInBackingStyles.ids)
        assertEquals(directory.listFiles().orEmpty().map { it.name }.sorted(), BuiltInBackingStyles.ids.map { "$it.cho" }.sorted())
    }

    /**
     * A song names a built-in by its id alone, so the id and what it plays are the app's promise to every song written
     * since: never renamed, removed, or changed once released. An improved style ships under a new id, added to both
     * lists below (anywhere in the picker's order); only the shown `label` may change, which the checksum leaves out.
     */
    @Test
    fun `the released ids are never renamed or removed`() {
        val released = listOf(
            "boom-chuck", "bluegrass", "waltz", "strum", "folk", "island", "pop", "rock", "soul", "funk", "dance", "reggae",
            "blues", "shuffle", "swing", "bossa-nova", "ballad", "keys-ballad", "waltz-ballad", "ballad-six-eight",
            "soul-six-eight", "worship-pad",
        )
        assertEquals(emptyList(), released - BuiltInBackingStyles.ids.toSet())
    }

    @Test
    fun `a released built-in plays exactly as it did`() {
        val released = mapOf(
            "boom-chuck" to "060c3295967b3ab4eb4fd3e51fc47fc26606278c918fd02fd9dc10182f4fd056",
            "bluegrass" to "c84e5f2e7f1691fc1449efac35de703b038ff21afcc4f5f0a8ff450ab7f14cad",
            "waltz" to "bebb92f60464768eda2ac0aa27a859e9909cf51089fad8bb915e0927803910aa",
            "strum" to "0908baafe4b9b9594aa3a1a141be7672a49b6e238bed9479e7b11fd340292676",
            "folk" to "504c904dfa7f6c1ad7d8171426c2f8d2268b7944fa5b6ae5a552f5c65fab33ca",
            "island" to "09b0368b528ddb26ad60609bcb31fb57728f48de5fceebb8d246609fdf766e1e",
            "pop" to "aa30bdc4438473969eaabd5fa5037c172159279793a25e18514524fe84190f76",
            "rock" to "d4b5eaad6862e0a5112810fc11f194db15286cd44cb9d717fc6b3e3ba8286359",
            "soul" to "35371eceb8adf60c0223c943d08fc7466be89aee7bdb6ffd977364307db6892b",
            "funk" to "ff149a9ea401d9defa90d7066da68836bcaa94cebd0026fc5ac6d8a8748c4024",
            "dance" to "8f810f360a16ff4697d6755b47911043b80ce0c55ebc8565a478b983de22b4f1",
            "reggae" to "2aa976faead71bb8a9549591faf3782e51d53a022b8672ce5c89bd35f79712ff",
            "blues" to "4d00977a4489e8a4efd38f2c8cd19f7ff1d92ab639fc490a6544d72f94f6de7b",
            "shuffle" to "c5a86c4f5bcbc4c01bf10583f26622341f894f1e7edadab58194a0926db5f900",
            "swing" to "8861439f5d0195f12d60bf51fb0510b6852259dff06d514d4209523eca47ec93",
            "bossa-nova" to "fe98c986db05422faa37a5f33bf5e1af5cfb6ae3489ea63d0c9a6976ae727077",
            "ballad" to "ee423fa9055af20176bcb19e314238412873b371c90990f979235894cd19ecf8",
            "keys-ballad" to "db1dc02d88f34aa0d478876fc1bcc0c805d1cbb882d6b1e73e67c69006798655",
            "waltz-ballad" to "1a52efda8e889e194d615186e7a444266d713cc1557cc9732435e5592409b8c5",
            "ballad-six-eight" to "54088222ffff854f99c35cdb1f526426593f39da363f6e647f80f4c5a9d47acb",
            "soul-six-eight" to "fb840b3e142dc94f896e66a9d58ae4a24eb93828510a5bb3d34900bca657cff8",
            "worship-pad" to "9dc1a502b327d51985c1c5b7292837d334fb12dcf280d116bd14173b01f9274b",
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
            val text = listOf("{x_campfire_style: $id}", "{time: ${style.beats}/${style.unit}}", "{start_of_grid}", "| Am $bar | G7 $bar |", "{end_of_grid}")
            val loop = assertNotNull(backingLoopOf(BackingSource(text.joinToString("\n")), storedShapes = emptyMap(), referencePitch = 440), id)
            assertEquals(BackingStyleKind.BUILT_IN, loop.styleKind, id)
            assertEquals(style.tracks.map { it.kind }, loop.instruments, id)
            loop.accompaniment.tracks.forEachIndexed { index, track ->
                assertTrue(track.hits.any { it.hit.notes.isNotEmpty() }, "$id: ${style.tracks[index].instrument}")
            }
        }
    }

    private val knownTokens = setOf(".", "x", "X", "R", "3", "5", "6", "7", "8", "-", "~")
}
