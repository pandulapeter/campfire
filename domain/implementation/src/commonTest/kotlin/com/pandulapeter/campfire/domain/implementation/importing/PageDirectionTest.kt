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

import com.pandulapeter.campfire.chordpro.language.WritingDirection.LEFT_TO_RIGHT
import com.pandulapeter.campfire.chordpro.language.WritingDirection.RIGHT_TO_LEFT
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PageDirectionTest {

    private val song = listOf("Lantern song", "Am   C", "שלום עולם", "G\u00a0\u00a0\u00a0F", "ערב טוב", "", "Sign in", "Comments")

    @Test
    fun `the chord rows and the lyric under each tell the side a song is read from`() {
        assertEquals(LEFT_TO_RIGHT, PageDirection.of(song, listOf(RIGHT_TO_LEFT, LEFT_TO_RIGHT, LEFT_TO_RIGHT, RIGHT_TO_LEFT, LEFT_TO_RIGHT, null, RIGHT_TO_LEFT, RIGHT_TO_LEFT)))
        assertEquals(RIGHT_TO_LEFT, PageDirection.of(song, listOf(LEFT_TO_RIGHT, null, null, RIGHT_TO_LEFT, null, null, LEFT_TO_RIGHT, LEFT_TO_RIGHT)))
    }

    @Test
    fun `rows marked evenly or not at all tell none whatever the other lines are marked`() {
        assertNull(PageDirection.of(song, listOf(LEFT_TO_RIGHT, RIGHT_TO_LEFT, RIGHT_TO_LEFT, LEFT_TO_RIGHT, LEFT_TO_RIGHT, null, LEFT_TO_RIGHT, LEFT_TO_RIGHT)))
        assertNull(PageDirection.of(song, listOf(LEFT_TO_RIGHT, null, null, null, null, null, LEFT_TO_RIGHT, LEFT_TO_RIGHT)))
        // More rows than lyrics, which contradict them.
        assertNull(PageDirection.of(listOf("Am   C") + song, listOf(LEFT_TO_RIGHT, null, LEFT_TO_RIGHT, RIGHT_TO_LEFT, LEFT_TO_RIGHT, RIGHT_TO_LEFT, null, null, null)))
        assertNull(PageDirection.of(song.joinToString("\n"), marks = null))
    }
}
