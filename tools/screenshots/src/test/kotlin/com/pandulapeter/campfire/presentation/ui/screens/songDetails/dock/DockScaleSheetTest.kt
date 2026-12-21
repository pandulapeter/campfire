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

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.instrument_choose
import com.pandulapeter.campfire.presentation.resources.instrument_guitar
import com.pandulapeter.campfire.presentation.resources.instrument_keyboard
import com.pandulapeter.campfire.presentation.resources.scale_natural_minor
import com.pandulapeter.campfire.presentation.resources.song_details_capo_increase
import com.pandulapeter.campfire.presentation.resources.song_details_chord_shape_capo
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.hasClickLabel
import com.pandulapeter.campfire.screenshots.openPlayingSheet
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertEquals

/** The scale sheet opened from the dock's chips: where the instrument its neck is drawn for is changed. */
@OptIn(ExperimentalTestApi::class)
internal class DockScaleSheetTest {

    @Test
    fun `without a card in the dock the scale sheet changes the instrument it is drawn on`() = runAppTest(
        extraPreferences = mapOf("areChordDiagramsEnabled" to JsonPrimitive(false), "isDockTunerEnabled" to JsonPrimitive(false)),
    ) {
        openScale()
        pickInstrument(Res.string.instrument_keyboard, UserPreferences.Instrument.KEYBOARD)
        onNode(hasText(string(Res.string.instrument_keyboard)) and changesInstrument()).assertExists()
    }

    @Test
    fun `a scale opened on a keyboard is drawn above the song's capo once the instrument is a guitar`() = runAppTest(
        extraPreferences = mapOf(
            "areChordDiagramsEnabled" to JsonPrimitive(false),
            "isDockTunerEnabled" to JsonPrimitive(false),
            "instrument" to JsonPrimitive(UserPreferences.Instrument.KEYBOARD.id),
        ),
    ) {
        openSong()
        openPlayingSheet()
        repeat(2) { tap(hasContentDescription(string(Res.string.song_details_capo_increase))) }
        pressBack()
        openScaleChip()
        pickInstrument(Res.string.instrument_guitar, UserPreferences.Instrument.GUITAR)
        // A chord of the scale is fingered as the shape two frets lower.
        val chord = onAllNodes(hasAnyAncestor(isDialog()) and hasContentDescription("Bm", substring = true) and hasClickAction()).fetchSemanticsNodes().first().id
        tap(SemanticsMatcher("is the chord") { it.id == chord })
        waitUntil { viewModel.dialogHost.visibleDialog.value is DialogType.ChordReference }
        waitForIdle()
        onNode(hasText(text(Res.string.song_details_chord_shape_capo, "Am", "2"))).assertExists()
    }

    @Test
    fun `with a card in the dock the scale sheet has no pill of its own`() = runAppTest {
        openScale()
        onNode(changesInstrument() and hasAnyAncestor(isDialog())).assertDoesNotExist()
        assertEquals(1, onAllNodes(changesInstrument()).fetchSemanticsNodes().size)
    }

    private fun AppTestScope.openScale() {
        openSong()
        openScaleChip()
    }

    private fun AppTestScope.openScaleChip() {
        waitForIdle()
        val chip = onAllNodes(hasText(string(Res.string.scale_natural_minor), substring = true) and hasClickAction()).fetchSemanticsNodes().first().id
        tap(SemanticsMatcher("is the first natural minor chip") { it.id == chip })
        waitUntil { viewModel.dialogHost.visibleDialog.value is DialogType.Scale }
    }

    /** Picks [instrument], named [name], over the scale sheet, and comes back to it. */
    private fun AppTestScope.pickInstrument(name: StringResource, instrument: UserPreferences.Instrument) {
        tap(changesInstrument())
        waitUntil { viewModel.dialogHost.visibleDialog.value == DialogType.Instrument }
        tap(hasText(string(name)) and hasClickAction() and !changesInstrument())
        waitUntil { viewModel.preferencesController.userPreferences.value?.instrument == instrument }
        if (viewModel.dialogHost.visibleDialog.value == DialogType.Instrument) pressBack()
        waitUntil { viewModel.dialogHost.visibleDialog.value is DialogType.Scale }
        waitForIdle()
    }

    private fun AppTestScope.changesInstrument() = hasClickLabel(string(Res.string.instrument_choose))
}
