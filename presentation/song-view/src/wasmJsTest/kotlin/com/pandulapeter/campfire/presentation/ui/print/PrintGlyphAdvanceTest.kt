/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.print

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.registerSkikoComposeImplementation
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.pandulapeter.campfire.presentation.resources.Res
import kotlinx.coroutines.await
import kotlinx.coroutines.test.runTest
import org.jetbrains.skiko.InternalSkikoApi
import org.jetbrains.skiko.wasm.awaitSkiko
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The browser is where a letter's advance could come out in whole points: Compose asks for the hinting of the system the
 * browser runs on, and on a Mac or Windows that is one the web's font engine rounds advances for.
 */
@OptIn(InternalComposeUiApi::class, InternalSkikoApi::class, ExperimentalWasmJsInterop::class)
class PrintGlyphAdvanceTest {

    @Test
    fun `a printed letter advances as far as its font says at any size`() = runTest {
        awaitSkiko.await<JsAny>()
        registerSkikoComposeImplementation()
        val inter = FontFamily(Font("inter_regular", Res.readBytes("font/inter_regular.ttf")))
        val renderer = PrintRenderer(
            measurer = TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr),
            textFontFamily = inter,
        )
        val uneven = "adeimnoprstuw".mapNotNull { letter ->
            val run = letter.toString().repeat(10)
            val printed = renderer.width(run, PrintStyle(12f))
            // At a hundred times the size, rounding to a whole point is lost in the advance.
            val designed = renderer.width(run, PrintStyle(1200f)) / 100
            "$letter: $printed for $designed".takeIf { abs(printed - designed) > designed * 0.01f }
        }
        assertTrue(uneven.isEmpty(), "Ten letters are off their font's advance: $uneven")
    }
}
