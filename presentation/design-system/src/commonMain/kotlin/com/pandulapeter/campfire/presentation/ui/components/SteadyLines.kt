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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import com.pandulapeter.campfire.presentation.ui.theme.LocalFallbackFontGeneration

/**
 * Makes every line of a text as tall as its tallest, wherever the text is wrapped or cut. A line with a character the
 * bundled fonts lack (an emoji, Thai) is drawn a pixel or two taller than the others, so without this a narrower text
 * could come out lower than a wider one: with the emoji cut off, or two of them on one line rather than on two. A list
 * whose items did that would never come to rest beside the fast scroller's column (`SongCardHeightTest`).
 */
internal class SteadyLines(private val lineHeight: Int) {

    private var lineCount = 1

    /** What the text's layout is told to, always before [modifier] reads it. */
    fun onTextLayout(layout: TextLayoutResult) {
        lineCount = layout.lineCount
    }

    val modifier = Modifier.layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, maxOf(placeable.height, lineCount * lineHeight)) { placeable.placeRelative(0, 0) }
    }
}

/** The [SteadyLines] of [text], or null where the bundled fonts have all of it and its lines are of one height by themselves. */
@Composable
internal fun rememberSteadyLines(text: String, style: TextStyle): SteadyLines? {
    if (text.all { it.isInBundledFonts() }) return null
    val measurer = rememberTextMeasurer(cacheSize = 0)
    return remember(text, style, measurer, LocalDensity.current, LocalFallbackFontGeneration.current) {
        SteadyLines(lineHeight = measurer.measure(text = text.replace('\n', ' '), style = style, softWrap = false, maxLines = 1).size.height)
    }
}

/**
 * Whether the bundled Inter surely has [this], which every character of [BUNDLED_CHARACTERS] is held to by a test. One it has
 * and these leave out only costs its text a measurement.
 */
internal fun Char.isInBundledFonts() = BUNDLED_CHARACTERS.any { this in it }

/** The letters, digits, and punctuation of the app's languages, and the accidentals: Latin, Cyrillic, Greek, Hebrew, and Arabic. */
private val BUNDLED_CHARACTERS = listOf(
    ' '..'~',
    '\u00A0'..'\u00AC',
    '\u00AE'..'\u0148',
    '\u014A'..'\u01C3',
    '\u2010'..'\u2027',
    '\u266D'..'\u266F',
    '\u1E00'..'\u1E9B',
    '\u1E9D'..'\u1EFF',
    '\u03FC'..'\u0479',
    '\u048A'..'\u049D',
    '\u0384'..'\u038A',
    '\u038C'..'\u038C',
    '\u038E'..'\u03A1',
    '\u03A3'..'\u03D7',
    '\u0591'..'\u05C7',
    '\u05D0'..'\u05EA',
    '\u05EF'..'\u05F4',
    '\u060C'..'\u060D',
    '\u061B'..'\u061B',
    '\u061F'..'\u061F',
    '\u0621'..'\u063A',
    '\u0640'..'\u0658',
    '\u0660'..'\u0671',
    '\u067E'..'\u067E',
    '\u0685'..'\u0686',
    '\u0698'..'\u0698',
    '\u06A9'..'\u06AD',
    '\u06AF'..'\u06AF',
    '\u06C0'..'\u06C3',
    '\u06C6'..'\u06D0',
    '\u06F0'..'\u06F9',
)
