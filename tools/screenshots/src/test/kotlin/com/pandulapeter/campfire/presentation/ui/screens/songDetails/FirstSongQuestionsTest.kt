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

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.chord_names_title
import com.pandulapeter.campfire.presentation.resources.song_layout_title
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlinx.serialization.json.JsonPrimitive
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The questions asked once over a song, read on every frame of the navigation into it: each waits until the song has slid
 * in, whose frames making the sheet's window would drop.
 */
@OptIn(ExperimentalTestApi::class)
internal class FirstSongQuestionsTest {

    @Test
    fun `the question about the layout comes up once the first song has slid in`() = assertAskedAfterOpening("isSongLayoutChosen", Res.string.song_layout_title)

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

    private class Frame(val isListShown: Boolean, val isAsked: Boolean)

    private fun songOf(title: String) = "{title: $title}\n{artist: Campfire Tests}\n{key: Em}\n{capo: 2}\n\n[Em]Words over [C]shapes a[G]bove a [D]capo\n"

    private companion object {
        const val OPENED = "Opened From the List"
        const val LEFT_IN_THE_LIST = "Left in the List"
        const val OPENING_FRAMES = 90
        const val REAL_MILLIS_PER_FRAME = 5L
        const val ASKED_TIMEOUT_MILLIS = 5_000L
    }
}
