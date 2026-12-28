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

import com.pandulapeter.campfire.presentation.ui.songView.TunePlaces
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SongLyricsInputs

/**
 * What a page of the audience screen is made from: [shown] of the [sections] the performer's page of a song is laid out
 * from, and the [inputs] that song was built with, for the chords a performer reading without them does not have.
 *
 * @param inputs Null for a song whose text could not be read, of which there is only the title.
 * @param playedSection The index in [sections] of the one a backing plays, null while none is heard or none is to stand out.
 * @param tunes Where the performer's page draws the staff systems of each ABC tune (`SongRows.tunes`).
 * @param tabLines Which lines of a tab's run each slot of it draws some of on that page
 *   (`SongRows.tabLinesAt`), of the runs of which only a part is on it, none where the chords are not shown.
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
    val playedSection: Int? = null,
    val tunes: Map<String, TunePlaces> = emptyMap(),
    val tabLines: Map<String, List<Set<Int>>> = emptyMap(),
)
