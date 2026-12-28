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

import com.pandulapeter.campfire.chordpro.syntax.ChordProContinuations
import com.pandulapeter.campfire.chordpro.syntax.ChordProHeaderLayout
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProMetaItems

/**
 * Sets the languages a song is sung in directly in its text, leaving every other byte of it exactly as it was, for
 * the same reason [ChordProTags] does: what comes out of here is written back to the user's own file, so the
 * formatting they chose has to survive a language being picked in a dialog.
 *
 * ChordPro has no directive for the language of a song, so this is `{meta: language en}` — a custom metadata item,
 * which the spec leaves free for exactly this. The other spellings a file may use are read, see
 * [ChordProMetaItems.language], but never written.
 */
public object ChordProLanguages {

    /**
     * Rewrites the song's language directives to be exactly [codes], in one pass: the ones no longer wanted are
     * dropped wherever they sit, whichever spelling they use, and the new ones are written after the last language
     * the file already declares. A set that is already what the file says returns the text unchanged. A language the
     * file already declares keeps the line and the spelling it is written on.
     *
     * The codes are normalized on the way in — folded to lower case and cut down to their primary subtag — so `en-US`
     * and `EN` name the same language as `en` does, and a code that names no language (`und`, `zxx`, an empty string)
     * is dropped rather than written.
     */
    public fun setLanguages(text: String, codes: List<String>): String {
        val wanted = codes.mapNotNull(ChordProMetaItems::languageCode).distinct()
        val lines = linesOf(text)
        val kept = mutableListOf<String>()
        val declared = mutableListOf<String>()
        lines.zip(languagesOn(lines)).forEach { (line, code) ->
            // A language the song is to keep stays on the line it is already written on, spelling included; one that
            // is not wanted any more, and a repeat of one already kept, are the lines that go.
            if (code == null || (code in wanted && code !in declared)) {
                kept += line
                code?.let { declared += it }
            }
        }
        val missing = wanted.filterNot { it in declared }
        if (missing.isEmpty() && kept.size == lines.size) return text
        kept.addAll(
            ChordProHeaderLayout.metadataInsertionIndex(kept, ChordProMetaItems.LANGUAGE_NAME),
            missing.map { "{meta: ${ChordProMetaItems.LANGUAGE_NAME} $it}" },
        )
        return ChordProLines.joinLines(kept, text)
    }

    /**
     * The language [value] names as the library files it under, or null where it names none: the primary subtag,
     * lowercase, and the two letter code where the standard has one, which is the same normalization a directive
     * goes through on the way in.
     *
     * It is here so that a caller with a piece of text in hand — the search field of the language picker, where
     * somebody may well type `HUN` or `en-US` — can ask the question a file would be answered with, and find the
     * language under the one code everything above this module knows it by.
     */
    public fun code(value: String): String? = ChordProMetaItems.languageCode(value)

    /**
     * Every language a directive line of [text] declares, in file order and once each, normalized as [setLanguages]
     * normalizes them. Unlike the parsed `ChordProMetadata.languages`, which stop at `ChordProMetadata.MAX_LANGUAGES`,
     * this is the whole set, so an edit built on it never drops the languages past that.
     */
    public fun declaredIn(text: String): List<String> = languagesOn(linesOf(text)).filterNotNull().distinct()

    private fun linesOf(text: String) =
        ChordProContinuations.withDirectivesJoined(ChordProLines.splitLines(text)) { ChordProMetaItems.language(it) != null }

    /** The language of each of [lines] that is a language directive, null for every other line. */
    private fun languagesOn(lines: List<String>) = ChordProLineScanner.directivesOn(lines).map { directive -> directive?.let { ChordProMetaItems.language(it) } }
}
