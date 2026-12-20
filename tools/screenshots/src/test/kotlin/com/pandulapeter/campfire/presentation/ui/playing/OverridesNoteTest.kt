/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.playing

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.metronome_beat
import com.pandulapeter.campfire.presentation.resources.song_details_capo_decrease
import com.pandulapeter.campfire.presentation.resources.song_details_capo_increase
import com.pandulapeter.campfire.presentation.resources.song_details_overrides_move
import com.pandulapeter.campfire.presentation.resources.song_details_overrides_none
import com.pandulapeter.campfire.presentation.resources.song_details_playing_override_library
import com.pandulapeter.campfire.presentation.resources.song_details_tempo_decrease
import com.pandulapeter.campfire.presentation.resources.song_details_tempo_increase
import com.pandulapeter.campfire.presentation.resources.song_details_transpose_up
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.openPlayingSheet
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.openTempoSheet
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The end of the Playing and Tempo sheets says whether the song plays as its file does and offers to move an adjustment
 * into it, and no control of the sheet moves as the one gives way to the other, on any frame of it.
 */
@OptIn(ExperimentalTestApi::class)
internal class OverridesNoteTest {

    @Test
    fun `the Tempo sheet’s controls hold still on a phone as the tempo is adjusted and put back`() = runAppTest { assertTempoSheetHoldsStill() }

    @Test
    fun `the Tempo sheet’s controls hold still on a desktop as the tempo is adjusted and put back`() =
        runAppTest(window = TestWindow.DESKTOP, platform = ImpersonatedPlatform.WINDOWS) { assertTempoSheetHoldsStill() }

    @Test
    fun `the Playing sheet’s controls hold still on a phone as the capo is adjusted and put back`() = runAppTest { assertPlayingSheetHoldsStill() }

    @Test
    fun `the Playing sheet’s controls hold still on a desktop as the capo is adjusted and put back`() =
        runAppTest(window = TestWindow.DESKTOP, platform = ImpersonatedPlatform.WINDOWS) { assertPlayingSheetHoldsStill() }

    @Test
    fun `the Playing sheet’s controls hold still in a long language at twice the text size`() =
        runAppTest(appearance = TestAppearance(language = AppLanguage.GERMAN, textScale = 2f)) { assertPlayingSheetHoldsStill() }

    private fun AppTestScope.assertTempoSheetHoldsStill() {
        openSong()
        openTempoSheet()
        assertHoldsStill(
            step = button(string(Res.string.song_details_tempo_increase)),
            back = button(string(Res.string.song_details_tempo_decrease)),
            other = button(string(Res.string.metronome_beat, 1)),
        )
    }

    private fun AppTestScope.assertPlayingSheetHoldsStill() {
        openSong()
        openPlayingSheet()
        assertHoldsStill(
            step = button(string(Res.string.song_details_capo_increase)),
            back = button(string(Res.string.song_details_capo_decrease)),
            other = button(string(Res.string.song_details_transpose_up)),
        )
    }

    private fun AppTestScope.assertHoldsStill(step: SemanticsMatcher, back: SemanticsMatcher, other: SemanticsMatcher) {
        val controls = listOf(step, back, other)
        val before = controls.map { bounds(it) }
        onNode(hasText(string(Res.string.song_details_overrides_none))).assertExists()
        onNode(moveToSongFile()).assertDoesNotExist()

        assertEquals(before, pressAndFollow(step, controls, before), "A control moved as the note appeared.")
        onNode(hasText(string(Res.string.song_details_playing_override_library))).assertExists()
        onNode(hasText(string(Res.string.song_details_overrides_none))).assertDoesNotExist()
        onNode(moveToSongFile()).assertExists()

        assertEquals(before, pressAndFollow(back, controls, before), "A control moved as the note left.")
        onNode(hasText(string(Res.string.song_details_overrides_none))).assertExists()
        onNode(moveToSongFile()).assertDoesNotExist()
    }

    /** Presses [pressed] and answers where [controls] are on the first frame of what follows that finds one off [expected], else at its end. */
    private fun AppTestScope.pressAndFollow(pressed: SemanticsMatcher, controls: List<SemanticsMatcher>, expected: List<Rect>): List<Rect> {
        mainClock.autoAdvance = false
        onNode(pressed).performTouchInput { click() }
        repeat(FOLLOWED_FRAMES) {
            mainClock.advanceTimeByFrame()
            val bounds = controls.map { bounds(it) }
            if (bounds != expected) return bounds
        }
        mainClock.autoAdvance = true
        waitForIdle()
        return controls.map { bounds(it) }
    }

    private fun button(label: String) = hasContentDescription(label) and hasClickAction()

    private fun AppTestScope.moveToSongFile() = hasText(string(Res.string.song_details_overrides_move)) and hasClickAction()

    private fun AppTestScope.bounds(matcher: SemanticsMatcher): Rect = onNode(matcher).fetchSemanticsNode().boundsInRoot

    private companion object {
        /** About a second, longer than any of the sheet's animations. */
        const val FOLLOWED_FRAMES = 60
    }
}
