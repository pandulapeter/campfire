/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.api.sync

/**
 * How two versions of one folder document ([SyncFolder.downloadDocument]) are brought together, by the document's name.
 * A service may hold two at once that neither replaced: Google Drive does while it holds two library folders, each
 * written by devices that see only their own. For a document named here the provider then keeps the one its own rules
 * keep, writes into it what the other holds that it lacks, and lets the other go only once a version that stands holds
 * all of it; any other document keeps one version, as the provider's rules say. A provider whose folder never holds two
 * versions never asks.
 *
 * A type of its own rather than a map, since the Koin compiler plugin resolves a collection parameter as every definition
 * of its element type (see [SyncProviders]).
 */
class FolderDocumentMerges(private val byName: Map<String, Merge>) {

    /** The names of the documents merged, as the folder documents are named. */
    val names get() = byName.keys

    /** The merge of the document [name], spelled as in [names], or null where it has none. */
    fun of(name: String) = byName[name]

    fun interface Merge {

        /**
         * [kept] with what [other] holds that it lacks, or null where it lacks nothing of it, and [other] can go. Null too
         * where either is not a version this one can merge (unreadable, or a later version's): the provider then keeps
         * [kept] alone, as for a document with no merge. Deterministic, so that devices merging the same two versions at
         * once write the same bytes.
         */
        fun merge(kept: ByteArray, other: ByteArray): ByteArray?
    }

    companion object {
        val None = FolderDocumentMerges(emptyMap())
    }
}
