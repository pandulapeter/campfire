/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.importing

import com.pandulapeter.campfire.domain.api.importing.PageSongLines
import com.pandulapeter.campfire.pageSong.PageCrop
import com.pandulapeter.campfire.pageSong.PageLineScores
import kotlin.test.Test
import kotlin.test.assertEquals

class PageSongLinesTest {

    @Test
    fun `a line the model takes for a detail is one only outside the song and where it is hardly sung`() {
        val detail = scores(song = 0.01f, metadata = 0.98f)
        val doubted = scores(song = 0.3f, metadata = 0.69f)
        val sung = scores(song = 0.98f, metadata = 0.01f)

        val lines = PageSongLines.of(PageCrop.of(listOf(detail, doubted, sung, detail, sung, sung, sung, sung, detail), blankLines = emptySet()))

        assertEquals(setOf(0, 8), lines?.detailLines)
        assertEquals((0..8).toList(), lines?.keptLines)
    }

    private fun scores(song: Float, metadata: Float) = PageLineScores(floatArrayOf(0.01f, song, 0f, 0f, metadata))
}
