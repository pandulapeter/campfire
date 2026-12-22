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

import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_blue
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_green
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_orange
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_pink
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_purple
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_red
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_yellow
import com.pandulapeter.campfire.presentation.resources.song_details_tag_color_cyan
import com.pandulapeter.campfire.presentation.resources.song_editor_chord_color_magenta

/**
 * The nine colours a song's chords and words are given (`{chordcolour}`, `{textcolour}`), each with the name a player is
 * shown, as ChordPro names them: the pure ones too, since the reader moves each to a shade that reads on the theme. The
 * quick buttons' Chord color and Text color menus and the Visual pane's colour sheet offer the same nine.
 */
internal val CHORDPRO_COLOR_NAMES = listOf(
    Res.string.settings_user_interface_theme_color_red to "red",
    Res.string.settings_user_interface_theme_color_orange to "darkorange",
    Res.string.settings_user_interface_theme_color_yellow to "yellow",
    Res.string.settings_user_interface_theme_color_green to "green",
    Res.string.song_details_tag_color_cyan to "cyan",
    Res.string.settings_user_interface_theme_color_blue to "blue",
    Res.string.settings_user_interface_theme_color_purple to "purple",
    Res.string.song_editor_chord_color_magenta to "magenta",
    Res.string.settings_user_interface_theme_color_pink to "deeppink",
)
