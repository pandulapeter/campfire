/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.preferences

interface StoreUserPreferencesUseCase {

    /**
     * Writes the preferences on show where the last write of them failed (a full device) and nothing has written them since,
     * and does nothing otherwise: a change stays on show either way, and one never written is gone with the next start.
     */
    suspend operator fun invoke()
}
