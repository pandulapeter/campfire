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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.presentation.ui.platform.WindowPhase
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.unclippedBounds
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Walks at random over a setlist's songs, stepping, flicking, and laying them out anew, some of it while the song still moves,
 * and asks at every rest what a reader is promised there. [GeneratedPageTest] asks the same of a page's sums alone, over many
 * more songs; this is for what the real scrolls make of them.
 */
@OptIn(ExperimentalTestApi::class)
internal class SongPageWalkTest {

    @Test
    fun `a setlist read in pages keeps the reader’s place whatever happens to its page`() = walk(seed = 2, pageTurn = PageTurn.PAGE)

    @Test
    fun `a setlist turned by column keeps the reader’s place whatever happens to its page`() = walk(seed = 25, pageTurn = PageTurn.COLUMN)

    @Test
    fun `a setlist turned by column in a right-to-left interface keeps the reader’s place whatever happens to its page`() =
        walk(seed = 2, pageTurn = PageTurn.COLUMN, appearance = TestAppearance(language = AppLanguage.HEBREW))

    @Test
    fun `a setlist in one column keeps the reader’s place whatever happens to its page`() =
        // Most walks this short are laid out anew only near the song's top, or where the view does not tell the reader's line.
        listOf(7, 10).forEach { seed -> walk(seed = seed, pageTurn = PageTurn.PAGE, actions = FEW_ACTIONS, songLayout = SongLayout.CONTINUOUS) }

    @Test
    fun `a setlist laid out by its window keeps the reader’s place as the layout changes with it`() =
        walk(seed = 5, pageTurn = PageTurn.COLUMN, songLayout = SongLayout.AUTOMATIC)

    private fun walk(seed: Int, pageTurn: PageTurn, actions: Int = ACTIONS, songLayout: SongLayout = SongLayout.PAGES, appearance: TestAppearance = TestAppearance()) =
        runSetlistTest(songs = songsOf(Random(seed)), pageTurn, songLayout, appearance) {
            SongPageWalk(app = this, random = Random(seed), songLayout = songLayout, pageTurn = pageTurn).run(actions)
        }

    private fun runSetlistTest(
        songs: List<String>,
        pageTurn: PageTurn = PageTurn.PAGE,
        songLayout: SongLayout = SongLayout.PAGES,
        appearance: TestAppearance = TestAppearance(),
        test: AppTestScope.() -> Unit,
    ) = runAppTest(
        window = TestWindow.DESKTOP,
        pageTurn = pageTurn,
        songLayout = songLayout,
        appearance = appearance,
        platform = ImpersonatedPlatform.WINDOWS,
        libraryFiles = songs.mapIndexed { index, song -> "songs/walked-$index.cho" to song.encodeToByteArray() }.toMap() + (
            "setlists/walked.setlist.json" to """{"title": "Walked", "songs": [${songs.indices.joinToString { """{"file": "walked-$it.cho"}""" }}]}""".encodeToByteArray()
        ),
    ) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText("Walked 0", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        tap(hasText("Walked 0", substring = true) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { linesInView().isNotEmpty() }
        waitForIdle()
        test()
    }

    private companion object {
        const val ACTIONS = 40
        const val FEW_ACTIONS = 15
        const val TIMEOUT_MILLIS = 10_000L
    }
}

/** One walk of [SongPageWalkTest] over [app], everything in it decided by [random]. */
@OptIn(ExperimentalTestApi::class)
private class SongPageWalk(private val app: AppTestScope, private val random: Random, private val songLayout: SongLayout, private val pageTurn: PageTurn) {

    /** Asked anew each time, since an automatic layout goes by the window as it is. */
    private val isSteppedThrough
        get() = when (songLayout) {
            SongLayout.PAGES -> true
            SongLayout.CONTINUOUS -> false
            SongLayout.AUTOMATIC -> app.windowSize.width >= NARROWEST_PAGED_WINDOW
        }

    private val isAcross get() = isSteppedThrough && pageTurn == PageTurn.COLUMN

    private val trail = mutableListOf<String>()

    /**
     * The line the reader is at: the first one read where they last came to rest by a movement of their own, one that moves
     * nothing leaving them where they were. Any new layout after that is still to show it, however many there are, as a pinch
     * through a hundred of them does. Null where the view does not tell, see [readAfter].
     */
    private var reading: String? = firstRead(app.linesInView())

    /** The line each song was last read at, by the letters of the songs that were, null where the view did not tell. */
    private val lastRead = mutableMapOf<Char, String?>()

    fun run(actions: Int) = repeat(actions) {
        try {
            act()
        } catch (failure: Throwable) {
            throw AssertionError("${failure.message}\nafter ${trail.joinToString(", ")}", failure)
        }
    }

    private fun act() {
        when (random.nextInt(10)) {
            in 0..2 -> step(isOn = random.nextInt(4) > 0)
            in 3..4 -> flick(isOn = random.nextInt(3) > 0)
            in 5..7 -> change()
            else -> changeOnTheMove()
        }
        settle()
        assertTrue(reading?.let { it in app.linesInView() } != false, "The reader’s line $reading is gone from view, which has ${app.linesInView()}.")
        assertAtRest()
    }

