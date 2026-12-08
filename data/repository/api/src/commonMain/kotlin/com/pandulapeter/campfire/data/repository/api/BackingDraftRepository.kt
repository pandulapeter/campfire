/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.api

/**
 * The Backing screen's draft, a ChordPro text kept on the device outside the library and the preferences: never
 * exported, synced, or backed up.
 */
interface BackingDraftRepository {

    /** Null when there is none, and when the one there cannot be read. */
    suspend fun loadBackingDraft(): String?

    /** Replaces the stored draft, null deleting it. Writes land in the order they were asked for. */
    suspend fun saveBackingDraft(text: String?)
}
