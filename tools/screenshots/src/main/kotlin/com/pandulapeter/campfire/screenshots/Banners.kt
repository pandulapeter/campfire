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

import com.pandulapeter.campfire.data.model.preferences.UiMode

/**
 * A set of the [shots] that one image shows at once, each on another device, which a [Composition] lays out: the
 * README's images, the Play Store's feature graphic, Apple's header and search results images, and the website's link
 * preview.
 *
 * @property folder The name of the folder the shots are rendered into.
 * @property isForStores Whether a store shows the image, which is then rendered in every language of the app, each into
 *   a folder of its own, with the store listing (the `store-banners` set); the README's and the website's are the
 *   `readme-banners` set.
 */
internal class Banner(
    val folder: String,
    val slots: List<Pair<Device, Shot>>,
    val isForStores: Boolean = false,
) {
    /** The name the render of the slot at [index] is written under, numbered by its place in [slots]. */
    fun fileName(index: Int) = slots[index].let { (device, shot) -> "%02d-%s-%s".format(index + 1, shot.id, device.name.lowercase()) }
}

/**
 * The README's two images, each in the dark and the light theme, between which its page switches: the hero, which is the
 * website's iPad and iPhone in front of the Mac's editor, and the strip of phones over its features. Then the Play
 * Store's feature graphic, which is the Android phone's library and song, Apple's product page header and search results
 * images, and the website's link preview, the song on the Mac with the library on the iPhone in front of it.
 *
 * The hero's Mac is in full screen, its editor's side panel editing the song's backing style: the devices in front cover
 * the lower corners of it, so what it shows has to be in the upper end of its screen.
 */
internal val banners: List<Banner> by lazy {
    listOf(UiMode.DARK, UiMode.LIGHT).flatMap { uiMode ->
        listOf(
            Banner(
                folder = "GitHub - Hero ${uiMode.id}",
                slots = listOf(
                    Device.MAC_FULL_SCREEN to shot("editor").inTheme(uiMode),
                    Device.IPAD to websiteShot("tablet-song", uiMode),
                    Device.IPHONE to websiteShot("phone-songs", uiMode),
                ),
            ),
            Banner(
                folder = "GitHub - Features ${uiMode.id}",
                slots = listOf("backing", "setlists", "tuner").map { Device.IPHONE to shot(it).inTheme(uiMode) },
            ),
        )
    } + listOf(
        Banner(
            folder = "Play Store - Banner",
            slots = listOf(Device.ANDROID_PHONE to shot("songs").inTheme(UiMode.DARK), Device.ANDROID_PHONE to shot("song")),
            isForStores = true,
        ),
        // Apple's product page header (21:9) and search results image (3:2): every Apple device at once on the first,
        // and the song on the iPad with its metronome and tuner on the iPhone on the second, all in the dark theme.
        Banner(
            folder = "App Store - Header",
            slots = listOf(
                Device.IPAD to shot("setlists").inTheme(UiMode.DARK),
                Device.MAC to shot("song"),
                Device.IPHONE to shot("songs").inTheme(UiMode.DARK),
            ),
            isForStores = true,
        ),
        Banner(
            folder = "App Store - Search results",
            slots = listOf(
                Device.IPAD to shot("song"),
                Device.IPHONE to shot("tuner").inTheme(UiMode.DARK),
            ),
            isForStores = true,
        ),
        Banner(
            folder = "Website - Link preview",
            slots = listOf(Device.MAC to shot("song"), Device.IPHONE to shot("songs").inTheme(UiMode.DARK)),
        ),
    )
}

/** The banner rendered into [folder]. */
internal fun banner(folder: String) = banners.first { it.folder == folder }
