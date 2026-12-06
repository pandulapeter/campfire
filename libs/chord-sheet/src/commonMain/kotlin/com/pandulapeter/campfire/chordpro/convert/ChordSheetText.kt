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

/** The text a sheet's lines are cleaned to and the values the converter writes from it. */
internal object ChordSheetText {
    /**
     * [text] without the invisible characters a copy or an extraction leaves in it, its ligatures spelled out, and its
     * spaces plain. The joiners stay: a zero-width joiner holds an emoji sequence together and asks for an Indic half form,
     * and a non-joiner keeps a Persian word's letters apart, which taken out would change the word drawn.
     */
    internal fun clean(text: String): String = buildString {
        for (c in text) when (c) {
            '\u00ad', '\u200b', '\u2060', '\ufeff', '\u007f', in '\u202a'..'\u202e', in '\u2066'..'\u2069' -> Unit
            '\ufb00' -> append("ff")
            '\ufb01' -> append("fi")
            '\ufb02' -> append("fl")
            '\ufb03' -> append("ffi")
            '\ufb04' -> append("ffl")
            '\ufb05', '\ufb06' -> append("st")
            else -> if (c.code >= 0x20 || c.isWhitespace()) append(if (c.isWhitespace() || c == '\u00a0' || c in '\u2000'..'\u200a' || c == '\u202f') ' ' else c)
        }
    }

    /** The punctuation that marks an extracted heading is not part of the section's name. */
    internal fun headingLabel(text: String) = ChordSheetHeadings.parse(text)?.label
        ?: text.trim().removeSurrounding("[", "]").removeSurrounding("(", ")").removeSuffix(":").trim()

    internal fun headerValue(value: String) = value.replace('{', '(').replace('}', ')').replace('\n', ' ').trim()
}
