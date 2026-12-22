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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.ChordProTempo
import com.pandulapeter.campfire.chordpro.edit.LyricMarkLines
import com.pandulapeter.campfire.chordpro.ChordProTime
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent.Change.Setting
import com.pandulapeter.campfire.chordpro.syntax.ChordProColors
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.chordpro.syntax.ChordProHeaderLayout
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/**
 * The changes among a song's lines ([SongBlockContent.Change]: a tempo, a time signature, a key change, a key, or a
 * colour from there on) read, written, and added, as the editor's Visual pane does: a change named by its written lines.
 * Every other line is kept; an edit naming no such change, block, or line gives null.
 */
public object ChordProBlockChanges {

    /** The change the directive [name] (lowercase, as read) saying [value] is on the written lines [line] to [lastLine], or null where it is none or its value cannot be read. */
    internal fun changeOf(name: String, value: String?, raw: String, line: Int, lastLine: Int): SongBlockContent.Change? {
        val setting = settingOf(name) ?: return null
        val written = value.orEmpty().trim()
        if (!isReadable(setting, written)) return null
        return SongBlockContent.Change(setting, written, line, lastLine, ChordProConditionals.selectorOn(raw))
    }

    /**
     * [text] with the change [change] setting [value] instead (empty for a colour's end), on one line in its own directive
     * as written (its selector too) and indent. Null where its first written line is no such change, or [value] is one the
     * change cannot take.
     */
    public fun withChangeWritten(text: String, change: SongBlockContent.Change, value: String): String? {
        val written = ChordProLines.splitLines(text)
        if (change.lastLine !in written.indices || change.line > change.lastLine) return null
        val name = nameOf(written[change.line])?.takeIf { settingOf(it.lowercase().replace("color", "colour")) == change.setting } ?: return null
        val trimmed = value.filterNot { it == '{' || it == '}' || it == '\n' || it == '\r' }.trim()
        if (!isReadable(change.setting, trimmed)) return null
        val indent = written[change.line].takeWhile { it == ' ' || it == '\t' }
        val line = if (trimmed.isEmpty()) "$indent{$name}" else "$indent{$name: $trimmed}"
        return ChordProLines.joinLines(written.subList(0, change.line) + line + written.subList(change.lastLine + 1, written.size), text)
    }

    /**
     * [text] with a change of [setting] (a tempo, a time signature, or a key change, as the Shortcuts write them) right
     * after the line [after] of the block [block], in a lyric section ([SongBlock.isLyricSection], no recall): the tempo
     * or time signature in force there, else [songValue], for a player to step from; a key change a semitone up from the
     * one in force. Its written line is in [SongBlockEdit.lines]. Null where there is no such line, or [setting] is one
     * the pane adds none of.
     */
    public fun withChangeAdded(text: String, block: Int, after: Int, setting: Setting, songValue: String): SongBlockEdit? {
        val target = ChordProSongBlocks.blocksOf(text).getOrNull(block)?.takeIf { it.isLyricSection && it.recall == null } ?: return null
        val at = (target.lines.getOrNull(after) ?: return null).lastLine + 1
        val added = addedLineOf(text, at, setting, songValue) ?: return null
        val written = ChordProLines.splitLines(text)
        return SongBlockEdit(ChordProLines.joinLines(ChordProLines.inserted(written, at, listOf(added)), text), lines = listOf(at))
    }

    /**
     * [text] with a change of [setting] (a tempo, a time signature, or a key change) between the block [block] and the one
     * before it, holding from there on: a line right before the block, at the value [withChangeAdded] starts one from, or
     * the one already standing there, the text then as it was. Its written line is in [SongBlockEdit.lines]. Null for the
     * block opening the body, whose values are the header's, and where [setting] is one the pane adds none of.
     */
    public fun withChangeBefore(text: String, block: Int, setting: Setting, songValue: String): SongBlockEdit? {
        val target = ChordProSongBlocks.blocksOf(text).getOrNull(block) ?: return null
        val written = ChordProLines.splitLines(text)
        if (ChordProHeaderLayout.bodyStartIndex(written) >= target.firstLine) return null
        val own = ChordProLineScanner.read(text).filter { it.index in target.leadLine until target.firstLine }.mapNotNull(::changeOn).lastOrNull { it.setting == setting && it.selector == null }
        if (own != null) return SongBlockEdit(text, lines = listOf(own.line))
        val added = addedLineOf(text, at = target.firstLine, setting, songValue) ?: return null
        return SongBlockEdit(ChordProLines.joinLines(written.subList(0, target.firstLine) + added + written.subList(target.firstLine, written.size), text), lines = listOf(target.firstLine))
    }

