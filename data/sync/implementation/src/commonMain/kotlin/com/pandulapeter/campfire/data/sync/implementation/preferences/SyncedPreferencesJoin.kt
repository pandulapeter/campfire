/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.preferences

import com.pandulapeter.campfire.data.model.preferences.PreferenceCategory
import com.pandulapeter.campfire.data.model.preferences.PreferenceSync
import com.pandulapeter.campfire.data.sync.implementation.merge.JoinedValues
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * Brings the categories this device shares to one value with the folder's before they are merged. The merge alone cannot:
 * a device that joins differs from the folder in everything it was ever set to, which reads as changes made here, and it
 * would overwrite every other device with them.
 *
 * What differs is left to the user ([PreferenceSync.undecided]) and passed through meanwhile. A setting the last synced
 * document lacks is joined on its own, so that one a later version adds to a category is not decided by its default.
 */
internal object SyncedPreferencesJoin {

    fun join(values: SyncedPreferences, base: JsonObject?, remote: JsonObject?): JoinedValues<SyncedPreferences> {
        val sync = values.preferenceSync
        if (!sync.isEnabled) return JoinedValues(values = values, base = base)
        val categories = sync.categories ?: SyncedPreferencesDocument.categoriesOf(remote).ifEmpty { PreferenceCategory.DEFAULTS }
        val joined = mutableSetOf<PreferenceCategory>()
        val undecided = mutableSetOf<PreferenceCategory>()
        val settings = mutableMapOf<PreferenceCategory, Map<String, JsonElement>>()
        var joinedBase = base
        categories.forEach { category ->
            val here = values.settings.getValue(category)
            val shared = SyncedPreferencesDocument.readableSettingsOf(remote, category)
            val baseKeys = SyncedPreferencesDocument.settingsOf(base, category).keys.takeIf { category in sync.joined }.orEmpty()
            val joiningKeys = here.keys - baseKeys
            val differing = shared.filter { (key, value) -> key in joiningKeys && value != here[key] }
            val answer = sync.answer.takeIf { category in sync.undecided }
            if (differing.isNotEmpty() && answer == null) {
                undecided += category
                settings[category] = here
            } else {
                joined += category
                settings[category] = if (answer == PreferenceSync.Answer.USE_SHARED) here + differing else here
                // The folder's own values are what this device's are now a change from, or no change at all.
                joinedBase = SyncedPreferencesDocument.withSettingsFrom(remote, category, joiningKeys, document = joinedBase)
            }
        }
        return JoinedValues(
            values = values.copy(
                settings = settings,
                preferenceSync = sync.copy(categories = categories, joined = joined, undecided = undecided, answer = null),
            ),
            base = joinedBase,
        )
    }
}
