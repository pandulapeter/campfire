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

import com.pandulapeter.campfire.chordpro.backing.BackingEdit
import com.pandulapeter.campfire.chordpro.backing.BackingNormalization
import com.pandulapeter.campfire.chordpro.backing.BackingStyleLines
import com.pandulapeter.campfire.chordpro.backing.StyleLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProKeyValues
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.TAB_PLAY
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.TAB_PLAY_KEY
import com.pandulapeter.campfire.chordpro.syntax.TabEnvironmentReading
import com.pandulapeter.campfire.chordpro.tabs.TabEnvironmentSpan

/**
 * What a tab's backing writes inside its block, edited: `{x_campfire_tab: play="false"}`, which leaves it out of the
 * song's order, as the tab's first line, and its `{x_campfire_style}` line after it, as a grid's (`grid/`'s
 * `GridSectionStyles`). Each is written only where it says something, so a tab played at its place in no style holds
 * neither, and every other line is kept as written; making an edit again changes nothing. A tab is named by its
 * environment ([com.pandulapeter.campfire.chordpro.model.ChordProLine.Tab.environment]); one the text does not hold
 * gives the text back.
 */
public object ChordProTabBacking {

    /**
     * The tab environment of [text] the written line [line] (0-based) stands in, its `{start_of_tab}` line or one of its
     * own lines, or null where it is in none holding a line: what names a tab found by its place in the text.
     */
    public fun environmentAt(text: String, line: Int): Int? =
        TabEnvironmentSpan.spansOf(text).firstOrNull { span -> line in span.start until span.start + span.startLineCount || line in span.lines }?.environment

    /**
     * [text] with the tab [environment] played at its place in the song, or left out of its order: for left out, its
     * first `{x_campfire_tab}` line saying `play="false"` (any other attribute it writes kept), else a new one written as
     * its first line, `play` taken off every other such line; for played, which a tab is by default, `play` taken off
     * every such line. A line left saying nothing is taken out.
     */
    public fun withTabPlayed(text: String, environment: Int, isPlayed: Boolean): String {
        val span = TabEnvironmentSpan.spansOf(text).getOrNull(environment) ?: return text
        val lines = span.directives.filter(::isPlayLine)
        val kept = if (isPlayed) null else lines.firstOrNull { TabEnvironmentReading.isLeftOut(it.directive?.value) } ?: lines.firstOrNull()
        val edit = BackingEdit()
        lines.filter { it != kept && (it.directive?.value?.let(::hasPlay) == true || otherAttributesOf(it).isEmpty()) }
            .forEach { edit.replace(it, playLineOf(it, isLeftOut = false)) }
        when {
            isPlayed -> Unit
            kept == null -> edit.insert(span.start + span.startLineCount, listOf(playLineOf(null, isLeftOut = true)!!))
            !TabEnvironmentReading.isLeftOut(kept.directive?.value) -> edit.replace(kept, playLineOf(kept, isLeftOut = true))
        }
        return edit.applyTo(text)
    }

    /**
     * [text] with the tab [environment] playing [styleName] (a style's name or a built-in's id, written as a style's name
     * is written) under it, or none where that is null or blank: its first style line naming something (else its first)
     * rewritten where it stands and every other one taken out, or a new one written after its `{x_campfire_tab}` line,
     * else as its first line; every style line taken out for none.
     */
    public fun withTabStyle(text: String, environment: Int, styleName: String?): String {
        val span = TabEnvironmentSpan.spansOf(text).getOrNull(environment) ?: return text
        val wanted = styleName?.let(BackingNormalization::name)?.takeIf { it.isNotEmpty() }
        val lines = span.directives.filter(StyleLines::isStyleLine)
        val kept = wanted?.let { lines.firstOrNull { StyleLines.nameOn(it) != null } ?: lines.firstOrNull() }
        val edit = BackingEdit()
        lines.filter { it != kept }.forEach { edit.replace(it, newLine = null) }
        when {
            wanted == null -> Unit
            kept == null -> {
                val playLine = span.directives.firstOrNull(::isPlayLine)
                val at = playLine?.let { it.index + it.writtenLines.size } ?: (span.start + span.startLineCount)
                edit.insert(at, listOf(StyleLines.lineOf(wanted)))
            }
            StyleLines.nameOn(kept) != wanted -> edit.replace(kept, kept.raw.takeWhile { it.isWhitespace() } + StyleLines.lineOf(wanted))
        }
        return edit.applyTo(text)
    }

    private fun isPlayLine(line: ChordProLineScanner.ScannedLine) = !line.isSourceComment && line.directive?.name == TAB_PLAY

    /** The attributes [line] writes besides `play`, as written, in order: a later version's, kept by every edit. */
    private fun otherAttributesOf(line: ChordProLineScanner.ScannedLine) =
        line.directive?.value?.trim()?.let(BackingStyleLines::attributesOf).orEmpty().filter { it.name != TAB_PLAY_KEY }.map { it.written }

    /** Whether an `{x_campfire_tab}` saying [value] writes `play`, as an attribute or as its whole value. */
    private fun hasPlay(value: String) = ChordProKeyValues.read(value, TAB_PLAY_KEY)[TAB_PLAY_KEY] != null

    /**
     * The line leaving its tab out of the song's order or saying nothing of it, in place of [line] (null for a new one),
     * its indentation and other attributes kept; null where it would say nothing.
     */
    private fun playLineOf(line: ChordProLineScanner.ScannedLine?, isLeftOut: Boolean): String? {
        val attributes = listOfNotNull("$TAB_PLAY_KEY=\"${TabEnvironmentReading.FALSE}\"".takeIf { isLeftOut }) + line?.let(::otherAttributesOf).orEmpty()
        if (attributes.isEmpty()) return null
        return line?.raw?.takeWhile { it.isWhitespace() }.orEmpty() + "{$TAB_PLAY: ${attributes.joinToString(" ")}}"
    }
}
