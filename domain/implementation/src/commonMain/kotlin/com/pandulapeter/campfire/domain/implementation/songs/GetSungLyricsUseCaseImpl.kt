/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.songs

import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.chordpro.text.ChordProSungLines
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.preferences.selectors
import com.pandulapeter.campfire.data.repository.api.FollowedRepository
import com.pandulapeter.campfire.data.repository.api.SongContentRepository
import com.pandulapeter.campfire.domain.api.songs.GetSungLyricsUseCase
import com.pandulapeter.campfire.domain.api.songs.SungLyrics
import kotlinx.coroutines.flow.flow
import org.koin.core.annotation.Factory

@Factory
internal class GetSungLyricsUseCaseImpl(
    private val songContentRepository: SongContentRepository,
    private val followedRepository: FollowedRepository,
) : GetSungLyricsUseCase {

    /** Read a batch at a time, which on the web is one call into the browser, so that the texts are never all held at once. */
    override fun invoke(fileNames: List<String>, instrument: UserPreferences.Instrument) = flow {
        val (followed, ofLibrary) = fileNames.partition { FollowedName.parse(it) != null }
        ofLibrary.chunked(BATCH_SIZE).forEach { batch ->
            songContentRepository.loadSongContents(batch).forEach { emit(sungLyricsOf(fileName = it.fileName, text = it.text, instrument = instrument)) }
        }
        followed.forEach { fileName ->
            FollowedName.parse(fileName)?.let { followedRepository.loadSongText(it) }
                ?.let { text -> emit(sungLyricsOf(fileName = fileName, text = text, instrument = instrument)) }
        }
    }

    private fun sungLyricsOf(fileName: String, text: String, instrument: UserPreferences.Instrument) =
        SungLyrics(fileName = fileName, lines = ChordProSungLines.of(ChordProConditionals.resolved(text, instrument.selectors)))

    private companion object {
        const val BATCH_SIZE = 64
    }
}
