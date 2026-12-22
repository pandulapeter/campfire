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
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull

/**
 * One preference the devices can share: where it is in the folder's document ([key] under its [category], neither ever
 * changed), and how it is read from the preferences and written into them.
 *
 * @param decode Null for a value this version could not have written, which is passed through untouched.
 */
internal class SyncedSetting<T : Any>(
    val category: PreferenceCategory,
    val key: String,
    private val encode: (T) -> JsonElement,
    private val decode: (JsonElement) -> T?,
    private val get: (UserPreferences) -> T,
    private val set: UserPreferences.(T) -> UserPreferences,
) {

    /** The setting as an entry of `SyncIndexDocument.syncedPreferencesFields`. */
    val path = "${SyncedPreferencesDocument.SETTINGS}.${category.id}.$key"

    fun read(preferences: UserPreferences) = encode(get(preferences))

    fun isReadable(value: JsonElement) = decode(value) != null

    /** [preferences] with [value], or as they are where it is not readable. */
    fun write(preferences: UserPreferences, value: JsonElement) = decode(value)?.let { preferences.set(it) } ?: preferences
}

internal fun flag(category: PreferenceCategory, key: String, get: (UserPreferences) -> Boolean, set: UserPreferences.(Boolean) -> UserPreferences) =
    SyncedSetting(category, key, ::JsonPrimitive, { (it as? JsonPrimitive)?.takeUnless { value -> value.isString }?.booleanOrNull }, get, set)

internal fun number(category: PreferenceCategory, key: String, range: IntRange, get: (UserPreferences) -> Int, set: UserPreferences.(Int) -> UserPreferences) =
    SyncedSetting(category, key, ::JsonPrimitive, { (it as? JsonPrimitive)?.takeUnless { value -> value.isString }?.intOrNull?.takeIf(range::contains) }, get, set)

/** One of [entries], by the id [idOf] gives it. */
internal fun <T : Any> choice(
    category: PreferenceCategory,
    key: String,
    entries: List<T>,
    idOf: (T) -> String,
    get: (UserPreferences) -> T,
    set: UserPreferences.(T) -> UserPreferences,
) = SyncedSetting(category, key, { JsonPrimitive(idOf(it)) }, { value -> value.text?.let { id -> entries.firstOrNull { idOf(it) == id } } }, get, set)

/** An id the preferences keep as it is, whether or not this version knows it. */
internal fun id(category: PreferenceCategory, key: String, get: (UserPreferences) -> String, set: UserPreferences.(String) -> UserPreferences) =
    SyncedSetting(category, key, ::JsonPrimitive, { value -> value.text?.takeIf { it.isNotBlank() } }, get, set)

internal fun ids(
    category: PreferenceCategory,
    key: String,
    get: (UserPreferences) -> Map<String, String>,
    set: UserPreferences.(Map<String, String>) -> UserPreferences,
) = SyncedSetting(
    category = category,
    key = key,
    encode = { values -> JsonObject(values.mapValues { JsonPrimitive(it.value) }) },
    decode = { value -> (value as? JsonObject)?.mapValues { it.value.text.orEmpty() }?.takeIf { values -> values.values.none { it.isBlank() } } },
    get = get,
    set = set,
)

internal fun idLists(
    category: PreferenceCategory,
    key: String,
    get: (UserPreferences) -> Map<String, List<String>>,
    set: UserPreferences.(Map<String, List<String>>) -> UserPreferences,
) = SyncedSetting(
    category = category,
    key = key,
    encode = { lists -> JsonObject(lists.mapValues { (_, ids) -> JsonArray(ids.map(::JsonPrimitive)) }) },
    decode = { value ->
        (value as? JsonObject)
            ?.mapValues { (_, ids) -> (ids as? JsonArray)?.mapNotNull { it.text }?.takeIf { it.size == ids.size }.orEmpty() }
            ?.takeIf { lists -> lists.values.none { it.isEmpty() } }
    },
    get = get,
    set = set,
)

private val JsonElement.text get() = (this as? JsonPrimitive)?.takeIf { it.isString }?.content
