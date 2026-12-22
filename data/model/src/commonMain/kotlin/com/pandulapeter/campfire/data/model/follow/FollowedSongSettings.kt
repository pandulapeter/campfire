/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.follow

/**
 * How the reader plays one song of a followed link, which stays theirs to change where the content is the sender's. Kept
 * with the link rather than in the preferences' maps by song, which sync empties of names the library does not hold.
 *
 * @param alone How it is played where it is opened by itself.
 * @param inSetlist How it is played in the link's setlist, over what the sender's setlist says.
 * @param autoScrollSpeed As `UserPreferences.autoScrollSpeeds` holds it, null for the song's own pace.
 * @param beatLevels As `UserPreferences.beatLevels` holds them, by time signature.
 * @param foldedSections As `UserPreferences.foldedSections` holds them.
 */
data class FollowedSongSettings(
    val alone: FollowedPlaying = FollowedPlaying(),
    val inSetlist: FollowedPlaying = FollowedPlaying(),
    val autoScrollSpeed: Int? = null,
    val beatLevels: Map<String, List<String>> = emptyMap(),
    val foldedSections: Set<String> = emptySet(),
)

/** The reader's key, tempo, and capo for a song, each null where the sender's plays. */
data class FollowedPlaying(
    val transposition: FollowedOverride? = null,
    val tempo: FollowedOverride? = null,
    val capo: FollowedOverride? = null,
)

/**
 * A value of the reader's own, which plays only as long as the sender's copy says what it said when it was set: a new key
 * for the band reaches everybody.
 *
 * @param value Null for the song as its file is written, over a setlist that says otherwise.
 * @param over What the sender's copy said, in words of its own that are only ever compared.
 */
data class FollowedOverride(
    val value: Int?,
    val over: String,
)
