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

import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.data.model.preferences.SetlistSortingMode
import com.pandulapeter.campfire.data.model.preferences.SortingMode
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import kotlinx.serialization.json.JsonPrimitive

/**
 * The screenshots of campfire-songbook.com (`assets/screenshots` in the website's repository): the three devices of
 * its hero and the page of the PDF export its tour shows, everything else on the home page being drawn by the page
 * itself, and the Backing screen its guide to backing tracks shows (the guide's other screenshot is the hero's song).
 * Each is in the light and the dark theme the page switches between, named as the page names them, and in every
 * language of the app: English at the top of the folder, the others in a folder named after the language
 * (`hu/phone-songs-dark`), as the website keeps them for its pages in that language. The library's songs are the same
 * in all of them; only the app around them is translated. They are written at the device's own size, and scaled down
 * to the page's sizes as they are copied there (the website-screenshots skill's `website_screenshots.py`).
 *
 * The export is the one exception, [PDF_PAGE]: the tour draws the Share song screen itself, in its own colors, around
 * a picture of the page alone, which is white in either theme. So it is taken once, in the dark theme, where the page
 * is the only white thing in the preview, and the script cuts the page out of it.
 */
internal val websiteShots: List<Triple<String, Device, Shot>> by lazy {
    listOf(
        // The song list in English, sorted by artist and scrolled to Poison.
        Triple(
            "phone-songs",
            Device.IPHONE,
            Shot(
                id = "phone-songs",
                uiMode = UserPreferences.UiMode.DARK,
                preferences = { byArtist },
                prepare = {
                    val unfiltered = awaitSongGroups { it.groups.isNotEmpty() }.filterKey
                    viewModel.songListState.toggleLanguageFilter("en")
                    awaitSongGroups { it.filterKey != unfiltered }
                    scrollSongsTo("Poison")
                },
            ),
        ),
        // Amazing Grace, its first page: chords over the lyrics, its tune as staff notation, and a picking pattern's arpeggios
        // as a tab.
        Triple("tablet-song", Device.IPAD, song("tablet-song", AMAZING_GRACE, fontScale = AMAZING_GRACE_FONT_SCALE)),
        // Amazing Grace, the song the page's tour follows, exported as a two-column A4 PDF, every option ticked: the
        // tour's own Share song screen shows this page in its preview.
        Triple(
            PDF_PAGE,
            Device.IPAD,
            Shot(
                id = PDF_PAGE,
                uiMode = UserPreferences.UiMode.DARK,
                preferences = { mapOf("printSettings" to printSettings(isLandscape = false)) },
                drive = { viewModel.dialogHost.showDialog(DialogType.Export(song = song(AMAZING_GRACE))) },
            ),
        ),
        // The Backing screen for the website's guide to backing tracks: a style as a step grid over its chart of chords.
        // The style is Pop, picked from the style it opens with, for its six tracks of drums, bass, guitar, and pad in
        // one bar of eighths. The built-in styles are named the same in every language.
        Triple(
            "tablet-backing",
            Device.IPAD,
            Shot(
                id = "tablet-backing",
                uiMode = UserPreferences.UiMode.DARK,
                drive = {
                    viewModel.selectTopLevelDestination(CampfireDestination.Backing)
                    settle()
                    tap(BACKING_OPENING_STYLE)
                    tap(BACKING_STYLE)
                },
            ),
        ),
        Triple("laptop-setlists", Device.LAPTOP, setlists),
    ).flatMap { (name, device, shot) ->
        AppLanguage.entries.filter { it != AppLanguage.SYSTEM_DEFAULT }.flatMap { language ->
            val folder = if (language == AppLanguage.ENGLISH) "" else "${language.id}/"
            if (name == PDF_PAGE) {
                listOf(Triple("$folder$name", device, shot.inTheme(UserPreferences.UiMode.DARK, language)))
            } else {
                listOf(UserPreferences.UiMode.LIGHT, UserPreferences.UiMode.DARK).map { uiMode ->
                    Triple("$folder$name-${uiMode.id}", device, shot.inTheme(uiMode, language))
                }
            }
        }
    }
}

private val byArtist = mapOf("sortingMode" to JsonPrimitive(SortingMode.BY_ARTIST.id))

private val setlists = Shot(
    id = "setlists",
    uiMode = UserPreferences.UiMode.DARK,
    preferences = { mapOf("setlistSortingMode" to JsonPrimitive(SetlistSortingMode.BY_DATE.id)) },
    drive = { viewModel.selectTopLevelDestination(CampfireDestination.Setlists) },
)

/**
 * The render the website's page of the PDF export is cut out of, by the name the script knows it by: the Share song
 * screen on the iPad, of which only the preview's first page is kept.
 */
private const val PDF_PAGE = "page-export"

/** The built-in style the Backing screen opens with, whose name its style picker is opened by. */
private const val BACKING_OPENING_STYLE = "Boom-chuck"

/** The built-in style the Backing screen's shot shows. */
private const val BACKING_STYLE = "Pop"

private const val AMAZING_GRACE = "john_newton-amazing_grace.cho"

/** The largest text size at which Amazing Grace's sheet music and picking pattern share the iPad's first column. */
private const val AMAZING_GRACE_FONT_SCALE = 1.2f

/**
 * A song from the library at [fontScale], chosen so that its first page on the device ends where a section ends, since
 * sections are cut across columns and pages wherever a column ends; a change to the song, the device or the layout
 * calls for looking again.
 */
private fun song(id: String, fileName: String, fontScale: Float = 1f) = Shot(
    id = id,
    uiMode = UserPreferences.UiMode.DARK,
    preferences = { mapOf("fontScale" to JsonPrimitive(fontScale)) },
    drive = { openSong(fileName) },
)
