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

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.screenshots.opensTempoSheet
import com.pandulapeter.campfire.screenshots.scrollIntoView
import kotlin.test.assertEquals
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.semantics.SemanticsProperties
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_auto_scroll_lead_in
import com.pandulapeter.campfire.presentation.resources.song_details_auto_scroll_play
import com.pandulapeter.campfire.presentation.resources.song_details_section_collapse
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A song laid out in one column that scrolls by itself, driven as a performer drives it. While it plays, the clock is
 * the test's to advance: playing awaits a frame forever, and with a clock that advances by itself, waiting for the app
 * to go idle waits for that to end.
 */
@OptIn(ExperimentalTestApi::class)
internal class AutoScrollTest {

    @Test
    fun `a section folded while the song plays leaves the reader where the song had played to`() = runAppTest(
        window = TestWindow.PHONE,
        songs = listOf(LONG_SONG_FILE),
        songLayout = SongLayout.CONTINUOUS,
    ) {
        openSong(LONG_SONG_TITLE)
        val start = topmostLine()
        mainClock.autoAdvance = false
        try {
            onRoot().performKeyInput { pressKey(Key.Spacebar) }
            mainClock.advanceTimeBy(PLAYED_MILLIS)
            // Played on until a section's header is in sight below the reading line, as the sections may be longer
            // than the room the dock leaves the song.
            repeat(MAX_WAITS) { if (chevronBelowReadingLine() == null) mainClock.advanceTimeBy(WAIT_MILLIS) }
            val played = topmostLine()
            assertTrue(played.index > start.index, "The song has not moved while playing, so nothing could send it back.")
            foldSectionBelowReadingLine()
            mainClock.advanceTimeBy(FOLDED_MILLIS)
            val folded = topmostLine()
            val playedIndex = folded.keys.indexOf(played.keys[played.index])
            assertTrue(
                folded.index >= playedIndex,
                "Folding a section sent the song back from \"${played.keys[played.index].first}\" to \"${folded.keys[folded.index].first}\".",
            )
        } finally {
            // Stopped before the clock is handed back, so that no frame loop is left running.
            onRoot().performKeyInput { pressKey(Key.Spacebar) }
            mainClock.advanceTimeByFrame()
            mainClock.autoAdvance = true
        }
    }

    @Test
    fun `two quick presses of the pedal nudge a scrolling song twice as far as one`() = runAppTest(
        window = TestWindow.PHONE,
        songs = listOf(LONG_SONG_FILE),
        songLayout = SongLayout.CONTINUOUS,
    ) {
        openSong(LONG_SONG_TITLE)
        val line = topmostLine().let { it.keys[it.index] }
        val start = lineTop(line)
        onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        waitForIdle()
        val nudged = lineTop(line)
        val one = start - nudged
        mainClock.autoAdvance = false
        try {
            onRoot().performKeyInput { pressKey(Key.DirectionDown) }
            mainClock.advanceTimeBy(SECOND_PRESS_MILLIS)
            onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        } finally {
            mainClock.autoAdvance = true
        }
        waitForIdle()
        val two = nudged - lineTop(line)
        assertTrue(one > 0f, "A press of the pedal did not nudge the song.")
        assertTrue(abs(two - 2 * one) <= 1f, "Two quick presses nudged the song $two, not twice the $one of one press.")
    }

    @Test
    fun `a chord's sheet opened from the dock pauses the song until it is put away, and the Tempo sheet stops it`() = runAppTest(
        window = TestWindow.PHONE,
        songs = listOf(LONG_SONG_FILE),
        songLayout = SongLayout.CONTINUOUS,
        extraPreferences = NO_LEAD_IN,
    ) {
        openSong(LONG_SONG_TITLE)
        val chordCell = hasText(DOCK_CHORD) and hasClickAction() and hasAnyAncestor(hasScrollAction())
        scrollIntoView(chordCell)
        mainClock.autoAdvance = false
        try {
            onRoot().performKeyInput { pressKey(Key.Spacebar) }
            mainClock.advanceTimeBy(SHEET_MILLIS)
            onAllNodes(chordCell).onFirst().performTouchInput { click() }
            mainClock.advanceTimeBy(SHEET_MILLIS)
            val paused = scroll()
            mainClock.advanceTimeBy(SHEET_MILLIS)
            assertEquals(paused, scroll(), "The song went on scrolling under the chord's sheet.")
            pressBack()
            mainClock.advanceTimeBy(SHEET_MILLIS)
            val resumed = scroll()
            mainClock.advanceTimeBy(SHEET_MILLIS)
            assertTrue(scroll() > resumed, "The song did not play on once the chord's sheet was put away.")
            onNode(opensTempoSheet()).performTouchInput { click() }
            mainClock.advanceTimeBy(SHEET_MILLIS)
            pressBack()
            mainClock.advanceTimeBy(SHEET_MILLIS)
            val stopped = scroll()
            mainClock.advanceTimeBy(SHEET_MILLIS)
            assertEquals(stopped, scroll(), "The song played on after the Tempo sheet, which stops it.")
        } finally {
            mainClock.advanceTimeByFrame()
            mainClock.autoAdvance = true
        }
    }

