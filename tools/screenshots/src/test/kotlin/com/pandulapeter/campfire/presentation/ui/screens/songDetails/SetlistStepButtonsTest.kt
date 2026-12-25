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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.chord_names_title
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play_from_start
import com.pandulapeter.campfire.presentation.resources.song_details_next_song
import com.pandulapeter.campfire.presentation.resources.song_details_step_again
import com.pandulapeter.campfire.presentation.resources.song_details_up_next
import com.pandulapeter.campfire.screenshots.APP_LANGUAGES
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.isWhole
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.screenshots.textLayout
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import org.koin.mp.KoinPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The step buttons of a setlist stand still as its songs change, whatever each has beside them, so that a press too many
 * in the place of the one that stepped on to a song never presses something else, its backing's play above all.
 */
@OptIn(ExperimentalTestApi::class)
internal class SetlistStepButtonsTest {

    @Test
    fun `in pages a press too many after stepping on to a song with a backing starts nothing`() = assertPressTooManyStartsNothing(SongLayout.PAGES, PageTurn.PAGE)

    @Test
    fun `turned by column a press too many after stepping on to a song with a backing starts nothing`() = assertPressTooManyStartsNothing(SongLayout.PAGES, PageTurn.COLUMN)

    @Test
    fun `in one column a press too many after stepping on to a song with a backing starts nothing`() = assertPressTooManyStartsNothing(SongLayout.CONTINUOUS, PageTurn.PAGE)

