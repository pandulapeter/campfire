/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.library

import com.pandulapeter.campfire.data.model.follow.FollowedLink
import com.pandulapeter.campfire.data.model.preferences.MatchMode
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.song.SongLanguage
import com.pandulapeter.campfire.data.model.song.Tag
import com.pandulapeter.campfire.data.model.preferences.SortingMode

data class ScreenData(
    /**
     * Every setlist, in the order the preferences ask for and with the archived ones last. Unfiltered on purpose:
     * the screen decides whether it shows the archived ones, while everything that writes to a setlist looks it up
     * in this list and has to find one that is merely out of sight.
     */
    val setlists: List<Setlist>,
    /**
     * The library and the songs of the followed links, narrowed by the [SongFilter] and the preferences and sorted the way
     * the preferences ask for. A followed song the library holds in the same version is left out, and one several links
     * hold in the same version is listed once. With [songSections], [tags], and [languages] this is what the songs screen
     * lists; everything else here that names no followed item is the library alone.
     */
    val songs: List<Song>,
    /**
     * The same songs in the same order, cut into the sections that order is listed under. It travels with [songs]
     * rather than being worked out from it by the caller, since a caller would have to know which order the list it
     * holds was sorted in, and the preference it would ask has usually moved on before the list has.
     */
    val songSections: List<SongSection>,
    /**
     * [Tag.FOLLOWED] and [Tag.NO_LONGER_UPDATED] where a song has that mark, and then every tag the songs use, the most
     * used one first, as the filter controls offer them. Counted before the tag
     * filter is applied and after every other one, so that selecting a tag does not empty the list of tags one could
     * select next. Every tag stays on the list even where the language filter has counted it down to nothing, with
     * a count of zero and after the rest: the controls show it disabled rather than not at all, so the chips do not
     * come and go as the other group changes, and a selected one can still be turned off. The songs that carry none
     * ([Tag.NONE]) are last, whatever their number, and only beside a real tag.
     */
    val tags: List<Tag>,
    /**
     * Every language the library sings in, the most used one first and the songs that declare none
     * ([SongLanguage.UNKNOWN]) last, whatever their number. Counted the way [tags] are, and with the tag filter
     * applied, so that the two filter groups narrow each other rather than emptying each other.
     */
    val languages: List<SongLanguage>,
    /**
     * Every tag of the whole library, counted over all of it and ordered as [tags] is: what a control that ignores the
     * songs screen's filters offers (the song picker), so that it never counts the library a second time by a rule of
     * its own.
     */
    val libraryTags: List<Tag> = emptyList(),
    /** Every language of the whole library, counted over all of it and ordered as [languages] is; see [libraryTags]. */
    val libraryLanguages: List<SongLanguage> = emptyList(),
    /**
     * The whole library, whether or not the filters hide a song and in no particular order. The setlists are read
     * from here rather than from [songs]: a setlist is the list somebody wrote down, so it shows what it holds
     * whatever the song list is currently narrowed to, and an entry missing from here is a file that is really gone.
     */
    val unfilteredSongs: List<Song>,
    /**
     * The whole library in the order [songs] is sorted in, the filters left out: what the song picker lists, which
     * would otherwise sort the library a second time on every change.
     */
    val sortedSongs: List<Song> = emptyList(),
    /**
     * Every song of the followed links, whether [songs] lists it or not, named by its `FollowedName`: what a followed
     * setlist's entries, and a song opened from one, are looked up in.
     */
    val followedSongs: List<Song> = emptyList(),
    /** [setlists] and the followed ones in one order, as the setlists screen lists them. */
    val listedSetlists: List<Setlist> = setlists,
    /** The links the followed items come from, by the key their names carry (`FollowedName.key`), without how their songs are played. */
    val followedLinks: Map<String, FollowedLink> = emptyMap(),
    /**
     * False when the songs or the setlists could not be read at all and stand in here as empty, so that the part that
     * was read can still be shown - the state this arrives in is then a failure. Nothing that decides something from
     * what the library holds (whether it is empty, what it counts, whether the demo songs are in it) may take such a
     * value for the library.
     */
    val isWholeLibrary: Boolean = true,
    /**
     * The filter [songs] was narrowed by, and below it the preferences it was narrowed and sorted by. They travel with
     * the list rather than being read by the caller from where they are set, since those have moved on before the list
     * built from them arrives, and they are what makes two equal lists built for two different filters two different
     * values: a caller that has to tell which filter the list on screen answers (the song list keeping a tapped row in
     * place) would otherwise never hear about a filter that left every song where it was.
     */
    val songFilter: SongFilter = SongFilter(),
    val sortingMode: SortingMode = SortingMode.BY_ARTIST,
    val tagMatchMode: MatchMode = MatchMode.ANY,
    val languageMatchMode: MatchMode = MatchMode.ANY,
)
