/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add_section
import com.pandulapeter.campfire.presentation.resources.backing_groove_automatic
import com.pandulapeter.campfire.presentation.resources.backing_songs_groove_choose_label
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.song_details_backing_groove
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.hasClickLabel
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * On a phone the editor's Visual pane picks and edits a song's grooves in their sheets, the one place they are: a new
 * groove started from a part's chip, in a song playing none, is written into the text as the song's once its groove sheet
 * closes; a song on the automatic style takes a built-in its parts play as its own from the grooves sheet; and a groove
 * renamed in its sheet is renamed wherever the song names it, once, however the sheet closes.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorGrooveSheetsTest {

    @Test
    fun `a new groove started from a part’s chip becomes the song’s where the song has none`() = runGrooveSheetsTest(SONG) {
        onAllNodes(grooveChip(string(Res.string.backing_groove_automatic)))[0].performScrollTo().performClick()
        startGrooveFrom(FOLK)
        // A groove made from a starting point is the song's own, written in full rather than by the built-in's id.
        assertText { "{x_campfire_groove: $FOLK}" in it && ChordProBacking.styleIn(it, FOLK) != null && ChordProGridSections.groovesOf(it) == listOf(null) }
    }

    @Test
    fun `a song on the automatic style takes a built-in its parts play as its own groove from the grooves sheet`() = runGrooveSheetsTest(FOLK_SECTIONS_SONG) {
        onAllNodes(grooveChip(FOLK))[0].performScrollTo().performClick()
        // The song's row says it plays the automatic style and offers Choose, which lists the built-in by its name.
        tap(hasClickLabel(string(Res.string.backing_songs_groove_choose_label)) and hasAnyAncestor(isDialog()))
        tap(hasText(FOLK) and hasAnyAncestor(isPopup()))
        // The song names it by the built-in's id, as its parts do, nothing copied.
        assertText { text -> text.lines().count { it == "{x_campfire_groove: folk}" } == 2 && ChordProBacking.styleIn(text, FOLK) == null }
    }

    @Test
    fun `a groove renamed through its sheet’s title is renamed wherever the song names it`() = runGrooveSheetsTest(RENAMED_SONG) {
        renameGroove(from = "Pad", to = "Strings")
        assertText { isRenamed(it) }
    }

    @Test
    fun `a groove sheet closed by Back while its rename sheet is open writes its edits`() = runGrooveSheetsTest(RENAMED_SONG) {
        openGrooveSheet("Pad")
        renameInGrooveSheet("Strings")
        openGrooveRenaming()
        repeat(MAX_BACKS) { if (onAllNodes(isDialog()).fetchSemanticsNodes().isNotEmpty()) pressBack() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        assertText { isRenamed(it) }
    }

    private fun runGrooveSheetsTest(song: String, test: AppTestScope.() -> Unit) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to song.encodeToByteArray()),
        window = TestWindow.PHONE,
        platform = ImpersonatedPlatform.ANDROID,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_add_section))).fetchSemanticsNodes().isNotEmpty() }
        test()
    }

    private fun AppTestScope.grooveChip(groove: String) = hasContentDescription(text(Res.string.song_details_backing_groove, groove)) and hasClickAction()

    /** Waits for the editor's text, read on its Text pane, to be what [isWritten] wants. */
    private fun AppTestScope.assertText(isWritten: (String) -> Boolean) {
        tap(hasText(string(Res.string.backing_view_text)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isWritten(fieldText()) }
        assertEquals(true, isWritten(fieldText()))
    }

    private fun isRenamed(text: String) = ChordProBacking.styleIn(text, "Strings") != null && ChordProBacking.styleIn(text, "Pad") == null &&
        ChordProGridSections.groovesOf(text) == listOf("Strings") && ChordProSungSections.groovesOf(text) == listOf("Strings")

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val MAX_BACKS = 4
        const val TITLE = "Campfire editor groove sheets test"
        const val SONG_PATH = "songs/campfire_tests-editor_groove_sheets.cho"
        const val FOLK = "Folk"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {key: G}

            {start_of_verse}
            [G]Down by the [C]water
            {end_of_verse}

            {start_of_grid: label="Chorus"}
            | D . . . | G . . . |
            {end_of_grid}
        """.trimIndent() + "\n"

        /** A song on the automatic style whose grid plays the built-in Folk by its id, as a song made in an older version does. */
        val FOLK_SECTIONS_SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {key: G}

            {start_of_verse}
            [G]Down by the [C]water
            {end_of_verse}

            {start_of_grid: label="Chorus"}
            {x_campfire_groove: folk}
            | D . . . | G . . . |
            {end_of_grid}
        """.trimIndent() + "\n"

        /** A song whose grid and the section sung over it both play its own groove, Pad. */
        val RENAMED_SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {key: G}
            {x_campfire_start_of_groove: label="Pad"}
            {x_campfire_track: pad: ~}
            {x_campfire_end_of_groove}

            {start_of_grid: label="Chorus"}
            {x_campfire_groove: Pad}
            | D . . . | G . . . |
            {end_of_grid}

            {x_campfire_over: label="Chorus"}
            {x_campfire_groove: Pad}
            [D]Down by the [G]water
        """.trimIndent() + "\n"
    }
}
