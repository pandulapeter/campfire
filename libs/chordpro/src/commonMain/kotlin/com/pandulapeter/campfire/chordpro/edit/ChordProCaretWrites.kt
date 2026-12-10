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

import com.pandulapeter.campfire.chordpro.backing.BackingStyleLines
import com.pandulapeter.campfire.chordpro.edit.ChordProCaretDirectives.Kind
import com.pandulapeter.campfire.chordpro.grid.GridSectionGrooves
import com.pandulapeter.campfire.chordpro.grid.GridSectionHiding
import com.pandulapeter.campfire.chordpro.grid.GridSectionLabels
import com.pandulapeter.campfire.chordpro.grid.SungOverDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/**
 * The editor's Shortcuts' writes into the backing directive at a caret ([ChordProCaretDirectives]): a value picked for the
 * part the caret is in, and an attribute selected, or added for its value to be typed. Each changes the one line, every
 * other attribute and byte of it kept as written, in order; a value is written into the quotes it stands in.
 */
public object ChordProCaretWrites {

    /** A text written, and the selection to put on it ([selectionStart] to [selectionEnd], a caret where equal). */
    public data class Written(val text: String, val selectionStart: Int, val selectionEnd: Int = selectionStart)

    /**
     * [text] with [value] in place of the part of the directive at [caret] that holds it (or the value's own part of a
     * `{x_campfire_backing}` line, wherever the caret stands on it), the caret then just past it: past its closing quote,
     * or past the line's closing brace for the value's own part, so the line's other parts are reached next. Null where the
     * caret stands in no part.
     */
    public fun valueWritten(text: String, caret: Int, value: String): Written? {
        val directive = ChordProCaretDirectives.at(text, caret) ?: return null
        val part = directive.partAt(caret) ?: directive.part(null)?.takeIf { directive.kind == Kind.BACKING } ?: return null
        val quote = if (part.isQuoted) text[part.end] else null
        val cleaned = value.filter { it != '\n' && it != '\r' && it != '{' && it != '}' && it != quote }.trim()
        val written = (if (part.start == part.end) part.opening else "") + cleaned
        val edited = text.replaceRange(part.start, part.end, written)
        val after = part.start + written.length
        val caretAfter = when {
            part.isQuoted -> after + 1
            part.name == null -> directive.closingBrace + (after - part.end) + 1
            else -> after
        }
        return Written(edited, caretAfter)
    }

    /**
     * [text] with the value of the attribute [name] of the directive at [caret] selected, or with the attribute added after
     * the others, holding [default] selected (the caret inside its quotes where that is empty). A groove's and a grid's
     * `label`, and a sung-over line's `name`, select a plain name or label too ([ChordProCaretDirectives.Part.name] null). A
     * value of no attributes is written as them first: a groove's plain name as `label="…"`, a sung-over line's as
     * `name="…"`, a grid's label and shape as `shape` and `label` (as
     * [GridSectionGrooves.withAttribute] writes a groove). Null where [caret] stands on no groove, grid start, or sung-over
     * line.
     */
    public fun attributeSelected(text: String, caret: Int, name: String, default: String = ""): Written? {
        val directive = ChordProCaretDirectives.at(text, caret) ?: return null
        if (directive.kind != Kind.GROOVE && directive.kind != Kind.GRID_START && directive.kind != Kind.SUNG_OVER) return null
        val existing = directive.part(name) ?: directive.part(null)?.takeIf { name == plainName(directive.kind) && it.opening.isEmpty() }
        if (existing != null) return Written(text, existing.start, existing.end)
        val line = lineWith(directive, name, quoted(default))
        val raw = text.substring(directive.lineStart, directive.lineEnd)
        val indent = raw.takeWhile { it.isWhitespace() }
        val edited = text.replaceRange(directive.lineStart, directive.lineEnd, indent + line + raw.takeLastWhile { it == '\r' })
        val added = ChordProCaretDirectives.onLine(edited, directive.lineStart)?.part(name) ?: return Written(edited, directive.lineStart)
        return Written(edited, added.start, added.end)
    }

