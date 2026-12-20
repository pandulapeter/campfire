/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.metronome

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class MediaArtworkTest {

    @Test
    fun `a song whose cover is on the device shows it from the start`() = runTest {
        assertEquals(listOf("small cover"), artworkOf(URL) { flowOf("cover".encodeToByteArray()) })
    }

    @Test
    fun `the logo stands in for a cover the device has no copy of until one arrives`() = runTest {
        assertEquals(listOf("logo", "small cover"), artworkOf(URL) { flowOf(null, "cover".encodeToByteArray()) })
    }

    @Test
    fun `the logo is shown once for a song without a cover and for a copy that is no picture`() = runTest {
        assertEquals(listOf("logo"), artworkOf(null) { error("No cover to look for") })
        assertEquals(listOf("logo"), artworkOf(URL) { flowOf(null, "broken".encodeToByteArray()) })
    }

    private suspend fun artworkOf(url: String?, storedCoverArt: (String) -> Flow<ByteArray?>) = mediaArtworkOf(
        coverArtUrl = url,
        storedCoverArt = storedCoverArt,
        makeThumbnail = { bytes -> bytes.decodeToString().takeIf { it != "broken" }?.let { "small $it".encodeToByteArray() } },
        readLogo = { "logo".encodeToByteArray() },
    ).toList().map { it.decodeToString() }

    private companion object {
        const val URL = "https://covers/a.jpg"
    }
}
