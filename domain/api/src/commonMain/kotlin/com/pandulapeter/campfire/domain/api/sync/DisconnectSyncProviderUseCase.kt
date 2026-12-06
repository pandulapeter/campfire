/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.sync

interface DisconnectSyncProviderUseCase {

    /**
     * Forgets the account. Nothing in the library and nothing in the remote folder is touched, but for a move
     * ([isMoving]), which first leaves the folder a note telling the devices still syncing with it. Answers false only
     * for a move whose note could not be left; the account is forgotten either way.
     */
    suspend operator fun invoke(isMoving: Boolean): Boolean
}
