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

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.back
import com.pandulapeter.campfire.presentation.resources.chord_names_title
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlinx.serialization.json.JsonPrimitive
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * What is asked once over a song, read on every frame of the navigation into it: each waits until the song has slid
 * in, whose frames making the sheet's window would drop.
 */
@OptIn(ExperimentalTestApi::class)
internal class FirstSongQuestionsTest {

    @Test
    fun `the question about the chord names comes up once the song with a capo has slid in`() =
        assertAskedAfterOpening("isChordNamesChosen", Res.string.chord_names_title)

    private fun assertAskedAfterOpening(answered: String, title: StringResource) = runAppTest(
        libraryFiles = mapOf(
            "songs/campfire_tests-opened.cho" to songOf(OPENED).encodeToByteArray(),
            "songs/campfire_tests-left_in_the_list.cho" to songOf(LEFT_IN_THE_LIST).encodeToByteArray(),
        ),
        extraPreferences = mapOf(answered to JsonPrimitive(false)),
    ) {
        val question = hasText(string(title)) and hasAnyAncestor(isDialog())
        mainClock.autoAdvance = false
        val frames = try {
            onNode(hasText(OPENED) and hasClickAction()).performTouchInput { click() }
            List(OPENING_FRAMES) {
                // The song and the question's example are read on other threads, in real time.
                Thread.sleep(REAL_MILLIS_PER_FRAME)
                mainClock.advanceTimeByFrame()
                runWithoutImplicitWait {
                    Frame(
                        isListShown = onAllNodes(hasText(LEFT_IN_THE_LIST)).fetchSemanticsNodes().isNotEmpty(),
                        isAsked = onAllNodes(question).fetchSemanticsNodes().isNotEmpty(),
                    )
                }
            }
        } finally {
            mainClock.autoAdvance = true
        }
        assertTrue(frames.first().isListShown && !frames.last().isListShown, "The song did not open in the frames read.")
        assertEquals(emptyList(), frames.indices.filter { frames[it].isListShown && frames[it].isAsked }, "Asked on these frames, the song still sliding in.")
        waitUntil(timeoutMillis = ASKED_TIMEOUT_MILLIS) { onAllNodes(question).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `the question about the chord names never stays over the list the song was left for`() =
        assertNeverAskedOverTheList("isChordNamesChosen", Res.string.chord_names_title)

    /**
     * The song is left at every few frames of its opening, by a press on Back held for a few more, between which the
     * question comes up on some. One already up as Back would be pressed covers it, so the song is not left then.
     */
    private fun assertNeverAskedOverTheList(answered: String, title: StringResource) = runAppTest(
        libraryFiles = mapOf("songs/campfire_tests-opened.cho" to songOf(OPENED).encodeToByteArray()),
        extraPreferences = mapOf(answered to JsonPrimitive(false)),
    ) {
        val question = hasText(string(title)) and hasAnyAncestor(isDialog())
        val back = hasContentDescription(string(Res.string.back)) and hasClickAction()
        var leftCount = 0
        val asked = (FIRST_LEFT_FRAME..LAST_LEFT_FRAME step LEFT_FRAME_STEP).filter { frame ->
            mainClock.autoAdvance = false
            try {
                onNode(hasText(OPENED) and hasClickAction()).performTouchInput { click() }
                advanceFrames(frame)
                val isCovered = runWithoutImplicitWait { onAllNodes(question).fetchSemanticsNodes().isNotEmpty() }
                if (!isCovered) {
                    // Pressed from here on, the click landing as the button is released.
                    advanceFrames(PRESS_FRAMES)
                    runWithoutImplicitWait { onNode(back).performSemanticsAction(SemanticsActions.OnClick) }
                    advanceFrames(OPENING_FRAMES)
                    val isLeft = runWithoutImplicitWait { onAllNodes(back).fetchSemanticsNodes().isEmpty() }
                    if (isLeft) leftCount++
                    isLeft && runWithoutImplicitWait { onAllNodes(question).fetchSemanticsNodes().isNotEmpty() }
                } else {
                    false
                }
            } finally {
                mainClock.autoAdvance = true
                if (onAllNodes(isDialog()).fetchSemanticsNodes().isNotEmpty()) pressBack()
                waitUntil(timeoutMillis = ASKED_TIMEOUT_MILLIS) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
                if (onAllNodes(back).fetchSemanticsNodes().isNotEmpty()) pressBack()
                waitUntil(timeoutMillis = ASKED_TIMEOUT_MILLIS) { onAllNodes(back).fetchSemanticsNodes().isEmpty() }
            }
        }
        assertTrue(leftCount > 0, "The song was never left.")
        assertEquals(emptyList(), asked, "Asked over the list where the song was left on these frames.")
    }

    @Test
    fun `a question put away after the app was recreated under it is not asked again over the same song`() = runAppTest(
        libraryFiles = mapOf("songs/campfire_tests-opened.cho" to songOf(OPENED).encodeToByteArray()),
        extraPreferences = mapOf("isChordNamesChosen" to JsonPrimitive(false)),
    ) {
        val question = hasText(string(Res.string.chord_names_title)) and hasAnyAncestor(isDialog())
        onNode(hasText(OPENED) and hasClickAction()).performTouchInput { click() }
        waitUntil(timeoutMillis = ASKED_TIMEOUT_MILLIS) { onAllNodes(question).fetchSemanticsNodes().isNotEmpty() }
        recreate()
        waitUntil(timeoutMillis = ASKED_TIMEOUT_MILLIS) { onAllNodes(question).fetchSemanticsNodes().isNotEmpty() }
        pressBack()
        waitUntil(timeoutMillis = ASKED_TIMEOUT_MILLIS) { onAllNodes(question).fetchSemanticsNodes().isEmpty() }
        advanceFrames(OPENING_FRAMES)
        waitForIdle()
        assertEquals(0, onAllNodes(question).fetchSemanticsNodes().size, "Asked again over the song it was put away on.")
    }

    private fun AppTestScope.advanceFrames(count: Int) = repeat(count) {
        Thread.sleep(REAL_MILLIS_PER_FRAME)
        mainClock.advanceTimeByFrame()
    }

    private class Frame(val isListShown: Boolean, val isAsked: Boolean)

    private fun songOf(title: String) = "{title: $title}\n{artist: Campfire Tests}\n{key: Em}\n{capo: 2}\n\n[Em]Words over [C]shapes a[G]bove a [D]capo\n"

    private companion object {
        const val OPENED = "Opened From the List"
        const val LEFT_IN_THE_LIST = "Left in the List"
        const val OPENING_FRAMES = 90
        const val REAL_MILLIS_PER_FRAME = 5L
        const val ASKED_TIMEOUT_MILLIS = 5_000L
        const val FIRST_LEFT_FRAME = 6
        const val LAST_LEFT_FRAME = 54
        const val LEFT_FRAME_STEP = 4
        const val PRESS_FRAMES = 4
    }
}