    /** The attribute name a plain value is the value of: a groove's and a grid's label, a sung-over line's name. */
    private fun plainName(kind: Kind) = if (kind == Kind.SUNG_OVER) NAME else LABEL

    private fun lineWith(directive: ChordProCaretDirectives.Directive, name: String, value: String): String {
        val written = directive.value.trim()
        if (directive.kind == Kind.GRID_START) return GridSectionGrooves.withAttribute(directive.writtenName, written, name, value)
        val attributes = when {
            written.isEmpty() -> ""
            BackingStyleLines.attributesOf(written, plainName(directive.kind)) == null -> plainName(directive.kind) + "=" + quoted(written)
            else -> written
        }
        return "{${directive.writtenName}: " + listOf(attributes, "$name=$value").filter { it.isNotEmpty() }.joinToString(" ") + "}"
    }

    /**
     * [text] with the grid whose start line is the directive at [caret] hidden where [isHidden] (`x_campfire_hidden="true"`),
     * else shown, every other attribute kept ([GridSectionHiding]), the caret kept on the line; null where [caret] stands on
     * no grid's start line.
     */
    public fun hiddenSet(text: String, caret: Int, isHidden: Boolean): Written? {
        val directive = ChordProCaretDirectives.at(text, caret)?.takeIf { it.kind == Kind.GRID_START } ?: return null
        val raw = text.substring(directive.lineStart, directive.lineEnd)
        val indent = raw.takeWhile { it.isWhitespace() }
        val line = GridSectionHiding.directiveOf(directive.writtenName, directive.value, isHidden)
        val edited = text.replaceRange(directive.lineStart, directive.lineEnd, indent + line + raw.takeLastWhile { it == '\r' })
        return Written(edited, caret.coerceAtMost(directive.lineStart + indent.length + line.length))
    }

    /**
     * [text] with the attribute [name] taken off the directive at [caret], so that what it set falls back to its default: a
     * grid's groove to the song's ([GridSectionGrooves.withAttribute]), a sung-over line's groove to its grid's and its
     * `times` to as many passes as the section's chords take, the line then written as [SungOverDirectives.lineOf] writes
     * it (the plain `{x_campfire_over: Name}` where only a name is left). The caret goes after the directive's value, before
     * its closing brace. Null where the directive at [caret] is no grid's start or sung-over line, or does not write [name].
     */
    public fun attributeRemoved(text: String, caret: Int, name: String): Written? {
        val directive = ChordProCaretDirectives.at(text, caret) ?: return null
        if (directive.part(name) == null) return null
        val line = when (directive.kind) {
            Kind.GRID_START -> GridSectionGrooves.withAttribute(directive.writtenName, directive.value.trim(), name, wanted = null)
            Kind.SUNG_OVER -> {
                val value = SungOverDirectives.read(directive.value) ?: return null
                SungOverDirectives.lineOf(
                    name = value.name,
                    groove = value.groove.takeUnless { name == BACKING },
                    times = value.times.takeUnless { name == TIMES },
                    value = directive.value,
                )
            }
            else -> return null
        }
        val raw = text.substring(directive.lineStart, directive.lineEnd)
        val indent = raw.takeWhile { it.isWhitespace() }
        val edited = text.replaceRange(directive.lineStart, directive.lineEnd, indent + line + raw.takeLastWhile { it == '\r' })
        return Written(edited, directive.lineStart + indent.length + line.trimEnd().length - 1)
    }

    /**
     * The name a sung-over line gives to sing its section over nothing ("No backing"), which no grid answers to, so a hidden
     * grid's label does not bind the section either.
     */
    public const val NO_BACKING: String = SungOverDirectives.NONE

    /** [value] as an attribute's quoted value, in whichever quote it does not hold. */
    private fun quoted(value: String) = GridSectionLabels.quoted(value)

    private const val NAME = "name"
    private const val LABEL = "label"
    private const val BACKING = ChordProVocabulary.OVER_BACKING
    private const val TIMES = ChordProVocabulary.OVER_TIMES
}
