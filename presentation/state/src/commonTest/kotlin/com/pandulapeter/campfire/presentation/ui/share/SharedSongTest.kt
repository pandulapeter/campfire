/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.share

import com.pandulapeter.campfire.data.model.library.LibraryFiles
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class SharedSongTest {

    private val songKeys = setOf(LibraryFiles.identityKey("own.cho"))
    private val setlistKeys = setOf(LibraryFiles.identityKey("gig.setlist.json"))

    private fun isShared(fileName: String, setlistFileName: String?) = isSongShared(fileName, setlistFileName, songKeys, setlistKeys)

    @Test
    fun `a song with a link of its own is shared wherever it is opened from`() {
        assertTrue(isShared("Own.cho", null))
        assertTrue(isShared("own.cho", "other.setlist.json"))
    }

    @Test
    fun `a song with no link is shared only where it is opened from a shared setlist`() {
        assertTrue(isShared("song.cho", "gig.setlist.json"))
        assertFalse(isShared("song.cho", "other.setlist.json"))
        assertFalse(isShared("song.cho", null))
    }
}
