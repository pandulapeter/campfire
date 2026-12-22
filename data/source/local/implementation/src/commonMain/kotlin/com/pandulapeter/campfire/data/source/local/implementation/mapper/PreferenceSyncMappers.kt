/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.mapper

import com.pandulapeter.campfire.data.model.preferences.PreferenceCategory
import com.pandulapeter.campfire.data.model.preferences.PreferenceSync
import com.pandulapeter.campfire.data.source.local.implementation.model.PreferenceSyncDocument

internal fun PreferenceSyncDocument.toModel() = PreferenceSync(
    isEnabled = isEnabled,
    categories = categories?.toCategories(),
    joined = joined.toCategories(),
    undecided = undecided.toCategories(),
    answer = PreferenceSync.Answer.entries.firstOrNull { it.id == answer },
)

internal fun PreferenceSync.toDocument() = PreferenceSyncDocument(
    isEnabled = isEnabled,
    categories = categories?.map { it.id },
    joined = joined.map { it.id },
    undecided = undecided.map { it.id },
    answer = answer?.id,
)

private fun List<String>.toCategories() = mapNotNullTo(mutableSetOf(), PreferenceCategory::fromId).toSet()
