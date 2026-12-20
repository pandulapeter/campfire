/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.controls

import com.pandulapeter.campfire.presentation.ui.components.controls.key.KeyChipLine
import com.pandulapeter.campfire.presentation.ui.components.controls.key.KeyChipText
import kotlin.test.Test
import kotlin.test.assertEquals

internal class KeyOfTextChipTest {

    @Test
    fun `a key with no capo is named as the key`() {
        val chip = keyOfTextChip(key = "F#m", capo = null, canTranspose = true)
        assertEquals(KeyChipText(key = "F♯m", capo = null, opensSheet = true), chip)
        assertEquals(KeyChipLine.LABELLED_KEY, chip.keyLine)
        assertEquals(chip, keyOfTextChip(key = "F#m", capo = 0, canTranspose = true))
    }

    @Test
    fun `a key over a capo is named as the shapes`() =
        assertEquals(KeyChipText(key = "F♯m", capo = 2, opensSheet = true, namesShapes = true), keyOfTextChip(key = "F#m", capo = 2, canTranspose = true))

    @Test
    fun `a text whose chords tell no key is a question mark after the bare label`() {
        val chip = keyOfTextChip(key = null, capo = 2, canTranspose = true)
        assertEquals("?", chip.key)
        assertEquals(KeyChipLine.LABELLED_SEMITONES, chip.keyLine)
    }

    @Test
    fun `a text with nothing to move is the bare label or its capo alone`() {
        assertEquals(KeyChipLine.LABEL_ALONE, keyOfTextChip(key = " ", capo = null, canTranspose = false).keyLine)
        assertEquals(KeyChipLine.NONE, keyOfTextChip(key = null, capo = 2, canTranspose = false).keyLine)
    }
}
