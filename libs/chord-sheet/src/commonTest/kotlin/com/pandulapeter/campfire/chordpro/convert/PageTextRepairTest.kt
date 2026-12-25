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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PageTextRepairTest {

    private fun repaired(vararg lines: String) = PageTextRepair.repaired(lines.toList())

    @Test
    fun `letters quotes and dashes read in another encoding are restored`() {
        assertEquals(listOf("d’or et d’été – Ärger, straße, łódź"), repaired("dâ€™or et dâ€™Ã©tÃ© â€\u201c Ã„rger, straÃŸe, Å‚Ã³dÅº"))
        // Read as Latin-1, whose codes there are controls.
        assertEquals(listOf("it’s"), repaired("it\u00e2\u0080\u0099s"))
        // Beside a pair that is surely one letter, a capital and a no-break space are one too.
        assertEquals(listOf("été", "à deux"), repaired("Ã©tÃ©", "Ã\u00a0 deux"))
    }

    @Test
    fun `a capital closing a word before a quote or a space stays`() {
        for (line in listOf("“MINHA IRMÃ”", "AMANHÃ…", "MAÇÃ\u00a0E MEL", "É\u00a0fogo", "Âme – âge", "JÄ’", "»GÅ« »PÅ«")) assertEquals(listOf(line), repaired(line))
    }

    @Test
    fun `a control for a dash is the dash of its encoding`() {
        assertEquals("small – peace’s", ChordSheetText.clean("small \u0096 peace\u0092s"))
        assertEquals("\u0081", ChordSheetText.clean("\u0081"))
        assertEquals("small peace", ChordSheetText.clean("small\u0085peace"))
    }

    @Test
    fun `drawn and broken bars are bars but not what is left of a letter`() {
        val grid = ChordSheetConverter.convert(ChordSheet.ofPlainText("│ G │ C │ D │ G │\n\n¦ Am ¦ F ¦\n\n[Verse]\nLanterns on the hill")).single()
        assertTrue("| G | C | D | G |" in grid && "| Am | F |" in grid, grid)
        assertEquals("e|--3--|", ChordSheetText.clean("e¦--3--¦"))
        assertFalse('|' in ChordSheetText.clean("znaÃ¦ widaÃ¦"))
    }
}
