/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProField

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.pandulapeter.campfire.chordpro.edit.ChordProHighlighter
import kotlin.test.Test
import kotlin.test.assertEquals

class FieldFontStylesTest {

    @Test
    fun `a song in the bundled font’s evenly wide letters is laid out without a style`() {
        val text = "{title: Ünnepi dal}\n[Am]Ébred a [B♭maj7]tűz\n# Припев, Ρεφρέν\n[*slowly]Sing"
        assertEquals(emptyList(), keptFontStyles(text, ChordProHighlighter.tokenize(text), STYLES))
    }

    @Test
    fun `a bold or slanted token with a letter past them keeps its weight or slant and only that`() {
        val text = "{title: שיר}\n[לה]שיר\n# פזמון\n[C]Sing"
        val kept = keptFontStyles(text, ChordProHighlighter.tokenize(text), STYLES)
        assertEquals(
            listOf(
                AnnotatedString.Range(SpanStyle(fontWeight = FontWeight.Bold), text.indexOf("[לה]"), text.indexOf("[לה]") + 4),
                AnnotatedString.Range(SpanStyle(fontStyle = FontStyle.Italic), text.indexOf("# פזמון"), text.indexOf("# פזמון") + 7),
            ),
            kept,
        )
    }
}
