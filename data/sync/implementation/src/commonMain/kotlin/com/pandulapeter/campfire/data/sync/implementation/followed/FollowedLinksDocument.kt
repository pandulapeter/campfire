/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.followed

import com.pandulapeter.campfire.data.model.JsonBounds
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.data.source.remote.api.sync.FolderDocumentMerges
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/**
 * `followed-links.json` at the root of the cloud folder: the links the user follows, by their addresses alone, whose
 * content every device downloads for itself. How the songs are played stays on each device.
 *
 * @param entries In the order they were followed. One this version cannot open is kept for the devices that can.
 * @param unknownFields The members of a later version, kept through this one's edits.
 */
internal data class FollowedLinksDocument(
    val entries: List<Entry> = emptyList(),
    val unknownFields: Map<String, JsonElement> = emptyMap(),
) {

    /** The keys of the links this version can open. */
    val keys: Set<String> get() = entries.mapNotNullTo(mutableSetOf()) { it.key }

    /** @param fields The entry as it is written, [LINK_KEY] among them. */
    data class Entry(val fields: JsonObject) {

        val link = ((fields[LINK_KEY] as? JsonPrimitive)?.contentOrNull?.let(ShareLinks::parse) as? SharedLink.CloudCopy)

        val key = link?.let(FollowedName::keyOf)

        companion object {
            fun of(link: SharedLink.CloudCopy) = Entry(JsonObject(mapOf(LINK_KEY to JsonPrimitive(link.landingUrl))))
        }
    }

    fun encode() = json.encodeToString(
        JsonElement.serializer(),
        JsonObject(unknownFields + mapOf(VERSION_KEY to JsonPrimitive(VERSION), LINKS_KEY to JsonArray(entries.map { it.fields }))),
    )

    sealed interface Decoded {

        data class Readable(val document: FollowedLinksDocument) : Decoded

        /** A later version's list, which this one neither follows nor edits. */
        data object FromNewerVersion : Decoded

        /** Not JSON, or not this shape: edited by hand, or cut short. */
        data object Unreadable : Decoded
    }

    /**
     * Two lists a folder holds at once (a Google Drive with two library folders): every link of either. One unfollowed in
     * one of them alone may come back that way, which asks for a second Unfollow; one dropped would leave every device.
     */
    object Merge : FolderDocumentMerges.Merge {

        override fun merge(kept: ByteArray, other: ByteArray): ByteArray? {
            val keptDocument = (decode(kept.decodeToString()) as? Decoded.Readable)?.document ?: return null
            val otherDocument = (decode(other.decodeToString()) as? Decoded.Readable)?.document ?: return null
            val keys = keptDocument.keys
            val missing = otherDocument.entries.filter { if (it.key == null) it !in keptDocument.entries else it.key !in keys }
            return if (missing.isEmpty()) null else keptDocument.copy(entries = keptDocument.entries + missing).encode().encodeToByteArray()
        }
    }

    companion object {

        const val FILE_NAME = "followed-links.json"
        private const val VERSION = 1
        private const val VERSION_KEY = "version"
        private const val LINKS_KEY = "links"
        private const val LINK_KEY = "link"
        private val json = Json { prettyPrint = true }

        fun decode(text: String): Decoded {
            // The folder can be edited by hand, and the parser would overflow the stack or the heap past these bounds.
            if (!JsonBounds.isWithin(text, maxTokens = JsonBounds.MAX_TOKENS)) return Decoded.Unreadable
            val root = try {
                json.parseToJsonElement(text) as? JsonObject
            } catch (_: SerializationException) {
                null
            } ?: return Decoded.Unreadable
            val version = (root[VERSION_KEY] as? JsonPrimitive)?.intOrNull ?: return Decoded.Unreadable
            if (version > VERSION) return Decoded.FromNewerVersion
            val links = root[LINKS_KEY] as? JsonArray ?: return Decoded.Unreadable
            return Decoded.Readable(
                FollowedLinksDocument(
                    entries = links.filterIsInstance<JsonObject>().map(::Entry).distinctBy { it.key ?: it.fields },
                    unknownFields = root - setOf(VERSION_KEY, LINKS_KEY),
                ),
            )
        }
    }
}
