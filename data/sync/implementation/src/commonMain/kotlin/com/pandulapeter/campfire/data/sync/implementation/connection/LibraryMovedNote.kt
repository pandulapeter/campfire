/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.connection

import com.pandulapeter.campfire.data.model.sync.LibraryMovedNotice
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * `library-moved.json`, the folder document a device leaves as it disconnects to move the library to another service.
 * Only ever written whole and read whole: [id] is new for every move, and [movedAt] is the moving device's clock, shown as
 * a day and never compared with anything.
 */
@Serializable
internal data class LibraryMovedNote(
    val version: Int = 0,
    val id: String = "",
    val movedAt: Long = 0,
) {

    fun encode() = json.encodeToString(this).encodeToByteArray()

    fun toNotice() = LibraryMovedNotice(id = id, movedAt = movedAt)

    companion object {

        const val FILE_NAME = "library-moved.json"

        /** The one version there is. A newer one may mean something this version cannot say, so it shows nothing. */
        const val VERSION = 1

        private val json = Json { ignoreUnknownKeys = true }

        /** The note [bytes] hold, or null for anything that is not one this version understands. */
        fun decode(bytes: ByteArray): LibraryMovedNote? = try {
            json.decodeFromString<LibraryMovedNote>(bytes.decodeToString()).takeIf { it.version == VERSION && it.id.isNotEmpty() }
        } catch (_: IllegalArgumentException) {
            // A SerializationException included: the note only ever adds a notice, so anything unreadable is none.
            null
        }
    }
}
