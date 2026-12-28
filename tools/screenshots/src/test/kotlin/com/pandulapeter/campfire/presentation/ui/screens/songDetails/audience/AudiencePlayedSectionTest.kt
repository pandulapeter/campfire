/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.audience

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play
import com.pandulapeter.campfire.presentation.ui.audience.AudienceTarget
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.JsonPrimitive
import org.koin.mp.KoinPlatform

/** The section a backing plays, told to the audience's screen with the page it is on. */
@OptIn(ExperimentalTestApi::class)
internal class AudiencePlayedSectionTest {

    @Test
    fun `the section the backing plays stands out on the page that follows it until it stops`() = runAppTest(window = TestWindow.DESKTOP, libraryFiles = SONG_FILES) {
        openSong()
        present()
        assertEquals(emptyList(), audienceController.frame.value?.playedSections)
        val metronome = playSong()
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { linePlayed() == lineOf(1) }
        val first = assertNotNull(audienceController.frame.value)
        metronome.beat(beatIndex = 0, accompanimentBar = GRID_BARS)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { linePlayed() == lineOf(2) }
        assertEquals(first.copy(playedSections = emptyList()), audienceController.frame.value?.copy(playedSections = emptyList()), "More than what is played changed.")
        metronome.beat(beatIndex = 0, accompanimentBar = GRID_BARS * (VERSES - 1))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { linePlayed() == lineOf(VERSES) }
        metronome.endAccompaniment()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { audienceController.frame.value?.playedSections?.isEmpty() == true }
        assertTrue(isShown(lineOf(VERSES)))
    }

    @Test
    fun `with the highlight switched off the page follows the backing with nothing standing out`() = runAppTest(
        window = TestWindow.DESKTOP,
        extraPreferences = mapOf("isAudiencePlayedSectionHighlighted" to JsonPrimitive(false)),
        libraryFiles = SONG_FILES,
    ) {
        openSong()
        present()
        val metronome = playSong()
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isShown(lineOf(1)) }
        metronome.beat(beatIndex = 0, accompanimentBar = GRID_BARS * (VERSES - 1))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isShown(lineOf(VERSES)) }
        waitForIdle()
        assertEquals(emptyList(), audienceController.frame.value?.playedSections)
    }

    private val AppTestScope.audienceController get() = viewModel.audienceController

    private fun AppTestScope.openSong() {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
    }

    private fun AppTestScope.present() {
        val projector = AudienceTarget.Screen(id = "1", name = "Projector", size = 1920 to 1080)
        runOnIdle {
            audienceController.onTargetsChanged(listOf(projector, AudienceTarget.NewWindow))
            audienceController.present(projector)
        }
        waitUntil { audienceController.frame.value != null }
        waitForIdle()
    }

    /** Plays the song from its last verse, any bar of which the metronome is then told to have got to. */
    private fun AppTestScope.playSong(): SilentMetronome {
        val verse = onAllNodes(hasContentDescription(string(Res.string.song_details_backing_play)) and hasClickAction()).onLast()
        // A page at a time, as a reader gets there: scrolled to, the page would rest between two.
        while (audienceController.frame.value?.sections?.lastOrNull()?.lines?.firstOrNull()?.text != lineOf(VERSES)) {
            onRoot().performKeyInput { pressKey(Key.DirectionDown) }
            waitForIdle()
        }
        verse.performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        return metronome
    }

    private fun AppTestScope.linePlayed() = audienceController.frame.value?.let { frame -> frame.playedSections.singleOrNull()?.let { frame.sections[it].lines.first().text } }

    private fun AppTestScope.isShown(line: String) = audienceController.frame.value?.sections.orEmpty().any { section -> section.lines.any { it.text == line } }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire played section test"
        const val INTRO = "Ember chart"
        const val VERSES = 10
        const val GRID_BARS = 4

        fun lineOf(verse: Int) = "Boats on river number $verse"

        private val VERSE_TEXT = (1..VERSES).joinToString("\n\n") { verse ->
            """
            {start_of_verse}
            {x_campfire_over: $INTRO}
            [G]Boats [C]on river number $verse
            [D]Boats [G]by mill number $verse
            {end_of_verse}
            """.trimIndent()
        }
        val SONG_FILES = mapOf(
            "songs/campfire_tests-played_section.cho" to (
                "{title: $TITLE}\n{artist: Campfire Tests}\n{key: G}\n{tempo: 120}\n\n" +
                    "{start_of_grid: label=\"$INTRO\"}\n{x_campfire_hidden}\n| G . . . | C . . . | D . . . | G . . . |\n{end_of_grid}\n\n" + VERSE_TEXT + "\n"
                ).encodeToByteArray(),
        )
    }
}
