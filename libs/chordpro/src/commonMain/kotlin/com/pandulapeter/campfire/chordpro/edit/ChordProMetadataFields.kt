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

import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.chordpro.syntax.ChordProContinuations
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProHeaderLayout
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProMetaItems
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.META
import com.pandulapeter.campfire.chordpro.syntax.CreditValue
import com.pandulapeter.campfire.chordpro.syntax.MetadataKind

/**
 * The directives that say what a song is — what it is called, who made it, what record it came out on — set directly in
 * its text and leaving every other byte of it as it was, for the same reason [ChordProTags] does: what comes out of here
 * is written back to the user's own file.
 */
public object ChordProMetadataFields {

    /**
     * One directive a song says one thing with, under the name the app knows it by (see
     * [ChordProHeaderLayout.metadataKind]). The repeatable ones — tags, languages, links — and the cover have editors of
     * their own.
     *
     * How the song is played is here too — [KEY], [CAPO], [TEMPO] and [TIME] — as the values the song itself declares,
     * which a setlist or a device may override where the song is read without ever touching the file. A later `{key}`,
     * `{tempo}` or `{time}` is a change in the body rather than a second value of its field, so [KEY], [TEMPO] and [TIME]
     * edit the header line the song starts in and leave their lines in the body where they stand.
     */
    public enum class Field(internal val kind: MetadataKind) {
        TITLE(MetadataKind.TITLE),
        SUBTITLE(MetadataKind.SUBTITLE),
        ARTIST(MetadataKind.ARTIST),
        COMPOSER(MetadataKind.COMPOSER),
        LYRICIST(MetadataKind.LYRICIST),
        ARRANGER(MetadataKind.ARRANGER),
        ALBUM(MetadataKind.ALBUM),
        YEAR(MetadataKind.YEAR),
        COPYRIGHT(MetadataKind.COPYRIGHT),
        DURATION(MetadataKind.DURATION),
        KEY(MetadataKind.KEY),
        CAPO(MetadataKind.CAPO),
        TEMPO(MetadataKind.TEMPO),
        TIME(MetadataKind.TIME),
        ;

        /** The long name of the directive the field is written with. */
        internal val directiveName get() = kind.longName
    }

    /** What [metadata] says for [field], as text, or null where the song declares nothing for it. */
    public fun valueOf(metadata: ChordProMetadata, field: Field): String? = when (field) {
        Field.TITLE -> metadata.title
        Field.SUBTITLE -> metadata.subtitle
        Field.ARTIST -> metadata.artist
        Field.COMPOSER -> metadata.composer
        Field.LYRICIST -> metadata.lyricist
        Field.ARRANGER -> metadata.arranger
        Field.ALBUM -> metadata.album
        Field.YEAR -> metadata.year
        Field.COPYRIGHT -> metadata.copyright
        Field.DURATION -> metadata.duration
        Field.KEY -> metadata.key
        Field.CAPO -> metadata.capo?.toString()
        Field.TEMPO -> metadata.tempo
        Field.TIME -> metadata.time
    }?.takeIf { it.isNotBlank() }

    /**
     * Makes each value of [values] what the song says for its field, in one pass over [text]; a field not in [values]
     * is left alone. The line the parser reads the value from is rewritten where it stands, in the spelling it was
     * written in (`{t: …}` stays short, `{meta: title …}` stays a `meta`), and the other lines of the same field, which
     * the parser reads past or joins into the value being replaced, are dropped — except for [Field.KEY], [Field.TEMPO] and [Field.TIME], whose lines in the
     * body are changes mid-song and are always kept (see [ChordProHeaderLayout.bodyStartIndex]): their value is the first line
     * of the header, or where the header has no line of the field, the first line of the body. A field the song does not
     * declare yet gets a line in the header, where [ChordProHeaderLayout.metadataInsertionIndex] puts it. A null or blank value
     * removes the field instead — except that clearing a header line of a field the body still changes leaves it in the
     * header empty, so that the song declares nothing rather than starting in its first change; a value that only the
     * body declares has no header to keep that line in, so clearing it makes the next change the song's. A line break in
     * a value is read as a space, since it would otherwise end the directive and leave the rest in the song as lyrics. A
     * text that already says all of it returns unchanged.
     */
    public fun set(text: String, values: Map<Field, String?>): String = values.entries.fold(text) { current, (field, value) ->
        set(text = current, field = field, value = value)
    }

    /**
     * Gives each field of [values] a line in the header with its value - which may be empty, `{key: }`, a line that says
     * nothing yet - where the song has no line of that field anywhere; a field it has a line of, an empty one or a change
     * in the body included, is left as it is, so this never changes what the song declares. The lines go where
     * [ChordProHeaderLayout.metadataInsertionIndex] puts them, every other byte of [text] kept.
     */
    public fun declare(text: String, values: Map<Field, String>): String {
        val names = values.keys.map { it.directiveName }
        val lines = linesOf(text) { it in names }.toMutableList()
        var isChanged = false
        values.forEach { (field, value) ->
            if (lines.none { it.kind() == field.directiveName }) {
                val cleaned = value.replace('\r', ' ').replace('\n', ' ').trim()
                lines.add(ChordProHeaderLayout.metadataInsertionIndex(lines, field.directiveName), "{${field.directiveName}: $cleaned}")
                isChanged = true
            }
        }
        return if (isChanged) ChordProLines.joinLines(lines, text) else text
    }

