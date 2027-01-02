/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.preferences

/**
 * These preferences with everything kept for the song filed as [fileName] moved to [newFileName], or dropped where
 * that is null - every map keyed by a song's file name, so that a new one is added here and nowhere else. A song with
 * nothing kept answers an equal copy, which is a change that writes nothing.
 */
fun UserPreferences.withSongRenamed(fileName: String, newFileName: String?): UserPreferences = copy(
    transpositions = transpositions.movedTo(fileName, newFileName),
    tempos = tempos.movedTo(fileName, newFileName),
    capos = capos.movedTo(fileName, newFileName),
    autoScrollSpeeds = autoScrollSpeeds.movedTo(fileName, newFileName),
    beatLevels = beatLevels.movedTo(fileName, newFileName),
    foldedSections = foldedSections.movedTo(fileName, newFileName),
    midiNumbers = midiNumbers.movedTo(fileName, newFileName),
)

/**
 * These preferences with every song they keep something for under the name [spelling] gives it. Where a song has something
 * kept under both, the one under the other name wins, as in [withSongRenamed].
 */
fun UserPreferences.withSongsRespelled(spelling: (fileName: String) -> String): UserPreferences =
    listOf(transpositions, tempos, capos, autoScrollSpeeds, beatLevels, foldedSections, midiNumbers)
        .flatMapTo(linkedSetOf()) { it.keys }
        .fold(this) { preferences, fileName ->
            val spelt = spelling(fileName)
            if (spelt == fileName) preferences else preferences.withSongRenamed(fileName, spelt)
        }

/** What is kept for the song filed as [fileName], in every map [withSongRenamed] moves. */
fun UserPreferences.songOverridesOf(fileName: String) = SongOverrides(
    transposition = transpositions[fileName],
    tempo = tempos[fileName],
    capo = capos[fileName],
    autoScrollSpeed = autoScrollSpeeds[fileName],
    beatLevels = beatLevels[fileName],
    foldedSections = foldedSections[fileName],
    midiNumbers = midiNumbers[fileName],
)

/** These preferences with [overrides] kept for the song filed as [fileName], but for what is kept for that name already. */
fun UserPreferences.withSongOverrides(fileName: String, overrides: SongOverrides): UserPreferences = copy(
    transpositions = transpositions.withMissing(fileName, overrides.transposition),
    tempos = tempos.withMissing(fileName, overrides.tempo),
    capos = capos.withMissing(fileName, overrides.capo),
    autoScrollSpeeds = autoScrollSpeeds.withMissing(fileName, overrides.autoScrollSpeed),
    beatLevels = beatLevels.withMissing(fileName, overrides.beatLevels),
    foldedSections = foldedSections.withMissing(fileName, overrides.foldedSections),
    midiNumbers = midiNumbers.withMissing(fileName, overrides.midiNumbers),
)

/** These preferences with nothing kept for any song, for a library that has been emptied. */
fun UserPreferences.withoutSongOverrides(): UserPreferences = copy(
    transpositions = emptyMap(),
    tempos = emptyMap(),
    capos = emptyMap(),
    autoScrollSpeeds = emptyMap(),
    beatLevels = emptyMap(),
    foldedSections = emptyMap(),
    midiNumbers = emptyMap(),
)

private fun <T : Any> Map<String, T>.withMissing(fileName: String, value: T?): Map<String, T> =
    if (value == null || fileName in this) this else this + (fileName to value)

/** The map with the entry of [fileName] put under [newFileName], or dropped where that is null. */
private fun <T> Map<String, T>.movedTo(fileName: String, newFileName: String?): Map<String, T> {
    val value = this[fileName] ?: return this
    return if (newFileName == null) this - fileName else this - fileName + (newFileName to value)
}
