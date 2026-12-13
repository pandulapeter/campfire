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

import com.pandulapeter.campfire.data.model.Logger
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CropPastedLyricsUseCaseImplTest {

    @Test
    fun `the lines around the song are left out and the blank lines between its verses stay`() = runTest {
        val crop = CropPastedLyricsUseCaseImpl(FakePageCropper { songLines(2, 3, 5, 6) }, Logger { })

        assertEquals("Down by the river\nWe sang\n\nUnder the stars\nWe danced", crop(PASTE))
    }

    @Test
    fun `the lines heading the song with its title and artist are left out too`() = runTest {
        val crop = CropPastedLyricsUseCaseImpl(FakePageCropper { songLines(2, 3, 5, 6, titleLine = 0, headerLines = listOf(0)) }, Logger { })

        assertEquals("Down by the river\nWe sang\n\nUnder the stars\nWe danced", crop(PASTE))
    }

    @Test
    fun `a title line that does not head the song stays as a line of it`() = runTest {
        val crop = CropPastedLyricsUseCaseImpl(FakePageCropper { songLines(2, 5, 6, titleLine = 3) }, Logger { })

        assertEquals("Down by the river\nWe sang\n\nUnder the stars\nWe danced", crop(PASTE))
    }

    @Test
    fun `a paste with no song found or no model to find one is kept whole`() = runTest {
        val logged = mutableListOf<String>()

        assertEquals(PASTE, CropPastedLyricsUseCaseImpl(FakePageCropper { null }, Logger { }).invoke(PASTE))
        assertEquals(PASTE, CropPastedLyricsUseCaseImpl(FakePageCropper { error("No weights") }, Logger { logged += it }).invoke(PASTE))
        assertTrue(logged.any { "No weights" in it })
    }

    @Test
    fun `ChordPro is kept as written without asking the cropper`() = runTest {
        val cropper = FakePageCropper { songLines(1) }
        val chordPro = "Sign in\n[G]Down by the [D]river\n[C]We sang\nShare this song"

        assertEquals(chordPro, CropPastedLyricsUseCaseImpl(cropper, Logger { }).invoke(chordPro))
        assertTrue(cropper.asked.isEmpty())
    }

    private companion object {
        const val PASTE = "River Song\nSign in to comment\nDown by the river\nWe sang\n\nUnder the stars\nWe danced\nShare this song"
    }
}
