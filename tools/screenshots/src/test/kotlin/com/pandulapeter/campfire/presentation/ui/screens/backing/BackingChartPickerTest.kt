/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_chart_no_search_results
import com.pandulapeter.campfire.presentation.resources.backing_chart_replace_chart
import com.pandulapeter.campfire.presentation.resources.backing_chart_song_other_meter
import com.pandulapeter.campfire.presentation.resources.backing_chart_songs_none_for_meter
import com.pandulapeter.campfire.presentation.resources.backing_chart_take
import com.pandulapeter.campfire.presentation.resources.backing_section_edit
import com.pandulapeter.campfire.presentation.resources.backing_style_from_songs
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openBacking
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Replace…: a progression is taken in the draft's key at its own tempo; on From songs a chart of another meter is listed,
 * disabled and naming its meter, under a line saying what would take it, and a chart of several sections is checked off.
 */
@OptIn(ExperimentalTestApi::class)
internal class BackingChartPickerTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `a progression is taken in the draft’s key at its own tempo and names its section`() = runAppTest {
        openBacking()
        openReplace()
        val blues = hasText("12-bar blues") and hasClickAction() and inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(blues).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasText("G7 C7 G7 D7 …", substring = true) and inSheet).assertExists("The row does not show its chords in the draft’s key.")
        tap(blues)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        waitForLibrary { storedBackingDraft()?.let { "{tempo: 100}" in it && "| D7 | C7 | G7 | D7 |" in it && "{key: G}" in it } == true }
        onNode(hasContentDescription(text(Res.string.backing_section_edit, "12-bar blues"))).assertExists("The section taken is not named after its progression.")
    }

    @Test
    fun `a chart in another meter is listed disabled with its meter and a press takes nothing`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openBacking()
        val draftBefore = storedBackingDraft()
        openFromSongs()
        val row = hasText(TITLE) and inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(row).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasText(string(Res.string.backing_chart_songs_none_for_meter, TimeSignature.COMMON_TIME.toString())) and inSheet)
            .assertExists("The line does not say to change the time signature.")
        val meter = string(Res.string.backing_chart_song_other_meter, "6/8")
        val texts = onNode(row, useUnmergedTree = false).fetchSemanticsNode().config.getOrElse(SemanticsProperties.Text) { emptyList() }
        assertTrue(onAllNodes(hasText(meter, substring = true) and inSheet).fetchSemanticsNodes().isNotEmpty(), "The row does not name its meter: $texts")
        val item = onNode(hasText(TITLE) and inSheet and hasClickAction(), useUnmergedTree = false)
        item.assertIsNotEnabled()
        item.performClick()
        waitForIdle()
        assertTrue(onAllNodes(row).fetchSemanticsNodes().isNotEmpty(), "A press on a song of another meter closed the sheet.")
        assertEquals(draftBefore, storedBackingDraft(), "A song of another meter was taken.")

        onNode(hasSetTextAction() and inSheet).performTextInput("zzz")
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(row).fetchSemanticsNodes().isEmpty() }
        onNode(hasText(string(Res.string.backing_chart_no_search_results)) and inSheet).assertExists("A search finding nothing says nothing.")
    }

    @Test
    fun `the sections of a chart are picked in a checklist whose back returns to the search and Take takes the checked ones`() = runAppTest(
        libraryFiles = mapOf(THREE_PARTS_PATH to THREE_PARTS.encodeToByteArray(), ONE_PART_PATH to ONE_PART.encodeToByteArray()),
    ) {
        openBacking()
        val draftBefore = storedBackingDraft()
        openFromSongs()
        val search = hasSetTextAction() and inSheet
        onNode(search).performTextInput("three")
        val threeParts = hasText(THREE_PARTS_TITLE) and hasClickAction() and inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(threeParts).fetchSemanticsNodes().size == 1 }
        tap(threeParts)
        val take = hasText(string(Res.string.backing_chart_take)) and hasClickAction() and inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(take).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasText(THREE_PARTS_TITLE, substring = true) and inSheet and !hasClickAction()).assertExists("The checklist does not name the song.")
        listOf("Intro", "Verse", "Chorus").forEach { onNode(hasText(it) and inSheet).assertExists("The checklist has no $it.") }
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(take).fetchSemanticsNodes().isEmpty() }
        onNode(search).assertTextContains("three")
        onNode(threeParts).assertExists("The list did not come back under the checklist.")
        assertEquals(draftBefore, storedBackingDraft(), "A checklist gone back from took a chart.")

        tap(threeParts)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(take).fetchSemanticsNodes().isNotEmpty() }
        tap(hasText("Verse") and hasClickAction() and inSheet)
        tap(take)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        waitForLibrary { storedBackingDraft()?.let { ChordProGridSections.sectionsOf(it).map { section -> section.label } } == listOf("Intro", "Chorus") }

        openFromSongs()
        val onePart = hasText(ONE_PART_TITLE) and hasClickAction() and inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(onePart).fetchSemanticsNodes().isNotEmpty() }
        tap(onePart)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        waitForLibrary { storedBackingDraft()?.let { ChordProGridSections.sectionsOf(it).map { section -> section.label } } == listOf("Riff") }
    }

    private fun AppTestScope.openReplace() = tap(hasText(string(Res.string.backing_chart_replace_chart)) and hasClickAction())

    private fun AppTestScope.openFromSongs() {
        openReplace()
        tap(hasText(string(Res.string.backing_style_from_songs)) and hasClickAction() and inSheet)
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val THREE_PARTS_TITLE = "Campfire three parts test"
        const val THREE_PARTS_PATH = "songs/campfire_tests-chart_three_parts.cho"
        const val ONE_PART_TITLE = "Campfire one part test"
        const val ONE_PART_PATH = "songs/campfire_tests-chart_one_part.cho"
        val THREE_PARTS = "{title: $THREE_PARTS_TITLE}\n{time: 4/4}\n\n{start_of_grid: Intro}\n| D . . . |\n{end_of_grid}\n\n" +
            "{start_of_grid: Verse}\n| G . . . |\n{end_of_grid}\n\n{start_of_grid: Chorus}\n| A . . . |\n{end_of_grid}\n"
        val ONE_PART = "{title: $ONE_PART_TITLE}\n{time: 4/4}\n\n{start_of_grid: Riff}\n| E . . . |\n{end_of_grid}\n"
        const val TITLE = "Campfire jig test"
        const val SONG_PATH = "songs/campfire_tests-chart_jig.cho"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {time: 6/8}

            {start_of_grid: Jig}
            | G . . . . . | D . . . . . |
            {end_of_grid}
        """.trimIndent() + "\n"
    }
}
