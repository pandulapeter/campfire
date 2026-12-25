/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.widget

import com.pandulapeter.campfire.presentation.ui.widget.SetlistWidgetContent
import com.pandulapeter.campfire.presentation.ui.widget.SetlistWidgetSong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SetlistWidgetRowsTest {

    @Test
    fun `a setlist as long as a widget can list is listed whole`() {
        val content = setlist(MAX_LISTED_SONGS)
        assertEquals(content.songs, content.listedSongs)
        assertNull(content.firstUnlistedSong)
    }

    @Test
    fun `a longer setlist is listed up to the limit and goes on at the song after it`() {
        val content = setlist(300)
        assertEquals((1..MAX_LISTED_SONGS).toList(), content.listedSongs.map { it.number })
        assertEquals("campfire://setlist/gig/${MAX_LISTED_SONGS + 1}", content.firstUnlistedSong?.link)
    }

    private fun setlist(size: Int) = SetlistWidgetContent.Shown(
        title = "Gig",
        relativeDay = "Today",
        songs = (1..size).map { SetlistWidgetSong(number = it, title = "Song $it", artist = "", cover = null, link = "campfire://setlist/gig/$it") },
        link = "campfire://setlist/gig",
    )
}