    /** The change whose first written line is [line], a `{tempo}` or `{time}` before a block included, or null where there is none. */
    public fun changeAt(text: String, line: Int): SongBlockContent.Change? = ChordProLineScanner.read(text).firstOrNull { it.index == line }?.let(::changeOn)

    private fun changeOn(line: ChordProLineScanner.ScannedLine): SongBlockContent.Change? {
        if (line.isSourceComment || line.isDelegated) return null
        val directive = line.directive ?: return null
        return changeOf(directive.name, directive.value, line.raw, line.index, line.index + line.writtenLines.size - 1)
    }

    /** The line a change of [setting] added at the written line [at] is, or null where [setting] is one the pane adds none of. */
    private fun addedLineOf(text: String, at: Int, setting: Setting, songValue: String): String? {
        val inForce = valueInForce(text, before = at, setting)
        return when (setting) {
            Setting.TEMPO -> "{${ChordProVocabulary.TEMPO}: ${inForce ?: songValue}}"
            Setting.TIME -> "{${ChordProVocabulary.TIME}: ${inForce ?: songValue}}"
            Setting.KEY_CHANGE -> "{${ChordProVocabulary.TRANSPOSE}: ${semitonesValueOf((inForce?.let(::semitonesOf) ?: 0) + 1)}}"
            else -> null
        }
    }

    /**
     * [text] with the written lines [lines] in the colour [color] (a ChordPro colour name) of [setting] (a text or chord
     * colour), as the Shortcuts' Text color and Chord color write it around a selection: the directive naming it on a line
     * before them, and after them one giving back the colour in force before them, so that the lines after keep theirs (a
     * bare one, the reader's colour, where the song set none). Where the lines already stand right between two directives
     * of [setting], the first is written [color] instead. Its edit's [SongBlockEdit.lines] holds the index of the first of
     * [lines] where it now stands. Null where there are no such lines, or [setting] is no colour.
     */
    public fun withLinesColored(text: String, lines: IntRange, setting: Setting, color: String): SongBlockEdit? {
        val name = when (setting) {
            Setting.TEXT_COLOR -> ChordProVocabulary.TEXT_COLOUR
            Setting.CHORD_COLOR -> ChordProVocabulary.CHORD_COLOUR
            else -> return null
        }
        val written = ChordProLines.splitLines(text)
        if (lines.isEmpty() || lines.first < 0 || lines.last > written.lastIndex) return null
        // The strokes drawn on the first line stay right above it, inside the colour with it.
        val first = LyricMarkLines.startOf(written, lines.first)
        val before = written.getOrNull(first - 1)
        val after = written.getOrNull(lines.last + 1)
        val isWrapped = before != null && after != null && setting == nameOf(before)?.let(::settingOfWritten) &&
            setting == nameOf(after)?.let(::settingOfWritten)
        if (isWrapped) {
            val change = SongBlockContent.Change(setting, "", first - 1, first - 1)
            return withChangeWritten(text, change, color)?.let { SongBlockEdit(it, lines = listOf(lines.first)) }
        }
        val end = valueInForce(text, before = lines.first, setting).let { if (it.isNullOrEmpty()) "{$name}" else "{$name: $it}" }
        val closed = ChordProLines.inserted(written, lines.last + 1, listOf(end))
        val colored = closed.subList(0, first) + "{$name: $color}" + closed.subList(first, closed.size)
        return SongBlockEdit(ChordProLines.joinLines(colored, text), lines = listOf(lines.first + 1))
    }

    /**
     * [text] without the change [change], and, for a colour, without the end that only closes it: the next directive of
     * its setting, where that gives back the very colour in force before [change] (a bare one where none was), so that
     * every line after it stays as it is drawn. Any other next one (another colour, or an end that now closes a colour
     * around this one) stays. One for an instrument (its selector) is no part of what the others read, so it is taken out
     * alone, and passed over on the way to the end. Null where the line of [change] is no such change.
     */
    public fun withChangeRemoved(text: String, change: SongBlockContent.Change): String? {
        val scanned = ChordProLineScanner.read(text).toList()
        if (scanned.firstOrNull { it.index == change.line }?.directive?.name?.let(::settingOf) != change.setting) return null
        val withoutEnd = endClosing(text, scanned, change)?.let { ChordProBlockItems.withItemRemoved(text, it) } ?: text
        return ChordProBlockItems.withItemRemoved(withoutEnd, change.line..change.lastLine)
    }

