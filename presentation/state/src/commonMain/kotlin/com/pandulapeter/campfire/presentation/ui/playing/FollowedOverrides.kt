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

import com.pandulapeter.campfire.data.model.follow.FollowedLink
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.follow.FollowedOverride
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.preferences.withFollowedSettings
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song

/** The overrides of one kind as the preferences, the setlists, and the followed links hold them. */
internal fun storedOverridesOf(
    kind: PlayingOverrideKind,
    preferences: UserPreferences?,
    setlists: List<Setlist>,
    songs: Map<String, Song>,
): SongOverrides<Int> = preferences?.followedLinks.orEmpty()
    .fold(SongOverrides.of(library = preferences?.let(kind::of).orEmpty(), setlists = setlists, read = kind::of)) { overrides, link ->
        overrides.withFollowed(kind = kind, link = link, setlists = setlists, songs = songs)
    }

/** These overrides with the reader's own for the songs of [link] over the sender's, but for one set over what the sender has changed since. */
private fun SongOverrides<Int>.withFollowed(kind: PlayingOverrideKind, link: FollowedLink, setlists: List<Setlist>, songs: Map<String, Song>): SongOverrides<Int> {
    if (link.songSettings.isEmpty()) return this
    val setlist = setlists.firstOrNull { FollowedName.parse(it.fileName)?.key == link.key }
    return link.songSettings.entries.fold(this) { overrides, (fileName, settings) ->
        val songFileName = FollowedName(key = link.key, fileName = fileName).toString()
        val song = songs[songFileName]
        val entry = setlist?.entryOf(songFileName)
        val alone = kind.of(settings.alone)?.takeIf { it.over == kind.sentBy(song, entry = null) }
        val inSetlist = kind.of(settings.inSetlist)?.takeIf { entry != null && it.over == kind.sentBy(song, entry) }
        overrides
            .let { if (alone == null) it else it.with(SongPlace(songFileName = songFileName, setlistFileName = null), alone.value) }
            .let { if (inSetlist == null) it else it.with(SongPlace(songFileName = songFileName, setlistFileName = setlist?.fileName), inSetlist.value) }
    }
}

/**
 * These preferences with [change] made to the reader's own override of the followed song [name], in [entry] of its link's
 * setlist or, for null, by itself. [change] is handed what plays there now, and an answer the sender's copy gives anyway is
 * kept as none. Null where the link is no longer followed.
 */
internal fun UserPreferences.withFollowedOverride(
    kind: PlayingOverrideKind,
    name: FollowedName,
    song: Song?,
    entry: Setlist.Entry?,
    change: (Int?) -> Int?,
): UserPreferences? {
    val sent = kind.sentBy(song, entry)
    val sentValue = entry?.let(kind::of)
    return withFollowedSettings(name) { settings ->
        val playing = if (entry == null) settings.alone else settings.inSetlist
        val current = kind.of(playing)?.takeIf { it.over == sent }.let { if (it == null) sentValue else it.value }
        val changed = kind.with(playing, change(current).let { value -> if (value == sentValue) null else FollowedOverride(value = value, over = sent) })
        if (entry == null) settings.copy(alone = changed) else settings.copy(inSetlist = changed)
    }
}

internal fun Setlist.entryOf(songFileName: String) = entries.firstOrNull { LibraryFiles.isSameLibraryName(it.songFileName, songFileName) }
