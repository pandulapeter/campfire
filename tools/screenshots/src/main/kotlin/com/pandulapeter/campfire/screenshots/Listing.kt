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

import com.pandulapeter.campfire.data.model.preferences.UserPreferences

/** [shot] as [device] shows it, in a [ListingEntry]'s image. */
internal data class ListingScreen(
    val device: Device,
    val shot: Shot,
)

/**
 * One image of the store listing: its [id], which its texts in `screenshot-texts` and its chips in [listingChipIcons]
 * go by, and the one or two screens it shows on a listing device, the one at the back first.
 */
internal class ListingEntry(
    val id: String,
    val screens: (Device) -> List<ListingScreen>,
) {
    /** Whether the image's screens, which share one theme, are light. */
    fun isLight(device: Device) = screens(device).first().shot.uiMode == UserPreferences.UiMode.LIGHT
}

/** The listing, in the order the stores show it: two dark images, two light ones, and again. */
internal val listing = listOf(
    entry("song", "song"),
    entry("backing", "backing"),
    entry("setlists", "setlists"),
    entry("chords-scales", "chords", "scales"),
    entry("editor", "editor"),
    entry("metronome-tuner", "metronome", "tuner"),
    entry("import-export", "import", "export"),
    // The same library on two devices. A computer stands beside another of its own kind, showing a song of the library:
    // Microsoft takes no screenshot with a device that does not run Windows in it.
    ListingEntry(id = "library") { device ->
        when (device) {
            Device.IPHONE, Device.IPAD -> listOf(ListingScreen(Device.IPAD, shot("songs")), ListingScreen(Device.IPHONE, shot("songs")))
            Device.IPHONE_DUO -> listOf(ListingScreen(Device.IPAD, shot("songs")), ListingScreen(Device.IPHONE_DUO, shot("songs")))
            Device.CHROMEBOOK, Device.MAC, Device.WINDOWS ->
                listOf(ListingScreen(device, shot("songs")), ListingScreen(device, shot("amazing-grace")))
            else -> listOf(ListingScreen(Device.ANDROID_LARGE_TABLET, shot("songs")), ListingScreen(Device.ANDROID_PHONE, shot("songs")))
        }
    },
)

private fun entry(id: String, vararg shotIds: String) =
    ListingEntry(id = id) { device -> shotIds.map { ListingScreen(device = device, shot = shot(it)) } }

/** The shot called [id]. */
internal fun shot(id: String) = shots.first { it.id == id }

/** Every screen the listing's images need rendered, each once, whichever images show it. */
internal val listingScreens
    get() = Device.entries
        .flatMap { device -> device.listingEntries.flatMap { it.screens(device) } }
        .distinctBy { it.device to it.shot.id }
