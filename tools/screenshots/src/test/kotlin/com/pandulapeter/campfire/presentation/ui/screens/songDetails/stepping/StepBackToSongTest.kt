/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.localization.isolatedLeftToRight
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.audience_screen
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play
import com.pandulapeter.campfire.presentation.resources.song_details_song_position
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.ui.audience.AudienceTarget
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.HOME_ON_THE_RANGE
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.demoSongText
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import org.koin.mp.KoinPlatform

/**
 * A step back from the top of a setlist's song to the end of the one before it, or on to the top of the next one. What the
 * two songs' docks hold is seldom as tall, or as wide, so the song stepped into is laid out anew as it comes in, after it was
 * put at that end, and the reader is to be there until they move, whatever else lays it out or moves it.
 */
@OptIn(ExperimentalTestApi::class)
internal class StepBackToSongTest {

    @Test
    fun `a step back to a song with chords from one without shows its end`() = assertStepsBackToEnd(hasFirstChords = true)

    @Test
    fun `a step back to a song without chords from one with them shows its end`() = assertStepsBackToEnd(hasFirstChords = false)

    @Test
    fun `a step back through a setlist opened at its last song shows the end of every song before it`() {
        val songs = listOf(demoSongText(HOME_ON_THE_RANGE), WORDS_ALONE, demoSongText(HOUSE_OF_THE_RISING_SUN), WORDS_ALONE)
        val misses = mutableListOf<String>()
        for ((window, layout) in waysToRead(count = 3)) {
            val (songLayout, pageTurn) = layout
            runSetlistTest(songs = songs.mapIndexed { index, song -> song + "\n{start_of_verse}\n$LAST_LINE of $index\n{end_of_verse}\n" }, window, pageTurn, songLayout, opened = songs.lastIndex) {
                for (index in songs.lastIndex - 1 downTo 0) {
                    val position = string(Res.string.song_details_song_position, index + 1, songs.size).isolatedLeftToRight()
                    var presses = 0
                    while (onAllNodes(hasText(position), useUnmergedTree = true).fetchSemanticsNodes().isEmpty() && presses++ < MAX_STEPS) {
                        onRoot().performKeyInput { pressKey(Key.PageUp) }
                        rest()
                    }
                    if (!isInView("$LAST_LINE of $index")) misses += "song $index in ${window.width} x ${window.height}, $songLayout by $pageTurn"
                }
            }
        }
        assertTrue(misses.isEmpty(), "The end of ${misses.size} songs is not shown: ${misses.joinToString("; ")}.")
    }

    @Test
    fun `a step back pressed as the songs still turn shows the end of the one before`() {
        for ((window, pageTurn) in listOf(TestWindow.PHONE_ON_ITS_SIDE to PageTurn.PAGE, TestWindow.DESKTOP to PageTurn.COLUMN)) runSetlistTest(window, pageTurn, hasFirstChords = true) {
            for (delay in listOf(150L, 250L, 400L)) {
                goToEnd()
                mainClock.autoAdvance = false
                flickOn()
                mainClock.advanceTimeBy(delay)
                onRoot().performKeyInput { pressKey(Key.PageUp) }
                mainClock.autoAdvance = true
                rest()
                assertTrue(isInView(LAST_LINE), "The end of the song is not shown $delay ms after the flick in ${window.width} x ${window.height}, turned by $pageTurn.")
            }
        }
    }

