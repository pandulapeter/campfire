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

import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.follow.FollowedSongSettings

/** What is kept for the followed song [fileName], null for one of the library or with nothing kept. */
fun UserPreferences.followedSettingsOf(fileName: String): FollowedSongSettings? {
    if (followedLinks.isEmpty()) return null
    val name = FollowedName.parse(fileName) ?: return null
    return followedLinks.firstOrNull { it.key == name.key }?.songSettings?.get(name.fileName)
}

/** These preferences with [change] made to what is kept for the followed song [name], or null where its link is not followed. */
fun UserPreferences.withFollowedSettings(name: FollowedName, change: (FollowedSongSettings) -> FollowedSongSettings): UserPreferences? {
    if (followedLinks.none { it.key == name.key }) return null
    return copy(
        followedLinks = followedLinks.map { link ->
            if (link.key != name.key) return@map link
            val settings = change(link.songSettings[name.fileName] ?: FollowedSongSettings())
            link.copy(songSettings = if (settings == FollowedSongSettings()) link.songSettings - name.fileName else link.songSettings + (name.fileName to settings))
        },
    )
}

/** The speed the song [fileName] scrolls by itself at, of the library or followed, null for its own pace. */
fun UserPreferences.autoScrollSpeedOf(fileName: String): Int? = autoScrollSpeeds[fileName] ?: followedSettingsOf(fileName)?.autoScrollSpeed

fun UserPreferences.withAutoScrollSpeed(fileName: String, speed: Int?): UserPreferences = withSongSetting(
    fileName = fileName,
    followed = { it.copy(autoScrollSpeed = speed) },
    own = { copy(autoScrollSpeeds = if (speed == null) autoScrollSpeeds - fileName else autoScrollSpeeds + (fileName to speed)) },
)

/** The keys of the sections folded away in the song [fileName], of the library or followed. */
fun UserPreferences.foldedSectionsOf(fileName: String): Set<String> = foldedSections[fileName] ?: followedSettingsOf(fileName)?.foldedSections.orEmpty()

fun UserPreferences.withFoldedSections(fileName: String, sections: Set<String>): UserPreferences = withSongSetting(
    fileName = fileName,
    followed = { it.copy(foldedSections = sections) },
    own = { copy(foldedSections = if (sections.isEmpty()) foldedSections - fileName else foldedSections + (fileName to sections)) },
)

/** The accents tapped for every song that has its own, by time signature, the followed ones under their followed names. */
val UserPreferences.songBeatLevels: Map<String, Map<String, List<String>>>
    get() = beatLevels + followedLinks.flatMap { link ->
        link.songSettings.filterValues { it.beatLevels.isNotEmpty() }.map { (fileName, settings) -> FollowedName(key = link.key, fileName = fileName).toString() to settings.beatLevels }
    }

fun UserPreferences.withSongBeatLevels(fileName: String, levels: Map<String, List<String>>): UserPreferences = withSongSetting(
    fileName = fileName,
    followed = { it.copy(beatLevels = levels) },
    own = { copy(beatLevels = if (levels.isEmpty()) beatLevels - fileName else beatLevels + (fileName to levels)) },
)

/** A setting of the song [fileName] changed where it is kept: with its link ([followed]) or in the library's maps ([own]). */
private fun UserPreferences.withSongSetting(
    fileName: String,
    followed: (FollowedSongSettings) -> FollowedSongSettings,
    own: UserPreferences.() -> UserPreferences,
): UserPreferences {
    val name = FollowedName.parse(fileName) ?: return own()
    // A link unfollowed while its song was still on screen keeps nothing.
    return withFollowedSettings(name, followed) ?: this
}
