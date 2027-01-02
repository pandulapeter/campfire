/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.fullscreen

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.back
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play_from_start
import com.pandulapeter.campfire.presentation.resources.song_details_backing_stop
import com.pandulapeter.campfire.presentation.resources.song_details_draw
import com.pandulapeter.campfire.presentation.resources.song_details_fullscreen
import com.pandulapeter.campfire.presentation.resources.song_details_fullscreen_leave
import com.pandulapeter.campfire.presentation.resources.song_details_next_page
import com.pandulapeter.campfire.presentation.resources.song_details_next_song
import com.pandulapeter.campfire.presentation.resources.song_details_previous_song
import com.pandulapeter.campfire.presentation.resources.song_details_scroll_down
import com.pandulapeter.campfire.presentation.resources.song_details_song_position
import com.pandulapeter.campfire.presentation.resources.song_details_step_progress_page
import com.pandulapeter.campfire.presentation.resources.song_details_up_next
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.handleKeyEvent
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.presentation.ui.platform.WindowPhase
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.SystemChrome
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.opensTempoSheet
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.koin.mp.KoinPlatform

/** The song's fullscreen mode: what it hides, what its strip says instead, and every way in and out of it. */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
internal class SongFullscreenTest {

    @Test
    fun `the app bar makes the song fullscreen and Escape first leaves the mode and then the song`() = runAppTest(platform = ImpersonatedPlatform.WINDOWS) {
        openSong()
        tap(hasContentDescription(string(Res.string.song_details_fullscreen)))
        assertFullscreen()
        assertTrue(count(hasText(RISING_SUN_TITLE, substring = true)) > 0, "The strip does not name the song.")
        pressEscape()
        assertNotFullscreen()
        pressEscape()
        assertEquals(CampfireDestination.Songs, top())
    }

    @Test
    fun `a double click on the fullscreen button makes the song fullscreen as one click does`() = runAppTest(platform = ImpersonatedPlatform.WINDOWS) {
        openSong()
        onNode(hasContentDescription(string(Res.string.song_details_fullscreen))).performTouchInput { doubleClick() }
        waitForIdle()
        assertFullscreen()
    }

    @Test
    fun `a second click where the fullscreen button was neither steps the song nor plays it`() = listOf(SystemChrome.None, SystemChrome.AndroidPhone).forEach { chrome ->
        runAppTest(platform = ImpersonatedPlatform.WINDOWS, chrome = chrome) {
            openSong()
            repeat(3) {
                onRoot().performKeyInput { pressKey(Key.DirectionDown) }
                waitForIdle()
            }
            // The half of it the strip’s play button comes to.
            val button = onNode(hasContentDescription(string(Res.string.song_details_fullscreen))).fetchSemanticsNode().boundsInRoot.let { Offset(x = it.center.x + it.width / 4, y = it.center.y) }
            onRoot().performTouchInput { click(button) }
            waitForIdle()
            assertEquals(0, count(readsPage(0)), "The song is on its first page, with nowhere to step back to.")
            val afterOne = lyricsInView().map { it.lyrics() }
            listOf(100L, 200L, 300L).forEach { gap ->
                pressF()
                mainClock.autoAdvance = false
                onRoot().performTouchInput { click(button) }
                mainClock.advanceTimeBy(gap)
                onRoot().performTouchInput { click(button) }
                mainClock.autoAdvance = true
                waitForIdle()
                assertFullscreen()
                assertEquals(afterOne, lyricsInView().map { it.lyrics() }, "A second click after $gap ms stepped the song.")
                val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
                assertTrue(metronome.playback.value !is MetronomePlayback.Playing, "A second click after $gap ms played the song.")
            }
        }
    }

