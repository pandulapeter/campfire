/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.preferences_page_song
import com.pandulapeter.campfire.presentation.resources.settings_show_chords_inline
import com.pandulapeter.campfire.presentation.resources.settings_show_chords
import com.pandulapeter.campfire.presentation.resources.songs
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openSettingsTab
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
internal class InlineChordDisplayTest {

    @Test
    fun `Show chords inline renders bracketed chords as visible lyric text when switched on`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG_TEXT.encodeToByteArray()),
    ) {
        openSettingsTab(string(Res.string.preferences_page_song))
        tap(inlineSwitch())
        tapSongsTab()
        tap(hasText(TITLE) and hasClickAction())

        waitForText(INLINE_LINE)
    }

    @Test
    fun `the Song settings page offers Show chords inline below Show chords and off by default`() = runAppTest {
        openSettingsTab(string(Res.string.preferences_page_song))

        waitForText(string(Res.string.settings_show_chords_inline))
        onNode(inlineSwitch()).assertIsOff()

        val showChords = onNode(hasText(string(Res.string.settings_show_chords)) and isToggleable()).fetchSemanticsNode().boundsInRoot
        val showInline = onNode(inlineSwitch()).fetchSemanticsNode().boundsInRoot
        assertTrue(showInline.top >= showChords.bottom, "${string(Res.string.settings_show_chords_inline)} at $showInline is not below Show chords at $showChords.")
    }

    @Test
    fun `the Song settings Show chords inline switch turns inline chords on and off`() = runAppTest {
        openSettingsTab(string(Res.string.preferences_page_song))
        waitForText(string(Res.string.settings_show_chords_inline))

        onNode(inlineSwitch()).assertIsOff()
        tap(inlineSwitch())
        onNode(inlineSwitch()).assertIsOn()

        tap(inlineSwitch())
        onNode(inlineSwitch()).assertIsOff()
    }

    @Test
    fun `the Show chords inline switch hides with the Show chords switch`() = runAppTest {
        openSettingsTab(string(Res.string.preferences_page_song))
        waitForText(string(Res.string.settings_show_chords_inline))

        tap(hasText(string(Res.string.settings_show_chords)) and hasClickAction())

        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodesWithText(string(Res.string.settings_show_chords_inline)).fetchSemanticsNodes().isEmpty()
        }
    }

    private fun AppTestScope.inlineSwitch(): SemanticsMatcher = hasText(string(Res.string.settings_show_chords_inline)) and isToggleable()

    private fun AppTestScope.tapSongsTab() {
        onNode(hasText(string(Res.string.songs)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .performTouchInput { click() }
        waitForIdle()
    }

    private fun AppTestScope.waitForText(text: String) = waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }
}

private const val TITLE = "Inline chord test"
private const val FILE_NAME = "campfire_tests-inline_chord_test.cho"
private const val SONG_PATH = "songs/$FILE_NAME"
private const val INLINE_LINE = "[G]Amazing [D]grace"
private const val SONG_TEXT = "{title: $TITLE}\n$INLINE_LINE\n"
private const val TIMEOUT_MILLIS = 10_000L