    @Test
    fun `stepping on from a backing that plays leaves the next button where it was`() = runSetlistTest(SongLayout.CONTINUOUS, PageTurn.PAGE) { metronome ->
        tap(hasText(PLAYED, substring = true) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        val next = centerOfNext()
        tap(playButton())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Playing }
        waitForIdle()
        assertEquals(next, centerOfNext(), "The backing's stop moved the next button.")
        repeat(2) { press(next) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
        assertTrue(isShown(LAST), "The setlist did not step on to its last song.")
    }

    @Test
    fun `the next song is named whole before the press that steps on to it`() = runSetlistTest(SongLayout.PAGES, PageTurn.PAGE, isDockFull = true) {
        tap(hasText(SUNG, substring = true) and hasClickAction())
        waitForIdle()
        press(centerOfNext())
        val prompt = onNode(hasText(text(Res.string.song_details_up_next, PLAYED)), useUnmergedTree = true).fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        assertEquals(true, prompt.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts))
        assertFalse(layouts.single().isLineEllipsized(0), "The next song's name was cut short.")
        onNode(hasText(string(Res.string.song_details_step_again)), useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `the press that steps on is asked for whole in every language`() = APP_LANGUAGES.forEach { language ->
        runSetlistTest(SongLayout.PAGES, PageTurn.PAGE, appearance = TestAppearance(language = language)) {
            tap(hasText(SUNG, substring = true) and hasClickAction())
            waitForIdle()
            press(centerOfNext())
            val hint = string(Res.string.song_details_step_again)
            assertTrue(textLayout(hasText(hint)).isWhole, "${language.id}: \"$hint\" is cut short.")
        }
    }

    @Test
    fun `stepping on to a song with a capo asks nothing which opening it does`() = runSetlistTest(
        songLayout = SongLayout.PAGES,
        pageTurn = PageTurn.PAGE,
        extraPreferences = mapOf("isChordNamesChosen" to JsonPrimitive(false)),
    ) {
        val question = hasText(string(Res.string.chord_names_title)) and hasAnyAncestor(isDialog())
        tap(hasText(PLAYED, substring = true) and hasClickAction())
        waitForIdle()
        val next = centerOfNext()
        repeat(2) { press(next) }
        assertTrue(isShown(LAST), "The setlist did not step on to the song with a capo.")
        mainClock.advanceTimeBy(ASKING_MILLIS)
        waitForIdle()
        assertTrue(onAllNodes(question).fetchSemanticsNodes().isEmpty(), "The question about the capo came up between two songs.")
        pressBack()
        waitForIdle()
        tap(hasText(LAST, substring = true) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(question).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun assertPressTooManyStartsNothing(songLayout: SongLayout, pageTurn: PageTurn) = runSetlistTest(songLayout, pageTurn) { metronome ->
        tap(hasText(SUNG, substring = true) and hasClickAction())
        waitForIdle()
        val next = centerOfNext()
        press(next)
        onNode(hasText(string(Res.string.song_details_step_again), substring = true)).assertExists("The first press did not say what comes next.")
        press(next)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        assertTrue(isShown(PLAYED), "The second press did not step on to the next song.")
        press(next)
        assertEquals(0, metronome.starts, "The press after the one that stepped on started the backing.")
    }

    private fun runSetlistTest(
        songLayout: SongLayout,
        pageTurn: PageTurn,
        isDockFull: Boolean = false,
        extraPreferences: Map<String, JsonElement> = emptyMap(),
        appearance: TestAppearance = TestAppearance(),
        test: AppTestScope.(SilentMetronome) -> Unit,
    ) = runAppTest(
        songLayout = songLayout,
        pageTurn = pageTurn,
        appearance = appearance,
        extraPreferences = extraPreferences + mapOf("areChordDiagramsEnabled" to JsonPrimitive(isDockFull), "areScaleSuggestionsEnabled" to JsonPrimitive(isDockFull)),
        libraryFiles = mapOf(
            "songs/$SUNG_FILE" to "{title: $SUNG}\n{artist: Nobody}\n\nWords [G]alone\n".encodeToByteArray(),
            "songs/$PLAYED_FILE" to "{title: $PLAYED}\n{artist: Nobody}\n\n{start_of_grid}\n| G . . . | C . . . |\n{end_of_grid}\n".encodeToByteArray(),
            "songs/$LAST_FILE" to "{title: $LAST}\n{artist: Nobody}\n{capo: 2}\n\nWords [G]alone\n".encodeToByteArray(),
            "setlists/friday.setlist.json" to
                """{"title": "Friday", "songs": [{"file": "$SUNG_FILE"}, {"file": "$PLAYED_FILE"}, {"file": "$LAST_FILE"}]}""".encodeToByteArray(),
        ),
    ) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(SUNG, substring = true)).fetchSemanticsNodes().isNotEmpty() }
        test(KoinPlatform.getKoin().get<Metronome>() as SilentMetronome)
    }

    private fun AppTestScope.press(point: Offset) {
        onRoot().performTouchInput { click(point) }
        waitForIdle()
    }

    /** The middle of the floating button that steps on to the next song, over the pager bar's, which says the same. */
    private fun AppTestScope.centerOfNext() = onAllNodes(hasContentDescription(string(Res.string.song_details_next_song)) and hasClickAction())
        .fetchSemanticsNodes().minBy { it.boundsInRoot.top }.boundsInRoot.center

    private fun AppTestScope.isShown(title: String): Boolean {
        val window = onRoot().fetchSemanticsNode().boundsInRoot
        return onAllNodes(hasText(title, substring = true), useUnmergedTree = true).fetchSemanticsNodes().any {
            !it.boundsInRoot.isEmpty && it.boundsInRoot.left >= window.left && it.boundsInRoot.right <= window.right
        }
    }

    private fun AppTestScope.playButton() = hasContentDescription(string(Res.string.song_details_backing_play_from_start)) and hasClickAction()

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L

        /** Longer than the question waits for the screen and the pager to be quiet. */
        const val ASKING_MILLIS = 5_000L
        const val SUNG = "Campfire sung alone"
        const val PLAYED = "Campfire played along"
        const val LAST = "Campfire sung last"
        const val SUNG_FILE = "nobody-campfire_sung_alone.cho"
        const val PLAYED_FILE = "nobody-campfire_played_along.cho"
        const val LAST_FILE = "nobody-campfire_sung_last.cho"
    }
}
