/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

/**
 * Plain text pasted as lyrics, cut into stanzas: what a song's sections are made of where the paste names none. Pasted
 * text comes from anywhere (a web page, a document, a message), so its line endings, non-breaking spaces, and invisible
 * characters are the page's, never the song's.
 */
public object PastedStanzas {

    /**
     * The stanzas of [text], each its lines in order: line breaks of every kind read as one, a non-breaking space as a
     * space, zero width characters and a byte order mark left out, each line trimmed at its end, a run of blank lines one
     * break between stanzas, and none before the first or after the last.
     */
    public fun stanzasOf(text: String): List<List<String>> {
        val stanzas = mutableListOf<List<String>>()
        var stanza = mutableListOf<String>()
        text.replace("\r\n", "\n").replace('\r', '\n').split('\n').forEach { written ->
            val line = cleaned(written).trimEnd()
            if (line.isBlank()) {
                if (stanza.isNotEmpty()) stanzas += stanza
                stanza = mutableListOf()
            } else {
                stanza += line
            }
        }
        if (stanza.isNotEmpty()) stanzas += stanza
        return stanzas
    }

    private fun cleaned(line: String) = buildString(line.length) {
        line.forEach { character ->
            when (character) {
                in SPACES -> append(' ')
                in INVISIBLE -> Unit
                else -> append(character)
            }
        }
    }

    /** No-break space, narrow no-break space, and figure space: a space a page set apart from a line break. */
    private const val SPACES = "   "

    /**
     * Zero width space, word joiner, and byte order mark; never a zero width joiner or non-joiner, which an emoji
     * sequence and several scripts' words are written with.
     */
    private const val INVISIBLE = "​⁠﻿"
}
