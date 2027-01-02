/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.setlists

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.app_update_update
import com.pandulapeter.campfire.presentation.resources.optional_field_label
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.setlists_add_break_after
import com.pandulapeter.campfire.presentation.resources.setlists_add_note
import com.pandulapeter.campfire.presentation.resources.setlists_break_name
import com.pandulapeter.campfire.presentation.resources.setlists_newer_version
import com.pandulapeter.campfire.presentation.resources.setlists_note
import com.pandulapeter.campfire.presentation.resources.setlists_remove_break
import com.pandulapeter.campfire.presentation.resources.song_details_next_song
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.visual_add
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** A break and a note made in a setlist, met again while it is played, and the setlist a later version of the app wrote. */
internal class SetlistBreakFlowTest {

    @Test
    fun `a break and a note are written from a song’s menu and met as the setlist is played`() = runAppTest(libraryFiles = libraryFiles()) {
        openSetlists()
        openMenuOf("Song 1")
        tap(menuEntry(string(Res.string.setlists_add_break_after)))
        type(string(Res.string.optional_field_label, string(Res.string.setlists_break_name)), "Interval")
        tap(hasText(string(Res.string.visual_add)) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitForLibrary { storedSong(1)["breaks"]?.jsonArray?.single()?.jsonObject?.getValue("title")?.jsonPrimitive?.content == "Interval" }
        awaitNode(hasText("Interval", substring = true))

        openMenuOf("Song 2")
        tap(menuEntry(string(Res.string.setlists_add_note)))
        type(string(Res.string.setlists_note), "Switch to strings")
        tap(hasText(string(Res.string.save)) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitForLibrary { storedSong(1)["note"]?.jsonPrimitive?.content == "Switch to strings" }
        awaitNode(hasText("Switch to strings", substring = true))

        tap(hasText("Song 1", substring = true) and hasClickAction())
        val next = hasContentDescription(string(Res.string.song_details_next_song)) and hasClickAction()
        awaitNode(next)
        stepOn(next)
        awaitNode(hasText("Interval", substring = true) and hasText("Song 2", substring = true))
        stepOn(next)
        awaitNode(hasText("Switch to strings", substring = true))
    }

    @Test
    fun `a break taken out is offered back`() = runAppTest(libraryFiles = libraryFiles(breaks = """, "breaks": [{"title": "Interval", "duration": "20:00"}]""")) {
        openSetlists()
        openMenuOf("Interval")
        tap(menuEntry(string(Res.string.setlists_remove_break)))
        waitForLibrary { "breaks" !in storedSong(1) }
        tap(hasText(string(Res.string.song_editor_undo)) and hasClickAction())
        waitForLibrary { storedSong(1)["breaks"]?.jsonArray?.single()?.jsonObject?.getValue("duration")?.jsonPrimitive?.content == "20:00" }
        awaitNode(hasText("Interval", substring = true))
    }

    @Test
    fun `a setlist a later version wrote is told of with the way to update`() = runAppTest(
        libraryFiles = libraryFiles() + ("setlists/later.setlist.json" to """{"version": 99, "title": "Later"}""".encodeToByteArray()),
    ) {
        awaitNode(hasText(string(Res.string.app_update_update)) and hasClickAction())
        openSetlists()
        awaitNode(hasText(pluralString(Res.plurals.setlists_newer_version, 1), substring = true))
    }

    /** The pager bar and the song both have the button. */
    private fun AppTestScope.stepOn(next: SemanticsMatcher) {
        onAllNodes(next).onFirst().performTouchInput { click() }
        waitForIdle()
    }

    private fun AppTestScope.openSetlists() {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        awaitNode(hasText("Song 1", substring = true))
    }

    private fun AppTestScope.openMenuOf(row: String) = tap(hasContentDescription(string(Res.string.songs_actions)) and hasAnyAncestor(hasText(row, substring = true)))

    private fun menuEntry(text: String) = hasText(text) and hasClickAction() and hasAnyAncestor(isPopup())

    private fun AppTestScope.type(label: String, text: String) {
        val field = hasText(label) and hasSetTextAction()
        awaitNode(field)
        onNode(field).performTextInput(text)
    }

    private fun AppTestScope.awaitNode(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private fun AppTestScope.storedSong(index: Int): JsonObject = storedSetlist(SETLIST).getValue("songs").jsonArray[index].jsonObject

    /** Three songs in a setlist, [breaks] written on the second. */
    private fun libraryFiles(breaks: String = "") = (1..3).associate { "songs/nobody-song_$it.cho" to "{title: Song $it}\n{artist: Nobody}\n[C]La\n".encodeToByteArray() } +
        ("setlists/$SETLIST" to """{"title": "Evening", "songs": [${(1..3).joinToString { "{\"file\": \"nobody-song_$it.cho\"${if (it == 2) breaks else ""}}" }}]}""".encodeToByteArray())
}

private const val SETLIST = "evening.setlist.json"
private const val TIMEOUT_MILLIS = 10_000L
