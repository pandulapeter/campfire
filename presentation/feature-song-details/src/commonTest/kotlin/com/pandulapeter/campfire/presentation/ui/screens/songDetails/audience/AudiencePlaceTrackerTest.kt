/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.audience

import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class AudiencePlaceTrackerTest {

    private val tracker = AudiencePlaceTracker()

    @Test
    fun `with nothing heard a page is at its first section and a step to another moves there`() {
        assertEquals(SongPlace(0), placeIn(page = FIRST_PAGE))
        assertEquals(SongPlace(2), placeIn(page = SECOND_PAGE))
    }

    @Test
    fun `what is heard comes before the page and the song stays in the section it stops in`() {
        assertEquals(SongPlace(1, 3), placeIn(heard = SongPlace(1, 3), page = FIRST_PAGE))
        assertEquals(SongPlace(1), placeIn(page = FIRST_PAGE))
        assertEquals(SongPlace(2), placeIn(page = SECOND_PAGE))
    }

    @Test
    fun `a page that turns after what was heard only once it has stopped is no step`() {
        placeIn(heard = SongPlace(3, 0), page = FIRST_PAGE)
        assertEquals(SongPlace(3), placeIn(page = THIRD_PAGE))
        assertEquals(SongPlace(0), placeIn(page = FIRST_PAGE))
        assertEquals(SongPlace(2), placeIn(page = THIRD_PAGE))
    }

    @Test
    fun `a page that does not say where the song is leaves it unknown`() {
        assertEquals(SongPlace(1, 0), placeIn(heard = SongPlace(1, 0), page = FIRST_PAGE))
        assertNull(placeIn(page = SECOND_PAGE, isPageRead = false))
        assertEquals(SongPlace(2), placeIn(page = SECOND_PAGE))
    }

    @Test
    fun `a section picked holds until the performer steps on`() {
        placeIn(page = FIRST_PAGE)
        tracker.pick(SONG, SECTIONS, 1)
        repeat(2) { assertEquals(SongPlace(1), placeIn(page = FIRST_PAGE)) }
        assertEquals(SongPlace(2), placeIn(page = SECOND_PAGE))
        assertEquals(SongPlace(0), placeIn(page = FIRST_PAGE))
    }

    @Test
    fun `a section picked while the song plays holds until it plays another`() {
        placeIn(heard = SongPlace(0, 0), page = FIRST_PAGE)
        tracker.pick(SONG, SECTIONS, 2)
        assertEquals(SongPlace(2), placeIn(heard = SongPlace(0, 0), page = FIRST_PAGE))
        assertEquals(SongPlace(2), placeIn(heard = SongPlace(0, 1), page = SECOND_PAGE))
        assertEquals(SongPlace(1, 0), placeIn(heard = SongPlace(1, 0), page = SECOND_PAGE))
        assertEquals(SongPlace(0, 0), placeIn(heard = SongPlace(0, 0), page = FIRST_PAGE))
    }

    @Test
    fun `one section can be picked again after the song has moved on from it`() {
        tracker.pick(SONG, SECTIONS, 1)
        placeIn(page = FIRST_PAGE)
        placeIn(page = SECOND_PAGE)
        tracker.pick(SONG, SECTIONS, 1)
        assertEquals(SongPlace(1), placeIn(page = SECOND_PAGE))
    }

    @Test
    fun `another song begins at its own page whatever was picked in the last`() {
        tracker.pick(SONG, SECTIONS, 1)
        placeIn(page = FIRST_PAGE)
        assertEquals(SongPlace(0), placeIn(song = "other", page = FIRST_PAGE))
        tracker.pick(SONG, SECTIONS, 2)
        assertEquals(SongPlace(0), placeIn(song = "other", page = FIRST_PAGE))
    }

    @Test
    fun `a part picked outlives another layout of the page and not a step on it`() {
        placeIn(page = FIRST_PAGE)
        tracker.pick(SONG, SECTIONS, 3)
        placeIn(page = FIRST_PAGE)
        assertEquals(SongPlace(3), placeIn(page = listOf(ShownItems(0, 0..0)), layout = "smaller"))
        assertEquals(SongPlace(3), placeIn(page = FIRST_PAGE, layout = "larger"))
        assertEquals(SongPlace(2), placeIn(page = SECOND_PAGE, layout = "larger"))
    }

    @Test
    fun `a page laid out anew keeps the section it was at for as long as it has it`() {
        placeIn(page = SECOND_PAGE)
        assertEquals(SongPlace(2), placeIn(page = listOf(ShownItems(1, 0..3), ShownItems(2, 0..3)), layout = "larger"))
        assertEquals(SongPlace(0), placeIn(page = FIRST_PAGE, layout = "elsewhere"))
    }

    @Test
    fun `the place is the same section when others come or go before it`() {
        placeIn(page = FIRST_PAGE)
        tracker.pick(SONG, SECTIONS, 2)
        assertEquals(SongPlace(2), placeIn(page = FIRST_PAGE))
        val fewer = SECTIONS.drop(1)
        assertEquals(SongPlace(1), placeIn(page = listOf(ShownItems(0, 0..3)), sections = fewer, layout = "fewer"))
        assertEquals(SongPlace(2), placeIn(page = FIRST_PAGE))
        // Picked of the sections there were a moment ago.
        tracker.pick(SONG, SECTIONS, 3)
        assertEquals(SongPlace(2), placeIn(page = listOf(ShownItems(0, 0..3)), sections = fewer, layout = "fewer"))
    }

    @Test
    fun `a part picked over what plays holds against the same section when others come or go before it`() {
        placeIn(heard = SongPlace(1, 0), page = FIRST_PAGE)
        tracker.pick(SONG, SECTIONS, 3)
        placeIn(heard = SongPlace(1, 0), page = FIRST_PAGE)
        assertEquals(SongPlace(2), placeIn(heard = SongPlace(0, 1), page = FIRST_PAGE, sections = SECTIONS.drop(1), layout = "fewer"))
    }

    @Test
    fun `a section that is gone leaves the place at the one after it`() {
        placeIn(page = SECOND_PAGE)
        assertEquals(SongPlace(2), placeIn(page = listOf(ShownItems(2, 0..3)), sections = SECTIONS - SECTIONS[2], layout = "fewer"))
    }

    private fun placeIn(
        song: String = SONG,
        heard: SongPlace? = null,
        page: List<ShownItems>,
        isPageRead: Boolean = true,
        sections: List<RenderSection> = SECTIONS,
        layout: String = "",
    ) = tracker.placeIn(song = song, heard = heard, page = AudiencePlaceTracker.Page(sections = sections, shown = page, layout = layout), isPageRead = isPageRead)

    private companion object {
        const val SONG = "song"
        val SECTIONS: List<RenderSection> = List(4) { RenderSection.Lines(header = "Verse", foldKey = "verse $it", parts = emptyList(), isOnCard = false) }
        val FIRST_PAGE = listOf(ShownItems(0, 0..1), ShownItems(1, 0..3))
        val SECOND_PAGE = listOf(ShownItems(2, 0..3))
        val THIRD_PAGE = listOf(ShownItems(2, 2..3), ShownItems(3, 0..3))
    }
}
