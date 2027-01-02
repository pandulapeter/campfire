/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/** The members of a stored document or of one of its entries but the ones called [keys], which this version knows. */
internal fun JsonObject.without(keys: Set<String>) = JsonObject(filterKeys { it !in keys })

/** Members this version does not know as a model carries them, nothing where there are none. */
internal fun JsonObject.toFieldsText() = if (isEmpty()) "" else toString()

/** The model's text is only ever one [toFieldsText] wrote, but it is a public field, and a save is no place to fail. */
internal fun String.toFields() = if (isEmpty()) JsonObject(emptyMap()) else try {
    Json.parseToJsonElement(this) as? JsonObject ?: JsonObject(emptyMap())
} catch (_: IllegalArgumentException) {
    JsonObject(emptyMap())
}
