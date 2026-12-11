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

import com.pandulapeter.campfire.presentation.ui.backing.SongGrooveWriter

/**
 * Where the sheets of a song's grooves ([SongGrooveSheets]) read and write the song: song details' writes its file, the
 * song editor's its field, one undo step, so that a groove picked or edited is the same sheets' work on either screen.
 */
interface SongGrooveWrites : SongGrooveWriter {

    /** The text of the song [fileName] the groove sheet opens on, or null where it cannot be read. */
    fun textOf(fileName: String): String?

    /** Names [groove] (null for the song's, or a lyric section's grid's) as the groove of the section [pick] names. */
    fun pick(pick: SongGroovePick, groove: String?)

    /** Makes [groove], one the song [fileName] holds, the song's own groove: a song on the automatic style given one. */
    fun pickSongs(fileName: String, groove: String)
}
