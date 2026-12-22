/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.songs

interface RestoreSongUseCase {

    /**
     * Undoes a deletion made since the app started: the file, with its pictures and attachments, its place in each
     * setlist that held it, and what the preferences kept for it. Throws where the file could not be written, with nothing
     * else touched.
     *
     * To the library it is a new file, so nothing that happened since is lost: a setlist changed meanwhile only gains the
     * song, next to the songs it stood by; a file that took its name meanwhile keeps it, the song coming back under a
     * numbered one; and a sync run that carried the deletion to other devices carries the song to them again. A shared
     * link ended with the deletion and stays ended, since a deleted copy's address never returns.
     *
     * @return False where a setlist is gone or renamed since, or something could not be put back: the song is there without it.
     */
    suspend operator fun invoke(song: DeletedSong): Boolean
}
