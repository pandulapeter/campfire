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
import androidx.compose.ui.semantics.AccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseInjectionScope
import androidx.compose.ui.test.ScrollWheel
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.song_details_previous_song
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/** Swipes over a setlist's songs, which follow the fingers and rest on a column or a song, with nothing gone by unseen. */
@OptIn(ExperimentalTestApi::class)
internal class SetlistSwipeTest {

    @Test
    fun `every column of every song is on the screen on the way through a setlist and back`() = runSetlistTest {
        for (direction in listOf(1, -1)) {
            val seen = linkedSetOf<String>()
            var steps = 0
            while (steps++ < MAX_STEPS && !(if (direction > 0) "Closing C" else "Opening A").let { it in linesInView() }) {
                seen += linesInView()
                wheel(direction * STEP)
            }
            seen += linesInView()
            assertEquals(LINES.toSet(), seen, "Lines went by unseen.")
            val songs = seen.map(::songOf)
            assertEquals(if (direction > 0) songs.sorted() else songs.sortedDescending(), songs, "The songs came out of order.")
        }
    }

    @Test
    fun `a trackpad’s swipe goes as far as its momentum and rests on a column`() = runSetlistTest {
        swipe()
        assertTrue("Opening A" !in linesInView(), "The swipe did not move the song.")
        assertAtRest()
        repeat(MAX_SWIPES) { swipe() }
        assertInView("Closing C")
        repeat(MAX_SWIPES) { swipe(direction = -1) }
        assertInView("Opening A")
    }

    @Test
    fun `a finger’s flick turns one column and then the song and back to its last column`() = runSetlistTest {
        for (column in listOf("A1 has", "A3 has", "A4 has")) {
            flick(reach = SHORT_REACH)
            assertEquals(column, linesInView().first(), "A flick did not turn one column.")
        }
        assertInView("Closing A")
        flick(reach = SHORT_REACH)
        assertInView("Opening B")
        flick(direction = -1, reach = SHORT_REACH)
        assertInView("Closing A")
    }

    @Test
    fun `a finger drags through one song into the next`() = runSetlistTest(first = shortSong("A")) {
        drag(listOf(-0.4f, -0.4f, -0.4f, -0.4f))
        assertAtRest()
        assertTrue("Opening A" !in linesInView() && "Opening B" !in linesInView(), "The drag stopped short.")
    }

    @Test
    fun `a finger that turns back takes the song back with it`() = runSetlistTest(first = shortSong("A")) {
        drag(listOf(-0.4f, 0.35f))
        assertInView("Opening A")
        drag(listOf(-0.3f, 0.2f))
        assertInView("Opening A")
    }

    @Test
    fun `a song whose chords take a panel from the page as it comes in rests in its place`() {
        for (pageTurn in PageTurn.entries) runSetlistTest(first = shortSong("A"), pageTurn = pageTurn) {
            flick()
            val second = startOf("Opening B")
            if (pageTurn == PageTurn.COLUMN) flicksTo("Closing B")
            flick(reach = SHORT_REACH)
            assertEquals(startOf("Opening C"), second, "The pager rested beside the song, turned by $pageTurn.")
        }
    }

    @Test
    fun `a swipe running on into a song whose chords take a panel from the page never takes it back`() {
        // Each system's wheel turns a little further or less far, which has the panel come in at another place of the swipe.
        for (reach in listOf(0.8f, 0.94f, 1f)) runSetlistTest(first = shortSong("A")) {
            mainClock.autoAdvance = false
            val swiped = SWIPE.map { distance ->
                wheelOn(listOf(reach * distance))
                songPlaces()
            }
            mainClock.autoAdvance = true
            waitForIdle()
            val rested = songPlaces()
            for (song in swiped.last().keys) {
                val places = swiped.mapNotNull { it[song] }
                assertEquals(places.sortedDescending(), places, "Song $song went back under the swipe of $reach.")
                val back = rested.getValue(song) - places.last()
                assertTrue(back < HALF_COLUMN, "Song $song went back to rest by $back, past the column nearest to where the swipe of $reach ended.")
            }
            assertAtRest()
            assertTrue("Opening A" !in linesInView() && "Opening B" !in linesInView(), "The swipe of $reach did not run on into the second song.")
        }
    }

