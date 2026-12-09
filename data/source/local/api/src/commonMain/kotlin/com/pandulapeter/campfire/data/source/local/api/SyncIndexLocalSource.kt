/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.api

/**
 * What sync remembers between runs on this device besides the tokens - the index, one note about the credentials, and one
 * about how the last connection ended - next to the preferences and so outside `library/`: neither is the user's data, and an export must not carry them.
 *
 * The index is an opaque string here. What is in it belongs to the repository that writes it, and the storage layer
 * has no business knowing its shape. The note is about credentials but goes with the index: its only client is the
 * repository, which decides when a previous installation's credentials are forgotten.
 */
interface SyncIndexLocalSource {

    /**
     * What the last successful run saw, which is how the next one tells a change from a deletion. Null only when there is
     * none; one that is there and cannot be read throws [LibraryStorageException], since a run that took it for none
     * would bring back every file deleted since and upload again every file deleted elsewhere.
     */
    suspend fun loadSyncIndex(): String?

    suspend fun saveSyncIndex(document: String?)

    /**
     * Whether forgetting the stored credentials is still owed: noted before a fresh installation forgets what a
     * previous one left in a store that outlived it, and cleared once that has succeeded or a connection made here has
     * replaced it. A file of this installation's own, so that the start up after a failed attempt - which is no longer
     * a first launch - still knows the credentials in the store are not this installation's. Kept out of the device
     * backup: it is about this device's Keychain, and another device has its own.
     */
    suspend fun isForgettingCredentialsOwed(): Boolean

    suspend fun setForgettingCredentialsOwed(isOwed: Boolean)

    /**
     * Whether the last connection ended in a move to another service, or with another device's note about one on screen:
     * the next connection then takes the note it finds in its folder as dismissed (`LibraryMovedNotes`), since that note
     * tells this device of a move it has made itself. Written by every disconnect and crossed off by the next connection's
     * first completed run. Kept out of the device backup with the index it goes with.
     */
    suspend fun isArrivingFromMove(): Boolean

    suspend fun setArrivingFromMove(isArriving: Boolean)

    /**
     * The ids of the moved library notes this device left as it moved away from a folder, newest last, so that coming
     * back to one it withdraws its own note there (`LibraryMovedNotes`): a device connecting to that folder later would
     * otherwise be told the library moved away from the folder it lives in. Kept across connections, out of the device
     * backup, since the notes are this device's own.
     */
    suspend fun leftMoveNotes(): List<String>

    suspend fun setLeftMoveNotes(ids: List<String>)
}
