/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test

class SongHeaderTest {

    @Test
    fun `a song centred as a whole is told from its title in proportion to its lines`() = assertTakesTimeInProportion(
        wholeSize = 16_000,
        inputOf = { size ->
            listOf(line("Riverlight", start = 260.0, end = 340.0, size = 16.0)) +
                List(size) { line("Sing it out for the river", start = 240.0, end = 360.0, size = 10.0) } +
                line("1", start = 10.0, end = 15.0, size = 10.0)
        },
    ) { lines ->
        val _ = SongHeader.title(lines, lines.map { LineKind.LYRIC }, ChordSheetProfile(bodySize = 10.0))
    }

    private fun line(text: String, start: Double, end: Double, size: Double) =
        ChordSheetConverter.render(ChordSheet.Line(listOf(ChordSheet.Span(text, start, end, size))), normalize = { it })
}