    @Test
    fun `a song scrolling by itself plays on into the next song of a setlist`() = runAppTest(
        window = TestWindow.PHONE,
        setlists = listOf(TWO_SONGS_SETLIST),
        songLayout = SongLayout.CONTINUOUS,
        extraPreferences = NO_LEAD_IN,
    ) {
        assertTrue(playedIntoNextSong() > 0f, "The next song of the setlist stood still after moving on to it while playing.")
    }

    @Test
    fun `with Keep scrolling through the setlist off the next song waits at its top`() = runAppTest(
        window = TestWindow.PHONE,
        setlists = listOf(TWO_SONGS_SETLIST),
        songLayout = SongLayout.CONTINUOUS,
        extraPreferences = NO_LEAD_IN + ("shouldAutoScrollThroughSetlist" to JsonPrimitive(false)),
    ) {
        assertEquals(0f, playedIntoNextSong(), "The next song of the setlist played with the switch off.")
    }

    @Test
    fun `a song played from its top holds still for its lead-in, counting it down, and then scrolls`() = runAppTest(
        window = TestWindow.PHONE,
        songs = listOf(LONG_SONG_FILE),
        songLayout = SongLayout.CONTINUOUS,
    ) {
        openSong(LONG_SONG_TITLE)
        mainClock.autoAdvance = false
        try {
            onRoot().performKeyInput { pressKey(Key.Spacebar) }
            mainClock.advanceTimeBy(SHEET_MILLIS)
            assertEquals(0f, scroll(), "The song moved before the lines above its reading line were played.")
            // The words before the count, whichever count is left, without the direction isolate the template puts around it
            // and the description, a plain text, leaves out.
            val countdown = pluralString(Res.plurals.song_details_auto_scroll_lead_in, 2).substringBefore("2").trimEnd('\u2068')
            assertTrue(
                onAllNodes(hasContentDescription(countdown, substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty(),
                "The seconds until the song moves were not counted down.",
            )
            repeat(MAX_WAITS) { if (scroll() == 0f) mainClock.advanceTimeBy(WAIT_MILLIS * 2) }
            assertTrue(scroll() > 0f, "The song never started scrolling after its lead-in.")
        } finally {
            onRoot().performKeyInput { pressKey(Key.Spacebar) }
            mainClock.advanceTimeByFrame()
            mainClock.autoAdvance = true
        }
    }

    @Test
    fun `a setlist played through onto an empty last song stops, and one Back leaves the screen`() = runAppTest(
        window = TestWindow.PHONE,
        songLayout = SongLayout.CONTINUOUS,
        extraPreferences = NO_LEAD_IN,
        libraryFiles = mapOf(
            "songs/$EMPTY_SONG_FILE" to "{title: Empty}\n".encodeToByteArray(),
            "setlists/$EMPTY_LAST_SETLIST" to """{"title": "Ends Empty", "songs": [{"file": "$HOUSE_OF_THE_RISING_SUN"}, {"file": "$EMPTY_SONG_FILE"}]}""".encodeToByteArray(),
        ),
    ) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        tap(hasText(RISING_SUN_TITLE, substring = true) and hasClickAction())
        waitUntil(timeoutMillis = OPEN_MILLIS) { songViewport() != null }
        waitForIdle()
        mainClock.autoAdvance = false
        try {
            onRoot().performKeyInput { pressKey(Key.Spacebar) }
            mainClock.advanceTimeBy(SHEET_MILLIS)
            assertTrue(onScreenScroll() > 0f, "The setlist's first song did not play.")
            onRoot().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.DirectionDown) } }
            mainClock.advanceTimeBy(SHEET_MILLIS)
            pressBack()
            mainClock.advanceTimeBy(SHEET_MILLIS)
            assertTrue(
                runOnIdle { viewModel.navigator.backStack.last() !is CampfireDestination.SongDetails },
                "The first Back was spent stopping a scroll the empty last song had nothing to play of.",
            )
        } finally {
            mainClock.advanceTimeByFrame()
            mainClock.autoAdvance = true
        }
    }

    @Test
    fun `a song of pictures alone scrolls by itself to its end, turned on its side too`() {
        val pictures = listOf(60, 120, 180).map(::portraitPng)
        val names = pictures.map { picture -> MessageDigest.getInstance("SHA-256").digest(picture).joinToString("") { "%02x".format(it) }.take(16) + ".png" }
        val song = "{title: $PICTURES_TITLE}\n{artist: Campfire Tests}\n" + names.joinToString("") { "{image: src=$it}\n" }
        runAppTest(
            window = TestWindow.PHONE,
            songLayout = SongLayout.CONTINUOUS,
            extraPreferences = NO_LEAD_IN,
            libraryFiles = mapOf("songs/$PICTURES_FILE" to song.encodeToByteArray()) + names.zip(pictures).associate { (name, bytes) -> "files/$name" to bytes },
        ) {
            openSong(PICTURES_TITLE)
            val play = hasContentDescription(string(Res.string.song_details_auto_scroll_play)) and hasClickAction()
            onNode(play).assertIsEnabled()
            mainClock.autoAdvance = false
            try {
                onNode(play).performTouchInput { click() }
                mainClock.advanceTimeBy(SHEET_MILLIS)
                val played = scroll()
                assertTrue(played > 0f, "A song of pictures alone did not scroll by itself.")
                resizeWindow(TestWindow.PHONE_ON_ITS_SIDE.width, TestWindow.PHONE_ON_ITS_SIDE.height)
                mainClock.advanceTimeBy(FOLDED_MILLIS)
                val turned = scroll()
                mainClock.advanceTimeBy(SHEET_MILLIS)
                assertTrue(scroll() > turned, "The song of pictures stopped scrolling once the window was turned on its side.")
                repeat(MAX_WAITS) { if (onAllNodes(play).fetchSemanticsNodes().isEmpty()) mainClock.advanceTimeBy(WAIT_MILLIS * 2) }
                assertTrue(onAllNodes(play).fetchSemanticsNodes().isNotEmpty(), "The song of pictures did not stop at its end.")
            } finally {
                mainClock.advanceTimeByFrame()
                mainClock.autoAdvance = true
            }
        }
    }

    /**
     * Opens the setlist's first song, plays it, moves on to the next with Shift + Down, and answers how far that one has
     * scrolled a while later.
     */
    private fun AppTestScope.playedIntoNextSong(): Float {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        // A setlist's row is numbered, which its text starts with.
        tap(hasText(FIRST_SETLIST_SONG_TITLE, substring = true) and hasClickAction())
        waitUntil(timeoutMillis = OPEN_MILLIS) { songViewport() != null }
        waitForIdle()
        mainClock.autoAdvance = false
        try {
            onRoot().performKeyInput { pressKey(Key.Spacebar) }
            mainClock.advanceTimeBy(SHEET_MILLIS)
            assertTrue(onScreenScroll() > 0f, "The setlist's first song did not play.")
            onRoot().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.DirectionDown) } }
            mainClock.advanceTimeBy(SHEET_MILLIS)
            val arrived = onScreenScroll()
            mainClock.advanceTimeBy(SHEET_MILLIS)
            val moved = onScreenScroll() - arrived
            // Stopped before the clock is handed back, so that no frame loop is left running.
            if (moved > 0f) onRoot().performKeyInput { pressKey(Key.Spacebar) }
            return moved
        } finally {
            mainClock.advanceTimeByFrame()
            mainClock.autoAdvance = true
        }
    }

    /** The scroll of the song on screen, of the setlist's songs the pager composes beside one another. */
    private fun AppTestScope.onScreenScroll(): Float {
        val window = onRoot().fetchSemanticsNode().boundsInRoot
        return onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .filter { it.children.isNotEmpty() && songPieces(it, 0f).isNotEmpty() }
            .single { it.boundsInRoot.left >= window.left && it.boundsInRoot.right <= window.right && !it.boundsInRoot.isEmpty }
            .scroll()
    }

    private fun AppTestScope.scroll() = checkNotNull(songViewport()).scroll()

    /** The pieces of the song in the order they are read, and which of them is the topmost one wholly on screen. */
    private class TopmostLine(val keys: List<Pair<String, Int>>, val index: Int)

    private fun AppTestScope.topmostLine(): TopmostLine {
        val viewport = checkNotNull(songViewport())
        val bounds = viewport.unclippedBounds()
        val scroll = viewport.scroll()
        val pieces = songPieces(viewport, bounds.top - scroll)
        return TopmostLine(
            keys = pieces.map { it.key },
            index = pieces.indexOfFirst { it.bounds.top >= scroll && it.bounds.bottom <= scroll + bounds.height },
        )
    }

    /** Where the piece of the song [key] names is on screen. */
    private fun AppTestScope.lineTop(key: Pair<String, Int>) = songPieces(checkNotNull(songViewport()), 0f).single { it.key == key }.bounds.top

    /**
     * Folds a section whose heading is on screen below the reading line, which is a third of the way down the song, with a
     * mouse's click on its chevron, which is the header's as much as its name is.
     */
    private fun AppTestScope.foldSectionBelowReadingLine() {
        val chevron = checkNotNull(chevronBelowReadingLine()) { "No section's header came into sight below the reading line." }
        onNode(SemanticsMatcher("is the chevron") { it.id == chevron.id }, useUnmergedTree = true).performMouseInput { click() }
    }

    /** The fold chevron of a section header on screen in the lower part of the song, past its reading line, if any. */
    private fun AppTestScope.chevronBelowReadingLine(): SemanticsNode? {
        val viewport = checkNotNull(songViewport()).unclippedBounds()
        return onAllNodes(hasContentDescription(string(Res.string.song_details_section_collapse), substring = true), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .firstOrNull { node ->
                val bounds = node.unclippedBounds()
                bounds.top > viewport.top + viewport.height / 2 && bounds.bottom < viewport.bottom
            }
    }
}