    /** The written lines of the directive that only ends the colour [change] starts ([withChangeRemoved]), or null where there is none. */
    private fun endClosing(text: String, scanned: List<ChordProLineScanner.ScannedLine>, change: SongBlockContent.Change): IntRange? {
        val isColor = change.setting == Setting.TEXT_COLOR || change.setting == Setting.CHORD_COLOR
        if (!isColor || change.value.isEmpty() || change.selector != null) return null
        val next = scanned.firstOrNull { it.index > change.lastLine && !it.isSourceComment && !it.isDelegated && SETTINGS[it.directive?.name] == change.setting } ?: return null
        val value = next.directive?.value?.trim()?.takeIf { isReadable(change.setting, it) }.orEmpty()
        if (value != valueInForce(text, before = change.line, change.setting).orEmpty()) return null
        return next.index until next.index + next.writtenLines.size
    }

    /** What the directive written as [name] sets (any case, either spelling of colour, a selector aside), or null. */
    private fun settingOfWritten(name: String) = settingOf(name.lowercase().replace("color", "colour"))

    /** The semitones a key change's [value] moves the chords by (`+2`, `-3`), or null where it names none. */
    public fun semitonesOf(value: String): Int? = value.trim().toIntOrNull()

    /** How a key change by [semitones] is written: signed, `+2` or `-3`, `0` for none. */
    public fun semitonesValueOf(semitones: Int): String = if (semitones > 0) "+$semitones" else semitones.toString()

    /** The key [key] moved by [semitones] as the transposer moves a `{key}`, or [key] itself where it reads none. */
    public fun keyStepped(key: String, semitones: Int): String {
        val line = "{${ChordProVocabulary.KEY}: $key}"
        val moved = ChordProTransposer.transposeText(line, semitones)
        return moved.substringAfter(':').substringBeforeLast('}').trim().ifEmpty { key }
    }

    private fun isReadable(setting: Setting, value: String) = when (setting) {
        Setting.TEMPO -> ChordProTempo.parse(value) != null
        Setting.TIME -> ChordProTime.parse(value) != null
        Setting.KEY_CHANGE -> semitonesOf(value) != null
        Setting.KEY -> ChordProTransposer.isKey(value)
        Setting.TEXT_COLOR, Setting.CHORD_COLOR -> value.isEmpty() || ChordProColors.parse(value) != null
    }

    /**
     * The value of the last readable directive of [setting] written before the line [before], or null where none is. A
     * colour's directive naming none, or one no reader can read, counts as the empty value: it gives back the reader's
     * colour, ending the one before it, and a key change naming none gives back the one before the last, as the parser reads
     * it.
     */
    private fun valueInForce(text: String, before: Int, setting: Setting): String? {
        var value: String? = null
        val restorable = ArrayDeque<String?>()
        for (line in ChordProLineScanner.read(text)) {
            if (line.index >= before) break
            if (line.isSourceComment || line.isDelegated) continue
            val directive = line.directive ?: continue
            if (SETTINGS[directive.name] != setting) continue
            val written = directive.value?.trim().orEmpty()
            if (setting == Setting.KEY_CHANGE) {
                // Read as the parser reads it, a value spelled with a suffix (`3f`) too, so that both give back the same one.
                if (written.isEmpty()) {
                    value = restorable.removeLastOrNull()
                } else {
                    val semitones = ChordProParser.transposeSemitones(written) ?: continue
                    restorable += value
                    value = semitonesValueOf(semitones)
                }
                continue
            }
            val read = written.takeIf { isReadable(setting, it) }
            if (read != null) value = read else if (setting == Setting.TEXT_COLOR || setting == Setting.CHORD_COLOR) value = ""
        }
        return value
    }

    /** What the lowercase directive [name] sets, a selector (`tempo-guitar`) aside, or null where it is no change. */
    private fun settingOf(name: String) = SETTINGS[ChordProConditionals.conditionalBaseOf(name) ?: name]

    /** The name of the directive [line] holds, as written (its selector too); null where it holds none. */
    private fun nameOf(line: String): String? {
        val trimmed = line.trim()
        if (!trimmed.startsWith('{') || !trimmed.endsWith('}')) return null
        return trimmed.drop(1).trimStart().takeWhile { it != ':' && it != '}' && !it.isWhitespace() }.takeIf { it.isNotEmpty() }
    }

    private val SETTINGS = mapOf(
        ChordProVocabulary.TEMPO to Setting.TEMPO,
        ChordProVocabulary.TIME to Setting.TIME,
        ChordProVocabulary.TRANSPOSE to Setting.KEY_CHANGE,
        ChordProVocabulary.KEY to Setting.KEY,
        ChordProVocabulary.TEXT_COLOUR to Setting.TEXT_COLOR,
        ChordProVocabulary.CHORD_COLOUR to Setting.CHORD_COLOR,
    )
}
