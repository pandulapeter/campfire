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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.pressKey
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.song_details_auto_scroll_play
import com.pandulapeter.campfire.presentation.resources.song_details_auto_scroll_taken_by_backing
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play
import com.pandulapeter.campfire.presentation.resources.song_details_backing_resume
import com.pandulapeter.campfire.presentation.resources.song_details_backing_stop
import com.pandulapeter.campfire.presentation.resources.song_details_draw
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.jetbrains.compose.resources.StringResource
import org.koin.mp.KoinPlatform
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A song's backing played from a later section, and the page following it: the section's play chip starts the engine at
 * that section's first bar, the page goes to the grid line heard when it is out of view (the pages turned, the column
 * scrolled), and the column's scrolling by itself is taken away while the backing plays and given back once it ends. The
 * song plays once: at the end of its last bar the backing stops by itself, the page left where it was.
 */
@OptIn(ExperimentalTestApi::class)
internal class SongBackingFollowTest {

    @Test
    fun `a later section’s play chip starts there and the pages follow the line heard`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openSong()
        val metronome = playOutro()
        metronome.beat(beatIndex = 0, accompanimentBar = OUTRO_FIRST_BAR)
        waitForIdle()
        playIntro()
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isShown(INTRO) && !isShown(OUTRO) }
        metronome.beat(beatIndex = 0, accompanimentBar = OUTRO_FIRST_BAR)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isShown(OUTRO) && !isShown(INTRO) }
    }

    @Test
    fun `a song’s backing reaching its end stops by itself and the page stays where it was`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openSong()
        val metronome = playOutro()
        assertTrue((metronome.playback.value as MetronomePlayback.Playing).pattern.accompaniment!!.isPlayedOnce, "The song was looped.")
        metronome.beat(beatIndex = 0, accompanimentBar = OUTRO_FIRST_BAR)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(stopButton()).fetchSemanticsNodes().isNotEmpty() }
        metronome.endAccompaniment()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(stopButton()).fetchSemanticsNodes().isEmpty() }
        assertTrue(metronome.playback.value !is MetronomePlayback.Playing, "The click outlived the song's backing.")
        assertTrue(isShown(OUTRO) && !isShown(INTRO), "The page went back to the song's start.")
        assertEquals(2, onAllNodes(playButton()).fetchSemanticsNodes().size, "A section's chip did not show play again.")
    }

    @Test
    fun `in one column the line heard is scrolled to and scrolling by itself waits for the backing to stop`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        songLayout = SongLayout.CONTINUOUS,
    ) {
        openSong()
        onNode(autoScrollButton(Res.string.song_details_auto_scroll_play)).assertExists("The column offered no scrolling by itself.")
        val metronome = playOutro()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(autoScrollButton(Res.string.song_details_auto_scroll_taken_by_backing) and isDisabled()).fetchSemanticsNodes().isNotEmpty()
        }
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isShown(INTRO) && !isShown(OUTRO) }
        metronome.beat(beatIndex = 0, accompanimentBar = OUTRO_FIRST_BAR)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isShown(OUTRO) && !isShown(INTRO) }
        // Moved back to the song's start, so that the column has something left to scroll once the backing has ended.
        playIntro()
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isShown(INTRO) && !isShown(OUTRO) }
        metronome.endAccompaniment()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(autoScrollButton(Res.string.song_details_auto_scroll_play) and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `drawing on the song pauses its backing with the page still under the pen and it resumes once drawing ends`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openSong()
        playOutro()
        playIntro()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isShown(INTRO) }
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.song_details_draw)) and hasAnyAncestor(isPopup()))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
        repeat(5) {
            mainClock.advanceTimeBy(300)
            waitForIdle()
        }
        assertTrue(isShown(INTRO), "The page moved while it was drawn on.")
        onNode(hasContentDescription(string(Res.string.song_details_backing_resume))).assertDoesNotExist()
        tap(hasContentDescription(string(Res.string.close)))
        waitForIdle()
        assertTrue(isShown(INTRO), "The page left the place the backing paused at.")
        tap(hasContentDescription(string(Res.string.song_details_backing_resume)))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Playing }
    }

    @Test
    fun `the fullscreen mode takes the line heard to its new place in one move`() = assertOneMoveIntoFullscreenAndBack()

    @Test
    fun `turned by column the fullscreen mode takes the line heard to its new place in one move`() = assertOneMoveIntoFullscreenAndBack(pageTurn = PageTurn.COLUMN)

    @Test
    fun `turned by column from the right the fullscreen mode takes the line heard to its new place in one move`() =
        assertOneMoveIntoFullscreenAndBack(pageTurn = PageTurn.COLUMN, song = SONG.replace("{key: G}", "{key: G}\n{meta: language he}").replace("Every lantern", "כל פנס").replace("Paper boats on the", "סירות נייר על"))

    @Test
    fun `in one column the fullscreen mode takes the line heard to its new place in one move`() = assertOneMoveIntoFullscreenAndBack(songLayout = SongLayout.CONTINUOUS)

    private fun assertOneMoveIntoFullscreenAndBack(songLayout: SongLayout = SongLayout.PAGES, pageTurn: PageTurn = PageTurn.PAGE, song: String = SONG) = runAppTest(
        window = TestWindow.DESKTOP,
        libraryFiles = mapOf(SONG_PATH to song.encodeToByteArray()),
        songLayout = songLayout,
        pageTurn = pageTurn,
    ) {
        openSong()
        val metronome = playOutro()
        metronome.beat(beatIndex = 0, accompanimentBar = OUTRO_FIRST_BAR)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isShown(OUTRO) }
        repeat(2) {
            val places = placesWhileTogglingFullscreen()
            assertTrue(isShown(OUTRO), "The line heard was left off the screen.")
            listOf(places.map { it.x }, places.map { it.y }).forEach { along ->
                val travelled = along.zipWithNext { from, to -> abs(to - from) }.sum()
                // The bars, the dock's panel the widest, move the page before it is laid out anew, so as much may be gone back on.
                assertTrue(travelled <= abs(along.last() - along.first()) + BARS_SIZE, "The line heard went back and forth: $along")
            }
        }
    }

    /** Where the outro's heading is on each frame from the F key until everything rests. */
    private fun AppTestScope.placesWhileTogglingFullscreen(): List<Offset> {
        fun place() = onAllNodes(hasText(OUTRO)).fetchSemanticsNodes().first().positionInRoot
        val places = mutableListOf(place())
        mainClock.autoAdvance = false
        onRoot().performKeyInput { pressKey(Key.F) }
        repeat(FRAMES_TO_REST) {
            mainClock.advanceTimeByFrame()
            places += place()
        }
        mainClock.autoAdvance = true
        waitForIdle()
        return places + place()
    }

    private fun AppTestScope.openSong() {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(playButton()).fetchSemanticsNodes().size >= 2 }
    }

    /** Scrolls to the outro's play chip, far below the intro's, and presses it, answering the engine once it plays. */
    private fun AppTestScope.playOutro(): SilentMetronome {
        val outro = onAllNodes(playButton())[1]
        outro.performScrollTo()
        waitForIdle()
        outro.performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        val accompaniment = (metronome.playback.value as MetronomePlayback.Playing).pattern.accompaniment!!
        assertEquals(OUTRO_FIRST_BAR, accompaniment.startBar, "The outro's play chip did not start the backing at the outro.")
        assertEquals(OUTRO_FIRST_BAR + 2, accompaniment.bars, "The whole song was not the loop.")
        return metronome
    }

    /** Scrolls to the intro's play chip, the only one left once the outro's plays, and presses it. */
    private fun AppTestScope.playIntro() {
        val intro = onAllNodes(playButton())[0]
        intro.performScrollTo()
        waitForIdle()
        intro.performClick()
        waitForIdle()
    }

    /** Whether the heading [label] is within the window, where the reader sees it. */
    private fun AppTestScope.isShown(label: String): Boolean {
        val window = onAllNodes(isRoot()).onFirst().fetchSemanticsNode().boundsInRoot
        val bounds = onAllNodes(hasText(label)).fetchSemanticsNodes().firstOrNull()?.boundsInRoot ?: return false
        // A node scrolled out of the window is clipped to nothing.
        return !bounds.isEmpty && bounds.top >= window.top && bounds.bottom <= window.bottom
    }

    private fun AppTestScope.stopButton() = hasContentDescription(string(Res.string.song_details_backing_stop)) and hasClickAction()

    private fun AppTestScope.playButton() = hasContentDescription(string(Res.string.song_details_backing_play)) and hasClickAction()

    private fun AppTestScope.autoScrollButton(description: StringResource) =
        hasContentDescription(string(description)) and hasClickAction()

    private fun isEnabled() = SemanticsMatcher("is enabled") { SemanticsProperties.Disabled !in it.config }

    private fun isDisabled() = SemanticsMatcher("is disabled") { SemanticsProperties.Disabled in it.config }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val FRAMES_TO_REST = 150
        const val BARS_SIZE = 170f
        const val TITLE = "Campfire song backing follow test"
        const val SONG_PATH = "songs/campfire_tests-song_backing_follow.cho"
        const val INTRO = "Lantern intro"
        const val OUTRO = "Lantern outro"
        const val OUTRO_FIRST_BAR = 2

        private val VERSES = (1..12).joinToString("\n\n") { verse ->
            """
            {start_of_verse}
            [G]Paper boats on the [C]river number $verse
            [D]drifting past the [G]old mill wheel
            [Em]Every lantern [C]keeps a little ember
            [D]glowing where the [G]shadows kneel
            {end_of_verse}
            """.trimIndent()
        }
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {key: G}

            {start_of_grid: label="$INTRO"}
            | G . . . | C . . . |
            {end_of_grid}

        """.trimIndent() + "\n" + VERSES + "\n\n" + """
            {start_of_grid: label="$OUTRO"}
            | D . . . | G . . . |
            {end_of_grid}
        """.trimIndent() + "\n"
    }
}
