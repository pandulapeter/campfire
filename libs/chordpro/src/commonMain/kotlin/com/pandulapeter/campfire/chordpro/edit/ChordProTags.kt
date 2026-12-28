/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.syntax.ChordProContinuations
import com.pandulapeter.campfire.chordpro.syntax.ChordProHeaderLayout
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProMetaItems

/**
 * Adds and removes the tags of a song directly in its text, leaving every other byte of it exactly as it was. The
 * same reasoning as [ChordProTransposer.transposeText]: what comes out of here is written back to the user's own
 * file, so the formatting they chose has to survive an edit made from a chip in the app bar of the viewer.
 *
 * Two spellings of the same word are the same tag, here as everywhere else, so a tag is matched without regard to
 * case and adding one the song already carries changes nothing.
 */
public object ChordProTags {

    /**
     * Writes a `{tag}` directive for [tag], after the last tag the file already has or, if it has none, at the end of
     * the directives it opens with. A blank tag, or one the song already carries, returns the text unchanged.
     *
     * @param fold What two spellings of a tag are compared as, besides their case — the caller's Unicode normalization,
     *   which this module has none of. The tag is written as it was given.
     */
    public fun addTag(text: String, tag: String, fold: (String) -> String = { it }): String {
        val trimmedTag = tag.asTag()
        val key = fold(trimmedTag)
        if (trimmedTag.isEmpty()) return text
        val lines = linesOf(text).toMutableList()
        // The lines rather than the parsed tags, which stop at ChordProMetadata.MAX_TAGS: a tag the file carries past
        // them is carried all the same, and writing it again would only add a duplicate line.
        if (tagsOn(lines).any { tag -> tag?.let(fold)?.equals(key, ignoreCase = true) == true }) return text
        lines.add(ChordProHeaderLayout.metadataInsertionIndex(lines, ChordProMetaItems.TAG_NAME), "{${ChordProMetaItems.TAG_NAME}: $trimmedTag}")
        return ChordProLines.joinLines(lines, text)
    }

    /**
     * Drops every tag directive naming [tag], whichever of the two spellings of it the file uses. A directive holds
     * one tag, so there is never anything left of the line to keep.
     *
     * @param fold As for [addTag]: every spelling it folds to the same key is dropped, a decomposed one included.
     */
    public fun removeTag(text: String, tag: String, fold: (String) -> String = { it }): String {
        val trimmedTag = tag.asTag()
        if (trimmedTag.isEmpty()) return text
        val key = fold(trimmedTag)
        val lines = linesOf(text)
        val tags = tagsOn(lines)
        val kept = lines.filterIndexed { index, _ -> tags[index]?.let(fold)?.equals(key, ignoreCase = true) != true }
        return if (kept.size == lines.size) text else ChordProLines.joinLines(kept, text)
    }

    private fun linesOf(text: String) =
        ChordProContinuations.withDirectivesJoined(ChordProLines.splitLines(text)) { ChordProMetaItems.tag(it) != null }

    /** The tag of each of [lines] that is a tag directive, null for every other line. */
    private fun tagsOn(lines: List<String>) = ChordProLineScanner.directivesOn(lines).map { directive -> directive?.let { ChordProMetaItems.tag(it) } }

    /** A tag is one line of the file, so the line breaks a pasted value may carry are the spaces between its words. */
    private fun String.asTag() = replace(lineBreakRegex, " ").trim()

    private val lineBreakRegex = Regex("[\\r\\n]+")
}
