/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.metronome

import com.pandulapeter.campfire.data.model.preferences.UserPreferences

/**
 * The media controls' picture last known ([rememberMediaArtwork]), with the cover address and the logo color it is for,
 * kept beside the click rather than in a composition: an activity recreated while a click plays (the system's dark mode or
 * language switched) hands the platform the picture it already shows, rather than none until it is read again, which
 * would take it off the media controls for a moment and have it decoded again. Read and written on the main thread only.
 */
class MediaArtworkMemory {

    private var last: Triple<String?, UserPreferences.ThemeColor, ByteArray>? = null

    /** The picture last kept for [coverArtUrl] in [logoColor], null where the last one was for anything else. */
    fun recall(coverArtUrl: String?, logoColor: UserPreferences.ThemeColor) =
        last?.takeIf { (url, color) -> url == coverArtUrl && color == logoColor }?.third

    fun keep(coverArtUrl: String?, logoColor: UserPreferences.ThemeColor, artwork: ByteArray) {
        last = Triple(coverArtUrl, logoColor, artwork)
    }
}
