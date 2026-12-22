/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.audience

import kotlinx.serialization.Serializable

/** What the audience screen shows of the song. A blackout is none of these, since it ends in the mode it began in. */
@Serializable
enum class AudienceMode {

    /** The words alone, for whoever sings along. */
    LYRICS,

    /** The words with the chords as they sound, for the band. */
    LYRICS_AND_CHORDS,
}