/** A PNG twice as tall as it is wide, so that a page of a scanned sheet fitted to a phone's column is taller than its screen. */
private fun portraitPng(blue: Int) = ByteArrayOutputStream().also { output ->
    val image = BufferedImage(300, 600, BufferedImage.TYPE_INT_RGB)
    for (y in 0 until 600) for (x in 0 until 300) image.setRGB(x, y, Color(x * 255 / 300, y * 255 / 600, blue).rgb)
    ImageIO.write(image, "png", output)
}.toByteArray()

/** Turns the lead-in off for the tests of what playing does once the song moves, so that it moves at once. */
private val NO_LEAD_IN = mapOf("isAutoScrollLeadInEnabled" to JsonPrimitive(false))

/** The demo songs in the order they are sung, Home on the Range first, so that it has one to move on to. */
private const val TWO_SONGS_SETLIST = "campfire_tests-two_songs.setlist.json"
private const val FIRST_SETLIST_SONG_TITLE = "Home on the Range"
private const val OPEN_MILLIS = 10_000L

/** A song that is its scanned sheet: three pictures, each taller than the phone is wide, and no line. */
private const val PICTURES_FILE = "campfire_tests-a_scanned_sheet.cho"
private const val PICTURES_TITLE = "A Scanned Sheet"

/** A setlist ending in a song with nothing but its title, after one that scrolls at the phone window. */
private const val EMPTY_LAST_SETLIST = "campfire_tests-ends_empty.setlist.json"
private const val EMPTY_SONG_FILE = "campfire_tests-empty.cho"

/** A chord of the song that is not its key, so that only its diagram in the dock is named by it alone. */
private const val DOCK_CHORD = "C"

/** Long enough for a sheet to come up or go, and for a playing song to move. */
private const val SHEET_MILLIS = 1_500L

private const val LONG_SONG_FILE = "campfire_tests-the_long_road_north.cho"
private const val LONG_SONG_TITLE = "The Long Road North"

/** About five lines of the song at its 112 BPM, two bars a line. */
private const val PLAYED_MILLIS = 20_000L

/** How long the song plays on at a time, at most [MAX_WAITS] times, waiting for a section's header to come into sight. */
private const val WAIT_MILLIS = 500L
private const val MAX_WAITS = 60

/** Well inside the first nudge's quarter of a second, so that the second press lands while it still moves. */
private const val SECOND_PRESS_MILLIS = 100L

/** The wait for a new layout to settle, the section's spring, and the glide back, with time to spare. */
private const val FOLDED_MILLIS = 2_000L
