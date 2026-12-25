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
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertTrue

/** The text over the dock's diagrams, at the system's large text sizes. */
@OptIn(ExperimentalTestApi::class)
internal class DockDiagramTextTest {

    @Test
    fun `the degrees at a large text size leave the diagrams the size they have at the default one`() {
        val heights = listOf(1f, 2f).associateWith { textScale ->
            var height = 0f
            runTwoKeysTest(TestAppearance(textScale = textScale)) { height = drawnDiagram().height }
            height
        }
        assertTrue(heights.getValue(2f) >= heights.getValue(1f), "The diagrams are $heights dp tall by the text's scale.")
    }

    private fun runTwoKeysTest(appearance: TestAppearance, test: suspend AppTestScope.() -> Unit) = runAppTest(
        window = TestWindow.PHONE,
        appearance = appearance,
        libraryFiles = mapOf("songs/campfire_tests-two_keys.cho" to SONG.encodeToByteArray()),
        extraPreferences = mapOf("areChordDegreesEnabled" to JsonPrimitive(true)),
    ) {
        tap(hasText(SONG_TITLE) and hasClickAction())
        waitForIdle()
        test()
    }

    /** Where the first chord's diagram itself is drawn, without the lines over it. */
    private fun AppTestScope.drawnDiagram(): Rect = onAllNodes(IS_DIAGRAM, useUnmergedTree = true).fetchSemanticsNodes().first().boundsInRoot
}

private fun String.withoutIsolates() = filterNot { it in "\u2066\u2067\u2068\u2069" }

/** What follows a chord's name in what its diagram says, Persian with a comma of its own. */
private val DIAGRAM_COMMAS = listOf(",", "،")
private val IS_DIAGRAM = SemanticsMatcher("is a diagram of G") { node ->
    node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().any { description -> DIAGRAM_COMMAS.any { description.withoutIsolates().startsWith("G$it") } }
}
private const val SONG_TITLE = "Two Keys"
private val SONG = """
    {title: $SONG_TITLE}
    {artist: Campfire Tests}
    {key: G}
    {start_of_verse}
    [G]Made up words with [C]made up chords and [D]more
    {end_of_verse}
    {transpose: +1}
    {start_of_chorus}
    [G]Made up words with [C]made up chords and [D]more
    {end_of_chorus}
""".trimIndent()
