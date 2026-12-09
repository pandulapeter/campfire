/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TypedChordFieldTest {

    @Test
    fun `a typed chord is written in the standard notation whatever it was typed in`() {
        assertEquals("F#m7/C#", typedChordOf(" f#m7/C# ", ChordNotation.STANDARD))
        assertEquals("B7", typedChordOf("H7", ChordNotation.GERMAN))
        assertEquals("Am", typedChordOf("Lam", ChordNotation.LATIN))
    }

    @Test
    fun `a name that is no chord is refused`() {
        assertNull(typedChordOf("hello", ChordNotation.STANDARD))
        assertNull(typedChordOf("", ChordNotation.STANDARD))
    }
}
