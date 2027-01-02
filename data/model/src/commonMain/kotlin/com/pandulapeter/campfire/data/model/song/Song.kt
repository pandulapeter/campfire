/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.song

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import kotlin.time.Duration

/**
 * One `.cho` file in the library, as the song lists need it: the metadata read from its directives, without the text.
 * The text is loaded on demand, see `SongContentRepository`.
 */
data class Song(
    /** The file name inside the songs directory, extension included. Unique, and the identity of the song. */
    val fileName: String,
    /**
     * `{title}` (falling back to the file name without its extension) with `{subtitle}` after it in parentheses,
     * which is how a song is named everywhere in the app, see `ChordProMetadata.displayTitle`.
     */
    val title: String,
    /** Every `{artist}`, joined, or an empty string. */
    val artist: String,
    /** `{key}` as written, null if the song does not declare one. */
    val key: String?,
    /**
     * The `{transpose}` the file opens with, the amount it asks to be read at on top of whatever the reader picked, see
     * `ChordProMetadata.transpose`. It travels with the metadata because [key] means nothing without it: a list
     * naming the key of a song has to name the one it sounds in, and that is the only place the two are apart.
     */
    val transpose: Int,
    /** The labels the file is tagged with, in the order it lists them, see `ChordProMetadata.tags`. */
    val tags: List<String>,
    /**
     * The languages the song is sung in as lowercase ISO codes, in the order the file lists them, see
     * `ChordProMetadata.languages`. Empty for a file that says nothing about its language.
     */
    val languages: List<String>,
    /**
     * The address of the song's cover image, from its `{meta: cover …}` directive, see `ChordProMetadata.coverArt`.
     * Null for a song that names none. Only ever an `http` or `https` URL, which the app fetches and keeps a copy of
     * outside the library, so the file itself carries nothing but the address.
     */
    val coverArtUrl: String?,
    val hasChords: Boolean,
    /**
     * Whether the file is named something other than what its own metadata would name it, which is what puts the
     * "Update file name" action in the song's menu. Worked out once per library scan, since every row of the song
     * list asks it.
     *
     * False for a file that declares no `{title}`: its name is what titles it, so there is nothing better to rename
     * it to. False as well for a name that only differs by the suffix a collision added, which is already as close
     * as that song can get. False as well for a name that differs from the derived one only in case or Unicode form,
     * which is the same file to the file systems and to sync.
     */
    val canUpdateFileName: Boolean,
    val lastModified: Long,
    /** The bytes the file takes up, as the scan listed it, which is what the library's size on the settings screen adds up. */
    val size: Long,
    /**
     * `{duration}`, null if the song does not declare one or declares something that is not a duration (see
     * `ChordProDuration`), so that whatever adds these up never counts a value it had to guess at.
     */
    val duration: Duration? = null,
    /**
     * How long the song's backing plays once through (`:libs:chordpro`'s `ChordProBackingLength`), for a song writing no
     * `{duration}` whose backing plays every part every reader reads; null otherwise. Shown where [duration] would be
     * ([shownDuration]), never written: the file and its editor know nothing of it. Worked out in the scan, from a file
     * naming a grid or a tab only, so that a list never parses a file for it.
     */
    val backingDuration: Duration? = null,
    /**
     * The first `{tempo}` in beats per minute, rounded (see `ChordProTempo`), or null where the song names none that
     * reads as one. Read with the rest of the metadata rather than from the text, so that a metronome paged on to the
     * next song of a setlist has its tempo before that song's text is loaded. Not clamped: what the file says is shown
     * as it is, and only what is played is held within the metronome's range.
     */
    val tempo: Int? = null,
    /** The first `{time}` as written, null where the song names none; read into a time signature where it is played. */
    val time: String? = null,
    /**
     * `{capo}`, the fret the song is played at, null where the song names none (or names something that is not a
     * number). Read with the rest of the metadata, like [tempo], so that the capo stepper of the song details screen
     * knows what a reset goes back to before the song's text has been read.
     */
    val capo: Int? = null,
    /**
     * The key the chords of a capo chart are written in where its `{key}` names the key that sounds over shapes in
     * another (`{key: G}` and `{capo: 5}` over D shapes), as only the chords can tell (`SongKeys.capoChartKeyOf`); null
     * where [key] is the chords' own. Worked out with the rest of the metadata, so that a list never parses a file to
     * name its key.
     */
    val capoChartKey: String? = null,
    /**
     * Whether the file holds an `abc` block with a tune in it, which the app draws as staff notation. Read with the rest of the metadata,
     * so that the app can start the notation engine before any song with a tune is opened, and knows a song of a tune alone
     * as one with something to transpose ([isTransposable]).
     */
    val hasSheetMusic: Boolean = false,
    /**
     * Every picture the file's `{image}` directives name, generously (commented-out lines, definitions, and other
     * instruments' directives included): the library keeps a picture while any song names it, so a name missing here
     * would cost the user the picture.
     */
    val imageNames: Set<String> = emptySet(),
    /** Every file the file's attachment lines name, read as generously as [imageNames] and for the same reason. */
    val attachmentNames: Set<String> = emptySet(),
    /** The first `{artist}`, which the song is filed under: in its file name and in the list by artist. */
    val filedArtist: String = artist,
    /** What the lists sort the song by in place of [title], from `{sorttitle}`, or null. */
    val sortTitle: String? = null,
    /** What the lists sort [filedArtist] by in place of its own name, from `{sortartist}`, or null. */
    val sortArtist: String? = null,
    /**
     * The backing styles the file defines in blocks of its own, as a style file would hold them (each style's lines as
     * `:libs:chordpro`'s `ChordProBacking.linesOf` writes them, normalized), or null where it defines none: what the
     * Backing screen's picker offers from the library's songs without reading every file again. Read in the scan only
     * from a file that holds a style line, so that the scan of every other file stays one walk.
     */
    val backingStyles: String? = null,
    /**
     * The song's chart as a text of its own (its key, its timing, and its grids as written, `:libs:chordpro`'s
     * `ChordProChartCopy.chartOf`), or null where it holds no grid: what the Backing screen's From a song… offers and takes
     * without reading every file again. Read in the scan only from a file naming a grid, so that the scan of every other
     * file stays one walk.
     */
    val backingChart: String? = null,
    /**
     * Whether the file says it holds something only a later version of the app knows (`:libs:chordpro`'s
     * `ChordProRequirements`). It is a song like any other, which the user is told an update shows more of.
     */
    val needsNewerVersion: Boolean = false,
    /**
     * The song as the players of an instrument read it, for each instrument its conditional directives
     * (`{capo-guitar: 5}`, `:libs:chordpro`'s `ChordProConditionals`) make it another song: what it is played with (its
     * key, capo, tempo, time, and chart), every other field the file's own. Empty for nearly every song. The song
     * itself is the file as nobody in particular reads it, which is what names, keeps, and syncs it; a screen shows
     * [readBy] its player.
     */
    val instrumentReadings: Map<UserPreferences.Instrument, Song> = emptyMap(),
) {

    /** The song as the player of [instrument] reads it, see [instrumentReadings]. */
    fun readBy(instrument: UserPreferences.Instrument): Song = instrumentReadings[instrument] ?: this

    /** Every library file the song keeps, its pictures and its attachments: what the pruning and sync keep for it. */
    val libraryFileNames: Set<String> get() = imageNames + attachmentNames

    /** How long the song lasts wherever a list shows it: its own [duration], else its [backingDuration]. */
    val shownDuration: Duration? get() = duration ?: backingDuration

    /** [key] read as the key the file's chords are written in, which is what every list names the sounding key from. */
    val chordsKey: String? get() = capoChartKey ?: key

    /**
     * Whether a transposition moves anything the song is read by: its chords (a tab's frets among them), or its tunes, whose
     * notes and chord symbols move together. A song with neither is lyrics only.
     */
    val isTransposable: Boolean get() = hasChords || hasSheetMusic

    companion object {
        /** The frets a capo can be put on, and so the only values a stored override may hold; 0 is no capo. */
        val CAPO_RANGE = 0..12
    }
}
