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

import com.pandulapeter.campfire.data.model.style.StoredBackingDraft

/**
 * The Backing screen's draft, one ChordPro text kept in a file of its own outside the library and the preferences
 * document: it is rewritten whole every time an edit holds still, and the preferences document, which every screen
 * reads, would be rewritten and published with it. Where its style came from is kept in a second file beside it, so
 * that the draft's stays plain ChordPro. Never exported, synced, or backed up.
 */
interface BackingDraftLocalSource {

    /**
     * Null when there is none, and when the one there cannot be read, which is first set aside under a name of its own,
     * so that the next edit is saved without writing over it; one that can be neither read nor set aside throws
     * [LibraryStorageException], since a draft taken for none would be written over. An origin that cannot be read is
     * none, the text kept.
     */
    suspend fun loadBackingDraft(): StoredBackingDraft?

    /** Replaces the stored draft and its origin; null deletes both. */
    suspend fun saveBackingDraft(draft: StoredBackingDraft?)
}