    @Test
    fun `a second click where the button leaving the mode was opens no menu, and a later one does`() = runAppTest(platform = ImpersonatedPlatform.WINDOWS) {
        openSong()
        pressF()
        val button = onNode(hasContentDescription(string(Res.string.song_details_fullscreen_leave))).fetchSemanticsNode().boundsInRoot.center
        val menuEntry = hasText(string(Res.string.songs_edit_song)) and hasClickAction()
        mainClock.autoAdvance = false
        onRoot().performTouchInput { click(button) }
        mainClock.advanceTimeBy(200)
        onRoot().performTouchInput { click(button) }
        mainClock.autoAdvance = true
        waitForIdle()
        assertNotFullscreen()
        assertEquals(0, count(menuEntry), "The second click opened the menu.")
        mainClock.advanceTimeBy(600)
        onRoot().performTouchInput { click(button) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { count(menuEntry) > 0 }
    }

    @Test
    fun `a fullscreen song read in pages takes the room of its step buttons and is stepped by a tap`() = runAppTest(platform = ImpersonatedPlatform.WINDOWS) {
        openSong()
        assertTrue(count(stepButton()) > 0, "There were no step buttons to begin with.")
        pressF()
        assertEquals(0, count(stepButton()), "The step buttons are still beside the song.")
        assertTrue(count(readsPage(0)) > 0, "The strip does not show where the song is.")
        onRoot().performTouchInput { click(Offset(x = centerX, y = height * 0.9f)) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { count(readsPage(1)) > 0 }
        pressF()
        assertTrue(count(stepButton()) > 0, "The step buttons did not come back.")
    }

    @Test
    fun `a fullscreen song plays and stops its backing from the strip`() = runAppTest(platform = ImpersonatedPlatform.WINDOWS) {
        openSong()
        pressF()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        tap(hasContentDescription(string(Res.string.song_details_backing_play_from_start)) and isInStrip())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Playing }
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        val stop = hasContentDescription(string(Res.string.song_details_backing_stop)) and isInStrip()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { count(stop) == 1 }
        tap(stop)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing && count(stop) == 0 }
        assertFullscreen()
    }

    @Test
    fun `a fullscreen song scrolling by itself keeps its controls beside it`() = runAppTest(songLayout = SongLayout.CONTINUOUS, platform = ImpersonatedPlatform.WINDOWS) {
        openSong()
        val scrollDown = hasContentDescription(string(Res.string.song_details_scroll_down))
        assertEquals(1, count(scrollDown))
        pressF()
        assertFullscreen()
        assertEquals(1, count(scrollDown))
    }

    @Test
    fun `the system's back gesture and the strip's button leave the mode and not the song`() = runAppTest(platform = ImpersonatedPlatform.WINDOWS) {
        openSong()
        pressF()
        assertFullscreen()
        swipeBack()
        assertNotFullscreen()
        pressF()
        tap(hasContentDescription(string(Res.string.song_details_fullscreen_leave)))
        assertNotFullscreen()
    }

