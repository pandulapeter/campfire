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
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openPlayingSheet
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test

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
private const val RISING_SUN_TITLE = "House of the Rising Sun"
