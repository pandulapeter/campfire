/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.screenshots.resourceText

/** The setlist a screen's song is opened from, null for the library: one for each overrides, archived and not. */
internal fun SongScreen.setlistFileName() = when (source) {
    SongSource.LIBRARY, SongSource.LIBRARY_ALONE -> null
    SongSource.SETLIST -> setlistFileName(overrides, isArchived = false)
    SongSource.ARCHIVED_SETLIST -> setlistFileName(overrides, isArchived = true)
}

private fun setlistFileName(overrides: CombinedOverrides, isArchived: Boolean) =
    "campfire_tests-${overrides.name.lowercase()}${if (isArchived) "_archived" else ""}.setlist.json"

/** The preferences of a screen with its overrides among them, which a song opened from a setlist reads its setlist's instead of. */
internal fun SongScreen.storedPreferences(): UserPreferences {
    fun <T : Any> ofEverySong(value: T?) = if (value == null) emptyMap() else CombinedSong.entries.associate { it.fileName to value }
    return preferences.copy(
        areSetlistsEnabled = source.areSetlistsEnabled,
        transpositions = ofEverySong(overrides.transposition.takeIf { it != 0 }),
        capos = ofEverySong(overrides.capo),
        tempos = ofEverySong(overrides.tempo),
    )
}

/** Every song and setlist the combinations open, by its path in the library. */
internal fun combinedLibrary(): Map<String, ByteArray> {
    val songs = CombinedSong.entries.associate { song ->
        "songs/${song.fileName}" to when (song) {
            CombinedSong.VERY_LONG -> veryLongSong()
            CombinedSong.PICTURE -> SONG_WITH_A_PICTURE
            else -> resourceText("songs/${song.fileName}")
        }
    }
    val setlists = CombinedOverrides.entries.flatMap { overrides ->
        listOf(true, false).map { isArchived -> "setlists/${setlistFileName(overrides, isArchived)}" to setlist(overrides, isArchived) }
    }
    return (songs + setlists).mapValues { it.value.encodeToByteArray() }
}

private fun setlist(overrides: CombinedOverrides, isArchived: Boolean): String {
    val capo = overrides.capo?.let { """, "capo": $it""" }.orEmpty()
    val tempo = overrides.tempo?.let { """, "tempo": $it""" }.orEmpty()
    val entries = CombinedSong.entries.joinToString { """{"file": "${it.fileName}", "transposition": ${overrides.transposition}$capo$tempo}""" }
    return """{"title": "${overrides.name}", "isArchived": $isArchived, "songs": [$entries]}"""
}

/** Twenty verses with a tempo, a capo of their own, and no line like another. */
private fun veryLongSong() = "{title: ${CombinedSong.VERY_LONG.title}}\n{tag: Fireside}\n{artist: Campfire Tests}\n{key: G}\n{tempo: 100}\n{capo: 2}\n" +
    (1..20).joinToString("\n") { verse ->
        """
        {start_of_verse}
        The [G]road of verse $verse goes [C]over hill $verse
        and [D]on along the [G]river $verse,
        the [Em]lantern $verse is [C]burning low,
        so [D7]verse $verse turns for [G]home.
        {end_of_verse}
        """.trimIndent() + "\n"
    }

/** A picture the library does not hold, whose placeholder is as tall as the song screen has to make room for. */
private val SONG_WITH_A_PICTURE = """
    {title: ${CombinedSong.PICTURE.title}}
    {tag: Fireside}
    {artist: Campfire Tests}
    {start_of_verse}
    The [C]first verse stands above the [G]picture
    {end_of_verse}
    {image: src=a_missing_picture.png}
    {start_of_verse}
    The [F]second verse stands under [C]it
    {end_of_verse}
""".trimIndent()
