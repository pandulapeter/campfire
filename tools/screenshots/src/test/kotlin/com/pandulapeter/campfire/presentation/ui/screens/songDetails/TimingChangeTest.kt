/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.import_files
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play
import com.pandulapeter.campfire.presentation.resources.song_details_timing_pick
import com.pandulapeter.campfire.presentation.resources.songs_new_song
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.opensTempoSheet
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.koin.mp.KoinPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A later `{tempo}` and `{time}` are a line where they stand: a song that fits the screen with one is read whole, with
 * nothing to step, and the metronome button after each line, the opening's included, sets the dock's tempo to it. The
 * first line played on the screen decides until then, and the backing while it is heard.
 */
@OptIn(ExperimentalTestApi::class)
internal class TimingChangeTest {

    @Test
    fun `a short song that changes its time is read whole with its change in place`() = runAppTest(
        window = TestWindow(width = 800.dp, height = 600.dp),
        songs = listOf(SONG_FILE),
    ) {
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText(SONG_TITLE))
        tap(hasText(SONG_TITLE) and hasClickAction())
        // The line's description wraps the signature in a direction isolate, so it is found by the signature alone.
        val change = hasContentDescription("3/4", substring = true)
        waitUntil(timeoutMillis = OPEN_TIMEOUT_MILLIS) { onAllNodes(change, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        val chorus = hasText(CHORUS_LINE, substring = true) or hasContentDescription(CHORUS_LINE, substring = true)
        assertTrue(onAllNodes(chorus, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty(), "The chorus under the change is not on the screen.")
        val steps = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo), useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue(steps.isEmpty(), "A song that fits the screen with a change of time is stepped through.")
        // The opening's line and the change's, in the song's order, each with its button.
        val picks = onAllNodes(hasContentDescription(string(Res.string.song_details_timing_pick)) and hasClickAction())
        assertEquals(2, picks.fetchSemanticsNodes().size)
        picks[1].performClick()
        waitUntil(timeoutMillis = OPEN_TIMEOUT_MILLIS) { "140" in tempoChipText() }
        picks[0].performClick()
        waitUntil(timeoutMillis = OPEN_TIMEOUT_MILLIS) { "100" in tempoChipText() }
    }

    @Test
    fun `a song opens in its intro's time and its lines follow the backing heard, with nothing to pick meanwhile`() = runAppTest(
        window = TestWindow(width = 800.dp, height = 600.dp),
        libraryFiles = mapOf("songs/$INTRO_SONG_FILE" to INTRO_SONG.encodeToByteArray()),
    ) {
        tap(hasText(INTRO_SONG_TITLE) and hasClickAction())
        waitUntil(timeoutMillis = OPEN_TIMEOUT_MILLIS) { onAllNodes(timingPick()).fetchSemanticsNodes().size == 2 }
        waitUntil(timeoutMillis = OPEN_TIMEOUT_MILLIS) { "140" in tempoChipText() }
        onAllNodes(hasContentDescription(string(Res.string.song_details_backing_play)) and hasClickAction())[0].performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = OPEN_TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        metronome.beat(beatIndex = 0, accompanimentBar = 2)
        waitUntil(timeoutMillis = OPEN_TIMEOUT_MILLIS) { "90" in tempoChipText() }
        onAllNodes(timingPick())[0].assertIsNotEnabled()
        metronome.beat(beatIndex = 0, accompanimentBar = 1)
        waitUntil(timeoutMillis = OPEN_TIMEOUT_MILLIS) { "140" in tempoChipText() }
        metronome.endAccompaniment()
        waitUntil(timeoutMillis = OPEN_TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
        waitForIdle()
        onAllNodes(timingPick())[1].assertIsEnabled().performClick()
        waitUntil(timeoutMillis = OPEN_TIMEOUT_MILLIS) { "90" in tempoChipText() }
    }

    @Test
    fun `an import's preview shows the changes of time with no button to play them by`() = runAppTest(
        pickedFiles = listOf(ImportedFile(name = "new.cho", bytes = INTRO_SONG.encodeToByteArray())),
    ) {
        onNodeWithContentDescription(string(Res.string.songs_new_song)).performClick()
        onNode(hasText(string(Res.string.import_files)) and hasAnyAncestor(isPopup())).performClick()
        val change = hasContentDescription("5/4", substring = true)
        waitUntil(timeoutMillis = OPEN_TIMEOUT_MILLIS) { onAllNodes(change, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        onAllNodes(timingPick()).assertCountEquals(0)
    }

    private fun AppTestScope.timingPick() = hasContentDescription(string(Res.string.song_details_timing_pick)) and hasClickAction()

    /** Everything the dock's tempo chip says. */
    private fun AppTestScope.tempoChipText() = onNode(opensTempoSheet()).fetchSemanticsNode().config.let { config ->
        config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString { it.text } +
            config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString()
    }
}

private const val SONG_TITLE = "A Change of Time"
private const val SONG_FILE = "campfire_tests-a_change_of_time.cho"
private const val CHORUS_LINE = "Waltzing back to"
private const val OPEN_TIMEOUT_MILLIS = 10_000L
private const val INTRO_SONG_TITLE = "An Intro in Five"
private const val INTRO_SONG_FILE = "campfire_tests-an_intro_in_five.cho"
private val INTRO_SONG = """
    {title: $INTRO_SONG_TITLE}
    {artist: Campfire Tests}
    {key: G}
    {tempo: 100}
    {time: 4/4}

    {start_of_intro}
    {tempo: 140}
    {time: 5/4}
    {start_of_grid}
    | G . . . . | C . . . . |
    {end_of_grid}
    {tempo: 90}
    {time: 4/4}
    {start_of_grid}
    | D . . . | G . . . |
    {end_of_grid}
    {end_of_intro}

    {start_of_verse}
    [G]Four in the bar for [C]all of the verse
    [D]Longer by far than the [G]intro
    {end_of_verse}
""".trimIndent() + "\n"