    /** The first of the lines in [view] that is read: in one column, which rests anywhere, the first one lies under the top edge's fade. */
    private fun firstRead(view: List<String>) = if (isSteppedThrough) view.first() else view.getOrElse(1) { view.first() }

    /** Waits for the song to rest where it stays: a new layout is only followed once it has held still for a moment. */
    private fun settle() {
        app.waitForIdle()
        app.mainClock.advanceTimeBy(SETTLE_MILLIS)
        app.waitForIdle()
    }

    /** Moves the song by [movement], and where that is not cut short the reader with it. */
    private fun move(isSwipe: Boolean = false, movement: () -> Unit): List<String> {
        val before = app.linesInView()
        movement()
        settle()
        val after = app.linesInView()
        if (isSteppedThrough) assertNothingPassed(before, after)
        lastRead[before.first().first()] = reading
        reading = readAfter(before, after, isSwipe)
        return after
    }

    /** The line read once a movement has taken the reader from one view to another, null where that can be more than one of those in it. */
    private fun readAfter(before: List<String>, after: List<String>, isSwipe: Boolean): String? {
        val first = firstRead(after)
        val song = first.first()
        return when {
            // A swipe there is no way on for leaves them at the line they were at, and one that springs back at the view's first.
            // The whole song in view can still have scrolled by less than a line.
            before == after && reading == lastLineOf(after) && isSeenWhole(after) -> null
            before == after -> reading.takeIf { !isSwipe || it == first || it == lastLineOf(after) }
            // Read from its last column, or page, which starts further on than a view that holds more than that.
            after.first().first() < before.first().first() -> null
            // Turning to another song, or swiping over a whole one, leaves the reader's place in it where it was.
            (isSwipe || song != before.first().first()) && song in lastRead && lastRead[song].let { it == null || it != first && it in after } -> null
            else -> first
        }
    }

    /** On to the next stop, or back to the one before, and there again by way of where it came from, within the same song. */
    private fun step(isOn: Boolean) {
        val before = app.linesInView()
        val there = if (isOn) Key.PageDown else Key.PageUp
        val after = move { press(there) }
        if (after.first().first() < before.first().first()) {
            assertSteppedBackTo(after)
            // A song seen whole is read from its first line, unless a little of it is left to scroll.
            reading = lastLineOf(after).takeIf { !isSeenWhole(after) }
        }
        if (!isSteppedThrough || before == after || before.first().first() != after.first().first()) return
        assertEquals(before, move { press(if (isOn) Key.PageUp else Key.PageDown) }, "A step and one back did not return to the same stop.")
        move { press(there) }
    }

    /** A step back to another song shows its end, wherever that was left and however it is laid out anew as it comes in. */
    private fun assertSteppedBackTo(view: List<String>) {
        val song = view.first().first()
        assertTrue(lastLineOf(view) in view, "A step back to song $song does not show its end, but $view.")
    }

    /** The last line of the song in [view], which a step back leaves its reader at. */
    private fun lastLineOf(view: List<String>) = LINES.last { it.first() == view.first().first() }

    private fun isSeenWhole(view: List<String>) = LINES.filter { it.first() == view.first().first() }.let { it.first() in view && it.last() in view }

    private fun flick(isOn: Boolean) {
        val _ = move(isSwipe = true) { fling(isOn) }
    }

    /** A step with a new layout coming while it still moves, which may take it to a stop of either. */
    private fun changeOnTheMove() {
        lastRead[app.linesInView().first().first()] = null
        app.mainClock.autoAdvance = false
        press(Key.PageDown)
        app.mainClock.advanceTimeBy(random.nextLong(20, 250))
        change()
        app.mainClock.autoAdvance = true
        reading = null
    }

    /** The mode with the window taken along by the system, as macOS does: announced, resized a frame later, and landed. */
    private fun toggleFullscreenWithWindow() {
        press(Key.F)
        app.windowPhase = WindowPhase.ANIMATING
        app.mainClock.advanceTimeByFrame()
        app.resizeWindow(random.nextInt(360, 1_300).dp, random.nextInt(420, 900).dp)
        app.windowPhase = WindowPhase.LANDING
        repeat(2) { app.mainClock.advanceTimeByFrame() }
        app.windowPhase = WindowPhase.AT_REST
    }

    private fun change() {
        val preferences = app.viewModel.preferencesController
        val what = random.nextInt(6)
        app.runOnIdle {
            when (what) {
                0 -> app.resizeWindow(random.nextInt(360, 1_300).dp, random.nextInt(420, 900).dp)
                1 -> app.viewModel.fontScaleController.setFontScale(random.nextInt(8, 17) / 10f)
                2 -> preferences.setChordsEnabled(preferences.userPreferences.value?.areChordsEnabled == false)
                3 -> app.viewModel.overrides.stepTransposition(songFileName = "walked-0.cho", setlistFileName = "walked.setlist.json", semitones = 1)
                else -> Unit
            }
        }
        if (what == 4) press(Key.F)
        if (what == 5) toggleFullscreenWithWindow()
        trail += "change $what (${app.windowSize}, ${app.viewModel.fontScaleController.fontScale})"
    }

