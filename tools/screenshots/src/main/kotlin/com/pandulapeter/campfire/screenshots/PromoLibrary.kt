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

import java.io.File
import java.time.LocalDate

/** The song the promo video's music is (`tools/promo-video/soundtrack.cho`), as the app's screens in it read it. */
private val promoSong: String by lazy {
    File(requireNotNull(System.getProperty("campfire.screenshots.promoSong")) { "Run the tool through Gradle, which sets the promo video's song." }).readText()
}

/** The song up to the end of its first grid, what the soundtrack opens with: the Backing screen's draft. */
internal val promoDraft: String by lazy { promoSong.substringBefore(GRID_END) + GRID_END + "\n" }

/** The song's own style, the one it opens with and plays its chorus in. */
internal const val PROMO_STYLE = "Sleigh ride"

internal const val PROMO_SONG = "james_lord_pierpont-jingle_bells_one_horse_open_sleigh.cho"
internal const val O_HOLY_NIGHT = "adolphe_adam-o_holy_night_cantique_de_noel.cho"
internal const val DECK_THE_HALLS = "traditional_welsh-deck_the_halls_nos_galan.cho"
internal const val CHRISTMAS_SETLIST = "christmas_by_the_campfire.setlist.json"
internal const val CHRISTMAS_TAG = "Christmas"

/** The promo video's carols with their covers and pictures, all in the public domain, and a setlist of them (`tools/promo-video/library`). */
internal val promoLibrary: File by lazy {
    File(requireNotNull(System.getProperty("campfire.screenshots.promoLibrary")) { "Run the tool through Gradle, which sets the promo video's library." })
}

/**
 * What the recording changes of [promoLibrary]: Jingle Bells plays the soundtrack's own style, so that the backing seen
 * is the one heard, and the setlist's day is as far away as it is on the day the video is published.
 */
internal val promoLibraryChanges: Map<String, String> by lazy {
    listOf(
        Triple("library/songs/$PROMO_SONG", STYLE_START, { song: String -> song.replaceBetween(STYLE_START, STYLE_END, with = promoDraft) }),
        Triple("library/setlists/$CHRISTMAS_SETLIST", CHRISTMAS_EVE, { setlist: String -> setlist.replace(CHRISTMAS_EVE, LocalDate.now().plusDays(DAYS_TO_CHRISTMAS_EVE).toString()) }),
    ).associate { (path, replaced, change) ->
        val text = File(promoLibrary, path).readText()
        check(replaced in text) { "The promo video's $path no longer holds \"$replaced\"." }
        path to change(text)
    }
}

/** This text with what stands from [start] to [end] taken from the same place of [with]. */
private fun String.replaceBetween(start: String, end: String, with: String) =
    substringBefore(start) + start + with.substringAfter(start).substringBefore(end) + end + substringAfter(start).substringAfter(end)

/** The day the video is published, which its screens show whatever day they are recorded on, and the days left then to its setlist. */
internal const val PUBLISHED_DAY = "Mon Dec 21"
private const val DAYS_TO_CHRISTMAS_EVE = 3L
private const val CHRISTMAS_EVE = "2026-12-24"

private const val STYLE_START = "{x_campfire_start_of_style: label=\"$PROMO_STYLE\""
private const val STYLE_END = "{x_campfire_end_of_style}"
private const val GRID_END = "{end_of_grid}"
