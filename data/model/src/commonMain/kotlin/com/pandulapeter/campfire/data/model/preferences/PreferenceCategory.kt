/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.preferences

/**
 * What the user decides as one when choosing which preferences their devices share: two preferences are in one category only
 * if nobody would want one of them shared and not the other. A preference in none (the text size, the volumes, the read only
 * mode, the update check, and whatever was shown or asked once) is always each device's own.
 *
 * @param id Names the category in the cloud folder's `preferences.json` and in the stored preferences; never changed.
 * @param isOnByDefault Off for what depends on the screen or the room a device is used in rather than on its user.
 */
enum class PreferenceCategory(val id: String, val isOnByDefault: Boolean = true) {
    LANGUAGE("language"),
    COLORS("colors"),
    LIGHT_OR_DARK("lightOrDark", isOnByDefault = false),
    FEATURES("features"),
    SORTING("sorting"),
    SONG_LAYOUT("songLayout", isOnByDefault = false),
    TEXT("text"),
    SONG_CONTENTS("songContents"),
    DOCK("dock"),
    CHORD_NAMES("chordNames"),
    INSTRUMENT("instrument"),
    METRONOME_AND_BACKING("metronomeAndBacking"),
    PDF("pdf"),
    ;

    companion object {
        val DEFAULTS = entries.filterTo(mutableSetOf()) { it.isOnByDefault }.toSet()

        fun fromId(id: String) = entries.firstOrNull { it.id == id }
    }
}
