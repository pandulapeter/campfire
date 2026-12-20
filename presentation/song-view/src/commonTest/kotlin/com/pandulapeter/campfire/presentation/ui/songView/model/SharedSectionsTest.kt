/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView.model

import com.pandulapeter.campfire.chordpro.model.ChordProLine
import kotlin.test.Test
import kotlin.test.assertNotSame
import kotlin.test.assertSame

class SharedSectionsTest {

    @Test
    fun `sections equal by content share one instance within a list and from one list to the next`() {
        val shared = SharedSections()
        val before = shared.of(listOf(section("One"), section("Two"), section("One")))
        assertSame(before[0], before[2])
        assertNotSame(before[0], before[1])
        val after = shared.of(listOf(section("Three"), section("Two")))
        assertSame(before[1], after[1])
        assertNotSame(before[0], after[0])
    }

    private fun section(lyric: String) = RenderSection.Lines(
        header = "Verse",
        foldKey = "verse#1",
        parts = listOf(SectionPart.Lines(listOf(ChordProLine.Lyrics(text = lyric, chords = emptyList())))),
        isOnCard = false,
    )
}
