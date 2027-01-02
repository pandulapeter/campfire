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
import com.pandulapeter.campfire.data.model.notes.NewerSongNotesException
import com.pandulapeter.campfire.data.model.notes.NotedSong
import com.pandulapeter.campfire.data.model.notes.SongNote
import com.pandulapeter.campfire.data.model.notes.SongNotes
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

/**
 * How a `*.notes.json` file is read and written, member by member rather than by a serializer: an item of a kind this version
 * does not know, or whose known members do not hold what they should, is kept whole as [SongNote.Content.Unknown], while a
 * document that is not one, or that holds an item without an id, is refused whole and so never written over.
 *
 * The same notes give the same bytes on every device, which merging them relies on: the members stand in one order, known ones
 * first, and the items and ids in [SongNotes]' own.
 */
internal object SongNotesDocumentFormat {

    /** Pretty printed for the reason a setlist is. */
    private val json = Json { prettyPrint = true }

    /** Bumped only for a change that this version could not carry through; anything else is a new member or a new kind of item. */
    private const val FORMAT_VERSION = 1

    /** About 11 to an item, so some 18,000 of them, a drawing of which nobody finishes. */
    private const val MAX_TOKENS = 200_000

    private const val VERSION = "version"
    private const val SONG = "song"
    private const val TITLE = "title"
    private const val ARTIST = "artist"
    private const val BASES = "bases"
    private const val ITEMS = "items"
    private const val REMOVED = "removed"
    private val DOCUMENT_KEYS = setOf(VERSION, SONG, TITLE, ARTIST, BASES, ITEMS, REMOVED)

    private const val ID = "id"
    private const val BASE = "base"
    private const val LINE = "line"
    private const val STROKE = "stroke"
    private const val NOTE = "note"
    private const val PICTURE = "picture"
    private const val WIDTH = "width"
    private val KINDS = setOf(STROKE, NOTE, PICTURE)

    /** Whether [text] is within what [decode] parses at all. */
    fun isWithinBounds(text: String) = JsonBounds.isWithin(text, maxTokens = MAX_TOKENS)

    /** Throws [IllegalArgumentException] on a text that is no such document, and [NewerSongNotesException] on a later version's. */
    fun decode(fileName: String, text: String): SongNotes {
        require(isWithinBounds(text)) { "The notes are too large or too deeply nested to read." }
        val document = requireNotNull(json.parseToJsonElement(text) as? JsonObject) { "The notes are not an object." }
        document[VERSION]?.let { version ->
            val number = requireNotNull((version as? JsonPrimitive)?.takeUnless { it.isString }?.doubleOrNull) { "The notes' version is not a number." }
            if (number > FORMAT_VERSION) throw NewerSongNotesException()
        }
        return SongNotes(
            fileName = fileName,
            song = document[SONG].textOrNull()?.let { NotedSong(fileName = it, title = document[TITLE].textOrNull().orEmpty(), artist = document[ARTIST].textOrNull().orEmpty()) },
            bases = document[BASES]?.let { bases -> requireNotNull(bases as? JsonObject) { "The notes' bases are not an object." } }.orEmpty()
                .mapValues { (_, text) -> requireNotNull(text.textOrNull()) { "One of the notes' bases is not a text." } },
            items = document.array(ITEMS).map { it.toItem() },
            removed = document.array(REMOVED).map { id -> requireNotNull(id.textOrNull()) { "One of the removed ids is not a text." } },
            unknownFields = document.without(DOCUMENT_KEYS).toFieldsText(),
        ).tidied()
    }

    fun encode(notes: SongNotes): String {
        val document = buildJsonObject {
            put(VERSION, FORMAT_VERSION)
            notes.song?.let { song ->
                put(SONG, song.fileName)
                put(TITLE, song.title)
                put(ARTIST, song.artist)
            }
            put(BASES, JsonObject(notes.bases.mapValues { (_, text) -> JsonPrimitive(text) }))
            put(ITEMS, JsonArray(notes.items.map { it.toJson() }))
            put(REMOVED, JsonArray(notes.removed.map(::JsonPrimitive)))
            notes.unknownFields.toFields().forEach { (key, value) -> put(key, value) }
        }
        return json.encodeToString(JsonElement.serializer(), document)
    }

    private fun JsonElement.toItem(): SongNote {
        val item = requireNotNull(this as? JsonObject) { "One of the notes is not an object." }
        val id = requireNotNull(item[ID].textOrNull()?.takeIf { it.isNotBlank() }) { "One of the notes has no id." }
        val base = item[BASE].textOrNull()
        val line = (item[LINE] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull?.takeIf { it >= 0 }
        val content = item.toContent()?.takeIf {
            val isPlaceRead = (BASE in item) == (base != null) && (LINE in item) == (line != null) && (base == null) == (line == null)
            isPlaceRead && (base != null || it !is SongNote.Content.Stroke)
        } ?: SongNote.Content.Unknown
        val known = buildSet {
            add(ID)
            if (base != null) add(BASE)
            if (line != null) add(LINE)
            addAll(content.toFields().keys)
        }
        return SongNote(id = id, base = base, line = line, content = content, unknownFields = item.without(known).toFieldsText())
    }

    /** Null where the item names none or several of the [KINDS], or the one it names does not hold what it should. */
    private fun JsonObject.toContent(): SongNote.Content? = when (keys.singleOrNull { it in KINDS }) {
        STROKE -> this[STROKE].textOrNull()?.let(SongNote.Content::Stroke)
        NOTE -> this[NOTE].textOrNull()?.let(SongNote.Content::Text)
        PICTURE -> this[PICTURE].textOrNull()?.takeIf { WIDTH !in this || this[WIDTH].textOrNull() != null }
            ?.let { SongNote.Content.Picture(fileName = it, width = this[WIDTH].textOrNull()) }
        else -> null
    }

    private fun SongNote.toJson() = buildJsonObject {
        put(ID, id)
        base?.let { put(BASE, it) }
        line?.let { put(LINE, it) }
        (content.toFields() + unknownFields.toFields()).forEach { (key, value) -> put(key, value) }
    }

    private fun SongNote.Content.toFields(): Map<String, JsonElement> = when (this) {
        is SongNote.Content.Stroke -> mapOf(STROKE to JsonPrimitive(attributes))
        is SongNote.Content.Text -> mapOf(NOTE to JsonPrimitive(text))
        is SongNote.Content.Picture -> listOfNotNull(PICTURE to JsonPrimitive(fileName), width?.let { WIDTH to JsonPrimitive(it) }).toMap()
        SongNote.Content.Unknown -> emptyMap()
    }

    private fun JsonObject.array(key: String) =
        this[key]?.let { value -> requireNotNull(value as? JsonArray) { "The notes' \"$key\" is not a list." } }.orEmpty()

    private fun JsonElement?.textOrNull() = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun JsonObject.without(keys: Set<String>) = JsonObject(filterKeys { it !in keys })

    private fun JsonObject.toFieldsText() = if (isEmpty()) "" else toString()

    /** Only ever what [toFieldsText] wrote. */
    private fun String.toFields() = if (isEmpty()) JsonObject(emptyMap()) else json.parseToJsonElement(this) as JsonObject
}
