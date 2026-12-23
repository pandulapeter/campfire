/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.svg

import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.pandulapeter.campfire.chordpro.svg.SvgPictureReader
import com.pandulapeter.campfire.presentation.ui.registerComposeUiRuntime
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class SvgPainterTest {

    init {
        registerComposeUiRuntime()
    }

    private val painter = SvgPainter(TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr), fontFamily = null)

    @Test
    fun `whatever the reader reads can be painted`() {
        val pictures = listOf(
            """<g font-size="1000000em">""".repeat(8) + """<rect width="1em" height="1"/>""" + "</g>".repeat(8),
            """<g font-size="1000000em">""".repeat(8) + """<rect x="0em" width="1" height="1"/>""" + "</g>".repeat(8),
            """<rect width="1e-7" height="1e-38" rx="1e-9"/>""",
            """<circle r="1000000" cx="-1000000" cy="1e-20"/>""",
            """<path d="M1e-9.5.5-1E+5a1 1 0 01.5 0z"/>""",
            """<polygon points="1e6,-1e6 1e-30,0"/>""",
            """<path d="M0 0" stroke="red" stroke-width="1e6" stroke-miterlimit="1e6" stroke-dasharray="1e6 0" stroke-dashoffset="-1e6"/>""",
            """<g transform="matrix(1e6 0 0 1e6 1e6 1e6)"><use href="#a" x="1e6"/></g><path id="a" d="M0 0h1e6"/>""",
            """<path transform="scale(0)" d="M0 0h1"/>""",
            """<text font-size="0.1" x="1e6" dx="1e-30">a</text>""",
        ).mapNotNull { content -> SvgPictureReader.read("""<svg width="10" height="10">$content</svg>""")?.let { content to it } }

        assertTrue(pictures.isNotEmpty(), "The reader refused every picture.")
        pictures.forEach { (content, picture) ->
            assertNull(runCatching { painter.paint(picture) }.exceptionOrNull(), content.take(80))
        }
    }
}
