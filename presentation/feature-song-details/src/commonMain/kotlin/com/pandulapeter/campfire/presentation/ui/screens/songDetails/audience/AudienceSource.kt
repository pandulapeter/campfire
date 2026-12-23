/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.audience

import com.pandulapeter.campfire.presentation.ui.audience.AudienceView
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SongLyricsInputs

/**
 * What a page of the audience screen is made from: [shown] of the [sections] the performer's page of a song is laid out
 * from, and the [inputs] that song was built with, for the chords a performer reading without them does not have.
 *
 * @param inputs Null for a song whose text could not be read, of which there is only the title.
 * @param song Everything of the [sections] the performer's page can show, empty where a [page][AudienceView.PAGE] is asked for.
 * @param place Where the song is, null where a page is asked for or nothing tells.
 * @param isFirstPage Whether the song's first line is on the page, which the title is then shown over.
 */
internal data class AudienceSource(
    val title: String,
    val artist: String,
    val inputs: SongLyricsInputs?,
    val sections: List<RenderSection>,
    val shown: List<ShownItems>,
    val isRightToLeft: Boolean,
    val isFirstPage: Boolean,
    val view: AudienceView = AudienceView.PAGE,
    val song: List<ShownItems> = emptyList(),
    val place: SongPlace? = null,
)
