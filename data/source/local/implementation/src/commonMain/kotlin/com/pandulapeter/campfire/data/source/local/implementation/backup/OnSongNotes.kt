/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.backup

import com.pandulapeter.campfire.data.formats.document.parseXml
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * What an import uses of the `notes` OnSong's library keeps beside a song, or beside a set's entry of one, each null
 * where they do not say. They are a dictionary written as an Apple property list or as JSON, whichever the version of
 * the app wrote; either is read, and one that is neither says nothing.
 *
 * @param isCapoOn Whether the capo moves the chords OnSong shows.
 */
internal class OnSongNotes private constructor(val tempo: Int?, val time: String?, val copyright: String?, val isCapoOn: Boolean?) {

    companion object {

        fun read(text: String?): OnSongNotes {
            val values = text?.takeIf { it.length <= MAX_LENGTH }?.trimStart()?.let { if (it.startsWith("<")) propertyListOf(it) else jsonOf(it) }
            return of(values.orEmpty())
        }

        /** The notes with [values] by their names. */
        fun of(values: Map<String, String>) = OnSongNotes(
            tempo = values["tempo"]?.toDoubleOrNull()?.toInt(),
            time = values["timeSignature"],
            copyright = values["copyright"],
            isCapoOn = values["adjustForCapo"]?.toBooleanStrictOrNull(),
        )

        private fun jsonOf(text: String): Map<String, String>? =
            (ShallowJson.parse(text) as? JsonObject)?.mapNotNull { (key, value) -> (value as? JsonPrimitive)?.let { key to it.content } }?.toMap()

        /** The plain values of a property list's dictionary, whose keys and values are elements in turn, a boolean an element named for it. */
        private fun propertyListOf(text: String): Map<String, String>? {
            val entries = try {
                parseXml(text).child("dict")?.children ?: return null
            } catch (_: IllegalArgumentException) {
                return null
            } catch (_: IllegalStateException) {
                return null
            }
            return entries.zipWithNext().filter { (key, _) -> key.name == "key" }
                .associate { (key, value) -> key.text to if (value.name == "true" || value.name == "false") value.name else value.text }
        }

        private const val MAX_LENGTH = 1 shl 20
    }
}
