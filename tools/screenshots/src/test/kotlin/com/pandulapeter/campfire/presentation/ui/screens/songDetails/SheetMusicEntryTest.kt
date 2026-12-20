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

import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.abc.api.AbcPerformance
import com.pandulapeter.campfire.abc.api.AbcRenderer
import com.pandulapeter.campfire.abc.api.AbcRendering
import com.pandulapeter.campfire.abc.api.AbcSystem
import com.pandulapeter.campfire.abc.api.AbcTablature
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlinx.coroutines.CompletableDeferred
import org.koin.dsl.module
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * What a reader sees of a song opened with a tune never engraved before: the clock and the moment the engraving lands are
 * in the test's hands, and each frame is read for whether the song is drawn on it and how far the second verse stands under
 * the first, which tells the tune's text from its staff and cancels the enter transition's own movement of the page.
 */
@OptIn(ExperimentalTestApi::class)
internal class SheetMusicEntryTest {

    @Test
    fun `a song whose tune is engraved as it opens is seen with its staff in place on a phone`() =
        assertSeenWithItsStaff(TestWindow.PHONE, ImpersonatedPlatform.ANDROID)

    @Test
    fun `a song whose tune is engraved as it opens is seen with its staff in place on a desktop`() =
        assertSeenWithItsStaff(TestWindow.DESKTOP, ImpersonatedPlatform.WINDOWS)

    @Test
    fun `a song whose tune takes too long to engrave is seen with the tune as its text`() = runSong(TUNE_SONG, engraving = CompletableDeferred()) { _ ->
        val frames = open(frames = FRAMES_PAST_THE_HOLD)

        assertTrue(frames.last().isDrawn, "The song was still out of sight long after an engraving is waited for.")
    }

    @Test
    fun `a song without a tune is drawn on every frame it is in view`() = runSong(PLAIN_SONG, engraving = CompletableDeferred()) { _ ->
        val frames = open(frames = FRAMES_PAST_THE_HOLD)

        assertTrue(frames.filter { it.isInView }.all { it.isDrawn }, "The song was held back although it has no sheet music.")
    }

    private fun assertSeenWithItsStaff(window: TestWindow, platform: ImpersonatedPlatform) = runSong(TUNE_SONG, CompletableDeferred(), window, platform) { engraving ->
        val before = open(frames = FRAMES_BEFORE_ENGRAVING)
        engraving.complete(Unit)
        val after = frames(FRAMES_PAST_THE_HOLD)
        mainClock.autoAdvance = true
        waitForIdle()
        val settled = assertNotNull(frame().verseGap)

        val text = assertNotNull(before.firstNotNullOfOrNull { it.verseGap }, "The song was never laid out.")
        assertNotEquals(text, settled, "The tune was never engraved, or its staff stands as tall as its text.")
        assertTrue(before.any { it.isInView }, "The song's page was not in view yet when its tune was engraved.")
        assertTrue(before.none { it.isDrawn }, "The song was seen before its tune was engraved.")
        assertEquals(listOf(settled), after.filter { it.isDrawn }.map { it.verseGap }.distinct(), "The song moved while it was on screen.")
    }

    private fun runSong(
        song: String,
        engraving: CompletableDeferred<Unit>,
        window: TestWindow = TestWindow.PHONE,
        platform: ImpersonatedPlatform = ImpersonatedPlatform.ANDROID,
        test: AppTestScope.(engraving: CompletableDeferred<Unit>) -> Unit,
    ) = runAppTest(
        window = window,
        platform = platform,
        libraryFiles = mapOf("songs/campfire_tests-sheet_music_entry.cho" to song.encodeToByteArray()),
        extraFakes = listOf(module { single<AbcRenderer> { StaffAfter(engraving) } }),
    ) {
        try {
            test(engraving)
        } finally {
            engraving.complete(Unit)
            mainClock.autoAdvance = true
        }
    }

    /** Opens the song from the list with the clock stopped, which it is left, and reads the [frames] that follow. */
    private fun AppTestScope.open(frames: Int): List<Frame> {
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText(TITLE))
        waitForIdle()
        mainClock.autoAdvance = false
        onNode(hasText(TITLE) and hasClickAction()).performTouchInput { click() }
        return frames(frames)
    }

    private fun AppTestScope.frames(count: Int) = List(count) {
        // What is engraved is read on another thread, in real time, which the stopped clock would otherwise outrun.
        Thread.sleep(REAL_MILLIS_PER_FRAME)
        mainClock.advanceTimeByFrame()
        frame()
    }

    private fun AppTestScope.frame(): Frame = runWithoutImplicitWait {
        val first = boundsOf(FIRST_VERSE)
        val second = boundsOf(SECOND_VERSE)
        if (first == null || second == null) return@runWithoutImplicitWait Frame(verseGap = null, isInView = false, isDrawn = false)
        val pixels = onRoot().captureToImage().toPixelMap()
        val middle = first.center.y.toInt()
        val row = (first.left.toInt().coerceAtLeast(0) until minOf(first.right.toInt(), pixels.width)).map { x -> pixels[x, middle] }
        Frame(
            verseGap = second.top - first.top,
            isInView = row.size >= WIDTH_IN_VIEW,
            isDrawn = row.any { color -> abs(color.green - row.first().green) > VISIBLE_CONTRAST },
        )
    }

    private fun AppTestScope.boundsOf(verse: String) =
        onAllNodes(hasText(verse, substring = true), useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()?.unclippedBounds()

    /** [isInView] once the enter transition has brought enough of the first verse into the window to tell whether it [isDrawn]. */
    private class Frame(val verseGap: Float?, val isInView: Boolean, val isDrawn: Boolean)

    /** One staff of a fixed height for any tune, once [engraving] completes. */
    private class StaffAfter(private val engraving: CompletableDeferred<Unit>) : AbcRenderer {
        override suspend fun render(tune: String, width: Int, transposition: Int, tablature: AbcTablature?): AbcRendering {
            engraving.await()
            val svg = """<svg xmlns="http://www.w3.org/2000/svg" width="${width}px" height="${STAFF_HEIGHT}px" viewBox="0 0 $width $STAFF_HEIGHT"><path d="M0 40h${width}v2h-${width}z"/></svg>"""
            return AbcRendering.Systems(listOf(AbcSystem(svg = svg, height = STAFF_HEIGHT.toFloat())))
        }

        override suspend fun perform(tune: String, transposition: Int) = AbcPerformance.Failed("Nothing is heard here.")
    }

    private companion object {
        const val TITLE = "Sheet Music Entry"
        const val FIRST_VERSE = "The first verse stands above the tune"
        const val SECOND_VERSE = "The second verse stands under it"
        const val STAFF_HEIGHT = 200
        const val FRAMES_BEFORE_ENGRAVING = 8
        const val FRAMES_PAST_THE_HOLD = 45
        const val REAL_MILLIS_PER_FRAME = 10L
        const val VISIBLE_CONTRAST = 0.05f
        const val WIDTH_IN_VIEW = 100
        const val TUNE = "{start_of_abc}\nX:1\nL:1/8\nK:G\nG2 B2 d2 B2|\n{end_of_abc}\n\n"
        val PLAIN_SONG = songOf(between = "")
        val TUNE_SONG = songOf(between = TUNE)

        fun songOf(between: String) = "{title: $TITLE}\n{artist: Campfire Tests}\n\n{start_of_verse}\n$FIRST_VERSE\n{end_of_verse}\n\n" +
            "$between{start_of_verse}\n$SECOND_VERSE\n{end_of_verse}\n"
    }
}
