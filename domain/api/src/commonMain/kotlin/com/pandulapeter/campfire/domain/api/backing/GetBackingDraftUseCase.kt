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

interface GetBackingDraftUseCase {

    /**
     * The Backing screen's draft and where its groove came from, as a previous run left them, or null when there is no
     * draft or it cannot be read.
     */
    suspend operator fun invoke(): StoredBackingDraft?
}
