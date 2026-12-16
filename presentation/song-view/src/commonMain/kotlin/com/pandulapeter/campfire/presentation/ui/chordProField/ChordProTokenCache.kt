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

import com.pandulapeter.campfire.chordpro.edit.ChordProHighlighter
import com.pandulapeter.campfire.chordpro.edit.ChordProHighlighting

/**
 * The tokens of the text the editor holds, kept from one value of the field's state to the next. The field reads them
 * for every new value (its kept font styles, [FieldFontStyles]) and every drawing of its lines ([highlightedLines]),
 * and most values differ from the one before only in where the caret is: a tap, an arrow key, every pointer event of a
 * selection being dragged. The tokens depend on the text alone, so they are only worked out again once that has
 * changed, and then only for the lines the edit changed (see [ChordProHighlighter.highlight]).
 *
 * It is a holder of its own rather than a part of [ChordProFieldStyles], which carries the colours and is made anew on
 * every frame of a theme change, while this has to outlive all of them.
 *
 * @param editorText The editor's text as one string, which the editor copies once per edit for everything that
 * follows it: taken instead of a copy of its own wherever it holds what the field shows.
 */
internal class ChordProTokenCache(private val editorText: () -> String) {

    private var highlighting: ChordProHighlighting? = null

    /** A selection change may supply a different [CharSequence] with the same content. */
    fun tokensOf(text: CharSequence): List<ChordProHighlighter.Token> {
        val cached = highlighting
        if (cached != null && text.matches(cached.text)) return cached.tokens
        val changedText = editorText().takeIf { text.matches(it) } ?: text.toString()
        return ChordProHighlighter.highlight(changedText, cached).also { highlighting = it }.tokens
    }

    private fun CharSequence.matches(other: String): Boolean {
        if (length != other.length) return false
        for (index in indices) {
            if (this[index] != other[index]) return false
        }
        return true
    }
}
