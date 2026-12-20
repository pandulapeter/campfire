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
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.data.model.song.SongContent
import com.pandulapeter.campfire.domain.api.songs.GetSongContentUseCase
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlinx.coroutines.CompletableDeferred
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A song whose text is read only after its screen, and its dock, have been on screen for some frames, as on a slow device
 * or right after a start. The dock learns in the same frame as the page that the song has no chords to draw, and gives
 * the page the room it took for them: the page is laid out once, in that room, and nothing on it moves.
 */
@OptIn(ExperimentalTestApi::class)
internal class LateSongTextTest {

    @Test
    fun `a song whose text arrives after its screen is laid out once, in the room its dock leaves`() = FRAMES_BEFORE_TEXT.forEach { framesBeforeText ->
        val mayRead = CompletableDeferred<Unit>()
        runAppTest(
            window = TestWindow.PHONE,
            libraryFiles = mapOf("songs/$FILE_NAME" to SONG.encodeToByteArray()),
            extraFakes = listOf(textReadAfter(mayRead)),
        ) {
            onNode(hasScrollToNodeAction()).performScrollToNode(hasText(TITLE))
            waitForIdle()
            val places = mutableListOf<List<Float>>()
            mainClock.autoAdvance = false
            try {
                onNode(hasText(TITLE) and hasClickAction()).performTouchInput { click() }
                repeat(framesBeforeText) { mainClock.advanceTimeByFrame() }
                mayRead.complete(Unit)
                awaitText()
                repeat(FRAMES_AFTER_TEXT) {
                    mainClock.advanceTimeByFrame()
                    versePlaces()?.let { places += it }
                }
            } finally {
                mainClock.autoAdvance = true
            }
            waitForIdle()
            assertEquals(listOf(versePlaces()), places.distinct(), "The song moved as it opened, its text read after $framesBeforeText frames.")
        }
    }

    private fun textReadAfter(mayRead: CompletableDeferred<Unit>) = module {
        factory<GetSongContentUseCase> {
            object : GetSongContentUseCase {
                override suspend fun invoke(fileName: String): SongContent {
                    mayRead.await()
                    return SongContent(fileName = fileName, text = SONG)
                }
            }
        }
    }

    /**
     * Waits for the text to be held, so that the very next frame draws it. Never with `waitUntil`, which also runs what the
     * last frame left to be done, where the frame that matters is one still owing the transition its first step.
     */
    private fun AppTestScope.awaitText() {
        val deadline = System.currentTimeMillis() + TIMEOUT_MILLIS
        while (FILE_NAME !in viewModel.songTextStore.songTexts.value) {
            check(System.currentTimeMillis() < deadline) { "The song's text was never read." }
            Thread.sleep(1)
        }
    }

    /** Where each verse stands from the first one, which leaves out the enter transition's own movement of the page. */
    private fun AppTestScope.versePlaces(): List<Float>? = runWithoutImplicitWait {
        val bounds = VERSES.map { verse ->
            onAllNodes(hasText(verse, substring = true), useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()?.unclippedBounds() ?: return@runWithoutImplicitWait null
        }
        bounds.flatMap { listOf(it.left - bounds.first().left, it.top - bounds.first().top) }
    }

    private companion object {
        const val TITLE = "Words Without Chords"
        const val FILE_NAME = "campfire_tests-words_without_chords.cho"
        const val FRAMES_AFTER_TEXT = 40
        const val TIMEOUT_MILLIS = 10_000L

        /** The screen is first composed in the second frame after the press, so the text arrives before, right after, and later. */
        val FRAMES_BEFORE_TEXT = 1..4
        val VERSES = listOf("The first verse", "The second verse", "The third verse")

        /** As tall as the page is with the dock's one row, and taller than it is under the rows a song of chords would have. */
        val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n\n" + VERSES.joinToString("\n\n") { verse ->
            "{start_of_verse}\n$verse is sung without a chord\n" + "And holds another line\n".repeat(3) + "{end_of_verse}"
        } + "\n"
    }
}
