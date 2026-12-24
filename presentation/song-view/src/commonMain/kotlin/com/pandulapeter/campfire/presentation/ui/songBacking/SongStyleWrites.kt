/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songBacking

import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.presentation.ui.backing.SongStyleWriter

/**
 * Where the sheets of a song's styles ([SongStyleSheets]) read and write the song: the song editor's field, one undo
 * step each (`EditorStyleWrites`).
 */
interface SongStyleWrites : SongStyleWriter {

    /** The text of the song [fileName] the style sheet opens on, or null where it cannot be read. */
    fun textOf(fileName: String): String?

    /** Names [styleName] (null for the song's, or a lyric section's grid's) as the style of the section [pick] names. */
    fun pick(pick: SongStylePick, styleName: String?)

    /** Plays the tabs [environments] of the song [fileName] at their places in the song, or not ([isPlayed]). */
    fun playTabs(fileName: String, environments: List<Int>, isPlayed: Boolean)

    /** Plays the melody of the ABC tune [tune] (`PlayableTune.environment`) of the song [fileName] on [instrument]. */
    fun playTuneOn(fileName: String, tune: Int, instrument: BackingInstrument)

    /** Makes [styleName], one the song [fileName] holds, the song's own style, the one it had staying in the song. */
    fun pickSongs(fileName: String, styleName: String)
}
