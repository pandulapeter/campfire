/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songs

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.delete
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_delete_song
import com.pandulapeter.campfire.presentation.ui.screens.songEditor.libraryName
import com.pandulapeter.campfire.presentation.ui.screens.songEditor.png
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** The Undo of the message about a deleted song: the file, its picture, its place in a setlist, and what was set for it. */
@OptIn(ExperimentalTestApi::class)
internal class DeleteSongUndoTest {

    private val picture = png()
    private val pictureName = libraryName(picture)
    private val song = "{title: $TITLE}\n{artist: Campfire Tests}\n{image: src=\"$pictureName\"}\n[C]Words".encodeToByteArray()

    @Test
    fun `a song deleted from its own screen comes back whole with Undo`() = runAppTest(
        libraryFiles = mapOf(
            "songs/$FILE" to song,
            "songs/other.cho" to "{title: Other}\nWords".encodeToByteArray(),
            "files/$pictureName" to picture,
            "setlists/$SETLIST" to """{"title": "Gig", "songs": [{"file": "$FILE", "transposition": 3, "tempo": 88, "capo": 2}, {"file": "other.cho"}]}""".encodeToByteArray(),
        ),
        extraPreferences = mapOf("transpositions" to JsonObject(mapOf(FILE to JsonPrimitive(-2)))),
    ) {
        val pictureFile = File(library, "files/$pictureName")
        val setlist = entries()
        tap(hasText(TITLE) and hasClickAction())
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_delete_song)) and hasClickAction())
        val delete = hasText(string(Res.string.delete)) and hasClickAction() and hasAnyAncestor(isDialog())
        awaitNode(delete)
        tap(delete)

        val undo = hasText(string(Res.string.song_editor_undo)) and hasClickAction()
        awaitNode(undo)
        assertFalse(File(library, "songs/$FILE").exists())
        assertEquals(1, entries().size)
        // The library lets go of the picture at once, as it does of any no song names.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { !pictureFile.exists() }

        tap(undo)
        awaitNode(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { entries() == setlist }
        assertContentEquals(song, File(library, "songs/$FILE").readBytes())
        assertContentEquals(picture, pictureFile.readBytes())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { viewModel.overrides.transpositions.value[FILE, null] == -2 }
    }

    private fun AppTestScope.entries() = checkNotNull(storedSetlist(SETLIST)["songs"]).let { songs ->
        (songs as JsonArray).map { entry -> listOf("file", "transposition", "tempo", "capo").map { ((entry as JsonObject)[it] as? JsonPrimitive)?.content ?: "0" } }
    }

    private fun AppTestScope.awaitNode(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Amber Fields"
        const val FILE = "campfire_tests-amber_fields.cho"
        const val SETLIST = "gig.setlist.json"
    }
}
