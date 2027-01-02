/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.setlists

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.setlists_actions
import com.pandulapeter.campfire.presentation.resources.setlists_done_reordering
import com.pandulapeter.campfire.presentation.resources.setlists_move_down
import com.pandulapeter.campfire.presentation.resources.setlists_reorder
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A song or a break of a setlist taller than the screen dragged by its handle or by a long press on it, and held still over its new place, where a touch screen
 * goes on reporting the finger without moving it: the list stays where it is under the finger.
 */
internal class SetlistReorderDragTest {

    @Test
    fun `a song dragged by its handle and held still leaves the list where it is`() = assertListStaysUnderHeldSong(isLongPress = false)

    @Test
    fun `a song dragged by a long press and held still leaves the list where it is`() = assertListStaysUnderHeldSong(isLongPress = true)

    @Test
    fun `a break dragged by its handle past two songs is written where it was dropped`() = assertListStaysUnderHeldSong(isLongPress = false, breakBefore = 4)

    @Test
    fun `a break dragged by a long press past two songs is written where it was dropped`() = assertListStaysUnderHeldSong(isLongPress = true, breakBefore = 4)

    @Test
    fun `a break dragged between two columns of songs is written where it was dropped`() =
        assertListStaysUnderHeldSong(isLongPress = false, breakBefore = 4, window = TestWindow.TABLET)

    @Test
    fun `a song taken past the middle of a break between two columns of songs goes after it`() = assertSongRestsOverBreak(pastBreak = 30f, goesAfterBreak = true)

    @Test
    fun `a song held short of the middle of a break between two columns of songs stays before it`() = assertSongRestsOverBreak(pastBreak = -6f, goesAfterBreak = false)