    @Test
    fun `a song stepped on into is read from its top, wherever it was left`() = runSetlistTest(
        songs = listOf("{title: x}\n\n$NEXT_SONG\n", longSong(hasChords = true)),
        window = TestWindow.PHONE,
        pageTurn = PageTurn.PAGE,
        opened = 1,
    ) {
        press(Key.PageDown)
        assertFalse(isInView(FIRST_LINE), "The song did not move from its top.")
        onRoot().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.DirectionLeft) } }
        rest()
        stepOnFromShortSong()
        assertTrue(isInView(FIRST_LINE), "The song stepped on into is not read from its top.")
    }

    @Test
    fun `the end stepped back to stays in view as the window is turned and the text grows, until the reader moves from it`() {
        for (songLayout in SongLayout.entries) runSetlistTest(TestWindow.PHONE, PageTurn.PAGE, hasFirstChords = true, songLayout) {
            stepBackToEnd()
            val changes = listOf<AppTestScope.() -> Unit>(
                { resizeWindow(TestWindow.PHONE.height, TestWindow.PHONE.width) },
                { viewModel.fontScaleController.setFontScale(1.4f) },
                { resizeWindow(TestWindow.PHONE.width, TestWindow.PHONE.height) },
            )
            for ((index, change) in changes.withIndex()) {
                runOnIdle { change() }
                rest()
                assertTrue(isInView(LAST_LINE), "The end of the song is gone after change $index, $songLayout.")
            }
            repeat(MOVES_FROM_END) { press(Key.PageUp) }
            val reading = versesInView().first()
            assertFalse(isInView(LAST_LINE), "Page Up did not leave the end of the song.")
            runOnIdle { resizeWindow(TestWindow.PHONE.width, TestWindow.PHONE.height + 80.dp) }
            rest()
            assertFalse(isInView(LAST_LINE), "The song went back to the end the reader had left, $songLayout.")
            assertTrue(reading in versesInView(), "The reader's $reading is gone from view, $songLayout.")
        }
    }

    @Test
    fun `a song stepped back to that is seen whole is read from its top once it no longer fits`() {
        for ((songLayout, pageTurn) in LAYOUTS) runSetlistTest(
            songs = listOf("{title: x}\n\n${verses(hasChords = false, count = if (songLayout == SongLayout.CONTINUOUS) 2 else 3)}$LAST_LINE\n", "{title: x}\n\n$NEXT_SONG\n[C]with [G]chords\n"),
            window = if (pageTurn == PageTurn.COLUMN) TestWindow.TABLET else TestWindow.PHONE,
            pageTurn = pageTurn,
            songLayout = songLayout,
        ) {
            stepBackToEnd()
            assertTrue(isInView(FIRST_LINE) && isInView(LAST_LINE), "The song does not fit, $songLayout by $pageTurn.")
            repeat(2) {
                runOnIdle { if (pageTurn == PageTurn.COLUMN) resizeWindow(360.dp, 360.dp) else viewModel.fontScaleController.setFontScale(1.8f) }
                rest()
                assertTrue(isInView(FIRST_LINE), "The song seen from its top is read on from elsewhere once it is longer, $songLayout by $pageTurn.")
                assertFalse(isInView(LAST_LINE), "The song still fits, $songLayout by $pageTurn.")
                runOnIdle { if (pageTurn == PageTurn.COLUMN) resizeWindow(TestWindow.TABLET.width, TestWindow.TABLET.height) else viewModel.fontScaleController.setFontScale(1f) }
                rest()
            }
        }
    }

    @Test
    fun `a song stepped back to that scrolls keeps its end through a layout it fits in`() {
        for ((songLayout, pageTurn) in LAYOUTS) runSetlistTest(
            songs = listOf("{title: x}\n\n${verses(hasChords = false, count = 6)}$LAST_LINE\n", "{title: x}\n\n$NEXT_SONG\n[C]with [G]chords\n"),
            window = TestWindow.PHONE,
            pageTurn = pageTurn,
            songLayout = songLayout,
        ) {
            stepBackToEnd()
            repeat(2) {
                assertTrue(isInView(LAST_LINE), "The end of the song is not shown, $songLayout by $pageTurn.")
                assertFalse(isInView(FIRST_LINE), "The song fits the smaller window, $songLayout by $pageTurn.")
                runOnIdle { resizeWindow(TestWindow.TABLET.width, TestWindow.TABLET.height) }
                rest()
                assertTrue(isInView(FIRST_LINE) && isInView(LAST_LINE), "The song does not fit the larger window, $songLayout by $pageTurn.")
                runOnIdle { resizeWindow(TestWindow.PHONE.width, TestWindow.PHONE.height) }
                rest()
            }
        }
    }

    @Test
    fun `a drag there is no way on for leaves the reader at the end stepped back to, also where the text grows under the finger`() {
        for (isGrowingUnderFinger in listOf(false, true)) runSetlistTest(TestWindow.PHONE, PageTurn.PAGE, hasFirstChords = true, SongLayout.CONTINUOUS) {
            stepBackToEnd()
            fun grow() = runOnIdle { viewModel.fontScaleController.setFontScale(1.4f) }
            onRoot().performTouchInput {
                down(center)
                repeat(5) { moveBy(Offset(0f, -20f)) }
            }
            if (isGrowingUnderFinger) {
                grow()
                rest()
            }
            onRoot().performTouchInput { up() }
            rest()
            if (!isGrowingUnderFinger) {
                grow()
                rest()
            }
            assertTrue(isInView(LAST_LINE), "The end of the song is gone, the text grown ${if (isGrowingUnderFinger) "under" else "after"} the finger.")
        }
    }

    @Test
    fun `a song stepped on into that scrolls by itself is not taken back to its top by a new viewport`() = runSetlistTest(
        songs = listOf("{title: x}\n\n$NEXT_SONG\n", longSong(hasChords = true)),
        window = TestWindow.PHONE,
        pageTurn = PageTurn.PAGE,
        songLayout = SongLayout.CONTINUOUS,
        extraPreferences = mapOf("isAutoScrollLeadInEnabled" to JsonPrimitive(false)),
    ) {
        stepOnFromShortSong()
        assertTrue(isInView(FIRST_LINE), "The next song is not read from its top.")
        mainClock.autoAdvance = false
        try {
            onRoot().performKeyInput { pressKey(Key.Spacebar) }
            repeat(MAX_STEPS) { if (isInView(FIRST_LINE)) mainClock.advanceTimeBy(REST_MILLIS) }
            assertFalse(isInView(FIRST_LINE), "The song did not scroll by itself.")
            resizeWindow(TestWindow.PHONE.width, TestWindow.PHONE.height - 80.dp)
            mainClock.advanceTimeBy(REST_MILLIS)
            assertFalse(isInView(FIRST_LINE), "The song scrolling by itself was taken back to its top.")
        } finally {
            onRoot().performKeyInput { pressKey(Key.Spacebar) }
            mainClock.advanceTimeByFrame()
            mainClock.autoAdvance = true
        }
    }

    @Test
    fun `a backing played from the end stepped back to turns the page to the line heard, and a new viewport leaves it there`() = runSetlistTest(
        songs = listOf(gridOf("Lantern intro") + verses(hasChords = true) + gridOf(LAST_LINE).substringAfter("{key: G}\n"), "{title: x}\n\n$NEXT_SONG\n"),
        window = TestWindow.PHONE,
        pageTurn = PageTurn.PAGE,
    ) {
        stepBackToEnd()
        onAllNodes(hasContentDescription(string(Res.string.song_details_backing_play)) and hasClickAction()).onLast().performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        rest()
        assertTrue(isInView("Lantern intro"), "The page did not turn to the line heard.")
        runOnIdle { resizeWindow(TestWindow.PHONE.width, TestWindow.PHONE.height - 80.dp) }
        rest()
        assertTrue(isInView("Lantern intro"), "The page went back to the end from the line heard.")
        metronome.endAccompaniment()
        rest()
    }

    @Test
    fun `a section unfolded at the end stepped back to keeps its header where it was tapped`() = runSetlistTest(
        songs = listOf("{title: x}\n\n" + verses(hasChords = true) + "{start_of_verse: $LAST_LINE}\n" + "with words to sing\n".repeat(40) + "{end_of_verse}\n", "{title: x}\n\n$NEXT_SONG\n"),
        window = TestWindow.PHONE,
        pageTurn = PageTurn.PAGE,
    ) {
        val header = hasText(LAST_LINE) and hasClickAction()
        goToEnd()
        tap(header)
        rest()
        stepBackToEnd()
        assertTrue(isInView(LAST_LINE), "The folded section at the end of the song is not shown.")
        tap(header)
        rest()
        assertTrue(isInView(LAST_LINE), "The section unfolded pushed its header out of view.")
    }

    @Test
    fun `the audience sees the end stepped back to, and keeps it in a new viewport`() = runSetlistTest(TestWindow.DESKTOP, PageTurn.PAGE, hasFirstChords = true) {
        val audience = viewModel.audienceController
        val screen = AudienceTarget.Screen(id = "1", name = "Projector", size = 1920 to 1080)
        runOnIdle { audience.onTargetsChanged(listOf(screen, AudienceTarget.NewWindow)) }
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.audience_screen)) and hasAnyAncestor(isPopup()))
        rest()
        tap(hasText(screen.name) and hasClickAction())
        rest()
        fun lastLine() = audience.frame.value?.sections?.flatMap { it.lines }?.lastOrNull()?.text
        stepBackToEnd()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { lastLine() == LAST_LINE }
        runOnIdle { resizeWindow(TestWindow.DESKTOP.width, TestWindow.DESKTOP.height - 120.dp) }
        rest()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { lastLine() == LAST_LINE }
    }

    private fun assertStepsBackToEnd(hasFirstChords: Boolean) {
        for ((window, pageTurn) in listOf(TestWindow.PHONE to PageTurn.PAGE, TestWindow.DESKTOP to PageTurn.COLUMN)) runSetlistTest(window, pageTurn, hasFirstChords) {
            stepBackToEnd()
            assertTrue(isInView(LAST_LINE), "The end of the song is not shown in ${window.width} x ${window.height}, turned by $pageTurn.")
        }
    }

    private fun AppTestScope.stepBackToEnd() {
        goToEnd()
        flickOn()
        rest()
        assertTrue(isInView(NEXT_SONG), "The flick did not turn to the next song.")
        press(Key.PageUp)
    }

    /** The first press at the end of a song can ask for another one before it goes on. */
    private fun AppTestScope.stepOnFromShortSong() = repeat(2) { if (isInView(NEXT_SONG)) press(Key.PageDown) }

    private fun AppTestScope.press(key: Key) {
        onRoot().performKeyInput { pressKey(key) }
        rest()
    }

    private fun AppTestScope.goToEnd() {
        repeat(MAX_STEPS) {
            if (isInView(LAST_LINE)) return
            onRoot().performKeyInput { pressKey(Key.PageDown) }
            waitForIdle()
        }
    }

    private fun AppTestScope.flickOn() = onRoot().performTouchInput { swipe(start = center + Offset(width / 4f, 0f), end = center - Offset(width / 4f, 0f), durationMillis = 80) }

    /** Waits until nothing lays the songs out any more, nor takes the reader along with that. */
    private fun AppTestScope.rest() {
        waitForIdle()
        mainClock.advanceTimeBy(REST_MILLIS)
        waitForIdle()
    }

    private fun AppTestScope.versesInView() = (0 until VERSES).map { "Verse $it" }.filter { isInView(it) }

    private fun AppTestScope.isInView(line: String): Boolean {
        val window = onRoot().fetchSemanticsNode().boundsInRoot
        return onAllNodes(hasText(line), useUnmergedTree = true).fetchSemanticsNodes().any { node ->
            val bounds = node.boundsInRoot
            node.layoutInfo.isPlaced && bounds.width >= node.size.width - 1 && bounds.height >= node.size.height - 1 && bounds.left >= window.left && bounds.right <= window.right
        }
    }

    private fun runSetlistTest(window: TestWindow, pageTurn: PageTurn, hasFirstChords: Boolean, songLayout: SongLayout = SongLayout.PAGES, test: AppTestScope.() -> Unit) = runSetlistTest(
        songs = listOf(longSong(hasChords = hasFirstChords), "{title: Next}\n\n$NEXT_SONG${if (hasFirstChords) "" else "\n[C]with [G]chords"}\n"),
        window = window,
        pageTurn = pageTurn,
        songLayout = songLayout,
        test = test,
    )

    private fun runSetlistTest(
        songs: List<String>,
        window: TestWindow,
        pageTurn: PageTurn,
        songLayout: SongLayout = SongLayout.PAGES,
        opened: Int = 0,
        extraPreferences: Map<String, JsonElement> = emptyMap(),
        test: AppTestScope.() -> Unit,
    ) = runAppTest(
        window = window,
        pageTurn = pageTurn,
        songLayout = songLayout,
        extraPreferences = extraPreferences,
        platform = ImpersonatedPlatform.WINDOWS,
        libraryFiles = songs.mapIndexed { index, song -> "songs/stepped-$index.cho" to song.replace(Regex("\\{title: .*\\}"), "{title: Stepped $index}").encodeToByteArray() }.toMap() +
            ("setlists/stepped.setlist.json" to """{"title": "Stepped", "songs": [${songs.indices.joinToString { """{"file": "stepped-$it.cho"}""" }}]}""".encodeToByteArray()),
    ) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        val song = hasText("Stepped $opened", substring = true) and hasClickAction()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(song).fetchSemanticsNodes().isNotEmpty() }
        tap(song)
        rest()
        test()
    }

    private companion object {
        val LAYOUTS = listOf(SongLayout.PAGES to PageTurn.PAGE, SongLayout.PAGES to PageTurn.COLUMN, SongLayout.CONTINUOUS to PageTurn.PAGE)

        /** [count] of every window in every layout, the others for another [SEED]. */
        fun waysToRead(count: Int): List<Pair<TestWindow, Pair<SongLayout, PageTurn>>> {
            val windows = listOf(TestWindow.PHONE, TestWindow.PHONE_ON_ITS_SIDE, TestWindow.TABLET, TestWindow.DESKTOP)
            return windows.flatMap { window -> LAYOUTS.map { window to it } }.shuffled(Random(SEED)).take(count)
        }

        const val SEED = 1
        const val FIRST_LINE = "Verse 0"
        const val VERSES = 16
        const val MOVES_FROM_END = 3
        const val NEXT_SONG = "The next song"
        const val LAST_LINE = "The very end"
        const val MAX_STEPS = 40
        const val REST_MILLIS = 3_000L
        const val TIMEOUT_MILLIS = 10_000L

        val WORDS_ALONE = "{title: Words alone}\n" + List(5) { "\n{start_of_verse}\n" + "Humming the words of an old refrain\n".repeat(6) + "{end_of_verse}\n" }.joinToString("")

        fun longSong(hasChords: Boolean) = "{title: x}\n{artist: Nobody}\n\n${verses(hasChords)}$LAST_LINE\n"

        fun verses(hasChords: Boolean, count: Int = VERSES) = (0 until count).joinToString("") { verse ->
            "{start_of_verse}\nVerse $verse\n" + (if (hasChords) "with [G]words to [C]sing\n" else "with words to sing\n").repeat(5) + "{end_of_verse}\n\n"
        }

        fun gridOf(label: String) = "{title: x}\n{key: G}\n\n{start_of_grid: label=\"$label\"}\n| G . . . | C . . . |\n{end_of_grid}\n\n"
    }
}
