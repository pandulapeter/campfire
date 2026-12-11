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

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.resources.backing_songs_groove_choose_label
import com.pandulapeter.campfire.presentation.resources.backing_songs_groove_automatic_note
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add_section
import com.pandulapeter.campfire.presentation.resources.backing_bars_groove
import com.pandulapeter.campfire.presentation.resources.backing_songs_groove_automatic
import com.pandulapeter.campfire.presentation.resources.backing_new_groove
import com.pandulapeter.campfire.presentation.resources.backing_track_step
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.edit_groove
import com.pandulapeter.campfire.presentation.resources.groove_plays_in
import com.pandulapeter.campfire.presentation.resources.groove_reset
import com.pandulapeter.campfire.presentation.resources.instrument_bass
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
import kotlin.test.assertTrue

/**
 * In a desktop's window the editor's Visual pane edits the song's grooves in its side panel, never in a groove sheet: a
 * part's groove chip shows its groove there (and opens its grooves' sheet), a row's pencil shows the one it names and
 * closes the sheet, the panel says which parts play the groove, and a step edited there is written into the song's text.
 * On a phone the page's head lists the song's grooves instead, each opening its groove sheet.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualGroovePanelTest {

    @Test
    fun `a part’s groove opens in the side panel, which names the parts playing it and writes a step edited into the song`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        openVisualPane()
        val chip = hasContentDescription(text(Res.string.song_details_backing_groove, BASS_GROOVE)) and hasClickAction()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(chip).fetchSemanticsNodes().size == 2 }
        onAllNodes(chip)[0].performScrollTo().performClick()
        // The part's groove is the panel's at once, with the parts that play it named under the chips.
        val note = text(Res.string.groove_plays_in, listOf(VERSE_1, VERSE_2).joinIsolated(", "))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(note)).fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(hasText(string(Res.string.backing_bars_groove)) and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty()
        }
        // A row's pencil shows its groove in the panel and closes the sheet, opening no groove sheet over the pane.
        val pencil = hasContentDescription(string(Res.string.edit_groove)) and hasClickAction() and hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(pencil).fetchSemanticsNodes().any { it.config.getOrNull(SemanticsProperties.Disabled) == null } }
        onAllNodes(pencil).fetchSemanticsNodes().size.let { onAllNodes(pencil)[it - 1].performClick() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasAnyAncestor(isDialog())).fetchSemanticsNodes().isEmpty() }
        assertTrue(onAllNodes(hasText(string(Res.string.groove_reset))).fetchSemanticsNodes().isNotEmpty(), "The panel lost its groove.")
        assertTrue(onAllNodes(hasText(note)).fetchSemanticsNodes().isNotEmpty(), "The panel does not show the groove the pencil named.")
        // The panel's row of the song's grooves shows the one it edits picked, and a press on another edits that one.
        onNode(hasText(BASS_GROOVE) and isSelected()).assertExists("The panel's row does not show its groove picked.")
        tap(hasText(string(Res.string.backing_songs_groove_automatic)) and isSelectable())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(BASS_GROOVE) and isSelected()).fetchSemanticsNodes().isEmpty() }
        tap(hasText(BASS_GROOVE) and isSelectable())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(note)).fetchSemanticsNodes().isNotEmpty() }
        // A step edited in the panel is one edit of the song's text.
        val step = hasContentDescription(text(Res.string.backing_track_step, string(Res.string.instrument_bass), "2")) and hasClickAction()
        onNode(step).performScrollTo().performTouchInput { click() }
        waitForIdle()
        tap(hasText(string(Res.string.backing_view_text)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { fieldText().lines().any { it.startsWith("{x_campfire_track: bass:") && it != BASS_LINE } }
    }

    @Test
    fun `a song on the automatic style is offered one of its grooves as its own in the side panel`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        openVisualPane()
        // The panel opens on the song's groove, which the song does not have: it says so and offers its grooves.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(hasText(string(Res.string.backing_songs_groove_automatic_note))).fetchSemanticsNodes().isNotEmpty()
        }
        tap(hasClickLabel(string(Res.string.backing_songs_groove_choose_label)))
        tap(hasText(BASS_GROOVE) and hasAnyAncestor(isPopup()))
        // The song names it as its own, and the panel edits it.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.groove_reset))).fetchSemanticsNodes().isNotEmpty() }
        tap(hasText(string(Res.string.backing_view_text)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { fieldText().lines().count { it == "{x_campfire_groove: $BASS_GROOVE}" } == 3 }
    }

    @Test
    fun `on a phone the page’s head lists the song’s grooves, each opening its groove sheet, and offers a new one`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.PHONE,
        platform = ImpersonatedPlatform.ANDROID,
    ) {
        openVisualPane()
        // The song plays the automatic style and holds one groove of its own: a pill for each.
        val pill = { name: String -> hasText(name) and hasClickLabel(string(Res.string.edit_groove)) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(pill(BASS_GROOVE)).fetchSemanticsNodes().isNotEmpty() }
        onNode(pill(string(Res.string.backing_songs_groove_automatic))).assertExists("The song's own groove has no pill.")
        // New groove ends the row, scrolled to past the song's own.
        val newGroove = hasContentDescription(string(Res.string.backing_new_groove)) and hasClickAction()
        onNode(hasScrollToNodeAction() and hasAnyDescendant(pill(BASS_GROOVE))).performScrollToNode(newGroove)
        onNode(newGroove).assertExists("No new groove is offered.")
        tap(pill(BASS_GROOVE))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(hasText(string(Res.string.groove_reset)) and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty()
        }
        onNode(hasText(BASS_GROOVE) and isSelected() and hasAnyAncestor(isDialog())).assertExists("The groove sheet is not on the pill's groove.")
    }

    private fun AppTestScope.openVisualPane() {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_add_section))).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire visual groove panel test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_groove_panel.cho"
        const val BASS_GROOVE = "Walking Bass"
        const val BASS_LINE = "{x_campfire_track: bass: R . . .}"
        const val VERSE_1 = "Verse 1"
        const val VERSE_2 = "Verse 2"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {x_campfire_start_of_groove: label="$BASS_GROOVE"}
            $BASS_LINE
            {x_campfire_end_of_groove}

            {start_of_grid: label="Verse"}
            {x_campfire_hidden}
            | G . . . | C . . . |
            {end_of_grid}

            {start_of_verse: $VERSE_1}
            {x_campfire_over: Verse}
            {x_campfire_groove: $BASS_GROOVE}
            [G]Amazing grace, how [C]sweet the sound
            {end_of_verse}

            {start_of_verse: $VERSE_2}
            {x_campfire_over: Verse}
            {x_campfire_groove: $BASS_GROOVE}
            [G]'Twas grace that [C]taught my heart
            {end_of_verse}
        """.trimIndent() + "\n"
    }
}