    @Test
    fun `a setlist played fullscreen has no pager bar and names its next song in the strip`() = runAppTest(window = TestWindow.DESKTOP, setlists = listOf(TWO_SONGS_SETLIST)) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        tap(hasText(FIRST_SONG_TITLE, substring = true) and hasClickAction())
        tap(hasContentDescription(string(Res.string.song_details_fullscreen)))
        assertFullscreen()
        assertEquals(0, count(hasContentDescription(string(Res.string.song_details_next_song))), "The pager bar is still there.")
        assertStripSays(string(Res.string.song_details_song_position, 1, 2))
        val upNext = hasText(text(Res.string.song_details_up_next, RISING_SUN_TITLE)) and hasClickAction()
        repeat(MAX_STEPS) {
            if (count(upNext) == 0) {
                onRoot().performKeyInput { pressKey(Key.DirectionDown) }
                waitForIdle()
            }
        }
        tap(upNext)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { count(upNext) == 0 }
        assertFullscreen()
        assertStripSays(string(Res.string.song_details_song_position, 2, 2))
        assertStripSays(RISING_SUN_TITLE)
    }

    @Test
    fun `the fullscreen dots of a setlist’s song of one page say so and offer the songs beside it`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
        libraryFiles = SHORT_SONGS.associate { title -> "songs/${shortSongFile(title)}" to "{title: $title}\n{artist: Campfire Tests}\n\n[C]Home again\n".encodeToByteArray() } +
            ("setlists/campfire_tests-short.setlist.json" to
                """{"title": "Campfire short songs", "songs": [${SHORT_SONGS.joinToString { """{"file": "${shortSongFile(it)}"}""" }}]}""".encodeToByteArray()),
    ) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        tap(hasText(SHORT_SONGS.first(), substring = true) and hasClickAction())
        tap(hasContentDescription(string(Res.string.song_details_fullscreen)))
        assertFullscreen()
        val dots = SemanticsMatcher("is the dots") { it.config.getOrNull(SemanticsProperties.StateDescription) == string(Res.string.song_details_step_progress_page, 1, 1) } and isInStrip()
        val actions = { onNode(dots).fetchSemanticsNode().config[SemanticsActions.CustomActions] }
        assertEquals(listOf(string(Res.string.song_details_next_song)), actions().map { it.label })
        // The first press asks for a second, as the button's does.
        repeat(2) {
            runOnIdle { actions().single().action() }
            waitForIdle()
        }
        assertStripSays(SHORT_SONGS.last())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { actions().map { it.label } == listOf(string(Res.string.song_details_previous_song)) }
    }

    @Test
    fun `a song drawn on is not made fullscreen`() = runAppTest(platform = ImpersonatedPlatform.WINDOWS) {
        openSong()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.song_details_draw)) and hasClickAction())
        pressF()
        assertEquals(0, count(hasContentDescription(string(Res.string.song_details_fullscreen_leave))))
        pressEscape()
        pressF()
        assertFullscreen()
    }

    @Test
    fun `a song edited or exported from the fullscreen mode is come back to outside it`() = runAppTest(platform = ImpersonatedPlatform.WINDOWS) {
        openSong()
        pressF()
        assertFullscreen()
        pressWithCtrl(Key.E)
        assertIs<CampfireDestination.SongEditor>(top())
        pressEscape()
        assertNotFullscreen()
        pressF()
        assertFullscreen()
        pressWithCtrl(Key.S)
        assertIs<DialogType.Export>(runOnIdle { viewModel.dialogHost.visibleDialog.value })
        swipeBack()
        // The export screen slides off over the song, which nothing can be read of until it is gone.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { count(hasContentDescription(string(Res.string.back))) == 1 }
        assertNotFullscreen()
    }

    @Test
    fun `a song whose window the system animates to the full screen waits for it and then makes for one place`() = runAppTest(window = TALL_WINDOW, platform = ImpersonatedPlatform.WINDOWS) {
        openSong()
        val narrow = windowSize
        assertOneMove(width = 1_500.dp, height = 1_100.dp)
        assertFullscreen()
        assertOneMove(width = narrow.width.dp, height = narrow.height.dp, hasDock = true)
        assertNotFullscreen()
    }

    @Test
    fun `a song whose window stays as it is moves to its place in one go as its bars and its dock leave and come back`() = runAppTest(window = DOCKED_WINDOW, platform = ImpersonatedPlatform.WINDOWS) {
        openSong()
        repeat(2) {
            val start = firstLine()
            mainClock.autoAdvance = false
            onRoot().performKeyInput { pressKey(Key.F) }
            val places = List(LANDING_FRAMES) {
                mainClock.advanceTimeByFrame()
                runWithoutImplicitWait { firstLine() }
            }
            mainClock.autoAdvance = true
            waitForIdle()
            val end = firstLine()
            assertOneGlide(start, places, end)
            assertTrue((places[GLIDE_FRAMES] - end).getDistance() <= 2f, "The song took longer than one glide to $end: $places")
        }
    }

    @Test
    fun `the app bar and the side panel slide out over the edges they stand at and back in over them`() = runAppTest(window = DOCKED_WINDOW, platform = ImpersonatedPlatform.WINDOWS) {
        openSong()
        fun appBarTop() = onAllNodes(hasContentDescription(string(Res.string.back))).fetchSemanticsNodes().firstOrNull()?.positionInRoot?.y
        fun panelStart() = onAllNodes(opensTempoSheet()).fetchSemanticsNodes().firstOrNull()?.positionInRoot?.x
        val top = assertNotNull(appBarTop())
        val start = assertNotNull(panelStart())
        repeat(2) { way ->
            mainClock.autoAdvance = false
            onRoot().performKeyInput { pressKey(Key.F) }
            val frames = List(LANDING_FRAMES) {
                mainClock.advanceTimeByFrame()
                runWithoutImplicitWait { appBarTop() to panelStart() }
            }
            mainClock.autoAdvance = true
            waitForIdle()
            // From the first place to past the edge, or the other way round.
            val tops = frames.mapNotNull { it.first }.let { if (way == 0) it else it.reversed() }
            val starts = frames.mapNotNull { it.second }.let { if (way == 0) it else it.reversed() }
            assertTrue(tops.zipWithNext().all { (before, after) -> after <= before } && tops.last() < top - 40f, "The app bar did not slide from $top: $tops")
            assertTrue(starts.zipWithNext().all { (before, after) -> after >= before } && starts.last() > start + 100f, "The side panel did not slide from $start: $starts")
        }
    }

    @Test
    fun `the scale chips stay drawn while the dock slides out`() = runAppTest(platform = ImpersonatedPlatform.WINDOWS) {
        openSong()
        val chip = hasText("minor", substring = true) and hasClickAction()
        fun contrast() = onAllNodes(chip).fetchSemanticsNodes().first().boundsInRoot.let { bounds ->
            val map = captureWindow().toPixelMap()
            val rows = bounds.top.toInt() until minOf(bounds.bottom.toInt(), map.height)
            val luminances = rows.flatMap { y -> (bounds.left.toInt() until bounds.right.toInt()).map { x -> map[x, y].luminance() } }
            luminances.max() - luminances.min()
        }
        val before = contrast()
        mainClock.autoAdvance = false
        onRoot().performKeyInput { pressKey(Key.F) }
        repeat(6) { mainClock.advanceTimeByFrame() }
        val after = runWithoutImplicitWait { contrast() }
        assertTrue(after > before * 0.8f, "The chip faded from a contrast of $before to $after")
        mainClock.autoAdvance = true
    }

    @Test
    fun `a page further into the song moves to its place in one go on a phone`() = runAppTest(platform = ImpersonatedPlatform.WINDOWS) {
        openSong()
        repeat(2) {
            onRoot().performKeyInput { pressKey(Key.DirectionDown) }
            waitForIdle()
        }
        repeat(2) {
            val start = lyricsInView().associate { it.lyrics() to it.positionInRoot }
            mainClock.autoAdvance = false
            onRoot().performKeyInput { pressKey(Key.F) }
            val frames = List(LANDING_FRAMES) {
                mainClock.advanceTimeByFrame()
                runWithoutImplicitWait { lyricsInView() }.associate { it.lyrics() to it.positionInRoot }
            }
            mainClock.autoAdvance = true
            waitForIdle()
            val end = lyricsInView().associate { it.lyrics() to it.positionInRoot }
            // A line bound for another page is off the screen before the bars rest, which is when that page takes its own place.
            val kept = start.keys.intersect(end.keys)
            assertTrue(kept.isNotEmpty(), "Nothing the reader saw is left: $start, $end")
            kept.forEach { line -> assertOneGlide(start.getValue(line), frames.map { assertNotNull(it[line], "\"$line\" was gone on its way") }, end.getValue(line)) }
        }
    }

    @Test
    fun `the end of the page is there until the dock coming back covers it`() = listOf(TestWindow.PHONE, DOCKED_WINDOW).forEach { window ->
        runAppTest(window = window, platform = ImpersonatedPlatform.WINDOWS) {
            openSong()
            pressF()
            val last = lyricsInView().maxBy { it.boundsInRoot.bottom }.lyrics()
            mainClock.autoAdvance = false
            onRoot().performKeyInput { pressKey(Key.F) }
            // In the next one a section bound for another page may be on its way out of the window.
            mainClock.advanceTimeByFrame()
            val shown = runWithoutImplicitWait { lyricsInView() }.map { it.lyrics() }
            assertTrue(last in shown, "\"$last\" was cut off before anything covered it: $shown")
            mainClock.autoAdvance = true
        }
    }

    @Test
    fun `a song in one column does not fade out before the dock coming back covers it`() = runAppTest(platform = ImpersonatedPlatform.WINDOWS, songLayout = SongLayout.CONTINUOUS) {
        openSong()
        pressF()
        val before = inkAboveDockRoom()
        mainClock.autoAdvance = false
        onRoot().performKeyInput { pressKey(Key.F) }
        repeat(2) { mainClock.advanceTimeByFrame() }
        val after = runWithoutImplicitWait { inkAboveDockRoom() }
        assertTrue(before > 50 && after > before / 2, "The song was drawn with $before dark pixels there, and then with $after")
        mainClock.autoAdvance = true
    }

    @Test
    fun `the bar of a setlist leaves from where it stood above the system’s own`() = runAppTest(
        window = TestWindow.PHONE,
        setlists = listOf(TWO_SONGS_SETLIST),
        chrome = SystemChrome.AndroidPhone,
    ) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        tap(hasText(FIRST_SONG_TITLE, substring = true) and hasClickAction())
        repeat(2) {
            mainClock.autoAdvance = false
            val tops = listOfNotNull(pagerBarTop()).toMutableList()
            runOnUiThread { viewModel.navigator.songFullscreen.toggle() }
            repeat(LANDING_FRAMES) {
                mainClock.advanceTimeByFrame()
                runWithoutImplicitWait { pagerBarTop() }?.let { tops += it }
            }
            mainClock.autoAdvance = true
            waitForIdle()
            assertTrue(tops.size > 5, "The bar was not seen on its way: $tops")
            assertTrue(tops.zipWithNext().all { (before, after) -> abs(after - before) <= 16f }, "The bar jumped: $tops")
        }
    }

    @Test
    fun `the step buttons and the dots are gone and back at once as the window lands`() = runAppTest(platform = ImpersonatedPlatform.WINDOWS) {
        openSong()
        assertEquals(1, count(stepButton()))
        repeat(2) {
            mainClock.autoAdvance = false
            windowPhase = WindowPhase.LANDING
            onRoot().performKeyInput { pressKey(Key.F) }
            repeat(3) { mainClock.advanceTimeByFrame() }
            val landed = runWithoutImplicitWait { stepControls() }
            windowPhase = WindowPhase.AT_REST
            mainClock.autoAdvance = true
            waitForIdle()
            assertEquals(stepControls(), landed, "The controls were still on their way.")
        }
        assertEquals(1, count(stepButton()))
    }

    @Test
    fun `the fullscreen dots fade away and back as another text size has the song fit its page or not`() = runAppTest(
        platform = ImpersonatedPlatform.WINDOWS,
        libraryFiles = mapOf("songs/$RESIZED_SONG_FILE" to RESIZED_SONG.encodeToByteArray()),
    ) {
        runOnIdle {
            viewModel.preferencesController.changeUserPreferences { copy(areBackingTracksEnabled = false) }
            viewModel.fontScaleController.setFontScale(UserPreferences.MAX_FONT_SCALE)
            viewModel.navigator.updateBackStack { add(CampfireDestination.SongDetails(listOf(RESIZED_SONG_FILE), setlistFileName = null, initialIndex = 0)) }
        }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { count(hasProgressBar()) > 0 }
        pressF()
        assertFullscreen()
        val dots = onNode(hasProgressBar()).fetchSemanticsNode().boundsInRoot
        val shown = inkIn(dots)
        assertTrue(shown > 0f, "There are no dots to begin with.")
        assertChangesGradually(dots, from = shown, to = 0f, fontScale = UserPreferences.MIN_FONT_SCALE)
        assertChangesGradually(dots, from = 0f, to = shown, fontScale = UserPreferences.MAX_FONT_SCALE)
    }

    /** Sets the text size to [fontScale], and follows what is drawn in [area] from what it is [from] to what it comes to. */
    private fun AppTestScope.assertChangesGradually(area: Rect, from: Float, to: Float, fontScale: Float) {
        mainClock.autoAdvance = false
        runOnUiThread { viewModel.fontScaleController.setFontScale(fontScale) }
        val frames = List(LANDING_FRAMES) {
            mainClock.advanceTimeByFrame()
            runWithoutImplicitWait { inkIn(area) }
        }
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals(to, inkIn(area), absoluteTolerance = 1f, "The dots did not come to what they were to be.")
        val between = maxOf(from, to) * 0.1f..maxOf(from, to) * 0.9f
        assertTrue(frames.count { it in between } >= 3, "The dots were there or gone at once: $frames")
    }

    /** How much is drawn in [area] over the color of its corner. */
    private fun AppTestScope.inkIn(area: Rect): Float {
        val pixels = captureWindow().toPixelMap(area.left.toInt(), area.top.toInt(), area.width.toInt(), area.height.toInt())
        val background = pixels[0, 0]
        return (0 until pixels.width).sumOf { x ->
            (0 until pixels.height).sumOf { y -> pixels[x, y].let { abs(it.red - background.red) + abs(it.green - background.green) + abs(it.blue - background.blue) }.toDouble() }
        }.toFloat()
    }

    /** Where the step buttons and the dots are, and how large: a button grows as it arrives, and the strip's dots widen. */
    private fun AppTestScope.stepControls() =
        listOf(stepButton(), hasProgressBar()).map { matcher -> onAllNodes(matcher).fetchSemanticsNodes().map { it.boundsInRoot } }

    private fun hasProgressBar() = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)

    /**
     * Toggles the mode as macOS does the window with it, and follows the first line of the song to where it comes to rest, and
     * the dock, where it is on its way back by then ([hasDock]), as the window's edge moves.
     */
    private fun AppTestScope.assertOneMove(width: Dp, height: Dp, hasDock: Boolean = false) {
        val start = firstLine()
        mainClock.autoAdvance = false
        windowPhase = WindowPhase.ANIMATING
        onRoot().performKeyInput { pressKey(Key.F) }
        repeat(ANIMATION_FRAMES) {
            mainClock.advanceTimeByFrame()
            assertEquals(start.x, runWithoutImplicitWait { firstLine() }.x, "The song was rearranged while the system animated the window.")
        }
        val dockRoom = if (hasDock) dockRoom() else null
        resizeWindow(width = width, height = height)
        mainClock.advanceTimeByFrame()
        if (hasDock) assertEquals(dockRoom, dockRoom(), "The dock let go of the window's edge.")
        windowPhase = WindowPhase.LANDING
        val places = List(LANDING_FRAMES) { frame ->
            mainClock.advanceTimeByFrame()
            if (frame == 1) windowPhase = WindowPhase.AT_REST
            runWithoutImplicitWait { firstLine() }
        }
        mainClock.autoAdvance = true
        waitForIdle()
        val end = firstLine()
        val distances = places.map { (it - end).getDistance() }
        assertTrue(distances.first() > 100f, "The song has nowhere to go: $places.")
        assertTrue(distances.zipWithNext().all { (before, after) -> after <= before + 2f }, "The song changed its mind on the way to $end: $places")
        assertTrue(distances.last() <= 2f, "The song was still on its way to $end: $places")
    }

    /** From [start] to [end] along both axes at once, and never back. */
    private fun assertOneGlide(start: Offset, places: List<Offset>, end: Offset) {
        assertTrue((start - end).getDistance() > 20f, "The song has nowhere to go: $places.")
        listOf(Offset::x, Offset::y).forEach { axis ->
            val distances = (listOf(start) + places).map { abs(axis(it) - axis(end)) }
            assertTrue(distances.zipWithNext().all { (before, after) -> after <= before + 1f }, "The song changed its mind on the way from $start to $end: $places")
        }
    }

    /** How much is written in the part of the window the dock takes last, where the song still shows as it sets off. */
    private fun AppTestScope.inkAboveDockRoom() = captureWindow().toPixelMap().let { map ->
        (map.height * 7 / 8 until map.height * 15 / 16).sumOf { y -> (0 until map.width).count { x -> map[x, y].luminance() < 0.05f } }
    }

    private fun AppTestScope.pagerBarTop() = onAllNodes(hasContentDescription(string(Res.string.song_details_next_song))).fetchSemanticsNodes().firstOrNull()?.positionInRoot?.y

    /** A line's text without the places it may be broken at. */
    private fun SemanticsNode.lyrics() = config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString().replace("\u200B", "")

    private fun AppTestScope.lyricsInView() = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true).fetchSemanticsNodes()
        .filter { node -> node.boundsInRoot.height > 2f && LYRICS.any { it in node.lyrics() } }

    /** How far above the window's bottom edge the dock's tempo ends. */
    private fun AppTestScope.dockRoom() = windowSize.height - runWithoutImplicitWait { onAllNodes(opensTempoSheet()).fetchSemanticsNodes().single() }.boundsInRoot.bottom

    private fun AppTestScope.firstLine() = onAllNodes(SemanticsMatcher("is the first line") { node ->
        val config = node.config
        "house in" in (config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + config.getOrNull(SemanticsProperties.Text).orEmpty()).joinToString()
    }, useUnmergedTree = true).fetchSemanticsNodes().first().boundsInRoot.topLeft

    private fun AppTestScope.assertFullscreen() {
        assertEquals(1, count(hasContentDescription(string(Res.string.song_details_fullscreen_leave))), "The strip is not there.")
        assertEquals(0, count(hasContentDescription(string(Res.string.back))), "The app bar is still there.")
        assertEquals(0, count(opensTempoSheet()), "The dock is still there.")
    }

    private fun AppTestScope.assertNotFullscreen() {
        assertIs<CampfireDestination.SongDetails>(top())
        assertEquals(0, count(hasContentDescription(string(Res.string.song_details_fullscreen_leave))), "The strip is still there.")
        assertEquals(1, count(hasContentDescription(string(Res.string.back))), "The app bar is not back.")
        assertEquals(1, count(opensTempoSheet()), "The dock is not back.")
    }

    private fun AppTestScope.stepButton() = hasContentDescription(string(Res.string.song_details_next_page)) and hasClickAction()

    /** Centred on the strip's line: a section's chip may stop the backing as well. */
    private fun isInStrip() = SemanticsMatcher("is in the strip") { it.boundsInRoot.center.y < STRIP_HEIGHT }

    /** The dots, at the page of [index]. */
    private fun readsPage(index: Int) = SemanticsMatcher("reads page $index") {
        it.config.getOrNull(SemanticsProperties.ProgressBarRangeInfo)?.current == index.toFloat()
    }

    /** The strip's text is one line with the parts isolated, so each is looked for on its own. */
    private fun AppTestScope.assertStripSays(part: String) = assertTrue(count(hasText(part, substring = true)) > 0, "The strip does not say \"$part\".")

    private fun AppTestScope.count(matcher: SemanticsMatcher) = onAllNodes(matcher).fetchSemanticsNodes().size

    private fun AppTestScope.top() = runOnIdle { viewModel.navigator.backStack.last() }

    private fun AppTestScope.pressF() {
        onRoot().performKeyInput { pressKey(Key.F) }
        waitForIdle()
    }

    private fun AppTestScope.pressWithCtrl(key: Key) {
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(key) } }
        waitForIdle()
    }

    /** Escape as the desktop's window hears it. */
    private fun AppTestScope.pressEscape() {
        runOnIdle { viewModel.handleKeyEvent(KeyEvent(key = Key.Escape, type = KeyEventType.KeyDown), onExit = {}) }
        waitForIdle()
    }
}

