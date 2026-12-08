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

interface SaveBackingDraftUseCase {

    /**
     * Keeps the Backing screen's draft, a ChordPro text, on the device, outside the library and the preferences, or
     * removes it when [text] is null. It is never exported, synced, or backed up.
     */
    suspend operator fun invoke(text: String?)
}
