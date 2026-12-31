/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * A song of a song details screen picked by its name, which the screen turns to: asked for by what is drawn over it (the
 * sheet of the setlist's songs), which knows nothing of its pager, and kept until the screen has turned, an activity
 * Android creates again meanwhile included.
 */
class SetlistJump {

    /** The song [songFileName] of the details screen [songDetailsId]. One object per press, so that two for one song are told apart. */
    class Request(val songDetailsId: String, val songFileName: String)

    var request by mutableStateOf<Request?>(null)
        private set

    fun turnTo(destination: CampfireDestination.SongDetails, songFileName: String) {
        println("Setlist songs: a song picked")
        request = Request(songDetailsId = destination.id, songFileName = songFileName)
    }

    /** The screen has turned to [answered], or the song is no longer there: a later request is left standing. */
    fun onAnswered(answered: Request) {
        if (request === answered) request = null
    }
}