private const val FIRST_SONG_TITLE = "Home on the Range"
private const val TWO_SONGS_SETLIST = "campfire_tests-two_songs.setlist.json"
private const val MAX_STEPS = 20

/** Words of its verses, which no bar or chip has. */
private val LYRICS = listOf("gambler", "mother", "sweetheart", "glasses", "drunkard", "suitcase", "mama", "platform", "poor soul", "New Orleans")
private val SHORT_SONGS = listOf("Campfire short song one", "Campfire short song two")

/** Read whole at the smallest text size and in several pages at the largest. */
private const val RESIZED_SONG_FILE = "campfire_tests-resized.cho"
private val RESIZED_SONG = "{title: Resized}\n{artist: Campfire Tests}\n\n" + ("{start_of_verse}\n" + "[E] [A] [E]\n".repeat(8) + "{end_of_verse}\n\n").repeat(4)

private fun shortSongFile(title: String) = "campfire_tests-${title.lowercase().replace(' ', '_')}.cho"

/** Tall enough for the first line to be on the first page of the song in it, as it is in the full screen. */
private val TALL_WINDOW = TestWindow(width = 700.dp, height = 950.dp)

/** Wide enough for the dock to be a panel beside the song, and for the song to be centred in what it leaves. */
private val DOCKED_WINDOW = TestWindow(width = 1_500.dp, height = 950.dp)

/** Longer than the bars take to follow the mode by themselves. */
private const val ANIMATION_FRAMES = 45
private const val LANDING_FRAMES = 60

/** What the one spring everything moves on takes to all but end. */
private const val GLIDE_FRAMES = 25
private const val STRIP_HEIGHT = 28f
private const val TIMEOUT_MILLIS = 5_000L
