/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import com.pandulapeter.campfire.presentation.resources.Res
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Data
import org.jetbrains.skia.FontMgr
import kotlin.test.Test
import kotlin.test.assertEquals

internal class SteadyLinesTest {

    @Test
    fun `every character said to be in the bundled fonts is in the character map of each`() {
        val claimed = (Char.MIN_VALUE..Char.MAX_VALUE).filter { it.isInBundledFonts() }
        val missing = listOf("regular", "medium", "bold").flatMap { weight ->
            val typeface = checkNotNull(FontMgr.default.makeFromData(Data.makeFromBytes(runBlocking { Res.readBytes("font/inter_$weight.ttf") })))
            claimed.filter { typeface.getUTF32Glyph(it.code) == 0.toShort() }.map { "U+${it.code.toString(16)} in $weight" }
        }
        assertEquals(emptyList(), missing)
    }
}
