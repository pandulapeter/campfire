/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProToolbar

import com.pandulapeter.campfire.chordpro.edit.ChordProSectionStarts
import com.pandulapeter.campfire.chordpro.model.ChordInstrument
import com.pandulapeter.campfire.chordpro.model.ChordProLine.Lyrics.Formatting
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.players.WritingFor
import org.jetbrains.compose.resources.DrawableResource

/**
 * One thing a toolbar button writes around the selection, or around the caret where there is none.
 *
 * @param isOwnLine True for everything in braces, since ChordPro only reads a directive as one when it is alone on
 *   its line; the two bracketed insertions belong inside a line of lyrics instead.
 * @param metadataName The kind of metadata this describes the song with, for the insertions that go into the header
 *   instead of to the caret, under the name `:libs:chordpro` knows it by. Null for everything that is part of the song.
 * @param emptyPrefix What is written in front of the caret in place of [prefix] where nothing is selected.
 * @param emptySuffix What is written after the caret in place of [suffix] where nothing is selected.
 * @param choices What a button that opens a menu offers, each written as an insertion of its own once it is picked;
 *   empty for a button that writes itself.
 * @param formatting The markup a Bold, Italic, or Underline button toggles around the selection (see
 *   `toggleFormatting`), in place of the two halves; null for every other button.
 * @param icon What the button shows in place of its [label], which then only names it for screen readers: the
 *   formatting buttons', whose icons every text editor shares and which would otherwise take a word each.
 * @param chordShapeInstrument The instrument a Chord shape menu entry writes a `{define}` for (see `insertChordShape`),
 *   in place of the two halves; null for every other entry.
 * @param imagePick What the Image button, which writes nothing at once, does instead: picks pictures, which arrive at the
 *   caret later (`EditorImageButton`). Null for every other button.
 * @param action What a button that writes nothing itself does instead (the Attach button, whose line arrives once the
 *   file picked is kept, and what is written into a grid); null for every button that writes.
 * @param wrapsEachLine True for a directive whose value is one line of text (a comment), which puts each selected line
 *   into a directive of its own, since ChordPro reads a directive from one line only.
 * @param isSongSection True for a part of the song (a verse, a chorus), which never goes inside another: with nothing
 *   selected it is written after the section the caret is in.
 * @param writingFor Who the editor writes for, which the Who it’s for menu (`EditorPlayersButton`) sets; null for every
 *   other button.
 * @param tabStaff The empty staff a Tab button writes for an instrument (null: the player's own), standard tuning, so
 *   that [writtenFor] can write the tab for the instrument the editor writes for; null for every other button.
 */
