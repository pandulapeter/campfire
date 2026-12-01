/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

package com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.instrument_guitar
import com.pandulapeter.campfire.presentation.resources.metronome_beat
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.metronome_stop
import com.pandulapeter.campfire.presentation.resources.metronome_tap_description
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.song_details_next_song
import com.pandulapeter.campfire.presentation.resources.song_details_tempo_increase
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.DATED_SETLIST
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.opensTempoSheet
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The dock of a song without diagrams, which keeps the instrument card while it holds the tuner: the metronome panel
 * beside the card where the panel's stepper, beats, and play and stop have room, else the card and the tempo chip as the
 * controls' row, play and stop in the chip, never squeezed out of the window.
 */
@OptIn(ExperimentalTestApi::class)
internal class DockMetronomePanelTest {

    @Test
    fun `on an upright phone a song without diagrams keeps play and stop, in the tempo chip beside the instrument card`() =
        runAppTest(extraPreferences = WITHOUT_DIAGRAMS) {
            openSong()
            waitForIdle()
            assertControlsRow(isRightToLeft = false)
        }

    @Test
    fun `read from the right a phone keeps play and stop in the tempo chip, the card on the right`() = runAppTest(
        extraPreferences = WITHOUT_DIAGRAMS,
        appearance = TestAppearance(language = AppLanguage.HEBREW),
    ) {
        openSong()
        waitForIdle()
        assertControlsRow(isRightToLeft = true)
    }

    @Test
    fun `at twice the interface's text size a phone keeps play and stop in the tempo chip`() = runAppTest(
        extraPreferences = WITHOUT_DIAGRAMS,
        appearance = TestAppearance(textScale = 2f),
    ) {
        openSong()
        waitForIdle()
        assertControlsRow(isRightToLeft = false)
    }

    @Test
    fun `from a setlist a phone keeps play and stop in the tempo chip, above the pager bar`() = runAppTest(
        extraPreferences = WITHOUT_DIAGRAMS,
        setlists = listOf(DATED_SETLIST),
    ) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        // A setlist's row is numbered, which its text starts with.
        tap(hasText(RISING_SUN_TITLE, substring = true) and hasClickAction())
        waitForIdle()
        val start = bounds(startNode())
        val nextSong = bounds(hasContentDescription(string(Res.string.song_details_next_song)))
        assertTrue(start.bottom <= nextSong.top, "Play at $start is not above the pager bar's Next song at $nextSong.")
        assertControlsRow(isRightToLeft = false)
    }

    @Test
    fun `a window with room keeps the metronome panel beside the card`() = runAppTest(window = WITH_ROOM, extraPreferences = WITHOUT_DIAGRAMS) {
        openSong()
        waitForIdle()
        assertPanel()
    }

    @Test
    fun `resizing across the panel's room stages the change and ends with play and stop in place`() = runAppTest(
        window = WITH_ROOM,
        extraPreferences = WITHOUT_DIAGRAMS,
    ) {
        openSong()
        waitForIdle()
        assertPanel()
        resizeWindow(TestWindow.PHONE.width, WITH_ROOM.height)
        waitForIdle()
        assertControlsRow(isRightToLeft = false, windowWidth = TestWindow.PHONE.width.value)
        resizeWindow(WITH_ROOM.width, WITH_ROOM.height)
        waitForIdle()
        assertPanel()
    }

    /** The card and the tempo chip as the controls' row: play and stop whole in the window, and no stepper in the dock. */
    private fun AppTestScope.assertControlsRow(isRightToLeft: Boolean, windowWidth: Float = TestWindow.PHONE.width.value) {
        val start = bounds(startNode())
        assertTrue(start.width >= MIN_BUTTON_WIDTH && start.left >= 0f && start.right <= windowWidth, "Play at $start is not whole in the window.")
        val tempoChip = tempoChip()
        val card = bounds(hasText(string(Res.string.instrument_guitar)) and hasClickAction())
        assertTrue(
            if (isRightToLeft) card.left >= tempoChip.right else card.right <= tempoChip.left,
            "The instrument card at $card does not stand at the row's start before the tempo chip at $tempoChip.",
        )
        onNode(hasContentDescription(string(Res.string.song_details_tempo_increase))).assertDoesNotExist()
        tap(startNode())
        onNode(hasContentDescription(string(Res.string.metronome_stop)) and hasClickAction()).assertExists()
        tap(hasContentDescription(string(Res.string.metronome_stop)) and hasClickAction())
    }

    /** The metronome panel beside the card: its stepper, its accents in place between Tap and play, and play in the window. */
    private fun AppTestScope.assertPanel() {
        onNode(opensTempoSheet()).assertDoesNotExist()
        onNode(hasContentDescription(string(Res.string.song_details_tempo_increase))).assertExists()
        val beat = bounds(hasContentDescription(string(Res.string.metronome_beat, 1)) and hasClickAction())
        val tap = bounds(hasContentDescription(string(Res.string.metronome_tap_description)) and hasClickAction())
        val start = bounds(startNode())
        assertTrue(beat.width > 0f && beat.left >= tap.right && beat.right <= start.left, "The first beat at $beat is not between Tap at $tap and play at $start.")
        assertTrue(start.right <= WITH_ROOM.width.value, "Play at $start is not within the window.")
    }

    private fun AppTestScope.startNode() = hasContentDescription(string(Res.string.metronome_start)) and hasClickAction()

    private fun AppTestScope.bounds(matcher: SemanticsMatcher): Rect = onNode(matcher).fetchSemanticsNode().boundsInRoot
}

/** The diagrams and the scale suggestions off: the dock's Tuner switch, on by default, keeps the instrument card. */
private val WITHOUT_DIAGRAMS = mapOf("areChordDiagramsEnabled" to JsonPrimitive(false), "areScaleSuggestionsEnabled" to JsonPrimitive(false))

/** A window wide enough for the metronome panel beside the card, short of the side panel's. */
private val WITH_ROOM = TestWindow(width = 600.dp, height = 800.dp)

/** The narrowest play and stop may be drawn and still be a button, in dp. */
private const val MIN_BUTTON_WIDTH = 24f
