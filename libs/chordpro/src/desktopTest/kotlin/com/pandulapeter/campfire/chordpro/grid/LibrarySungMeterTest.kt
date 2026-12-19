/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import com.pandulapeter.campfire.chordpro.ChordProParser
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** The demo waltz, its verses and choruses sung over hidden grids, heard in the time signature in force at each part. */
class LibrarySungMeterTest {

    private val text = File("../../tools/screenshots/library/library/songs/traditional_american-home_on_the_range_my_western_home.cho").readText()

    private fun sungTimesOf(text: String) = ChordProPlays.playsOf(ChordProParser.parse(text), player = null).filter { it.sung != null }.map { it.time }

    @Test
    fun `every part of Home on the Range is heard in the song’s 3 4 and so are its hidden grids`() {
        assertEquals(List(6) { "3/4" }, sungTimesOf(text))
        assertEquals(listOf("3/4", "3/4"), ChordProSectionTimings.timingsOf(text).map { it.time })
    }

    @Test
    fun `a second verse set to 4 4 is heard in it and the chorus recalled after it too`() {
        val changed = text.replace("{start_of_verse: Verse 2}", "{time: 4/4}\n{start_of_verse: Verse 2}")
        assertEquals(listOf("3/4", "3/4", "4/4", "4/4", "4/4", "4/4"), sungTimesOf(changed))
        assertEquals(listOf("3/4", "3/4"), ChordProSectionTimings.timingsOf(changed).map { it.time })
    }
}