    /**
     * Rewrites the song's changes of tempo mid-song: every `{tempo}` line of the body (see
     * [ChordProHeaderLayout.bodyStartIndex]), recognised as [set] recognises them, is passed its value to [transform], and
     * a non-null result is written back where the line stands, in the spelling it was written in (`{meta: tempo …}` stays
     * a `meta`); null keeps the line as it is. The header's lines, the song's own tempo, are never passed: [set] is what
     * changes those. A text in which nothing changes returns unchanged.
     */
    public fun mapTempoChanges(text: String, transform: (String) -> String?): String {
        val lines = linesOf(text) { it == Field.TEMPO.directiveName }
        val bodyStart = ChordProHeaderLayout.bodyStartIndex(lines)
        val kept = lines.mapIndexed { index, line ->
            val isChange = index >= bodyStart && line.kind() == Field.TEMPO.directiveName
            val newValue = if (isChange) transform(line.value().orEmpty()) else null
            if (newValue == null || newValue == line.value()) line else line.rewritten(Field.TEMPO, newValue)
        }
        return if (kept == lines) text else ChordProLines.joinLines(kept, text)
    }

    private fun set(text: String, field: Field, value: String?): String {
        val newValue = value?.replace('\r', ' ')?.replace('\n', ' ')?.trim()?.takeIf { it.isNotEmpty() }
        val lines = linesOf(text) { it == field.directiveName }
        val indices = lines.indices.filter { lines[it].kind() == field.directiveName }
        // Several lines of a credit are edited as the one value they are shown as, so the same value keeps them apart.
        if (newValue != null && field.kind.isCredit && newValue == CreditValue().apply { indices.forEach { consume(lines[it].value().orEmpty()) } }.value) {
            return text
        }
        // The lines of a field the song changes mid-song are its changes from the body on, which are always kept; only
        // the header's are the song's own value, and every field of any other kind is all header.
        val bodyStart = if (field.kind.isKeptInBody) ChordProHeaderLayout.bodyStartIndex(lines) else lines.size
        val (header, body) = indices.partition { it < bodyStart }
        fun List<Int>.declaring() = filter { !lines[it].value().isNullOrEmpty() }
        fun List<Int>.readable() = declaring().filter { field.kind.isReadable(lines[it].value().orEmpty()) }
        // The line the parser takes the value from: the first one that names one it can read, since a later one is a
        // change mid-song for a key, tempo or time signature and a contradiction for every other field, then the first
        // one it cannot read. An empty line of the template stands in where none says anything, so that filling a field
        // in fills the line the new song was created with, and the body stands in for a header that has no line of the
        // field at all.
        val effectiveIndex = header.readable().firstOrNull() ?: header.declaring().firstOrNull() ?: header.firstOrNull()
            ?: body.readable().firstOrNull() ?: body.declaring().firstOrNull() ?: body.firstOrNull()
        // Clearing the header's value while the body still changes it keeps an empty line in the header, which is what
        // tells the parser the song declares nothing rather than starting in the body's first change.
        val isKeptEmpty = newValue == null && effectiveIndex in header && body.declaring().isNotEmpty()
        val kept = mutableListOf<String>()
        lines.forEachIndexed { index, line ->
            when {
                index !in indices || (index in body && index != effectiveIndex) -> kept += line
                index != effectiveIndex -> Unit
                newValue != null -> kept += if (line.value() == newValue) line else line.rewritten(field, newValue)
                isKeptEmpty -> kept += if (line.value().isNullOrEmpty()) line else line.rewritten(field, "")
            }
        }
        if (newValue != null && effectiveIndex == null) {
            kept.add(ChordProHeaderLayout.metadataInsertionIndex(kept, field.directiveName), "{${field.directiveName}: $newValue}")
        }
        return if (kept == lines) text else ChordProLines.joinLines(kept, text)
    }

    /** The lines of [text], the directives of the kinds [isEdited] holds for on one line each. */
    private fun linesOf(text: String, isEdited: (kind: String?) -> Boolean) =
        ChordProContinuations.withDirectivesJoined(ChordProLines.splitLines(text)) { isEdited(ChordProHeaderLayout.metadataKind(it)) }

    private fun String.directive() = ChordProDirectives.matchDirective(trim())

    private fun String.kind() = directive()?.let(ChordProHeaderLayout::metadataKind)

    private fun String.value() = directive()?.let { ChordProMetaItems.standardMeta(it) ?: it }?.value?.trim()

    /**
     * This line with [value] in place of its own, its name kept as written: the name read is lowercase and without a
     * negated selector (`capo` for `{capo-guitar!: 2}`), which written back would make the line say something else.
     */
    private fun String.rewritten(field: Field, value: String): String {
        val indentation = takeWhile { it.isWhitespace() }
        val trimmed = trim()
        val name = directive()?.name ?: field.directiveName
        if (name == META) return "$indentation{$META: ${field.directiveName} $value}"
        val valueStart = ChordProDirectives.directiveValueStart(trimmed) ?: return "$indentation{$name: $value}"
        val gap = trimmed.substring(valueStart).takeWhile { it.isWhitespace() }.ifEmpty { " " }
        return "$indentation${trimmed.substring(0, valueStart).trimEnd()}$gap$value}"
    }
}
