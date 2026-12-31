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

import com.pandulapeter.campfire.presentation.resources.song_details_overrides_move
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.TestAppearance
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.viewModelScope
import androidx.compose.ui.test.click
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithContentDescription
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.song_details_capo_increase
import com.pandulapeter.campfire.presentation.resources.song_details_dock_key
import com.pandulapeter.campfire.presentation.resources.song_details_key_sounding
import com.pandulapeter.campfire.presentation.resources.song_details_transpose_up
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.openSong
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openPlayingSheet
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
internal class KeyPickerTest {

    @Test
    fun `a key picked in a setlist is the one the song sounds in there, a capo on it counted in`() = runAppTest(setlists = listOf(SETLIST)) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        tap(hasText(RISING_SUN_TITLE, substring = true) and hasClickAction())
        openPlayingSheet()
        onNode(hasText(string(Res.string.song_details_dock_key))).assertExists()
        onNode(key("Am")).assertIsSelected()

        // The nearest way from Am to Em is five semitones down.
        tap(key("Em"))
        waitForLibrary { transposition() == -5 }
        waitUntil { stepperReads("-5 · Em") }
        onNode(key("Em")).assertIsSelected()

        // Two frets up the same shapes sound in F♯m, which the stepper goes on naming by the shapes.
        repeat(2) { tap(hasContentDescription(string(Res.string.song_details_capo_increase))) }
        waitUntil { isSelected("F♯m") }
        onNode(hasText(string(Res.string.song_details_key_sounding))).assertExists()
        waitUntil { stepperReads("-5 · Em") }

        // The singer's Em is then played as Dm shapes.
        tap(key("Em"))
        waitForLibrary { transposition() == 5 }
        waitUntil { stepperReads("+5 · Dm") }
        onNode(key("Em")).assertIsSelected()
    }

    @Test
    fun `a key picked and at once the one before it again is that one`() = runAppTest(setlists = listOf(SETLIST)) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        tap(hasText(RISING_SUN_TITLE, substring = true) and hasClickAction())
        openPlayingSheet()
        tap(key("Em"))
        waitForLibrary { transposition() == -5 }
        waitUntil { isSelected("Em") }
        // Before the sheet marks the first of the two.
        mainClock.autoAdvance = false
        onNode(key("Dm")).performTouchInput { click() }
        onNode(key("Em")).performTouchInput { click() }
        mainClock.autoAdvance = true
        waitForIdle()
        val writes = viewModel.viewModelScope.launch { viewModel.overrides.writeWaiting(RISING_SUN) }
        waitUntil { writes.isCompleted }
        assertEquals(-5, transposition())
        waitUntil { isSelected("Em") }
    }

    @Test
    fun `a key picked right after Move to song file is counted from the chords moved, in a song that names no key`() = runAppTest(
        libraryFiles = mapOf(KEYLESS to "{title: $KEYLESS_TITLE}\n\n[Am]We walked [Dm]along the [E]river [Am]home\n".encodeToByteArray()),
    ) {
        openSong(KEYLESS_TITLE)
        openPlayingSheet()
        waitUntil { onAllNodes(key("Am")).fetchSemanticsNodes().isNotEmpty() }
        tap(key("Em"))
        waitUntil { isSelected("Em") }
        // Before the chords found in the file are the moved ones.
        mainClock.autoAdvance = false
        onNode(hasText(string(Res.string.song_details_overrides_move)) and hasClickAction()).performTouchInput { click() }
        onNode(key("Dm")).performTouchInput { click() }
        mainClock.autoAdvance = true
        waitForLibrary { "[Em]We walked" in File(library, KEYLESS).readText() }
        waitUntil { isSelected("Dm") }
        waitUntil { stepperReads("-2 · Dm") }
        tap(key("Am"))
        waitUntil { stepperReads("+5 · Am") }
        onNode(key("Am")).assertIsSelected()
    }

    @Test
    fun `every control of the sheet is reached on the smallest phone on its side and at the largest text`() {
        for ((window, textScale) in listOf(TestWindow.PHONE_ON_ITS_SIDE to 1f, TestWindow.PHONE to 2f, TestWindow.PHONE_ON_ITS_SIDE to 2f)) {
            runAppTest(window = window, appearance = TestAppearance(textScale = textScale)) {
                openSong()
                openPlayingSheet()
                tap(hasContentDescription(string(Res.string.song_details_capo_increase)))
                waitUntil { isSelected("B♭m") }
                for (name in listOf("Cm", "Bm")) {
                    tap(key(name))
                    waitUntil { isSelected(name) }
                }
                tap(hasText(string(Res.string.song_details_overrides_move)) and hasClickAction())
                waitUntil { onAllNodes(hasText(string(Res.string.song_details_overrides_move)) and hasClickAction()).fetchSemanticsNodes().isEmpty() }
                waitUntil { isSelected("Bm") }
            }
        }
    }

    private fun key(name: String) = hasText(name) and isSelectable()

    private fun AppTestScope.isSelected(name: String) =
        onNode(key(name)).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected) == true

    /** What the transposition stepper reads, which its buttons carry as their state for a screen reader. */
    private fun AppTestScope.stepperReads(value: String) = onNodeWithContentDescription(string(Res.string.song_details_transpose_up))
        .fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription) == value

    private fun AppTestScope.transposition() = Json.parseToJsonElement(File(library, "setlists/$SETLIST").readText())
        .jsonObject.getValue("songs").jsonArray.single().jsonObject.getValue("transposition").jsonPrimitive.int
}

private const val SETLIST = "campfire_tests-an_evening_by_the_fire.setlist.json"
private const val KEYLESS = "songs/campfire_tests-the_river_home.cho"
private const val KEYLESS_TITLE = "The River Home"
private const val RISING_SUN = "traditional_american-house_of_the_rising_sun.cho"
private const val RISING_SUN_TITLE = "House of the Rising Sun"
