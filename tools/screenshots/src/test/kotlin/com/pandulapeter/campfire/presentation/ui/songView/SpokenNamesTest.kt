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

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_section_times
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.song_details_attachment_missing
import com.pandulapeter.campfire.presentation.resources.song_details_attachments_missing
import com.pandulapeter.campfire.presentation.resources.song_details_section_collapse
import com.pandulapeter.campfire.presentation.resources.song_details_tab_collapse
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * What a screen reader says of the names on a song's page and in its editor that a mark stands beside: a description
 * merged into a button or a heading is read in place of its texts on the web, which leaves the name unsaid, and beside them
 * elsewhere.
 */
@OptIn(ExperimentalTestApi::class)
internal class SpokenNamesTest {

    @Test
    fun `the names on a song’s page are read with the marks beside them`() = runNamesTest {
        listOf(
            listOf(INTRO, string(Res.string.song_details_section_collapse)),
            listOf(VERSE, string(Res.string.song_details_section_collapse)),
            listOf("Tab", string(Res.string.song_details_tab_collapse)),
            listOf(TITLE, string(Res.string.song_details_attachments_missing)),
            listOf(string(Res.string.song_details_attachment_missing), ATTACHMENT),
        ).forEach { texts -> onNode(texts.map { hasText(it) }.reduce(SemanticsMatcher::and) and hasClickAction()).assertExists() }
        assertEquals(emptyList(), namesLeftUnsaid(), "Named by a description alone.")
    }

    @Test
    fun `a section’s heading in the editor is read with the times it plays`() = runNamesTest {
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        onNode(hasText(INTRO) and hasText(string(Res.string.backing_section_times) + ", 2") and isHeading()).assertExists()
        assertEquals(emptyList(), onAllNodes(isHeading()).fetchSemanticsNodes().filter { SemanticsProperties.ContentDescription in it.config }.map(::textsOf))
    }

    /** The texts of the buttons read by a description that does not repeat them. */
    private fun AppTestScope.namesLeftUnsaid() = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick)).fetchSemanticsNodes()
        .filter { node ->
            val description = node.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }.joinToString()
            description.isNotEmpty() && textsOf(node).any { it !in description }
        }
        .map(::textsOf)

    private fun textsOf(node: SemanticsNode) = node.config.getOrElse(SemanticsProperties.Text) { emptyList() }.map { it.text }

    private fun isHeading() = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    /** The song opened in a window with room for its links beside the title. */
    private fun runNamesTest(test: AppTestScope.() -> Unit) = runAppTest(
        window = TestWindow(width = 1400.dp, height = 1600.dp),
        libraryFiles = mapOf("songs/campfire_tests-spoken_names.cho" to SONG.encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        test()
    }
}

private const val TITLE = "Spoken Names"
private const val ATTACHMENT = "Rehearsal"
private const val INTRO = "Intro"
private const val VERSE = "Verse 1"

private const val SONG = """{title: $TITLE}
{artist: Campfire Tests}
{key: Em}
{capo: 2}
{meta: attachment campfire_tests-spoken_names.mp3 $ATTACHMENT}

{start_of_grid: label="$INTRO"}
|: G . . . | C . . . | D . . . | G . . . :|
{end_of_grid}

{start_of_verse: $VERSE}
[G]Lanterns along the [C]harbour wall
{start_of_tab}
e|---0---|
B|---1---|
{end_of_tab}
{end_of_verse}
"""
