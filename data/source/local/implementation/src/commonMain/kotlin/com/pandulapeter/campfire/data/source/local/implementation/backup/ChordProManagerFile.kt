/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.backup

/**
 * Reads one of ChordPro Manager's `.cpm` files: ChordPro under a block of the program's own page layout directives
 * (`{font:Title,…}`, `{left_margin: 800}`, `{print_major:yes}`), titled by `{t:}` with the artist in `{st:}`, and a body
 * whose chords are in brackets, on rows over the lyrics, or both.
 */
internal object ChordProManagerFile {

    /** The song as ChordPro; [fallbackTitle], the file's name, titles one whose header names no title. */
    fun read(text: String, fallbackTitle: String): String {
        var title: String? = null
        var artist: String? = null
        val body = mutableListOf<String>()
        for (line in text.replace("\r\n", "\n").replace('\r', '\n').lines()) {
            val directive = DIRECTIVE.matchEntire(line.trim())
            val name = directive?.groupValues?.get(1)?.lowercase()
            val value = directive?.groupValues?.get(2)?.trim()?.takeUnless { it.isEmpty() || it in PLACEHOLDERS }
            when {
                name in TITLE -> title = title ?: value
                // The program offers no artist field: its template asks for a subtitle, and every song fills it with
                // the artist, which is what a Campfire song names by it and files it under.
                name in SUBTITLE -> artist = artist ?: value
                name in LAYOUT || name?.startsWith("print_") == true -> Unit
                else -> body += line
            }
        }
        return ForeignSongHeader.songText(ForeignSongBody.chordProOf(body)) {
            directive("title", title ?: fallbackTitle, "t")
            directive("artist", artist)
        }
    }

    private val DIRECTIVE = Regex("""\{\s*([A-Za-z_]+)\s*(?::(.*))?\}""")

    private val TITLE = setOf("t", "title")

    private val SUBTITLE = setOf("st", "subtitle", "su")

    /** The program's page layout directives, which mean nothing to a song; `botton_margin` is spelled as it writes it. */
    private val LAYOUT = setOf(
        "chords_size", "chords_position", "font", "left_margin", "right_margin", "top_margin", "botton_margin", "bottom_margin",
    )

    /** What the program's template, `Default.cpm`, holds in its header until a song is written over it. */
    private val PLACEHOLDERS = setOf("(title)", "(subtitle)")
}
