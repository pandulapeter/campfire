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
     * or blank ([withAttribute]).
     */
    fun directiveOf(name: String, value: String?, groove: String?): String =
        withAttribute(name, value, ATTRIBUTE, groove?.let(BackingNormalization::name)?.takeIf { it.isNotEmpty() }?.let(::quoted))

    /**
     * The start directive [name] (as written) with [value] (as written) giving [attribute] the [wanted] value (written as
     * it goes into the line, quoted), or without it where that is null. An attribute value keeps every other attribute,
     * this one replaced where it stands or added after them, or taken out with the spaces before it. A value that is not
     * attributes (a plain label, a shape and a label) is written as `shape` and `label` attributes beside it, which
     * ChordPro reads back as the same shape and label; taking the attribute out leaves such a value as it is.
     */
    fun withAttribute(name: String, value: String?, attribute: String, wanted: String?): String {
        val written = wanted?.let { "$attribute=$it" }
        val trimmed = value?.trim().orEmpty()
        val line = when {
            trimmed.isEmpty() -> written.orEmpty()
            ChordProEnvironments.isAttributes(trimmed) -> {
                val found = ChordProEnvironments.attributeOf(trimmed, attribute)
                when {
                    found == null -> listOfNotNull(trimmed, written).joinToString(" ")
                    written == null -> trimmed.removeRange(trimmed.spacesBefore(found.start), found.end).trim()
                    else -> trimmed.replaceRange(found.start, found.end, written)
                }
            }
            written == null -> trimmed
            else -> listOfNotNull(
                GridShapes.shapeOf(trimmed)?.let { "$SHAPE=" + quoted(it) },
                GridShapes.labelOf(trimmed)?.let { "${ChordProEnvironments.LABEL}=" + quoted(it) },
                written,
            ).joinToString(" ")
        }
        return if (line.isEmpty()) "{$name}" else "{$name: $line}"
    }

    /**
     * Every groove [text] references outside its `{x_campfire_backing}` line, each once, as a writer writes a name: a
     * grid's start line's, an `x_campfire_backing` attribute on any other directive (a later `{start_of_abc}`'s or
     * `{start_of_tab}`'s), the `backing` of every `{x_campfire_over}`, and the `backing` attribute of any other
     * `x_campfire_` directive (a later version's). So a groove only a later version's line plays is still played here, and
     * neither taken out as unused nor left behind by a rename.
     */
    fun referencesIn(text: String): Set<String> {
        val references = linkedSetOf<String>()
        ChordProLineScanner.read(text).forEach { line ->
            val directive = line.referencingDirective() ?: return@forEach
            if (isGridStart(directive)) {
                grooveOf(directive.value)?.let(references::add)
            } else {
                referenceAttributesOf(directive).forEach { attribute ->
                    BackingNormalization.name(attribute.value).takeIf { it.isNotEmpty() }?.let(references::add)
                }
            }
        }
        return references + ChordProSungSections.groovesOf(text)
    }

    /**
     * [text] with every reference to the groove [from] ([referencesIn], compared as a writer writes a name) naming [to]
     * instead, or naming none where that is null; every other line, and every other attribute, kept as written. Every
     * `{start_of_grid}` is looked at, one holding no line included, so that no grid is left naming a groove that is gone.
     */
    fun withGroovesRenamed(text: String, from: String, to: String?): String {
        val normalized = BackingNormalization.name(from)
        val typed = to?.let(BackingNormalization::name)?.takeIf { it.isNotEmpty() }
        val edit = BackingEdit()
        ChordProLineScanner.read(text).forEach { line ->
            val directive = line.referencingDirective() ?: return@forEach
            if (isGridStart(directive)) {
                if (grooveOf(directive.value) == normalized) edit.replace(line, directiveOf(directive.name, directive.value, to))
            } else {
                renamedLine(line, directive, normalized, typed)?.let { edit.replace(line, it) }
            }
        }
        return ChordProSungSections.withGroovesRenamed(edit.applyTo(text), normalized, typed)
    }

    /**
     * The directive of [this] line that may reference a groove by an attribute: none of a source comment, a selector, or
     * the lines that name or define grooves themselves (`{x_campfire_backing}`, a groove's lines, and `{x_campfire_over}`,
     * which [ChordProSungSections] reads).
     */
    private fun ChordProLineScanner.ScannedLine.referencingDirective() = directive?.takeUnless {
        isSourceComment || ChordProDirectives.hasSelectorSuffix(it.name) || it.name in notReferencing
    }

    private fun isGridStart(directive: ChordProDirectives.Directive) =
        ChordProEnvironments.startOfEnvironment(directive.name)?.lowercase() == ChordProVocabulary.GRID

    /** The attributes of [directive] that reference a groove: `x_campfire_backing`, and on an `x_campfire_` one `backing`. */
    private fun referenceAttributesOf(directive: ChordProDirectives.Directive): List<ChordProEnvironments.Attribute> {
        val value = directive.value?.trim()?.takeIf { it.isNotEmpty() } ?: return emptyList()
        val isCustom = directive.name.startsWith(ChordProVocabulary.CUSTOM_PREFIX + CAMPFIRE)
        return ChordProEnvironments.attributesOf(value).filter { it.name == ATTRIBUTE || (isCustom && it.name == ChordProVocabulary.OVER_BACKING) }.toList()
    }

    /**
     * [line] with each attribute of [directive] referencing the groove [from] naming [to] instead, or taken out with the
     * spaces before it where that is null, written where the value stands so every other byte is kept; null where none
     * does, or where the line is written over several.
     */
    private fun renamedLine(line: ChordProLineScanner.ScannedLine, directive: ChordProDirectives.Directive, from: String, to: String?): String? {
        if (line.writtenLines.size != 1) return null
        val matching = referenceAttributesOf(directive).filter { BackingNormalization.name(it.value) == from }
        if (matching.isEmpty()) return null
        val value = directive.value?.trim().orEmpty()
        val indent = line.raw.indexOfFirst { !it.isWhitespace() }
        val valueStart = ChordProDirectives.directiveValueStart(line.trimmed) ?: return null
        val offset = indent + valueStart + line.trimmed.substring(valueStart).indexOfFirst { !it.isWhitespace() }
        val renamed = matching.asReversed().fold(value) { written, attribute ->
            if (to == null) {
                written.removeRange(written.spacesBefore(attribute.start), attribute.end)
            } else {
                written.replaceRange(attribute.start, attribute.end, "${attribute.name}=" + quoted(to))
            }
        }
        return line.raw.replaceRange(offset, offset + value.length, renamed.trim())
    }

    private const val CAMPFIRE = "campfire_"

    private val notReferencing = setOf(
        ChordProVocabulary.BACKING,
        ChordProVocabulary.GROOVE_START,
        ChordProVocabulary.BACKING_TRACK,
        ChordProVocabulary.BACKING_FILL,
        ChordProVocabulary.OVER,
    )
}
