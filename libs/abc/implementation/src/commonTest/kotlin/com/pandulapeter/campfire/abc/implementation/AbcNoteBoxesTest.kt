/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.abc.implementation

import com.pandulapeter.campfire.abc.api.AbcPerformance
import com.pandulapeter.campfire.abc.api.AbcRendering
import com.pandulapeter.campfire.abc.api.AbcSystem
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/** The note boxes of a rendering ([AbcSystem.NOTE_CLASS]) in the real engine, named as a performance names its notes. */
class AbcNoteBoxesTest {

    private val renderer = AbcRendererImpl()

    @Test
    fun `every note drawn is boxed where the performance hears it written`() = runTest {
        val systems = assertIs<AbcRendering.Systems>(renderer.render(TUNE, width = 600, transposition = 0)).systems
        val boxed = systems.flatMap { system -> BOX_START.findAll(system.svg).map { it.groupValues[1].toInt() }.toList() }
        val heard = assertIs<AbcPerformance.Tunes>(renderer.perform(TUNE, transposition = 0)).tunes.single().notes.map { it.offset }
        assertEquals(heard.distinct().sorted(), boxed.distinct().sorted())
        assertEquals("DGBGGEDdd", boxed.distinct().sorted().map { TUNE[it] }.joinToString(""))
    }

    @Test
    fun `a note box is moved out of the header and loses a column its line does not reach`() {
        val offsets = AbcNoteOffsets(source = "%%header\nK:C\nCDE|\n", headerLength = 9, tune = "K:C\nCDE|\n")
        assertEquals(5, offsets.tuneOffsetOf(14))
        assertNull(offsets.tuneOffsetOf(3))
        assertNull(AbcNoteOffsets(source = "%%h\nK:C long\n", headerLength = 4, tune = "K:C\n").tuneOffsetOf(10))
    }

    private companion object {
        val BOX_START = Regex("""class="${AbcSystem.NOTE_CLASS}" ${AbcSystem.NOTE_START_ATTRIBUTE}="(\d+)"""")
        const val TUNE = "X:1\nM:3/4\nL:1/4\nK:G\nD|G2 B/G/|G2 E|D2 d|d2|]"
    }
}
