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

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.chordpro.model.ChordProLine.Lyrics.Formatting
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_format_bold
import com.pandulapeter.campfire.presentation.resources.ic_format_italic
import com.pandulapeter.campfire.presentation.resources.ic_format_underlined
import com.pandulapeter.campfire.presentation.resources.song_editor_format_bold
import com.pandulapeter.campfire.presentation.resources.song_editor_format_italic
import com.pandulapeter.campfire.presentation.resources.song_editor_format_underline
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_annotation
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_chord
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_blue
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_green
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_orange
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_pink
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_purple
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_red
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_yellow
import com.pandulapeter.campfire.presentation.resources.song_editor_chord_color_magenta
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_chord_color
import com.pandulapeter.campfire.presentation.resources.song_details_tag_color_cyan
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_chord_shape
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_chorus_recall
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_named_section
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_text_color
import com.pandulapeter.campfire.presentation.resources.song_editor_section_bridge
import com.pandulapeter.campfire.presentation.resources.song_editor_section_chorus
import com.pandulapeter.campfire.presentation.resources.song_editor_section_intro
import com.pandulapeter.campfire.presentation.resources.song_editor_section_outro
import com.pandulapeter.campfire.presentation.resources.song_editor_section_pre_chorus
import com.pandulapeter.campfire.presentation.resources.song_editor_section_solo
import com.pandulapeter.campfire.presentation.resources.song_editor_section_verse
import com.pandulapeter.campfire.presentation.ui.chords.chordShapeInstruments
import com.pandulapeter.campfire.presentation.ui.instrument.model.chordInstrument
import com.pandulapeter.campfire.presentation.ui.instrument.model.instrumentLabel

/**
 * What goes into nearly every line of the song: what goes inside a line (chords, annotations, the definition of how
 * a chord is fingered, and the markup that sets words in bold, italic, or underlined, which Ctrl / Cmd + B, I, and U
 * toggle too), and every section the app has a name for, in the order a song tends to run through them (the chorus
 * recall right after the chorus it repeats), then Named section, which asks for a kind and a name of the section's own
 * ([NamedSectionSheet]).
 *
 * The Chord color and Text color menus sit with them too: they colour the chords (`{chordcolour}`) or the words
 * (`{textcolour}`) of what is selected, handing the reader's colour back after it.
 *
 * The Chord shape menu sits with the chords although it writes into the header: what it writes is how the chord at
 * the caret is played, which is what a player looks for next to the Chord button. The formatting buttons are icons,
 * the ones every text editor shares, since three words there would make the busiest row longer still.
 *
 * `{new_page}` and `{column_break}` would belong here and are deliberately missing, though the parser still reads
 * them without complaint: they belong to a renderer that paginates, and Campfire flows the sections into columns
 * itself at whatever size the window happens to be, so a break written by hand would decide nothing.
 *
 * A backing draft's [shortcuts] keep the chord and its shape alone (the backing's guitar strikes a `{define}`'s shape): a
 * draft has no words to annotate, colour, or format, and its sections are its grids.
 */
@Composable
internal fun contentInsertions(onNamedSection: () -> Unit, shortcuts: EditorShortcuts): List<List<EditorInsertion>> = if (shortcuts == EditorShortcuts.BACKING) {
    listOf(listOf(chordInsertion(), chordShapeInsertion()))
} else listOf(
    listOf(
        chordInsertion(),
        EditorInsertion(stringResource(Res.string.song_editor_insert_annotation), prefix = "[*", suffix = "]", isOwnLine = false),
        chordShapeInsertion(),
        EditorInsertion.menu(
            label = stringResource(Res.string.song_editor_insert_chord_color),
            choices = colorInsertions(directive = "chordcolour"),
        ),
        EditorInsertion.menu(
            label = stringResource(Res.string.song_editor_insert_text_color),
            choices = colorInsertions(directive = "textcolour"),
        ),
    ),
    listOf(
        EditorInsertion.formatting(stringResource(Res.string.song_editor_format_bold), Formatting.Style.BOLD, Res.drawable.ic_format_bold),
        EditorInsertion.formatting(stringResource(Res.string.song_editor_format_italic), Formatting.Style.ITALIC, Res.drawable.ic_format_italic),
        EditorInsertion.formatting(stringResource(Res.string.song_editor_format_underline), Formatting.Style.UNDERLINE, Res.drawable.ic_format_underlined),
    ),
    listOf(
        EditorInsertion.songSection(stringResource(Res.string.song_editor_section_intro), name = "intro"),
        EditorInsertion.songSection(stringResource(Res.string.song_editor_section_verse), name = "verse"),
        EditorInsertion.songSection(stringResource(Res.string.song_editor_section_pre_chorus), name = "pre-chorus"),
        EditorInsertion.songSection(stringResource(Res.string.song_editor_section_chorus), name = "chorus"),
        EditorInsertion.directive(stringResource(Res.string.song_editor_insert_chorus_recall), name = "chorus", hasValue = false),
        EditorInsertion.songSection(stringResource(Res.string.song_editor_section_bridge), name = "bridge"),
        EditorInsertion.songSection(stringResource(Res.string.song_editor_section_solo), name = "solo"),
        EditorInsertion.songSection(stringResource(Res.string.song_editor_section_outro), name = "outro"),
        EditorInsertion.action(stringResource(Res.string.song_editor_insert_named_section), action = onNamedSection),
    ),
)

@Composable
private fun chordInsertion() = EditorInsertion(stringResource(Res.string.song_editor_insert_chord), prefix = "[", suffix = "]", isOwnLine = false)

/** The Chord shape menu: a `{define}` of the chord at the caret, for the instrument picked. */
@Composable
private fun chordShapeInsertion() = EditorInsertion.menu(
    label = stringResource(Res.string.song_editor_insert_chord_shape),
    choices = chordShapeInstruments.mapNotNull { instrument ->
        instrument.chordInstrument?.let { EditorInsertion.chordShape(instrumentLabel(instrument), it) }
    },
)

/**
 * The colours the Chord color and Text color menus offer, as ChordPro names them for [directive]: the pure ones too, since
 * the reader moves each to a shade that reads on the theme.
 */
@Composable
private fun colorInsertions(directive: String) = listOf(
    Res.string.settings_user_interface_theme_color_red to "red",
    Res.string.settings_user_interface_theme_color_orange to "darkorange",
    Res.string.settings_user_interface_theme_color_yellow to "yellow",
    Res.string.settings_user_interface_theme_color_green to "green",
    Res.string.song_details_tag_color_cyan to "cyan",
    Res.string.settings_user_interface_theme_color_blue to "blue",
    Res.string.settings_user_interface_theme_color_purple to "purple",
    Res.string.song_editor_chord_color_magenta to "magenta",
    Res.string.settings_user_interface_theme_color_pink to "deeppink",
).map { (label, color) -> EditorInsertion.color(stringResource(label), directive = directive, color = color) }
