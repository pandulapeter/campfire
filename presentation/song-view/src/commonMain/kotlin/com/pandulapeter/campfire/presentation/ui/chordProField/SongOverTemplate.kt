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

import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields.Field
import com.pandulapeter.campfire.chordpro.edit.ChordProPrettifier
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks

/**
 * The song that takes the place of [template] once [pasted] arrives in it, or null where the paste goes in where it was
 * made: only a text with a title of its own is a whole song, and only the template nobody has written a line under yet
 * ([templateHeaderOf]) gives way to one, since the header would otherwise be there twice. What the paste declares wins;
 * the template's header lines, the artist and whatever else the New song form filled in among them, are kept for what it
 * says nothing about.
 */
internal fun songOverTemplate(template: String, pasted: String): String? {
    val metadata = ChordProParser.parseMetadata(pasted)
    if (metadata.title.isNullOrBlank()) return null
    val header = templateHeaderOf(template) ?: return null
    // An artist the paste leaves empty is filled in, where every other line it has, an empty one too, is left as it is.
    val artist = header[Field.ARTIST]?.takeIf { metadata.artist.isNullOrBlank() && it.isNotBlank() }
    val credited = if (artist == null) pasted else ChordProMetadataFields.set(text = pasted, values = mapOf(Field.ARTIST to artist))
    val song = ChordProPrettifier.prettify(ChordProMetadataFields.declare(text = credited, values = header))
    // A header pasted on its own keeps the empty verse, the one place the Visual pane has for a first word.
    val isHeaderAlone = ChordProParser.parse(pasted).blocks.isEmpty() && ChordProSongBlocks.blocksOf(pasted).none { it.environment != null }
    return if (isHeaderAlone) song.trimEnd() + "\n\n" + KEPT_VERSE else song
}

/** Where typing goes on in a [song] of [songOverTemplate]: in the empty verse it kept, else after all of it. */
internal fun caretIn(song: String) = song.length - if (song.endsWith(KEPT_VERSE)) KEPT_VERSE.length - KEPT_VERSE.indexOf("\n\n") - 1 else 0

/**
 * What an edit put into [before] at its caret, [selection], to make it [after], or null where it replaced something. Read
 * from the caret rather than from the edit's own ranges, which the web reports as the whole text over the whole text.
 */
internal fun insertedAtCaret(before: String, after: String, selection: TextRange): String? {
    if (!selection.collapsed) return null
    val head = before.substring(0, selection.start)
    val tail = before.substring(selection.start)
    return if (after.length >= before.length && after.startsWith(head) && after.endsWith(tail)) {
        after.substring(head.length, after.length - tail.length)
    } else {
        null
    }
}

/**
 * The header lines of [text] by their fields, or null where it is not a new song as it was created: one line for each
 * field it names, over an empty verse, and nothing else.
 */
private fun templateHeaderOf(text: String): Map<Field, String>? {
    val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
    if (lines.takeLast(EMPTY_VERSE.size) != EMPTY_VERSE) return null
    val header = linkedMapOf<Field, String>()
    lines.dropLast(EMPTY_VERSE.size).forEach { line ->
        val (name, value) = HEADER_LINE.matchEntire(line)?.destructured ?: return null
        val field = Field.entries.find { it.name.lowercase() == name } ?: return null
        if (header.put(field, value.trim()) != null) return null
    }
    return header
}

private val EMPTY_VERSE = listOf("{start_of_verse}", "{end_of_verse}")

private val KEPT_VERSE = EMPTY_VERSE.joinToString(separator = "\n\n", postfix = "\n")

private val HEADER_LINE = Regex("""\{([a-z]+):(.*)\}""")
