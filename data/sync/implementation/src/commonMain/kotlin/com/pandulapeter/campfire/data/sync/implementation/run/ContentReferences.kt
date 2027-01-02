/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.run

import com.pandulapeter.campfire.data.model.library.SyncCollection
import com.pandulapeter.campfire.data.sync.implementation.SyncKey

/**
 * What the documents of this device name, each content collection judged by the documents that name files of it alone
 * ([SyncReferences.target]): what becomes of one collection's files never waits for, or depends on, another's documents.
 *
 * @param byDocument The names each referencing document that was read holds.
 * @param unread The referencing collections of which some document could not be read, or was too large to be.
 */
internal class ContentReferences(
    private val byDocument: Map<SyncKey, Set<String>>,
    private val unread: Set<SyncCollection>,
    private val references: Map<SyncCollection, SyncReferences>,
) {

    /** The content collection the documents of [collection] name files of, null where they name none. */
    fun targetOf(collection: SyncCollection) = references[collection]?.target

    /**
     * The names of the files of [content] the documents [isCounted] accepts name, or null where a document that may name any of
     * them could not be read.
     */
    fun namedIn(content: SyncCollection, isCounted: (document: SyncKey) -> Boolean = { true }): Set<String>? =
        if (unread.any { targetOf(it) == content }) {
            null
        } else {
            byDocument.filterKeys { targetOf(it.kind) == content && isCounted(it) }.values.flatMapTo(hashSetOf()) { it }
        }
}
