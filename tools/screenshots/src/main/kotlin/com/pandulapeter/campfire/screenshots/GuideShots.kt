/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import androidx.compose.ui.geometry.Offset
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.data.model.preferences.UiMode
import kotlinx.serialization.json.JsonPrimitive

/**
 * The picture of each of the website's guides (`support/<guide>/`), one a guide, on [Device.GUIDE]. Each is reached by
 * the names of the buttons the guide tells the reader to press, so that a renamed or removed one fails the render rather
 * than leaving a guide with a step the app no longer has.
 */
internal val guideShots: List<Triple<String, Device, Shot>> = listOf(
    // The song list with the menu of its plus button open.
    guide("guide-add-songs", shows = "songs_paste_from_clipboard") { tap(string("songs_new_song")) },
    // The editor's Visual pane with the chord picker open over a line of the lyrics.
    guide("guide-chord-sheet", shows = "visual_add_chord") {
        openEditor()
        var swipes = 0
        while ((topLeftOf(LYRICS)?.y ?: Float.MAX_VALUE) > device.heightPx * LOWEST_PLACE) {
            check(swipes++ < MAX_SWIPES) { "The editor never came to the line a chord is added to." }
            scrollUp(0.3f)
        }
        tapAt(checkNotNull(topLeftOf(LYRICS)) + Offset(PLACE_X, PLACE_Y) * device.density)
    },
    // The Playing sheet, the song four semitones down from the G it is written in.
    guide("guide-change-key", shows = "song_details_transposition") {
        openSong(RED_RIVER_VALLEY)
        tapAction(string("song_details_dock_open_playing"))
        repeat(4) { tap(string("song_details_transpose_down")) }
    },
    // The song scrolling by itself, with the slider of its speed.
    guide("guide-hands-free", shows = "song_details_auto_scroll_pause") {
        openSong(RED_RIVER_VALLEY)
        tap(string("song_details_auto_scroll_play"))
    },
    // The editor's Visual pane with the button that gives every section a backing.
    guide("guide-practice-track", shows = "backing_add_everywhere") { openEditor() },
    // The Backing screen: the style it opens with as a step grid.
    guide("guide-backing-tracks", shows = "backing_add_track") { tap(string("backing")) },
    // The share screen of a setlist, on its link.
    guide("guide-share-setlist", shows = "setlists_share") {
        tap(string("setlists"))
        // The topmost, the setlist's own: its songs' menus have the same name in some languages.
        tapAt(centersOf(string("setlists_actions")).first())
        tap(string("share_or_export"))
    },
    // The Library tab of the settings, the last but one of a row of tabs wider than the screen, with an account connected.
    guide("guide-sync-devices", shows = "settings_sync_now") {
        tap(string("settings"))
        val tabs = checkNotNull(centerOf(string("chords"))) { "The settings show no tabs." }
        val direction = if (language.layoutDirection == AppLanguage.Direction.LEFT_TO_RIGHT) -1 else 1
        repeat(3) { drag(tabs, tabs + Offset(direction * device.widthPx * TAB_SWIPE, 0f)) }
        tap(string("settings_library"))
    },
)

/** A guide's picture, which [drive] brings the app to, and which has to show the string resource called [shows] once there. */
private fun guide(name: String, shows: String, drive: suspend ShotScope.() -> Unit) = Triple(
    name,
    Device.GUIDE,
    Shot(
        id = name,
        uiMode = UiMode.LIGHT,
        preferences = { mapOf("fontScale" to JsonPrimitive(1f), "songLayout" to JsonPrimitive(SongLayout.CONTINUOUS.id)) },
        files = { mapOf("library/songs/$RED_RIVER_VALLEY" to RED_RIVER_VALLEY_TEXT) },
        prepare = {
            val unfiltered = awaitSongGroups { it.groups.isNotEmpty() }.filterKey
            viewModel.songListState.toggleLanguageFilter("en")
            awaitSongGroups { it.filterKey != unfiltered }
        },
        drive = {
            drive()
            check(centersOf(string(shows)).isNotEmpty()) { "The screen of $name does not show \"${string(shows)}\"." }
        },
    ),
)

private suspend fun ShotScope.openEditor() {
    openSong(RED_RIVER_VALLEY)
    tap(string("songs_actions"))
    tap(string("songs_edit_song"))
    tap(string("backing_view_visual"))
}

/** A line of the song a chord is added to, and the lowest it may stand, as a fraction of the screen's height. */
private const val LYRICS = "bright eyes"
private const val LOWEST_PLACE = 0.7f
private const val MAX_SWIPES = 8

/** How far a finger moves the settings' tabs at a time, as a fraction of the screen's width. */
private const val TAB_SWIPE = 0.4f

/** Where in the lyric line, in dp from its corner, a chord is added. */
private const val PLACE_X = 90f
private const val PLACE_Y = 8f

private const val RED_RIVER_VALLEY = "traditional-red_river_valley.cho"

private val RED_RIVER_VALLEY_TEXT = """
    {title: Red River Valley}
    {artist: Traditional}
    {key: G}
    {tempo: 96}
    {time: 4/4}
    {meta: language en}

    {start_of_verse: Verse 1}
    From this [G]valley they say [D7]you are [G]going
    We will miss your bright eyes and sweet [D7]smile
    For they [G]say you are [G7]taking the [C]sunshine
    That has [D7]brightened our path for [G]a while
    {end_of_verse}

    {start_of_chorus}
    Come and [G]sit by my [D7]side if you [G]love me
    Do not hasten to bid me a[D7]dieu
    Just re[G]member the [G7]Red River [C]Valley
    And the [D7]cowboy who loved you so [G]true
    {end_of_chorus}
""".trimIndent()
