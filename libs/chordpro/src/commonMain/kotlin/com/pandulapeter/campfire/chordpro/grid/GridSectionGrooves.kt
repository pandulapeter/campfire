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

import com.pandulapeter.campfire.chordpro.backing.BackingEdit
import com.pandulapeter.campfire.chordpro.backing.BackingNormalization
import com.pandulapeter.campfire.chordpro.grid.GridSectionLabels.quoted
import com.pandulapeter.campfire.chordpro.grid.GridSectionLabels.spacesBefore
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProKeyValues
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary
import com.pandulapeter.campfire.chordpro.syntax.GridShapes

/**
 * The groove a section plays, written as an attribute of its own `{start_of_grid}` line
 * (`{start_of_grid: label="Chorus" x_campfire_backing="Funk"}`): a style's name or a built-in's id, as the
 * `{x_campfire_backing}` line names the song's. Standing on the start line, it goes wherever the section's lines go (a move,
 * a duplicate, a removal) and is never one of the lines a song's own style name is looked for in. A grid without it plays
 * the song's groove. ChordPro reads a start line's attributes and passes over one it does not know.
 */
internal object GridSectionGrooves {

    /** The attribute's name, a stored value: the directive's that names the song's style. */
    private const val ATTRIBUTE = ChordProVocabulary.BACKING

    private const val SHAPE = "shape"

    /** The groove the start line's [value] names, as a writer would write it, or null where it names none. */
    fun grooveOf(value: String?): String? {
        val trimmed = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return ChordProKeyValues.read(trimmed, SHAPE)[ATTRIBUTE]?.let(BackingNormalization::name)?.takeIf { it.isNotEmpty() }
    }

    /**
     * The start directive [name] (as written) with [value] (as written) naming [groove], or naming none where that is null
     * or blank. An attribute value keeps every other attribute, the groove's replaced where it stands or added after them,
     * or taken out with the spaces before it. A value that is not attributes (a plain label, a shape and a label) is
     * written as `shape` and `label` attributes beside the groove's, which ChordPro reads back as the same shape and label;
     * naming no groove leaves such a value as it is.
     */
    fun directiveOf(name: String, value: String?, groove: String?): String {
        val wanted = groove?.let(BackingNormalization::name)?.takeIf { it.isNotEmpty() }?.let { "$ATTRIBUTE=" + quoted(it) }
        val trimmed = value?.trim().orEmpty()
        val written = when {
            trimmed.isEmpty() -> wanted.orEmpty()
            ChordProEnvironments.isAttributes(trimmed) -> {
                val attribute = ChordProEnvironments.attributeOf(trimmed, ATTRIBUTE)
                when {
                    attribute == null -> listOfNotNull(trimmed, wanted).joinToString(" ")
                    wanted == null -> trimmed.removeRange(trimmed.spacesBefore(attribute.start), attribute.end).trim()
                    else -> trimmed.replaceRange(attribute.start, attribute.end, wanted)
                }
            }
            wanted == null -> trimmed
            else -> listOfNotNull(
                GridShapes.shapeOf(trimmed)?.let { "$SHAPE=" + quoted(it) },
                GridShapes.labelOf(trimmed)?.let { "${ChordProEnvironments.LABEL}=" + quoted(it) },
                wanted,
            ).joinToString(" ")
        }
        return if (written.isEmpty()) "{$name}" else "{$name: $written}"
    }

    /**
     * [text] with every grid's start line naming the groove [from] (compared as a writer writes a name) naming [to]
     * instead, or naming none where that is null; every other line, and every other attribute, kept as written. Every
     * `{start_of_grid}` is looked at, one holding no line included, so that no grid is left naming a groove that is gone.
     */
    fun withGroovesRenamed(text: String, from: String, to: String?): String {
        val normalized = BackingNormalization.name(from)
        val edit = BackingEdit()
        ChordProLineScanner.read(text).forEach { line ->
            val directive = line.directive?.takeUnless { line.isSourceComment || ChordProDirectives.hasSelectorSuffix(it.name) } ?: return@forEach
            if (ChordProEnvironments.startOfEnvironment(directive.name)?.lowercase() != ChordProVocabulary.GRID) return@forEach
            if (grooveOf(directive.value) == normalized) edit.replace(line, directiveOf(directive.name, directive.value, to))
        }
        return edit.applyTo(text)
    }
}
