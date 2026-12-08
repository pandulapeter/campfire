/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.backing

import com.pandulapeter.campfire.data.model.groove.StoredBackingDraft

interface SaveBackingDraftUseCase {

    /**
     * Keeps the Backing screen's draft, a ChordPro text, and where its groove came from on the device, outside the
     * library and the preferences, or removes both when [draft] is null. They are never exported, synced, or backed up.
     */
    suspend operator fun invoke(draft: StoredBackingDraft?)
}