internal data class EditorInsertion(
    val label: String,
    val prefix: String,
    val suffix: String,
    val isOwnLine: Boolean,
    val metadataName: String? = null,
    val emptyPrefix: String = prefix,
    val emptySuffix: String = suffix,
    val choices: List<EditorInsertion> = emptyList(),
    val formatting: Formatting.Style? = null,
    val icon: DrawableResource? = null,
    val chordShapeInstrument: ChordInstrument? = null,
    val imagePick: EditorImagePick? = null,
    val action: (() -> Unit)? = null,
    val wrapsEachLine: Boolean = false,
    val isSongSection: Boolean = false,
    val writingFor: WritingFor? = null,
    val tabStaff: ((UserPreferences.Instrument?) -> List<String>)? = null,
) {

    /** Whether it writes a directive that is complete as it is (`{chorus}`), which goes around nothing. */
    val isWholeLine get() = isOwnLine && prefix.isNotEmpty() && suffix.isEmpty()

    companion object {

        /** Markup around the selection, inside a line of lyrics or a comment, taken off again where it is there. */
        fun formatting(label: String, style: Formatting.Style, icon: DrawableResource) = EditorInsertion(
            label = label,
            prefix = "",
            suffix = "",
            isOwnLine = false,
            formatting = style,
            icon = icon,
        )

        /** A `{define}` for the chord at the caret, on [instrument], written into the header. */
        fun chordShape(label: String, instrument: ChordInstrument) = EditorInsertion(
            label = label,
            prefix = "",
            suffix = "",
            isOwnLine = true,
            chordShapeInstrument = instrument,
        )

        /** The Image button, which writes nothing itself but picks pictures with [imagePick], also on Ctrl / Cmd + Shift + I. */
        fun image(label: String, imagePick: EditorImagePick) = EditorInsertion(
            label = label,
            prefix = "",
            suffix = "",
            isOwnLine = true,
            imagePick = imagePick,
        )

        /** The Who it’s for menu, setting who the editor writes for ([writingFor]). */
        fun players(label: String, writingFor: WritingFor) = EditorInsertion(
            label = label,
            prefix = "",
            suffix = "",
            isOwnLine = true,
            writingFor = writingFor,
        )

        /** A button that writes nothing itself and does [action] instead. */
        fun action(label: String, action: () -> Unit) = EditorInsertion(
            label = label,
            prefix = "",
            suffix = "",
            isOwnLine = true,
            action = action,
        )

        /** A button that writes nothing itself and asks which of [choices] to write instead. */
        fun menu(label: String, choices: List<EditorInsertion>) = EditorInsertion(
            label = label,
            prefix = "",
            suffix = "",
            isOwnLine = true,
            choices = choices,
        )

        /**
         * A `{start_of_tab}` … `{end_of_tab}` environment for any instrument around what is selected, or around an empty
         * staff with the caret after the name of its top string where nothing is: the player's own instrument's
         * ([staffFor] given null). [writtenFor] writes it for one instrument.
         */
        fun tab(label: String, staffFor: (UserPreferences.Instrument?) -> List<String>) = tab(label, selector = null, staff = staffFor(null)).copy(tabStaff = staffFor)

        /**
         * A `{start_of_tab}` … `{end_of_tab}` environment around what is selected, or around an empty [staff] with the
         * caret after the name of its top string where nothing is.
         *
         * @param selector The instrument the tab is for, written after its opening directive's name
         *   (`{start_of_tab-guitar}`), or null for one for every instrument. The closing directive carries none, as
         *   ChordPro writes it.
         */
        fun tab(label: String, selector: String?, staff: List<String>): EditorInsertion {
            val section = section(label, name = TAB)
            val prefix = if (selector == null) section.prefix else "{start_of_$TAB-$selector}\n"
            val firstLine = staff.firstOrNull().orEmpty()
            val caret = firstLine.indexOf('|') + 1
            return section.copy(
                prefix = prefix,
                emptyPrefix = prefix + firstLine.take(caret),
                emptySuffix = (listOf(firstLine.drop(caret)) + staff.drop(1)).joinToString("\n") + section.suffix,
            )
        }

        /**
         * An `abc` block around what is selected, most likely a pasted tune carrying its own `X:`, or around the
         * [header] a tune needs to be drawn (`sheetMusicHeader`) with the caret on an empty line below it where nothing
         * is, for any instrument ([writtenFor] writes it for one).
         */
        fun sheetMusic(label: String, header: List<String>): EditorInsertion {
            val section = section(label, name = ABC)
            return section.copy(emptyPrefix = section.prefix + header.joinToString("\n") + "\n")
        }

        /** A `{start_of_x}` … `{end_of_x}` environment around what is selected, which becomes its first lines. */
        fun section(label: String, name: String) = EditorInsertion(
            label = label,
            prefix = "{start_of_$name}\n",
            suffix = "\n{end_of_$name}",
            isOwnLine = true,
        )

        /**
         * A [section] that is a part of the song rather than a way of writing lines down.
         *
         * @param sectionLabel The section's own name (`{start_of_verse: label="Verse 2, quiet"}`), or null for none, which
         *   the reader heads with its kind's name.
         */
        fun songSection(label: String, name: String, sectionLabel: String? = null): EditorInsertion {
            val prefix = ChordProSectionStarts.startOf(name, sectionLabel) + "\n"
            return section(label = label, name = name).copy(prefix = prefix, emptyPrefix = prefix, isSongSection = true)
        }

        /**
         * A colour [directive] (`chordcolour`, `textcolour`) naming [color] (a ChordPro colour name) before what is
         * selected and one with no value, which gives back the reader's colour, after it; with nothing selected, around
         * an empty line for the caret.
         */
        fun color(label: String, directive: String, color: String) = EditorInsertion(
            label = label,
            prefix = "{$directive: $color}\n",
            suffix = "\n{$directive}",
            isOwnLine = true,
        )

        /**
         * @param hasValue False for the directives that are a word on their own (`{chorus}`), which leave nothing
         *   to type after them and so have no closing half to put the caret in front of.
         */
        fun directive(label: String, name: String, hasValue: Boolean = true) = EditorInsertion(
            label = label,
            prefix = if (hasValue) "{$name: " else "{$name}",
            suffix = if (hasValue) "}" else "",
            isOwnLine = true,
        )

        /** A comment directive ([name] being `comment`, `comment_italic`, or `comment_box`), one per selected line. */
        fun comment(label: String, name: String) = directive(label = label, name = name).copy(wrapsEachLine = true)

        /** A directive that says what the song *is*, and so belongs in its header rather than at the caret. */
        fun metadata(label: String, name: String) = EditorInsertion(
            label = label,
            prefix = "{$name: ",
            suffix = "}",
            isOwnLine = true,
            metadataName = name,
        )

        /**
         * A custom metadata item, which is how ChordPro carries what it has no directive of its own for — the
         * language of a song, its cover and its links being the three Campfire reads, see `ChordProMetaItems.language`,
         * `ChordProMetaItems.cover` and `ChordProMetaItems.link`. Part of the header like every other [metadata] item, whatever it is spelled as.
         */
        fun meta(label: String, key: String) = EditorInsertion(
            label = label,
            prefix = "{meta: $key ",
            suffix = "}",
            isOwnLine = true,
            metadataName = key,
        )
    }
}

private const val TAB = "tab"
private const val ABC = "abc"
