/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.playing

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.domain.api.preferences.UpdateUserPreferencesUseCase
import com.pandulapeter.campfire.presentation.ui.state.SongNames
import com.pandulapeter.campfire.presentation.ui.state.setlistsSpeltAsLibrary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first

/**
 * Where the overrides are kept: a song's opened from a setlist in that setlist's entry, one's opened from the library in the
 * preferences, and a followed song's in its link's own record there.
 *
 * @param setlists Every setlist as the screens have it, the followed ones among them.
 * @param songsByFileName The library and the followed songs by file name.
 * @param storedPreferences The preferences as they were last changed, which the screens' own copy is a few hops behind.
 * @param storedSetlists The library's setlists in the same way.
 * @param updateSetlist A setlist changed as one step (`UpdateSetlistUseCase`), archived or not: an archived one is changed
 *   only by [PlayingOverrides.saveIntoSong], which keeps it playing as it did, never by a stepper.
 */
class OverrideStores(
    private val setlists: StateFlow<List<Setlist>>,
    private val songsByFileName: StateFlow<Map<String, Song>>,
    private val storedPreferences: Flow<DataState<UserPreferences>>,
    private val storedSetlists: Flow<DataState<List<Setlist>>>,
    private val updateUserPreferences: UpdateUserPreferencesUseCase,
    private val updateSetlist: suspend (fileName: String, transform: (Setlist) -> Setlist) -> Setlist?,
) {

    /** Every transposition as it is stored at this moment, read where [writeTransposition] writes it. */
    internal suspend fun transpositions(): Transpositions {
        val songs = songsByFileName.value
        val shown = setlists.value
        val stored = storedSetlists.first().data?.let { own ->
            setlistsSpeltAsLibrary(setlists = own, names = SongNames(songs.values.toList())) + shown.filter { FollowedName.isFollowed(it.fileName) }
        }
        return Transpositions(
            storedOverridesOf(kind = PlayingOverrideKind.TRANSPOSITION, preferences = storedPreferences.first().data, setlists = stored ?: shown, songs = songs),
        )
    }

    /**
     * Applies [change] to the transposition [place]'s store holds when the write runs and answers whether it was written:
     * false where the setlist is gone, no longer holds the song, or is archived and not [isArchiveChanged].
     */
    internal suspend fun writeTransposition(place: SongPlace, isArchiveChanged: Boolean = false, change: (Int) -> Int): Boolean {
        val setlistFileName = place.setlistFileName
        val songFileName = place.songFileName
        FollowedName.parse(songFileName)?.let { name ->
            return writeFollowed(kind = PlayingOverrideKind.TRANSPOSITION, name = name, place = place) { semitones -> wrapTransposition(change(semitones ?: 0)).takeIf { it != 0 } }
        }
        return if (setlistFileName == null) {
            updateUserPreferences { preferences ->
                val transposition = wrapTransposition(change(preferences.transpositions[songFileName] ?: 0))
                preferences.copy(
                    transpositions = if (transposition == 0) {
                        preferences.transpositions - songFileName
                    } else {
                        preferences.transpositions + (songFileName to transposition)
                    }
                )
            }
            true
        } else {
            var hasEntry = false
            updateSetlist(setlistFileName) { setlist ->
                if (setlist.isArchived && !isArchiveChanged) {
                    setlist
                } else {
                    setlist.withEntry(songFileName) { it.copy(transposition = wrapTransposition(change(it.transposition))) }.also { hasEntry = it != null } ?: setlist
                }
            } != null && hasEntry
        }
    }

    /**
     * Writes [value] as the override of [kind] at [place], null removing it, and answers whether it was written and is
     * expected to come back from the store.
     */
    internal suspend fun write(kind: PlayingOverrideKind, place: SongPlace, value: Int?): Boolean {
        val setlistFileName = place.setlistFileName
        FollowedName.parse(place.songFileName)?.let { name -> return writeFollowed(kind = kind, name = name, place = place) { value } }
        return if (setlistFileName == null) {
            updateUserPreferences { preferences ->
                val overrides = kind.of(preferences)
                kind.with(preferences, if (value == null) overrides - place.songFileName else overrides + (place.songFileName to value))
            }
            true
        } else {
            // A song a sync run took out of the setlist while its screen stayed open has no entry to hold the value,
            // and nothing would ever settle it. A reset has nothing left to clear there, so that one still counts.
            var hasEntry = false
            updateSetlist(setlistFileName) { setlist ->
                if (setlist.isArchived) setlist else setlist.withEntry(place.songFileName) { kind.with(it, value) }.also { hasEntry = it != null } ?: setlist
            }?.takeUnless { it.isArchived } != null && (hasEntry || value == null)
        }
    }

    /** An override of the followed song [name] changed in its link's own record, false where the link no longer brings it. */
    private suspend fun writeFollowed(kind: PlayingOverrideKind, name: FollowedName, place: SongPlace, change: (Int?) -> Int?): Boolean {
        val entry = place.setlistFileName?.let { setlistFileName ->
            setlists.value.firstOrNull { it.fileName == setlistFileName }?.entryOf(place.songFileName) ?: return false
        }
        val song = songsByFileName.value[place.songFileName]
        var isWritten = false
        updateUserPreferences { preferences ->
            val changed = preferences.withFollowedOverride(kind = kind, name = name, song = song, entry = entry, change = change)
            isWritten = changed != null
            changed ?: preferences
        }
        return isWritten
    }
}