    private fun press(key: Key) {
        trail += "$key"
        app.onRoot().performKeyInput { pressKey(key) }
    }

    private fun fling(isOn: Boolean) {
        trail += "flick ${if (isOn) "on" else "back"}"
        val readsLeftwards = app.linesInView().first().first() == RIGHT_TO_LEFT_SONG
        app.onRoot().performTouchInput {
            val way = if (isAcross) Offset(width * 0.25f * if (readsLeftwards) -1 else 1, 0f) else Offset(0f, height * 0.25f)
            val reach = if (isOn) way else -way
            swipe(start = center + reach / 2f, end = center - reach / 2f, durationMillis = 80)
        }
    }

    /** Lines are in the song's order, so whatever is between two views has been passed unseen. */
    private fun assertNothingPassed(before: List<String>, after: List<String>) {
        if (before.first().first() != after.first().first()) return
        val (earlier, later) = listOf(before, after).sortedBy { it.first() }
        val passed = LINES.filter { it > earlier.last() && it < later.first() }
        assertEquals(emptyList(), passed, "Lines went by unseen, from $before to $after.")
    }

    /** No song is left between two, and no strip between two columns. */
    private fun assertAtRest() {
        if (!isAcross) return
        val window = app.onRoot().fetchSemanticsNode().boundsInRoot
        val cut = app.linePlaces().filterValues { it.left < window.left - 1 && it.right > window.left + 1 }
        assertTrue(cut.isEmpty(), "The songs rest with columns cut by the edge: $cut.")
    }
}

/** The texts of the pages that are placed: the pager keeps others composed, which still tell where they last were. */
@OptIn(ExperimentalTestApi::class)
private fun AppTestScope.placedTexts() =
    onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true).fetchSemanticsNodes().filter { it.layoutInfo.isPlaced }

/** Where the songs' lines are on the screen, by their names, those wholly out of it left out. */
@OptIn(ExperimentalTestApi::class)
private fun AppTestScope.linePlaces(): Map<String, Rect> {
    val window = onRoot().fetchSemanticsNode().boundsInRoot
    return placedTexts().mapNotNull { node ->
        val name = node.config.getOrNull(SemanticsProperties.Text)?.joinToString()?.let(LINE_NAME::find)?.value
        val bounds = node.unclippedBounds()
        name?.takeIf { bounds.overlaps(window) && !node.boundsInRoot.isEmpty }?.let { it to bounds }
    }.toMap()
}

/** The lines wholly in view, in the songs' order. */
@OptIn(ExperimentalTestApi::class)
private fun AppTestScope.linesInView(): List<String> {
    val window = onRoot().fetchSemanticsNode().boundsInRoot
    return placedTexts().mapNotNull { node ->
        val name = node.config.getOrNull(SemanticsProperties.Text)?.joinToString()?.let(LINE_NAME::find)?.value ?: return@mapNotNull null
        val bounds = node.unclippedBounds()
        // What the page clips is out of view, a pixel of rounding aside.
        val isWhole = node.boundsInRoot.let { it.height >= bounds.height - 1 && it.width >= bounds.width - 1 }
        name.takeIf { isWhole && bounds.left >= window.left && bounds.right <= window.right + 1 }
    }.distinct().sorted()
}

private val LINE_NAME = Regex("[A-D]\\d\\d")

/** Longer than a new layout has to hold still for before the reader is taken along with it. */
private const val SETTLE_MILLIS = 300L

/** The narrowest window an automatic layout sets in pages, in pixels, which the tests draw a dp in. */
private const val NARROWEST_PAGED_WINDOW = 600

private const val RIGHT_TO_LEFT_SONG = 'D'

/** The lines of a song named [name], in sections of [sections] lines each, every one starting with a name of its own. */
private fun songOf(index: Int, name: Char, sections: List<Int>, words: String) = buildString {
    append("{title: Walked $index}\n{artist: Nobody}\n{key: C}\n\n")
    var line = 0
    sections.forEach { lines ->
        append("{start_of_verse}\n")
        repeat(lines) { append("$name${(line++).toString().padStart(2, '0')} $words\n") }
        append("{end_of_verse}\n\n")
    }
}

/** The setlist's songs, each with chords or without, as [random] has it, so that the dock's panel of them comes and goes between them. */
private fun songsOf(random: Random) = SECTIONS.mapIndexed { index, sections ->
    val words = if (index == SECTIONS.lastIndex) "[C]שלום לך [G]עולם" else "goes [F]on and [Am]on without a [G]break"
    songOf(index = index, name = 'A' + index, sections = sections, words = if (random.nextBoolean()) words else words.replace(Regex("\\[\\w+]"), ""))
}

private val SECTIONS = listOf(listOf(4, 6, 4, 6, 4, 8, 4), listOf(2), listOf(4, 45, 4), listOf(4, 6, 8, 6, 8, 4))

private val LINES = SECTIONS.flatMapIndexed { index, sections -> List(sections.sum()) { "${'A' + index}${it.toString().padStart(2, '0')}" } }