    @Test
    fun `a song’s own menu starts reordering its setlist and then offers it no more`() = runAppTest(libraryFiles = libraryFiles) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(titleOf(songFiles.first()), substring = true)).fetchSemanticsNodes().isNotEmpty() }
        tap(hasContentDescription(string(Res.string.songs_actions)) and hasAnyAncestor(hasText(titleOf(songFiles.first()), substring = true)))
        // The rows are read with their handles' "Reorder" too.
        val entry = hasText(string(Res.string.setlists_reorder)) and hasClickAction() and hasAnyAncestor(isPopup())
        tap(entry)
        waitForIdle()
        onNode(hasContentDescription(string(Res.string.setlists_done_reordering))).assertExists("The setlist is not being reordered.")
        tap(hasContentDescription(string(Res.string.songs_actions)) and hasAnyAncestor(hasText(titleOf(songFiles.first()), substring = true)))
        onNode(hasText(string(Res.string.setlists_move_down)) and hasClickAction()).assertExists("The song's menu did not open.")
        onNode(entry).assertDoesNotExist()
    }

    private val libraryFiles get() = libraryFiles(breakBefore = null)

    /** The setlist's songs, with a break before the one at [breakBefore]. */
    private fun libraryFiles(breakBefore: Int?) = songFiles.associate { "songs/$it" to "{title: ${titleOf(it)}}\n{artist: Nobody}\n[C]La\n".encodeToByteArray() } +
        ("setlists/$SETLIST" to """{"title": "A Long Evening", "songs": [${songFiles.withIndex().joinToString { (index, file) -> "{\"file\": \"$file\"${if (index == breakBefore) ", \"breaks\": [{\"title\": \"Interval\"}]" else ""}}" }}]}""".encodeToByteArray())

    /** Drags the fifth row, which is the break where there is one ([breakBefore]), to the third place. */
    private fun assertListStaysUnderHeldSong(isLongPress: Boolean, breakBefore: Int? = null, window: TestWindow = TestWindow.PHONE) = runAppTest(
        window = window,
        libraryFiles = libraryFiles(breakBefore),
    ) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(titleOf(songFiles.first()), substring = true)).fetchSemanticsNodes().isNotEmpty() }
        tap(hasContentDescription(string(Res.string.setlists_actions)))
        tap(hasText(string(Res.string.setlists_reorder)) and hasClickAction())
        waitForIdle()
        // The card merges its handle's text into its own, so the handles themselves are only in the unmerged tree.
        val grips = onAllNodes(hasText(string(Res.string.setlists_reorder)), useUnmergedTree = !isLongPress)
            .fetchSemanticsNodes().map { it.boundsInRoot.center }
        assertTrue(onAllNodes(hasText(titleOf(songFiles.first()), substring = true) and hasContentDescription("", substring = true)).fetchSemanticsNodes().isEmpty(), "A row is read by a description in place of its song's name.")
        val from = grips[4]
        val to = grips[2]
        // A song the dragged one never passes, on screen before and after any scroll the drag could make.
        val witness = songFiles[5]
        val witnessTop = topOf(witness)

        mainClock.autoAdvance = false
        try {
            onRoot().performTouchInput { down(from) }
            if (isLongPress) repeat(LONG_PRESS_FRAMES) { mainClock.advanceTimeByFrame() }
            for (step in 1..MOVE_FRAMES) {
                onRoot().performTouchInput { moveTo(Offset(from.x, from.y + (to.y - from.y) * step / MOVE_FRAMES)) }
                mainClock.advanceTimeByFrame()
            }
            repeat(HELD_FRAMES) {
                onRoot().performTouchInput { moveTo(to) }
                mainClock.advanceTimeByFrame()
                assertEquals(witnessTop, topOf(witness), "The list moved under the finger held still.")
            }
            onRoot().performTouchInput { up() }
        } finally {
            mainClock.autoAdvance = true
        }
        waitForLibrary {
            if (breakBefore == null) storedOrder() == songFiles.toMutableList().apply { add(2, removeAt(4)) } else storedOrder() == songFiles && storedBreakBefore() == songFiles[2]
        }
        waitForIdle()
        assertEquals(witnessTop, topOf(witness), "The list moved as the song was dropped.")
    }

    /**
     * Drags the fourth song over the break after it, far enough towards the middle of the window to cover the break's own, and holds
     * the finger [pastBreak] under it, which the card trails by what it took to lift it: on either side, no row goes on moving.
     */
    private fun assertSongRestsOverBreak(pastBreak: Float, goesAfterBreak: Boolean) = runAppTest(window = TestWindow.TABLET, libraryFiles = libraryFiles(breakBefore = 4)) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(titleOf(songFiles.first()), substring = true)).fetchSemanticsNodes().isNotEmpty() }
        tap(hasContentDescription(string(Res.string.setlists_actions)))
        tap(hasText(string(Res.string.setlists_reorder)) and hasClickAction())
        waitForIdle()
        val grips = onAllNodes(hasText(string(Res.string.setlists_reorder)), useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot.center }
        val from = grips[3]
        val to = Offset(x = from.x - 200f, y = grips[4].y + pastBreak)
        mainClock.autoAdvance = false
        try {
            onRoot().performTouchInput { down(from) }
            for (step in 1..MOVE_FRAMES) {
                onRoot().performTouchInput { moveTo(from + (to - from) * (step.toFloat() / MOVE_FRAMES)) }
                mainClock.advanceTimeByFrame()
            }
            repeat(SETTLE_FRAMES + HELD_FRAMES) { frame ->
                val before = songFiles.drop(4).map { topOf(it) }
                // A finger is never quite still, and every report of it is another chance to move a row.
                onRoot().performTouchInput { moveTo(to + Offset(x = frame % 2f, y = 0f)) }
                mainClock.advanceTimeByFrame()
                if (frame >= SETTLE_FRAMES) assertEquals(before, songFiles.drop(4).map { topOf(it) }, "The rows go on moving under the song held still.")
            }
            onRoot().performTouchInput { up() }
        } finally {
            mainClock.autoAdvance = true
        }
        if (goesAfterBreak) waitForLibrary { storedBreakBefore() == songFiles[3] }
        waitForIdle()
        assertEquals(songFiles[if (goesAfterBreak) 3 else 4], storedBreakBefore())
        assertEquals(songFiles, storedOrder())
    }

    private fun AppTestScope.topOf(songFile: String) =
        onAllNodes(hasText(titleOf(songFile), substring = true)).fetchSemanticsNodes().firstOrNull()?.positionInRoot?.y

    /** The song the setlist's one break stands before in its file. */
    private fun AppTestScope.storedBreakBefore() =
        storedSetlist(SETLIST).getValue("songs").jsonArray.map { it.jsonObject }.singleOrNull { "breaks" in it }?.getValue("file")?.jsonPrimitive?.content

    private fun AppTestScope.storedOrder() = storedSetlist(SETLIST).getValue("songs").jsonArray.map { it.jsonObject.getValue("file").jsonPrimitive.content }
}

private const val SETLIST = "a_long_evening.setlist.json"
private const val TIMEOUT_MILLIS = 10_000L

/** Longer than the long press that lifts a song takes, in frames. */
private const val LONG_PRESS_FRAMES = 60

/** How many frames the finger takes to the song's new place, and how many it is then held there. */
private const val MOVE_FRAMES = 30
private const val HELD_FRAMES = 20

/** How many frames the rows take to glide to their places. */
private const val SETTLE_FRAMES = 60

/** More songs than a phone's screen has room for. */
private val songFiles = (1..9).map { "nobody-song_$it.cho" }

private fun titleOf(songFile: String) = "Song " + songFile.removePrefix("nobody-song_").removeSuffix(".cho")
