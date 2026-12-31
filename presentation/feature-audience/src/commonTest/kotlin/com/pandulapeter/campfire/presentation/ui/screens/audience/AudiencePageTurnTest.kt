/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.audience

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import com.pandulapeter.campfire.presentation.ui.audience.AudienceFrame
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class AudiencePageTurnTest {

    private val turn = AudiencePageTurn()

    @Test
    fun `a song keeps its text size from page to page and from a dark page to a light one`() = runTest {
        turn.show(frame = FRAME, page = PAGE, screen = SCREEN)
        assertEquals(SIZE, turn.textSizeFor(FRAME.copy(sections = listOf(section("Chorus", "Other words"))), SCREEN))
        assertEquals(SIZE, turn.textSizeFor(FRAME.copy(isLight = true), SCREEN))
    }

    @Test
    fun `a page whose headings or title are switched off is fitted afresh`() = runTest {
        turn.show(frame = FRAME, page = PAGE, screen = SCREEN)
        assertNull(turn.textSizeFor(FRAME.copy(sections = listOf(section(null, "Words"))), SCREEN))
        assertNull(turn.textSizeFor(FRAME.copy(isFirstPage = false), SCREEN))
    }

    @Test
    fun `another song and another mode and another screen have sizes of their own`() = runTest {
        turn.show(frame = FRAME, page = PAGE, screen = SCREEN)
        assertNull(turn.textSizeFor(FRAME.copy(title = "Another"), SCREEN))
        assertNull(turn.textSizeFor(FRAME.copy(areChordsShown = true), SCREEN))
        assertNull(turn.textSizeFor(FRAME, Size(800f, 600f)))
    }

    @Test
    fun `a page that looks like the last one takes its place without a fade`() = runTest {
        turn.show(frame = FRAME, page = PAGE, screen = SCREEN)
        // There is no frame clock here, so a fade would throw.
        turn.show(frame = FRAME.copy(sections = listOf(section("Verse 2", "Words"))), page = pageOf(SIZE), screen = SCREEN)
    }

    @Test
    fun `the background is white only under a light page and black with no page on it`() = runTest {
        // Each on a screen of another size, which is shown at once.
        turn.show(frame = FRAME.copy(isLight = true), page = PAGE, screen = SCREEN)
        assertEquals(Color.White, turn.background)
        turn.show(frame = null, page = null, screen = Size(800f, 600f))
        assertEquals(Color.Black, turn.background)
        turn.show(frame = FRAME, page = PAGE, screen = SCREEN)
        assertEquals(Color.Black, turn.background)
    }

    private companion object {
        const val SIZE = 40f
        val SCREEN = Size(1920f, 1080f)
        val PAGE = pageOf(SIZE)
        val FRAME = AudienceFrame(title = "Song", isFirstPage = true, accentColor = 0, sections = listOf(section("Verse", "Words")))

        fun pageOf(textSize: Float) = PreparedAudiencePage(textSize = textSize, width = 100f, height = 100f, texts = emptyList(), highlight = AudienceHighlight(sectionCount = 0, resting = 0.5f))

        fun section(heading: String?, text: String) = AudienceFrame.Section(heading = heading, lines = listOf(AudienceFrame.Line(text = text)))
    }
}
