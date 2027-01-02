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

import com.pandulapeter.campfire.data.model.JsonBounds
import com.pandulapeter.campfire.data.model.setlist.NewerSetlistException
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject

/**
 * How a `*.setlist.json` file is read and written. The fields this version knows go through the serializer. Every
 * other member of the document and of each song is kept in `unknownFields` and written back after them, so a
 * field added by a later version, or by hand, outlives this version changing the setlist. The file is shared with
 * those versions through an export or a sync run.
 */
internal object SetlistDocumentFormat {

    /** Pretty printed because these files are meant to survive an export and be readable (and editable) outside the app. */
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        // A null where a value belongs says nothing, so the field falls back on its default like a missing one does.
        coerceInputValues = true
    }

    private val DOCUMENT_KEYS = SetlistDocument.serializer().descriptor.elementNames.toSet()
    private val SONG_KEYS = SetlistSongDocument.serializer().descriptor.elementNames.toSet()
    private const val SONGS_KEY = "songs"
    private const val VERSION_KEY = "version"

    /**
     * The format this version reads and writes. A later version bumps it only for a change older ones cannot pass
     * through, and it is that version that writes [VERSION_KEY]; nothing here writes it, so a file without it is this
     * format. The key is not declared, so it is kept in `unknownFields` like any other member this version does not know.
     */
    private const val FORMAT_VERSION = 1

    /**
     * What a later version writes for a change older ones can pass through but not show: the names of the features the setlist
     * uses, an array of texts. Such a document is read and changed as any other, the key kept as [VERSION_KEY] is, and the user
     * is told to update ([needsNewerVersion]). To be preferred over a bump of [FORMAT_VERSION] wherever the songs still make
     * a setlist.
     */
    private const val REQUIRES_KEY = "requires"

    /** The features this version knows, none so far; one that adds some names them here and writes them in the setlists using them. */
    private val KNOWN_FEATURES = emptySet<String>()

    /**
     * A song entry the app writes is at most about 9 tokens, so this holds over 10,000 songs, more than any library the
     * import's size budget admits, while the tree stays under about 15 MB.
     */
    private const val MAX_SETLIST_TOKENS = 100_000

    /**
     * Throws [IllegalArgumentException] on a text that is not a setlist document, as the serializer does, and on one past
     * [JsonBounds]' depth or [MAX_SETLIST_TOKENS] before it is parsed: the launch-time loaders read every setlist in the
     * library through here, not only an imported one.
     *
     * Also throws ([NewerSetlistException]) on a document whose [VERSION_KEY] is a number above [FORMAT_VERSION]: one written by a later version in a
     * format this one cannot keep what it carries through. Every caller skips a document that does not decode and
     * leaves its file alone, so the gate only ever hides such a file from this version, never writes over it.
     */
    fun decode(text: String): SetlistDocument {
        require(JsonBounds.isWithin(text, maxTokens = MAX_SETLIST_TOKENS)) { "The setlist is too large or too deeply nested to read." }
        val element = json.parseToJsonElement(text)
        val version = ((element as? JsonObject)?.get(VERSION_KEY) as? JsonPrimitive)?.takeUnless { it.isString }?.doubleOrNull
        if (version != null && version > FORMAT_VERSION) throw NewerSetlistException()
        val document = json.decodeFromJsonElement<SetlistDocument>(element)
        // The songs decode one for one from the array, so the index is what pairs each with its own leftovers.
        val songs = (element.jsonObject[SONGS_KEY] as? JsonArray).orEmpty()
        return document.copy(
            unknownFields = element.jsonObject.without(DOCUMENT_KEYS),
            songs = document.songs.mapIndexed { index, song ->
                song.copy(unknownFields = (songs.getOrNull(index) as? JsonObject)?.without(SONG_KEYS) ?: song.unknownFields)
            },
        )
    }

    /** Whether [document] names a feature in [REQUIRES_KEY] that is not among [KNOWN_FEATURES]. */
    fun needsNewerVersion(document: SetlistDocument) = (document.unknownFields[REQUIRES_KEY] as? JsonArray).orEmpty()
        .any { feature -> (feature as? JsonPrimitive)?.takeIf { it.isString }?.content?.let { it !in KNOWN_FEATURES } == true }

    fun encode(document: SetlistDocument): String {
        val songs = JsonArray(document.songs.map { song -> JsonObject(json.encodeToJsonElement(song).jsonObject + song.unknownFields) })
        val known = json.encodeToJsonElement(document).jsonObject
        // Known first, in the serializer's order, and "songs" replaced where it stands rather than moved to the end. An
        // empty list is left out, as the serializer leaves out every field at its default.
        val withSongs = if (document.songs.isEmpty()) known else known + (SONGS_KEY to songs)
        return json.encodeToString(JsonElement.serializer(), JsonObject(withSongs + document.unknownFields))
    }

    private fun JsonObject.without(keys: Set<String>) = JsonObject(filterKeys { it !in keys })
}