    @Test
    fun `a swipe begun while the songs still glide to rest is followed onto the next song`() = assertFollowedOutOfGlide(isFinger = false)

    @Test
    fun `a finger put down while the songs still glide to rest is followed onto the next song`() = assertFollowedOutOfGlide(isFinger = true)

    private fun assertFollowedOutOfGlide(isFinger: Boolean) = runSetlistTest(first = shortSong("A")) {
        fun place() = songPlaces().getValue("A")
        val home = place()
        mainClock.autoAdvance = false
        if (isFinger) pull(-0.1f) else wheelOn(List(6) { 5f })
        if (isFinger) onRoot().performTouchInput { up() }
        // How long the wheel has to be still for its gesture to be over is told by the machine's clock, not the test's.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            val before = place()
            mainClock.advanceTimeByFrame()
            place() > before
        }
        assertTrue(place() < home, "The songs do not glide back to rest.")
        if (isFinger) pull(-0.55f) else wheelOn(SWIPE.take(20))
        // The gesture is not over yet: only what is asked for the song on the screen tells which one that is taken for.
        onAllNodes(hasContentDescription(string(Res.string.song_details_previous_song))).onFirst().assertIsEnabled()
    }

    /** A finger that goes [way], in parts of the window, and stays down. */
    private fun AppTestScope.pull(way: Float) = onRoot().performTouchInput {
        down(Offset(width * 0.6f, height * 0.5f))
        repeat(MOVES) { moveBy(Offset(way * width / MOVES, 0f)) }
        advanceEventTime(PAUSE_MILLIS)
        move()
    }

    /** Turns the wheel by each of [distances], in dp, waiting for no rest. */
    private fun AppTestScope.wheelOn(distances: List<Float>) = distances.forEach { distance ->
        onRoot().performMouseInput {
            moveTo(center)
            scroll(distance.dp.toPx() / notchDistance(), ScrollWheel.Horizontal)
            advanceEventTime(STEP_MILLIS)
        }
    }

    @Test
    fun `a step pressed as a swipe to the next song is coming to rest goes on to its next column`() {
        // Without chords in the first song, the second one's panel takes its width from the page under the step too.
        for (first in listOf(shortSong("A"), shortSong("A") + "[C]words\n")) runSetlistTest(first = first) {
            for (delay in FLING_TAIL_MILLIS) {
                mainClock.autoAdvance = false
                flickWithoutRest()
                mainClock.advanceTimeBy(delay)
                onRoot().performKeyInput { pressKey(Key.PageDown) }
                val starts = List(SETTLE_FRAMES) {
                    mainClock.advanceTimeByFrame()
                    nodesOf("Opening B").singleOrNull()?.positionInRoot?.x
                }.filterNotNull()
                mainClock.autoAdvance = true
                waitForIdle()
                assertEquals(starts.sortedDescending(), starts, "The song went back under a step pressed $delay ms after the finger left.")
                assertAtRest()
                assertEquals("B1 has", linesInView().first(), "A step pressed $delay ms after the finger left did not turn one column.")
                flicksTo("Opening A", direction = -1)
            }
        }
    }

    @Test
    fun `a song whose chords take a panel from the page as it is flicked in is never past its place`() {
        for (first in listOf(shortSong("A"), shortSong("A") + "[C]words\n")) runSetlistTest(first = first) {
            mainClock.autoAdvance = false
            flickWithoutRest()
            val starts = List(SETTLE_FRAMES) {
                mainClock.advanceTimeByFrame()
                nodesOf("Opening B").singleOrNull()?.positionInRoot?.x
            }.filterNotNull()
            assertEquals(starts.sortedDescending(), starts, "The song came in past its place and slid back: $starts.")
        }
    }

    @Test
    fun `a tap that slides steps a song turned by column from where it was at once`() = runSetlistTest(first = cutSong("A")) {
        flick(reach = SHORT_REACH)
        val column = linesInView().first()
        for (slide in listOf(-0.06f, 0.06f)) {
            mainClock.autoAdvance = false
            onRoot().performTouchInput {
                val start = Offset(width * 0.75f, height * 0.5f)
                swipe(start = start, end = start + Offset(slide * width, 0f), durationMillis = 60)
            }
            val seen = List(SETTLE_FRAMES) {
                mainClock.advanceTimeByFrame()
                nodesOf(column).singleOrNull()?.positionInRoot?.x ?: Float.MIN_VALUE
            }
            mainClock.autoAdvance = true
            waitForIdle()
            assertEquals(seen.sortedDescending(), seen, "The song went back before the tap stepped it on.")
            assertTrue(column !in linesInView(), "The tap did not step the song.")
            assertAtRest()
            onRoot().performKeyInput { pressKey(Key.PageUp) }
            waitForIdle()
            assertEquals(column, linesInView().first(), "The tap stepped the song by more than a column.")
        }
    }

    @Test
    fun `steps pressed through a verse of several columns as the chord panel slides in turn a column each`() =
        runSetlistTest(first = shortSong("A"), second = cutSong("B")) {
            flicksTo("Opening B")
            val columns = List(3) {
                linesInView().first().also {
                    onRoot().performKeyInput { pressKey(Key.PageDown) }
                    waitForIdle()
                }
            }
            for (delay in FLING_TAIL_MILLIS) {
                flicksTo("Opening A", direction = -1)
                mainClock.autoAdvance = false
                flickWithoutRest()
                mainClock.advanceTimeBy(delay)
                repeat(2) {
                    onRoot().performKeyInput { pressKey(Key.PageDown) }
                    mainClock.advanceTimeBy(PAUSE_MILLIS)
                }
                mainClock.autoAdvance = true
                waitForIdle()
                assertAtRest()
                assertEquals(columns[2], linesInView().first(), "Two steps pressed $delay ms after the finger left did not turn two columns.")
            }
        }

    @Test
    fun `a screen reader turns every column of a song before the next one`() = runSetlistTest {
        val seen = linkedSetOf<String>()
        fun page(action: SemanticsPropertyKey<AccessibilityAction<() -> Boolean>>) {
            seen += linesInView()
            onNode(SemanticsMatcher.keyIsDefined(action)).performSemanticsAction(action)
            waitForIdle()
        }
        repeat(MAX_SWIPES) { page(SemanticsActions.PageRight) }
        assertEquals(LINES.toSet(), seen, "Lines went by unseen.")
        assertEquals(seen.map(::songOf).sorted(), seen.map(::songOf), "The songs came out of order.")
        repeat(MAX_SWIPES) { page(SemanticsActions.PageLeft) }
        assertInView("Opening A")
    }

    @Test
    fun `a finger turns one song sideways however the songs are read down`() {
        for ((pageTurn, songLayout) in listOf(PageTurn.PAGE to SongLayout.PAGES, PageTurn.PAGE to SongLayout.CONTINUOUS)) {
            runSetlistTest(pageTurn = pageTurn, songLayout = songLayout) {
                flick()
                assertInView("Opening B")
                flick(reach = SHORT_REACH)
                assertInView("Opening C")
                flick(direction = -1)
                assertInView("Opening B")
            }
        }
    }

    @Test
    fun `a right-to-left interface goes on to the right`() = runSetlistTest(first = shortSong("A"), second = shortSong("B"), appearance = TestAppearance(language = AppLanguage.HEBREW)) {
        flick(direction = -1)
        assertInView("Opening B")
        flick()
        assertInView("Opening A")
    }

    private fun runSetlistTest(
        first: String = longSong("A"),
        second: String = longSong("B"),
        appearance: TestAppearance = TestAppearance(),
        pageTurn: PageTurn = PageTurn.COLUMN,
        songLayout: SongLayout = SongLayout.PAGES,
        window: TestWindow = TestWindow.DESKTOP,
        test: AppTestScope.() -> Unit,
    ) = runAppTest(
        window = window,
        pageTurn = pageTurn,
        songLayout = songLayout,
        appearance = appearance,
        libraryFiles = mapOf(
            "songs/nobody-a.cho" to first.encodeToByteArray(),
            "songs/nobody-b.cho" to second.encodeToByteArray(),
            "songs/nobody-c.cho" to longSong("C").encodeToByteArray(),
            "setlists/friday.setlist.json" to
                """{"title": "Friday", "songs": [{"file": "nobody-a.cho"}, {"file": "nobody-b.cho"}, {"file": "nobody-c.cho"}]}""".encodeToByteArray(),
        ),
    ) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText("Swiped A", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        tap(hasText("Swiped A", substring = true) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { "Opening A" in linesInView() }
        waitForIdle()
        test()
    }

    /** Flicks until [line] is in view. */
    private fun AppTestScope.flicksTo(line: String, direction: Int = 1) {
        repeat(MAX_SWIPES) {
            flick(direction = direction, reach = SHORT_REACH)
            if (line in linesInView()) return
        }
        fail("$line was not reached in $MAX_SWIPES flicks, but ${linesInView()}.")
    }

    /** A trackpad's swipe with its momentum. */
    private fun AppTestScope.swipe(direction: Int = 1) = wheel(*SWIPE.map { direction * it }.toFloatArray())

    /** Turns the wheel by each of [distances], in dp. */
    private fun AppTestScope.wheel(vararg distances: Float) {
        onRoot().performMouseInput {
            advanceEventTime(PAUSE_MILLIS)
            moveTo(center)
            distances.forEach { distance ->
                scroll(distance.dp.toPx() / notchDistance(), ScrollWheel.Horizontal)
                advanceEventTime(STEP_MILLIS)
            }
        }
        waitForIdle()
    }

    /** How far, in pixels, Foundation scrolls the songs for a notch of the wheel, by a measure of its own on each system. */
    private fun MouseInjectionScope.notchDistance() = System.getProperty("os.name").let { system ->
        when {
            system.startsWith("Mac") -> 10.dp.toPx()
            system.startsWith("Linux") -> sqrt(width.toFloat())
            else -> width / 20f
        }
    }

    /** A finger's [flick], whose rest is not waited for where the clock stands still. */
    private fun AppTestScope.flickWithoutRest() {
        onRoot().performTouchInput { swipe(start = center + Offset(width / 4f, 0f), end = center - Offset(width / 4f, 0f), durationMillis = 80) }
    }

    /** A finger's quick swipe over [reach] of the window, on to what is at the right where [direction] is positive. */
    private fun AppTestScope.flick(direction: Int = 1, reach: Float = 0.5f) {
        onRoot().performTouchInput {
            val way = Offset(direction * width.toFloat(), 0f)
            swipe(start = center + way / 4f, end = center + way / 4f - way * reach, durationMillis = 80)
        }
        waitForIdle()
    }

    /** A finger that goes each of [ways], in parts of the window, and holds still before it lets go. */
    private fun AppTestScope.drag(ways: List<Float>) {
        onRoot().performTouchInput {
            down(center)
            ways.forEach { way ->
                repeat(MOVES) { moveBy(Offset(way * width / MOVES, 0f)) }
            }
            advanceEventTime(PAUSE_MILLIS)
            up()
        }
        waitForIdle()
    }

    private fun AppTestScope.assertInView(line: String) = assertTrue(line in linesInView(), "$line was not in view, but ${linesInView()}.")

    private fun AppTestScope.assertAtRest() = assertEquals(COLUMN_START, linesInView().minOf { startOf(it) }, "The songs rested between two columns.")

    private fun AppTestScope.startOf(line: String) = nodesOf(line).single().positionInRoot.x

    /** The lyric lines in the window that start with [line], and not the fold chevron of their section, which quotes its first one. */
    private fun AppTestScope.nodesOf(line: String) = onAllNodes(hasText(line, substring = true), useUnmergedTree = true).fetchSemanticsNodes().filter {
        val window = onRoot().fetchSemanticsNode().boundsInRoot
        it.config.getOrNull(SemanticsProperties.Text)?.any { text -> text.startsWith(line) } == true && !it.boundsInRoot.isEmpty && it.positionInRoot.x >= window.left && it.positionInRoot.x + it.size.width <= window.right
    }

    /**
     * How far each of the songs still placed is scrolled, by its opening line, on the screen or not: that one stays in the first
     * column, where a new layout glides the others to another, one of them then being the first in view for a while.
     */
    private fun AppTestScope.songPlaces() = listOf("A", "B", "C").mapNotNull { song ->
        onAllNodes(hasText("Opening $song"), useUnmergedTree = true).fetchSemanticsNodes().singleOrNull { it.layoutInfo.isPlaced }?.let { song to it.positionInRoot.x }
    }.toMap()

    /** Which of the songs' lines are wholly in the window, in their order. */
    private fun AppTestScope.linesInView() = LINES.filter { nodesOf(it).isNotEmpty() }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val SHORT_REACH = 0.25f
        const val MAX_SWIPES = 20
        const val MAX_STEPS = 400
        const val MOVES = 20

        /** Where the lines of the first column in view start in the desktop window, below a song with chords. */
        const val COLUMN_START = 20f

        /** Half the way from one of its columns to the next there. */
        const val HALF_COLUMN = 211f
        const val STEP = 120f
        const val STEP_MILLIS = 16L
        const val SETTLE_FRAMES = 90

        /** From where a flick's song is the one stepped through to where the spring of the flick has ended. */
        val FLING_TAIL_MILLIS = 100L..900L step 100L

        /** Between two swipes, the fingers lifted and put down again. */
        const val PAUSE_MILLIS = 100L

        /** In dp: the gathering of speed, and the momentum. */
        val SWIPE = listOf(5f, 15f, 45f, 110f, 200f, 240f) + generateSequence(220f) { it * 0.93f }.takeWhile { it > 1f }

        const val VERSES = 6

        /** The songs' lines that are looked for: their first, their last, and one of each verse. */
        val LINES = listOf("A", "B", "C").flatMap { song -> listOf("Opening $song") + List(VERSES) { "$song$it has" } + "Closing $song" }

        fun songOf(line: String) = if (line.endsWith("has")) line.first() else line.last()

        fun shortSong(name: String) = "{title: Swiped $name}\n{artist: Nobody}\n\nOpening $name\n"

        /** The [longSong]'s lines as a single verse, and as many again, cut into more columns than any page holds. */
        fun cutSong(name: String) = longSong(name).replace("{end_of_verse}\n\n{start_of_verse}\n", "")
            .replace("{end_of_verse}", "Still [C]more of them\n".repeat(36) + "{end_of_verse}")

        fun longSong(name: String) = buildString {
            append(shortSong(name)).append("\n")
            repeat(VERSES) { verse ->
                append("{start_of_verse}\n$name$verse has [G]words\n")
                // One line as long as a real song's, or the song would be set whole in more columns, as narrow as its lines.
                repeat(5) { append("And [C]more of them $it${if (verse == VERSES - 1 && it == 4) ", as long as a line may be" else ""}\n") }
                append("{end_of_verse}\n\n")
            }
            append("Closing $name\n")
        }
    }
}
