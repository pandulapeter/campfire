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

import com.pandulapeter.campfire.chordpro.backing.BackingNormalization
import com.pandulapeter.campfire.chordpro.backing.StyleLines
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong

/** The ABC tunes of a song, numbered as [ChordProPlays.playsOf] finds them. */
public object ChordProTunes {

    /**
     * Every `{start_of_abc}` environment of [song], in order, by [PlayableTune.environment]: each section of the song's
     * own blocks holding its lines (an environment is always a section of its own), a recalled chorus none.
     */
    public fun tunesOf(song: ChordProSong): List<WrittenTune> {
        var transpose = 0
        return song.blocks.mapNotNull { block ->
            if (block is ChordProBlock.Transpose) transpose = block.semitones
            (block as? ChordProBlock.Section)?.abcText()?.let { WrittenTune(it, transpose) }
        }
    }

    /**
     * The name each tune of [song] is found by, by its environment ([tunesOf]): its section's label
     * (`{start_of_abc: label="Amazing Grace"}`), else its first `T:` title; a tune with neither has none.
     */
    internal fun namesOf(song: ChordProSong): Map<Int, String> = song.blocks.filterIsInstance<ChordProBlock.Section>()
        .mapNotNull { section -> section.abcText()?.let { section to it } }
        .withIndex()
        .mapNotNull { (environment, tune) ->
            val (section, text) = tune
            val title = text.lineSequence().firstOrNull { it.startsWith(TITLE_FIELD) }?.removePrefix(TITLE_FIELD)
            (section.label ?: title)?.trim()?.takeIf { it.isNotEmpty() }?.let { environment to it }
        }
        .toMap()

    /**
     * The style each tune of [text] plays, by its environment ([tunesOf]): the first `{x_campfire_style}` line inside its
     * `{start_of_abc}` block naming one, as a writer writes a name, or null where none does, when it plays the song's.
     * Read without a parse, as a grid's is (`ChordProGridSections.stylesOf`); the parser keeps the line out of the tune.
     */
    public fun stylesOf(text: String): List<String?> = TuneEnvironmentSpan.spansOf(text).map { span -> span.directives.firstNotNullOfOrNull(StyleLines::nameOn) }

    /** The tune of [text] whose block holds the written line [line] (its start line too), by its environment, or null. */
    public fun environmentAt(text: String, line: Int): Int? =
        TuneEnvironmentSpan.spansOf(text).firstOrNull { line in it.start..it.lastLine }?.environment

    /**
     * [text] with the tune [environment] playing [styleName] (a style's name or a built-in's id, written as a style's name
     * is written), a `{x_campfire_style}` line inside its block, the first after its `{start_of_abc}` line, as a grid's
     * ([ChordProGridSections.withSectionStyle]); or naming none where that is null or blank, its style lines taken out,
     * when it plays the song's style. Unchanged where the text holds no such tune.
     */
    public fun withTuneStyle(text: String, environment: Int, styleName: String?): String {
        val span = TuneEnvironmentSpan.spansOf(text).getOrNull(environment) ?: return text
        val wanted = styleName?.let(BackingNormalization::name)?.takeIf { it.isNotEmpty() }
        if (span.directives.firstNotNullOfOrNull(StyleLines::nameOn) == wanted && span.directives.count(StyleLines::isStyleLine) <= 1) return text
        return GridSectionStyles.withStyle(text, span.directives, insertAt = span.start + span.startLineCount, styleName = wanted)
    }
}

/**
 * A tune as the song writes it: its ABC [text], its lines joined, and the semitones of the last `{transpose}` before it
 * ([transpose], 0 before the first), which move it as they move the chords around it.
 */
public data class WrittenTune(val text: String, val transpose: Int)

/** The tune a section holds, its lines joined, or null where it is no `{start_of_abc}` environment. */
internal fun ChordProBlock.Section.abcText(): String? {
    val tune = lines.filter { it is ChordProLine.Verbatim || it is ChordProLine.Blank }
    if (tune.none { it is ChordProLine.Verbatim && it.environment == ABC_ENVIRONMENT }) return null
    return tune.joinToString("\n") { (it as? ChordProLine.Verbatim)?.text.orEmpty() }
}

private const val ABC_ENVIRONMENT = "abc"
private const val TITLE_FIELD = "T:"
