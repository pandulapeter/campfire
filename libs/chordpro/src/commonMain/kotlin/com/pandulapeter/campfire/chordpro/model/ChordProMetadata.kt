/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.model

/**
 * The metadata directives of a song. Everything is optional; fallbacks (such as the file name becoming the title) are
 * the caller's job, not the parser's.
 */
public data class ChordProMetadata(
    val title: String? = null, // {title} / {t}
    val subtitle: String? = null, // {subtitle} / {st}
    /** The artists of the song, one per `{artist}` line, in file order. The first is the one it is filed under, see [artist]. */
    val artists: List<String> = emptyList(),
    /** What the song is sorted by in place of its title, from `{sorttitle}`; never shown. */
    val sortTitle: String? = null,
    /** What the first of [artists] is sorted by ("Beatles, The"), from the first `{sortartist}`; never shown. */
    val sortArtist: String? = null,
    val composer: String? = null, // {composer}, several joined like [artist]
    val lyricist: String? = null, // {lyricist}, joined the same way
    val arranger: String? = null, // {arranger}, joined the same way
    val album: String? = null, // {album}, joined the same way
    val year: String? = null,
    val copyright: String? = null,
    /**
     * The address of the song's cover image, from the first `{meta: cover https://…}` directive that holds an `http`
     * or `https` URL. ChordPro has no directive for it, so it is a custom metadata item, which any other ChordPro
     * program keeps and ignores.
     */
    val coverArt: String? = null,
    val key: String? = null, // {key}, kept as written, e.g. "Am" or "Bb"
    val capo: Int? = null,
    val tempo: String? = null, // {tempo}
    val time: String? = null, // {time}, e.g. "3/4"
    val duration: String? = null,
    val transpose: Int = 0, // the {transpose} before the song's first line, applied by the renderer on top of the user's transposition; see ChordProBlock.Transpose for the later ones
    /**
     * The labels the song was filed under, one per `{tag}` directive (or per `{meta: tag ...}`, which ChordPro
     * documents as the same thing). They are kept in the order the file lists them, without the duplicates a hand
     * written file may hold: two spellings of the same word are the same tag, and the first one wins. Only the first
     * [MAX_TAGS] distinct ones are read; the file keeps the rest.
     */
    val tags: List<String> = emptyList(),
    /**
     * The languages the song is sung in, one per `{meta: language en}` directive, as ISO codes folded to lower case
     * and cut down to their primary subtag (see `ChordProMetaItems.languageCode`). Usually one, and empty for a file
     * that says nothing about its language, which is most of them. Only the first [MAX_LANGUAGES] distinct ones are
     * read; the file keeps the rest.
     */
    val languages: List<String> = emptyList(),
    /**
     * Pages about the song — a recording, a video, a tab somebody else wrote — one per `{meta: link https://… Optional name}`
     * directive that holds an `http` or `https` URL, in file order and each address once, keeping its first name. ChordPro has no
     * directive for them either, so they are custom metadata items like [coverArt].
     */
    val links: List<ChordProLink> = emptyList(),
    /**
     * The files that go with the song, one per `{meta: attachment file Optional name}` directive whose file is a bare name
     * of the library (never an address), in file order and each file once, keeping its first name. Custom metadata items
     * like [links], which other ChordPro programs keep and ignore.
     */
    val attachments: List<ChordProAttachment> = emptyList(),
    /**
     * The shapes the song gives its chords, one per `{define}` or `{chord}` directive that holds one Campfire draws, in
     * file order, the last one of a chord on an instrument taking the place of the ones before it.
     */
    val definitions: List<ChordDefinition> = emptyList(),
    val custom: Map<String, List<String>> = emptyMap(), // {meta: name value} and unknown x_* directives (not a backing style's), in order
) {
    /** Every artist of the song as one credit, the way it is shown, or null where the song names none. */
    public val artist: String? get() = joinedCredit(artists)

    public companion object {

        /** Several names of one credit as the one value they are shown as, null for none. */
        internal fun joinedCredit(names: List<String>): String? = names.takeIf { it.isNotEmpty() }?.joinToString(", ")

        /**
         * The most tags a song is read with. Every row, details sheet, and filter draws each of a song's tags, so a file
         * declaring tens of thousands of them would freeze every screen showing it; a hundred is far beyond human use.
         */
        public const val MAX_TAGS: Int = 100

        /** The most languages a song is read with, for the same reason as [MAX_TAGS]. */
        public const val MAX_LANGUAGES: Int = 100
    }
}

/**
 * The title as the app shows it, wherever a song is named: `{title}`, or [fallback] where the file declares none,
 * with `{subtitle}` after it in parentheses.
 *
 * The subtitle belongs to the title rather than next to it: a song is told from the other recording of the same
 * song by it, so a list, an app bar and a dialog all have to carry it. A subtitle that only repeats the title is
 * dropped, since half the files in the wild spell the same name into both.
 */
public fun ChordProMetadata.displayTitle(fallback: String): String {
    val name = title?.takeIf { it.isNotBlank() } ?: fallback
    val suffix = subtitle?.takeIf { it.isNotBlank() && !it.equals(name, ignoreCase = true) } ?: return name
    return "$name ($suffix)"
}
