/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.audience

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** [AudienceFrame]s as text, for the screens that are drawn by another page or another device. */
object AudienceFrames {

    /** Raised when a receiver that does not know a change would draw the song wrongly, not for a field it can ignore. */
    const val VERSION = 1

    private val json = Json { ignoreUnknownKeys = true }

    /** [frame], or a black screen for null, as [decode] reads it. */
    fun encode(frame: AudienceFrame?) = json.encodeToString(Envelope.serializer(), Envelope(version = VERSION, frame = frame))

    /**
     * What [text] asks to be shown: null for a text that is no frame, or for one from a newer app whose frames this one
     * does not know, which leaves the screen on what it shows.
     */
    fun decode(text: String): Received? = try {
        // The version is read before the frame, whose newer form might not be readable at all.
        if (json.decodeFromString(Version.serializer(), text).version > VERSION) {
            null
        } else {
            Received(json.decodeFromString(Envelope.serializer(), text).frame)
        }
    } catch (_: IllegalArgumentException) {
        null
    }

    /** A message that could be read: [frame] is null for a black screen. */
    data class Received(val frame: AudienceFrame?)

    @Serializable
    private data class Envelope(val version: Int, val frame: AudienceFrame? = null)

    @Serializable
    private data class Version(val version: Int)
}
