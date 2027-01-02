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

import com.pandulapeter.campfire.chordpro.ChordProDuration
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** A break of a setlist, each member left out of the file where it says nothing. */
internal data class SetlistBreakDocument(
    val title: String = "",
    /** In the form of a song's `{duration}`. */
    val duration: String? = null,
    /** The same as [SetlistDocument.unknownFields], for one break. */
    val unknownFields: JsonObject = JsonObject(emptyMap()),
)

/**
 * Reads a list of breaks as far as it is one: a value that is no list, a member that is no object, and a title that is no
 * text and a duration that is none are each passed over, as [SetlistDocument]'s other optional fields do, since none of them may make the
 * setlist unreadable.
 */
@OptIn(ExperimentalSerializationApi::class)
internal object SetlistBreaksSerializer : KSerializer<List<SetlistBreakDocument>> {

    private const val TITLE_KEY = "title"
    private const val DURATION_KEY = "duration"

    override val descriptor: SerialDescriptor = SerialDescriptor("SetlistBreaks", ListSerializer(JsonElement.serializer()).descriptor)

    override fun deserialize(decoder: Decoder) = ((decoder as JsonDecoder).decodeJsonElement() as? JsonArray).orEmpty()
        .filterIsInstance<JsonObject>()
        .map { members ->
            SetlistBreakDocument(
                title = members.textOf(TITLE_KEY).orEmpty(),
                duration = members.durationOf(DURATION_KEY),
                // A title or a length written by hand that does not read as one stays in the file until another takes its place.
                unknownFields = JsonObject(members.filterNot { (key, _) -> (key == TITLE_KEY && members.textOf(key) != null) || (key == DURATION_KEY && members.durationOf(key) != null) }),
            )
        }

    override fun serialize(encoder: Encoder, value: List<SetlistBreakDocument>) = (encoder as JsonEncoder).encodeJsonElement(
        JsonArray(
            value.map { document ->
                JsonObject(
                    buildMap {
                        putAll(document.unknownFields)
                        if (document.title.isNotEmpty()) put(TITLE_KEY, JsonPrimitive(document.title))
                        document.duration?.let { put(DURATION_KEY, JsonPrimitive(it)) }
                    },
                )
            },
        ),
    )

    private fun JsonObject.durationOf(key: String) = textOf(key)?.takeIf { ChordProDuration.parse(it) != null }

    private fun JsonObject.textOf(key: String) = (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content
}
